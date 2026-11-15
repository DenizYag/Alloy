package de.studienplaner.service;

import de.studienplaner.service.DatenPfad.Ort;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * SQL-Export beim Beenden: echter H2-Export einer erfundenen Temp-Datenbank (und Wiederherstellung daraus), Reihenfolge im Beenden-Ablauf
 * (nach dem Checkpoint, vor dem Schließen), Aufbewahrung (5 neueste, verdächtige getrennt), nie blockierend, nur Dateien im Sicherungsordner,
 * der Pfad des neuesten Exports in der Verlust-Warnung. Nie die echte Datenbank.
 */
class DatenExportTest {

    private static final LocalDateTime JETZT = LocalDateTime.of(2026, 11, 8, 21, 0, 0);
    private static final DatenStand STAND = new DatenStand(1, 5, 2, Set.of(1L));

    @TempDir
    Path temp;

    private Ort ort() {
        return new Ort(temp.resolve("data"));
    }

    private List<String> dateien(Path ordner) throws IOException {
        try (var s = Files.list(ordner)) {
            return s.map(p -> p.getFileName().toString()).sorted().toList();
        }
    }

    @Test
    void derExportEnthaeltDieDatenUndLaesstSichInEineLeereDatenbankSpielen() throws Exception {
        String url = DatenPfad.jdbcUrl(temp.resolve("quelle"));
        Ort ort = new Ort(temp.resolve("quelle"));
        try (Connection c = DriverManager.getConnection(url, "sa", ""); Statement s = c.createStatement()) {
            s.execute("CREATE TABLE MODUL (ID BIGINT PRIMARY KEY, NAME VARCHAR(50))");
            s.execute("INSERT INTO MODUL VALUES (1, 'Beispiel Alpha'), (2, 'Beispiel Beta'), (3, 'Beispiel Gamma')");
            Optional<Path> export = DatenExport.exportieren(ort, JETZT, false, datei -> {
                try {
                    s.execute(DatenExport.skriptBefehl(datei));
                } catch (SQLException e) {
                    throw new IllegalStateException(e);
                }
            });
            assertThat(export).isPresent();
            assertThat(export.get().getParent()).isEqualTo(ort.sicherungsordner());
            assertThat(export.get().getFileName().toString()).isEqualTo("studienplaner-2026-11-08_21-00-00.sql");
            assertThat(Files.size(export.get())).isGreaterThan(0);
        }
        // zurückspielen: in eine NEUE, leere Datenbank
        Path skript = ort.sicherungsordner().resolve("studienplaner-2026-11-08_21-00-00.sql");
        try (Connection c = DriverManager.getConnection("jdbc:h2:mem:zurueck;DB_CLOSE_DELAY=-1", "sa", ""); Statement s = c.createStatement()) {
            s.execute("RUNSCRIPT FROM '" + skript.toString().replace('\\', '/') + "'");
            try (var r = s.executeQuery("SELECT COUNT(*) FROM MODUL")) {
                r.next();
                assertThat(r.getLong(1)).isEqualTo(3);
            }
        }
    }

    @Test
    void fuenfNeuesteBleibenAelterePassenNichtVerdraengtVerdaechtigeZaehlenGetrennt() throws IOException {
        Ort ort = ort();
        for (int i = 0; i < 8; i++) {
            assertThat(DatenExport.exportieren(ort, JETZT.plusMinutes(i), false, datei -> schreibe(datei, "gut"))).isPresent();
        }
        for (int i = 0; i < 4; i++) {
            assertThat(DatenExport.exportieren(ort, JETZT.plusHours(1 + i), true, datei -> schreibe(datei, "klein"))).isPresent();
        }
        Files.writeString(ort.sicherungsordner().resolve("eigene-notiz.txt"), "bleibt");
        Files.writeString(ort.sicherungsordner().resolve("studienplaner-eigene.sql"), "fremd, kein Export-Name");

        List<String> namen = dateien(ort.sicherungsordner());

        assertThat(namen.stream().filter(n -> n.matches("studienplaner-[\\d_-]+\\.sql")).toList()).as("fünf gute").hasSize(5)
                .contains("studienplaner-2026-11-08_21-07-00.sql").doesNotContain("studienplaner-2026-11-08_21-02-00.sql");
        assertThat(namen.stream().filter(n -> n.endsWith("-verdaechtig.sql")).toList()).as("zwei verdächtige").hasSize(2);
        assertThat(namen).contains("eigene-notiz.txt", "studienplaner-eigene.sql");
        assertThat(DatenExport.neuester(ort)).contains(ort.sicherungsordner().resolve("studienplaner-2026-11-08_21-07-00.sql")); // nie ein verdächtiger
    }

    @Test
    void einFehlerBlockiertNieNichtsHalbesBleibtUndNichtsWirdUeberschrieben() throws IOException {
        Ort ort = ort();

        assertThat(DatenExport.exportieren(ort, JETZT, false, datei -> {
            schreibe(datei, "halb");
            throw new IllegalStateException("Export geht nicht");
        })).isEmpty();
        assertThat(dateien(ort.sicherungsordner())).as("auch die halbe .tmp-Datei ist weg").isEmpty();

        assertThat(DatenExport.exportieren(ort, JETZT, false, datei -> { })).as("leere Datei zählt nicht").isEmpty();
        assertThat(dateien(ort.sicherungsordner())).isEmpty();

        assertThat(DatenExport.exportieren(ort, JETZT, false, datei -> schreibe(datei, "erste"))).isPresent();
        assertThat(DatenExport.exportieren(ort, JETZT, false, datei -> schreibe(datei, "zweite"))).as("derselbe Name: nie überschreiben").isEmpty();
        assertThat(Files.readString(ort.sicherungsordner().resolve("studienplaner-2026-11-08_21-00-00.sql"))).isEqualTo("erste");

        Files.writeString(temp.resolve("blockiert"), "kein Ordner"); // der Sicherungsordner lässt sich nicht anlegen
        assertThat(DatenExport.exportieren(new Ort(temp.resolve("blockiert").resolve("x")), JETZT, false, datei -> schreibe(datei, "x"))).isEmpty();
    }

