package de.studienplaner.service;

import de.studienplaner.service.DatenPfad.Ort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** B1 C: Angebot und Wiederherstellung aus dem SQL-Export. Nur @TempDir und erfundene Zeilen (kleine Tabellen mit den drei gezählten Namen). */
class DatenWiederherstellungTest {

    private static final LocalDateTime JETZT = LocalDateTime.of(2026, 11, 9, 21, 0, 0);
    private static final DatenStand GUT = new DatenStand(2, 10, 5, Set.of(1L, 2L));
    private static final DatenStand WENIG = new DatenStand(1, 2, 1, Set.of(1L));

    @TempDir
    Path temp;

    private Ort ort;

    @BeforeEach
    void vorbereiten() {
        ort = new Ort(temp.resolve("data"));
    }

    /** Legt die Datenbank des Ortes mit erfundenen Zeilen an; geschlossen. */
    private void datenbank(int profile, int module, int versuche, boolean exportieren) throws SQLException {
        try (Connection c = DriverManager.getConnection(DatenPfad.jdbcUrl(ort.datenordner()), "sa", ""); Statement s = c.createStatement()) {
            s.execute("CREATE TABLE IF NOT EXISTS STUDIENGANG (ID BIGINT PRIMARY KEY)");
            s.execute("CREATE TABLE IF NOT EXISTS MODUL (ID BIGINT PRIMARY KEY)");
            s.execute("CREATE TABLE IF NOT EXISTS VERSUCH (ID BIGINT PRIMARY KEY)");
            fuellen(s, "STUDIENGANG", profile);
            fuellen(s, "MODUL", module);
            fuellen(s, "VERSUCH", versuche);
            if (exportieren) {
                DatenExport.exportieren(ort, JETZT.minusDays(1), false, datei -> {
                    try {
                        s.execute(DatenExport.skriptBefehl(datei));
                    } catch (SQLException e) {
                        throw new IllegalStateException(e);
                    }
                }).ifPresent(datei -> DatenExport.standNotieren(datei, new DatenStand(profile, module, versuche,
                        java.util.stream.LongStream.rangeClosed(1, profile).boxed().collect(java.util.stream.Collectors.toSet()))));
            }
            s.execute("SHUTDOWN");
        }
    }

    private void fuellen(Statement s, String tabelle, int anzahl) throws SQLException {
        for (int i = 1; i <= anzahl; i++) {
            s.execute("INSERT INTO " + tabelle + " VALUES (" + i + ")");
        }
    }

    private void leereDatenbankMitWenig() throws Exception {
        Files.delete(ort.dbDatei());
        datenbank(1, 2, 1, false);
    }

    @Test
    void mitVollstaendigemExportUndZuWenigDatenGibtEsEinAngebot() throws Exception {
        datenbank(2, 10, 5, true);
        leereDatenbankMitWenig();

        Optional<DatenWiederherstellung.Angebot> angebot = DatenWiederherstellung.angebot(ort, WENIG);

        assertThat(angebot).isPresent();
        assertThat(angebot.get().inhalt()).isEqualTo(GUT);
    }

    @Test
    void reichenDieDatenGibtEsKeinAngebot() throws Exception {
        datenbank(2, 10, 5, true);

        assertThat(DatenWiederherstellung.angebot(ort, GUT)).isEmpty();
        assertThat(DatenWiederherstellung.angebot(ort, new DatenStand(2, 9, 5, Set.of(1L, 2L)))).as("90 Prozent genügen").isEmpty();
    }

    @Test
    void ohneExportOderMitFalscherBegleitdateiGibtEsKeinAngebot() throws Exception {
        assertThat(DatenWiederherstellung.angebot(ort, WENIG)).isEmpty();
        datenbank(2, 10, 5, true);
        Path export = DatenExport.neuester(ort).orElseThrow();
        DatenExport.standNotieren(export, new DatenStand(2, 11, 5, Set.of(1L, 2L))); // der Export enthält angeblich mehr, als er hat

        assertThat(DatenWiederherstellung.angebot(ort, WENIG)).as("nicht vollständig bewiesen").isEmpty();
    }

    @Test
    void einAbgeschnittenerExportWirdNichtAngeboten() throws Exception {
        datenbank(2, 10, 5, true);
        Path export = DatenExport.neuester(ort).orElseThrow();
        String text = Files.readString(export);
        Files.writeString(export, text.substring(0, text.length() * 2 / 3));

        assertThat(DatenWiederherstellung.angebot(ort, WENIG)).isEmpty();
    }

