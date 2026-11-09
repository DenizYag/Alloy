package de.studienplaner.service;

import de.studienplaner.service.DatenPfad.Ort;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** B1 A: Prüfung der geschlossenen Datei nach dem Beenden (Zahlen auf einer Kopie). Nur @TempDir und erfundene Daten. */
class DatenPruefungNachBeendenTest {

    private static final LocalDateTime JETZT = LocalDateTime.of(2026, 11, 9, 20, 0, 0);
    private static final DatenStand STAND = new DatenStand(2, 3, 1, Set.of(1L, 2L));

    @TempDir
    Path temp;

    /** Eine echte, kleine H2-Datei mit den drei gezählten Tabellen und erfundenen Zeilen; geschlossen. */
    private Path echteDatenbank(Path ordner, int profile, int module, int versuche) throws Exception {
        Files.createDirectories(ordner);
        try (Connection c = DriverManager.getConnection(DatenPfad.jdbcUrl(ordner), "sa", ""); Statement s = c.createStatement()) {
            s.execute("CREATE TABLE STUDIENGANG (ID BIGINT PRIMARY KEY)");
            s.execute("CREATE TABLE MODUL (ID BIGINT PRIMARY KEY)");
            s.execute("CREATE TABLE VERSUCH (ID BIGINT PRIMARY KEY)");
            for (int i = 1; i <= profile; i++) {
                s.execute("INSERT INTO STUDIENGANG VALUES (" + i + ")");
            }
            for (int i = 1; i <= module; i++) {
                s.execute("INSERT INTO MODUL VALUES (" + i + ")");
            }
            for (int i = 1; i <= versuche; i++) {
                s.execute("INSERT INTO VERSUCH VALUES (" + i + ")");
            }
            s.execute("SHUTDOWN");
        }
        return ordner.resolve("studienplaner.mv.db");
    }

    private Path grosseDatei(Ort ort) throws IOException {
        Files.createDirectories(ort.datenordner());
        byte[] inhalt = new byte[200 * 1024];
        new Random(3).nextBytes(inhalt);
        Files.write(ort.dbDatei(), inhalt);
        return ort.dbDatei();
    }

    @Test
    void zaehltEineEchteDateiUndLaesstDasOriginalUnveraendert() throws Exception {
        Path db = echteDatenbank(temp.resolve("a"), 2, 3, 1);
        byte[] vorher = Files.readAllBytes(db);
        var zeit = Files.getLastModifiedTime(db);

        Optional<DatenStand> stand = DatenZaehler.ausDatei(db);

        assertThat(stand).contains(STAND);
        assertThat(Files.readAllBytes(db)).isEqualTo(vorher);
        assertThat(Files.getLastModifiedTime(db)).isEqualTo(zeit);
    }

    @Test
    void eineKaputteDateiGibtLeerZurueckUndWirftNie() throws IOException {
        Path kaputt = temp.resolve("kaputt.mv.db");
        Files.write(kaputt, new byte[] {1, 2, 3, 4});

        assertThat(DatenZaehler.ausDatei(kaputt)).isEmpty();
        assertThat(DatenZaehler.ausDatei(temp.resolve("gibt-es-nicht.mv.db"))).isEmpty();
    }

    @Test
    void stimmenDieZahlenEntstehtSauberUndEineAlteWarnungVerschwindet() throws IOException {
        Ort ort = new Ort(temp.resolve("data"));
        grosseDatei(ort);
        DatenSauberWarnung.schreiben(ort, STAND, Optional.empty());

        var ergebnis = DatenSicherung.sauberSichern(ort, JETZT, STAND, datei -> Optional.of(STAND));

        assertThat(ergebnis.status()).isEqualTo(DatenSicherung.Status.ERSTELLT);
        assertThat(ergebnis.datei().getFileName().toString()).endsWith("-sauber.mv.db");
        assertThat(DatenSauberWarnung.lesen(ort)).isEmpty();
    }

