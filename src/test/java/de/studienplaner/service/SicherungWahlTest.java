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

/** Runde 16 B2: einen bestimmten Export selbst wählen und vormerken. Nur @TempDir und erfundene Zeilen. */
class SicherungWahlTest {

    private static final LocalDateTime ALT = LocalDateTime.of(2026, 11, 1, 10, 0, 0);
    private static final LocalDateTime NEU = LocalDateTime.of(2026, 11, 2, 10, 0, 0);
    private static final DatenStand STAND = new DatenStand(1, 2, 1, Set.of(1L));

    @TempDir
    Path temp;

    private Ort ort;

    @BeforeEach
    void vorbereiten() {
        ort = new Ort(temp.resolve("data"));
    }

    /** Legt eine kleine Datenbank (1 Profil, 2 Module, 1 Versuch) an und schreibt daraus einen Export zur Zeit {@code zeit}. */
    private Path export(LocalDateTime zeit, boolean verdaechtig) throws SQLException {
        try (Connection c = DriverManager.getConnection(DatenPfad.jdbcUrl(ort.datenordner()), "sa", ""); Statement s = c.createStatement()) {
            s.execute("CREATE TABLE IF NOT EXISTS STUDIENGANG (ID BIGINT PRIMARY KEY)");
            s.execute("CREATE TABLE IF NOT EXISTS MODUL (ID BIGINT PRIMARY KEY)");
            s.execute("CREATE TABLE IF NOT EXISTS VERSUCH (ID BIGINT PRIMARY KEY)");
            s.execute("MERGE INTO STUDIENGANG VALUES (1)");
            s.execute("MERGE INTO MODUL VALUES (1)");
            s.execute("MERGE INTO MODUL VALUES (2)");
            s.execute("MERGE INTO VERSUCH VALUES (1)");
            Path datei = DatenExport.exportieren(ort, zeit, verdaechtig, ziel -> {
                try {
                    s.execute(DatenExport.skriptBefehl(ziel));
                } catch (SQLException e) {
                    throw new IllegalStateException(e);
                }
            }).orElseThrow();
            s.execute("SHUTDOWN");
            return datei;
        }
    }

    @Test
    void alleListetDieExporteNeuesteZuerstUndMarkiertVerdaechtige() throws Exception {
        Path alt = export(ALT, false);
        Path neu = export(NEU, true);

        List<DatenExport.Eintrag> alle = DatenExport.alle(ort);

        assertThat(alle).extracting(DatenExport.Eintrag::datei).containsExactly(neu, alt);
        assertThat(alle).extracting(DatenExport.Eintrag::verdaechtig).containsExactly(true, false);
    }

    @Test
    void ohneSicherungsordnerIstDieListeLeer() {
        assertThat(DatenExport.alle(ort)).isEmpty();
    }

    @Test
    void einExportOhnePassendeBegleitdateiWirdNichtAngeboten() throws Exception {
        Path export = export(ALT, false);
        DatenExport.standNotieren(export, new DatenStand(5, 20, 9, Set.of(1L, 2L, 3L, 4L, 5L)));

        assertThat(DatenWiederherstellung.angebotFuer(ort, export)).isEmpty();
    }

    @Test
    void einGueltigerExportWirdAuchOhneDatenverlustAngebotenUndMitGenauDiesemNamenVorgemerkt() throws Exception {
        Path alt = export(ALT, false);
        DatenExport.standNotieren(alt, STAND);
        DatenExport.standNotieren(export(NEU, false), STAND);

        Optional<DatenWiederherstellung.Angebot> angebot = DatenWiederherstellung.angebotFuer(ort, alt);

        assertThat(angebot).isPresent();
        assertThat(DatenWiederherstellung.vormerken(ort, angebot.get())).isTrue();
        assertThat(DatenWiederherstellung.vorgemerkt(ort)).isTrue();
        assertThat(Files.readString(ort.sicherungsordner().resolve(DatenWiederherstellung.MARKE)))
                .startsWith("export=" + alt.getFileName() + "\n");
    }

    @Test
    void gleichesLaufwerkVergleichtNurDieWurzel() {
        assertThat(DatenOrdnerPruefung.gleichesLaufwerk(temp.resolve("a"), temp.resolve("b/c"))).isTrue();
        Path andereWurzel = temp.getRoot().toString().startsWith("C") ? Path.of("D:\\x") : Path.of("C:\\x");
        assertThat(DatenOrdnerPruefung.gleichesLaufwerk(temp, andereWurzel)).isFalse();
    }
}