    @Test
    void geschriebenWirdNurImSicherungsordnerAuchMitEigenemOrt() throws IOException {
        Ort eigen = new Ort(temp.resolve("daten"), temp.resolve("woanders").resolve("sicherung"));
        List<Path> geschrieben = new ArrayList<>();

        Optional<Path> export = DatenExport.exportieren(eigen, JETZT, false, datei -> {
            geschrieben.add(datei);
            schreibe(datei, "x");
        });

        assertThat(export).isPresent();
        assertThat(geschrieben).allSatisfy(p -> assertThat(p.getParent()).isEqualTo(eigen.sicherungsordner()));
        assertThat(temp.resolve("daten")).as("im Datenordner entsteht nichts").doesNotExist();
    }

    @Test
    void derSkriptBefehlHatSchraegstricheUndVerdoppeltEinHochkomma() {
        assertThat(DatenExport.skriptBefehl(temp.resolve("o'brien").resolve("a.sql")))
                .startsWith("SCRIPT TO '").endsWith("o''brien/a.sql'").doesNotContain("\\");
    }

    // ---- im Beenden-Ablauf ----

    private static void schreibe(Path datei, String text) {
        try {
            Files.writeString(datei, text);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    @Test
    void beimBeendenKommtDerExportNachDemCheckpointUndVorDemSchliessen() throws IOException {
        Ort ort = ort();
        Files.createDirectories(ort.datenordner());
        Files.write(ort.dbDatei(), new byte[200 * 1024]);
        List<String> schritte = new ArrayList<>();

        boolean sauber = DatenBeenden.beenden(Optional.of(ort), false, () -> STAND, () -> schritte.add("checkpoint"), datei -> {
            schritte.add("export");
            schreibe(datei, "SCRIPT");
        }, () -> schritte.add("zu"), JETZT);

        assertThat(schritte).containsExactly("checkpoint", "export", "zu");
        assertThat(sauber).isTrue();
        assertThat(ort.sicherungsordner().resolve("studienplaner-2026-11-08_21-00-00.sql")).exists();
    }

    @Test
    void scheitertDerExportLaeuftDasBeendenUnveraendertWeiter() throws IOException {
        Ort ort = ort();
        Files.createDirectories(ort.datenordner());
        Files.write(ort.dbDatei(), new byte[200 * 1024]);
        List<String> schritte = new ArrayList<>();

        boolean sauber = DatenBeenden.beenden(Optional.of(ort), false, () -> STAND, () -> schritte.add("checkpoint"), datei -> {
            throw new IllegalStateException("SCRIPT scheitert");
        }, () -> schritte.add("zu"), JETZT);

        assertThat(schritte).containsExactly("checkpoint", "zu");
        assertThat(sauber).as("die -sauber-Kopie entsteht trotzdem").isTrue();
        assertThat(dateien(ort.sicherungsordner())).noneMatch(n -> n.endsWith(".sql") || n.endsWith(".tmp"));
    }

    @Test
    void einStandDeutlichUnterDemHoechststandHeisstVerdaechtigUndVerdraengtNichts() throws IOException {
        Ort ort = ort();
        Files.createDirectories(ort.datenordner());
        Files.write(ort.dbDatei(), new byte[200 * 1024]);
        DatenStandDatei.schreiben(ort, new DatenStand(5, 202, 77, Set.of(6L, 7L, 8L, 9L, 10L))); // der Höchststand (wie am 08.11.)

        DatenBeenden.beenden(Optional.of(ort), false, () -> new DatenStand(2, 8, 10, Set.of(6L, 7L)), () -> { }, datei -> schreibe(datei, "klein"),
                () -> { }, JETZT);

        assertThat(dateien(ort.sicherungsordner())).contains("studienplaner-2026-11-08_21-00-00-verdaechtig.sql");
        assertThat(DatenExport.neuester(ort)).as("der verdächtige ist nie der Rückweg").isEmpty();
    }

    @Test
    void dieVerlustWarnungNenntDenNeuestenGutenExportMitPfad() throws IOException {
        Ort ort = ort();
        DatenExport.exportieren(ort, JETZT, false, datei -> schreibe(datei, "alt"));
        DatenExport.exportieren(ort, JETZT.plusDays(1), false, datei -> schreibe(datei, "neu"));
        DatenExport.exportieren(ort, JETZT.plusDays(2), true, datei -> schreibe(datei, "klein"));
        String warnung = "Es fehlen Daten: Module 8 statt 202. Sicherungen liegen im Sicherungsordner (Optionen, Reiter Allgemein, Ordner).";

        String text = DatenSicherungText.mitExport(warnung, DatenExport.neuester(ort));

        assertThat(text).startsWith(warnung).contains("Rückweg").contains("SQL-Export")
                .contains(ort.sicherungsordner().resolve("studienplaner-2026-11-09_21-00-00.sql").toString())
                .doesNotContain("verdaechtig").doesNotContain("2026-11-08_21-00-00");
        assertThat(DatenSicherungText.mitExport(warnung, Optional.empty())).as("ohne Export unverändert").isEqualTo(warnung);
    }
}