    @Test
    void weichenDieZahlenAbGibtEsKeinSauberNurVerdaechtigUndEineWarnung() throws IOException {
        Ort ort = new Ort(temp.resolve("data"));
        grosseDatei(ort);

        var ergebnis = DatenSicherung.sauberSichern(ort, JETZT, STAND, datei -> Optional.of(new DatenStand(2, 2, 1, Set.of(1L, 2L))));

        assertThat(ergebnis.status()).isEqualTo(DatenSicherung.Status.ABWEICHEND);
        assertThat(ergebnis.datei().getFileName().toString()).endsWith("-verdaechtig.mv.db");
        assertThat(DatenSicherung.neuesteSaubere(ort)).isEmpty();
        assertThat(DatenSauberWarnung.lesen(ort)).hasValueSatisfying(text -> assertThat(text).contains("erwartet 2,3,1").contains("gefunden 2,2,1"));
    }

    @Test
    void nichtLesbarZaehltAlsAbweichung() throws IOException {
        Ort ort = new Ort(temp.resolve("data"));
        grosseDatei(ort);

        var ergebnis = DatenSicherung.sauberSichern(ort, JETZT, STAND, datei -> Optional.empty());

        assertThat(ergebnis.status()).isEqualTo(DatenSicherung.Status.ABWEICHEND);
        assertThat(DatenSauberWarnung.lesen(ort)).hasValueSatisfying(text -> assertThat(text).contains("nicht lesbar"));
    }

    @Test
    void abweichendeKopienVerdraengenNieEineGuteSaubere() throws IOException {
        Ort ort = new Ort(temp.resolve("data"));
        grosseDatei(ort);
        DatenSicherung.sauberSichern(ort, JETZT, STAND, datei -> Optional.of(STAND));
        Path gute = DatenSicherung.neuesteSaubere(ort).orElseThrow();

        for (int i = 1; i <= 12; i++) { // weit mehr als die Zahl der verdächtigen, die bleiben
            DatenSicherung.sauberSichern(ort, JETZT.plusMinutes(i), STAND, datei -> Optional.empty());
        }

        assertThat(gute).exists();
        try (var s = Files.list(ort.sicherungsordner())) {
            List<String> verdaechtig = s.map(p -> p.getFileName().toString()).filter(n -> n.endsWith("-verdaechtig.mv.db")).toList();
            assertThat(verdaechtig).hasSize(DatenSicherung.VERDAECHTIG_BEHALTEN);
        }
    }

    @Test
    void beendenPruefDieGeschlosseneDateiMitDemStandVorDemSchliessen() throws IOException {
        Ort ort = new Ort(temp.resolve("data"));
        grosseDatei(ort);

        boolean sauber = DatenBeenden.beenden(Optional.of(ort), false, () -> STAND, () -> { }, null, () -> { }, JETZT,
                datei -> Optional.of(STAND));
        boolean abweichend = DatenBeenden.beenden(Optional.of(ort), false, () -> STAND, () -> { }, null, () -> { }, JETZT.plusMinutes(1),
                datei -> Optional.of(new DatenStand(1, 1, 1, Set.of(1L))));

        assertThat(sauber).isTrue();
        assertThat(abweichend).isFalse();
        assertThat(DatenSauberWarnung.lesen(ort)).isPresent();
    }

    @Test
    void derStartMeldetDieWarnung() throws IOException {
        Ort ort = new Ort(temp.resolve("data"));
        grosseDatei(ort);
        DatenSauberWarnung.schreiben(ort, STAND, Optional.of(new DatenStand(1, 1, 1, Set.of(1L))));

        var ergebnis = DatenStart.vorbereiten(ort, JETZT, new java.util.Properties());

        assertThat(ergebnis.warnung()).hasValueSatisfying(text -> assertThat(text).contains("nicht vollständig gespeichert"));
    }
}