    @Test
    void wiederherstellenKopiertZuerstDieJetzigeDatenbankUndTauschtDanach() throws Exception {
        datenbank(2, 10, 5, true);
        leereDatenbankMitWenig();
        byte[] jetzige = Files.readAllBytes(ort.dbDatei());
        var angebot = DatenWiederherstellung.angebot(ort, WENIG).orElseThrow();

        assertThat(DatenWiederherstellung.vormerken(ort, angebot)).isTrue();
        assertThat(DatenWiederherstellung.vorgemerkt(ort)).isTrue();
        Optional<String> meldung = DatenWiederherstellung.ausfuehren(ort, JETZT);

        assertThat(meldung).hasValueSatisfying(text -> assertThat(text).startsWith("Wiederhergestellt aus").contains("10 Module"));
        assertThat(DatenZaehler.ausDatei(ort.dbDatei())).contains(GUT);
        Path kopie = ort.sicherungsordner().resolve("vor-wiederherstellung-2026-11-09_21-00-00.mv.db");
        assertThat(Files.readAllBytes(kopie)).as("die Datenbank davor liegt unverändert daneben").isEqualTo(jetzige);
        assertThat(DatenWiederherstellung.vorgemerkt(ort)).isFalse();
        try (var s = Files.list(ort.sicherungsordner())) {
            assertThat(s.map(p -> p.getFileName().toString()).filter(n -> n.startsWith("wiederherstellung-")).toList()).as("Hilfsordner weg").isEmpty();
        }
    }

    @Test
    void ohneVormerkenAendertSichNichts() throws Exception {
        datenbank(2, 10, 5, true);
        leereDatenbankMitWenig();
        byte[] jetzige = Files.readAllBytes(ort.dbDatei());

        assertThat(DatenWiederherstellung.ausfuehren(ort, JETZT)).isEmpty();
        assertThat(Files.readAllBytes(ort.dbDatei())).isEqualTo(jetzige);
    }

    @Test
    void einFremderPfadInDerMarkeWirdAbgelehntUndDieDatenbankBleibt() throws Exception {
        datenbank(2, 10, 5, true);
        leereDatenbankMitWenig();
        byte[] jetzige = Files.readAllBytes(ort.dbDatei());
        Files.writeString(temp.resolve("fremd.sql"), "egal");
        Files.writeString(ort.sicherungsordner().resolve(DatenWiederherstellung.MARKE), "export=../../fremd.sql\n" + GUT.alsText());

        Optional<String> meldung = DatenWiederherstellung.ausfuehren(ort, JETZT);

        assertThat(meldung).hasValueSatisfying(text -> assertThat(text).contains("nicht ausgeführt"));
        assertThat(Files.readAllBytes(ort.dbDatei())).isEqualTo(jetzige);
        assertThat(DatenWiederherstellung.vorgemerkt(ort)).as("keine Schleife").isFalse();
    }

    @Test
    void stimmtDerExportBeimAusfuehrenNichtMehrBleibtDieDatenbankUnveraendert() throws Exception {
        datenbank(2, 10, 5, true);
        leereDatenbankMitWenig();
        byte[] jetzige = Files.readAllBytes(ort.dbDatei());
        var angebot = DatenWiederherstellung.angebot(ort, WENIG).orElseThrow();
        DatenWiederherstellung.vormerken(ort, angebot);
        Files.writeString(angebot.export(), "kaputt");

        assertThat(DatenWiederherstellung.ausfuehren(ort, JETZT)).hasValueSatisfying(text -> assertThat(text).contains("nicht ausgeführt"));
        assertThat(Files.readAllBytes(ort.dbDatei())).isEqualTo(jetzige);
        try (var s = Files.list(ort.sicherungsordner())) {
            List<String> namen = s.map(p -> p.getFileName().toString()).toList();
            assertThat(namen).noneMatch(n -> n.startsWith("vor-wiederherstellung-"));
        }
    }

    @Test
    void dieTexteNennenZahlenUndWeg() {
        assertThat(DatenSicherungText.wiederherstellenFrage("studienplaner-x.sql", GUT, WENIG)).contains("2 Profile, 10 Module, 5 Versuche")
                .contains("1 Profile, 2 Module, 1 Versuche").contains("kopiert").contains("nichts gelöscht");
        assertThat(DatenSicherungText.VORGEMERKT).doesNotContain("…");
    }
}
