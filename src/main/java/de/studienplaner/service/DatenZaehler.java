package de.studienplaner.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Zählt Profile, Module und Versuche (nur Zahlen und Nummern) in einer Datenbankdatei oder einem SQL-Export, immer auf einer KOPIE in einem
 * eigenen Wegwerf-Ordner (reine Klasse, kein Spring, kein JavaFX; wirft nie). Die geprüfte Datei bleibt unberührt: Eine H2-Datei zu öffnen
 * schreibt in sie hinein, deshalb wird nie das Original geöffnet.
 */
public final class DatenZaehler {

    private DatenZaehler() {
    }

    /** Zählt in einer Kopie der Datenbankdatei (nur lesend geöffnet); leer bei jedem Fehler (kaputt, fremde Version, nicht lesbar). */
    public static Optional<DatenStand> ausDatei(Path dbDatei) {
        Path wegwerf = null;
        try {
            wegwerf = Files.createTempDirectory("studienplaner-zaehler-");
            Files.copy(dbDatei, wegwerf.resolve(DatenPfad.DB_NAME + ".mv.db"), StandardCopyOption.REPLACE_EXISTING);
            String url = DatenPfad.URL_VORSATZ + DatenPfad.schraegstriche(wegwerf.toString()) + "/" + DatenPfad.DB_NAME
                    + ";IFEXISTS=TRUE;ACCESS_MODE_DATA=r;DB_CLOSE_ON_EXIT=FALSE";
            try (Connection c = DriverManager.getConnection(url, "sa", "")) {
                return Optional.of(zaehlen(c));
            }
        } catch (IOException | SQLException | RuntimeException nichtLesbar) {
            return Optional.empty();
        } finally {
            wegwerf(wegwerf);
        }
    }

    /** Spielt den SQL-Export in eine neue, leere Datenbank im Wegwerf-Ordner und zählt dort; leer, wenn das Skript nicht vollständig lief. */
    public static Optional<DatenStand> ausExport(Path skript) {
        Path wegwerf = null;
        try {
            wegwerf = Files.createTempDirectory("studienplaner-export-");
            String url = DatenPfad.URL_VORSATZ + DatenPfad.schraegstriche(wegwerf.toString()) + "/" + DatenPfad.DB_NAME + ";DB_CLOSE_ON_EXIT=FALSE";
            try (Connection c = DriverManager.getConnection(url, "sa", ""); Statement s = c.createStatement()) {
                s.execute("RUNSCRIPT FROM '" + skript.toAbsolutePath().toString().replace('\\', '/').replace("'", "''") + "'");
                return Optional.of(zaehlen(c));
            }
        } catch (IOException | SQLException | RuntimeException nichtLesbar) {
            return Optional.empty();
        } finally {
            wegwerf(wegwerf);
        }
    }

    private static DatenStand zaehlen(Connection c) throws SQLException {
        Set<Long> ids = new HashSet<>();
        try (Statement s = c.createStatement(); ResultSet r = s.executeQuery("SELECT ID FROM STUDIENGANG")) {
            while (r.next()) {
                ids.add(r.getLong(1));
            }
        }
        return new DatenStand(ids.size(), zahl(c, "MODUL"), zahl(c, "VERSUCH"), ids);
    }

    private static int zahl(Connection c, String tabelle) throws SQLException {
        try (Statement s = c.createStatement(); ResultSet r = s.executeQuery("SELECT COUNT(*) FROM " + tabelle)) {
            r.next();
            return r.getInt(1);
        }
    }

    /** Löscht nur den eigenen Wegwerf-Ordner samt Inhalt. */
    private static void wegwerf(Path ordner) {
        if (ordner == null) {
            return;
        }
        try (Stream<Path> alle = Files.walk(ordner)) {
            for (Path p : (Iterable<Path>) alle.sorted(java.util.Comparator.reverseOrder())::iterator) {
                Files.deleteIfExists(p);
            }
        } catch (IOException | RuntimeException bleibtLiegen) {
            // ein Wegwerf-Ordner im Temp-Verzeichnis, schadet nicht
        }
    }
}
