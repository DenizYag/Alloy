package de.studienplaner.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Optional;

/**
 * Prüft einen Ordner, den der Nutzer als Datenordner oder Sicherungsordner wählt (kein Spring, kein JavaFX): Er muss es geben, ein Ordner
 * sein und beschreibbar sein, der Pfad darf kein Semikolon haben (H2-URL), und er darf nicht im bisherigen Ordner liegen oder ihn enthalten
 * (sonst würde ein Kopieren in sich selbst laufen). Liegt dort schon eine Datenbank, wird die Zahl ihrer Profile gelesen: nur lesend
 * ({@code ACCESS_MODE_DATA=r}), nichts wird je geändert.
 */
public final class DatenOrdnerPruefung {

    private DatenOrdnerPruefung() {
    }

    /**
     * @param problem            Klartext, warum der Ordner nicht geht; leer = brauchbar
     * @param datenbankVorhanden dort liegt schon {@code studienplaner.mv.db}
     * @param profile            Zahl der Profile in dieser Datenbank; leer, wenn es keine gibt oder sie sich nicht lesen lässt
     */
    public record Befund(Optional<String> problem, boolean datenbankVorhanden, Optional<Integer> profile) {

        public boolean brauchbar() {
            return problem.isEmpty();
        }
    }

    /** @param bisher der bisherige Ordner (darf null sein) */
    public static Befund pruefen(Path ordner, Path bisher) {
        try {
            if (ordner == null || !Files.exists(ordner)) {
                return schlecht(DatenOrtText.NICHT_DA);
            }
            if (!Files.isDirectory(ordner)) {
                return schlecht(DatenOrtText.KEIN_ORDNER);
            }
            Path gewaehlt = ordner.toAbsolutePath().normalize();
            if (gewaehlt.toString().contains(";")) {
                return schlecht(DatenOrtText.SEMIKOLON);
            }
            if (bisher != null) {
                Path alt = bisher.toAbsolutePath().normalize();
                if (gewaehlt.equals(alt)) {
                    return schlecht(DatenOrtText.GLEICHER_ORDNER);
                }
                if (gewaehlt.startsWith(alt) || alt.startsWith(gewaehlt)) {
                    return schlecht(DatenOrtText.IM_ALTEN_ORDNER);
                }
            }
            if (!beschreibbar(gewaehlt)) {
                return schlecht(DatenOrtText.NICHT_BESCHREIBBAR);
            }
            Path db = gewaehlt.resolve(DatenPfad.DB_NAME + ".mv.db");
            boolean da = Files.isRegularFile(db);
            return new Befund(Optional.empty(), da, da ? profileZaehlen(gewaehlt) : Optional.empty());
        } catch (RuntimeException unerwartet) {
            return schlecht(DatenOrtText.NICHT_BESCHREIBBAR);
        }
    }

    /** Liegt der Ordner vermutlich in einer Cloud oder auf einem Netzlaufwerk (OneDrive, Dropbox, ...)? Nur ein Hinweis, kein Verbot. */
    public static boolean cloudVerdacht(Path ordner) {
        String pfad = ordner.toString().toLowerCase(java.util.Locale.ROOT);
        return pfad.startsWith("\\\\") || pfad.contains("onedrive") || pfad.contains("dropbox") || pfad.contains("google drive")
                || pfad.contains("googledrive") || pfad.contains("icloud");
    }

    /** Liegen beide Ordner auf demselben Laufwerk (gleiche Wurzel, z. B. {@code C:\})? Dann schützt die Sicherung nicht vor einem Plattenausfall. */
    public static boolean gleichesLaufwerk(Path a, Path b) {
        return a.toAbsolutePath().getRoot().equals(b.toAbsolutePath().getRoot());
    }

    private static Befund schlecht(String problem) {
        return new Befund(Optional.of(problem), false, Optional.empty());
    }

    /** Eine Probedatei anlegen und gleich wieder entfernen: die einzige Datei, die diese Prüfung je anlegt oder löscht. */
    private static boolean beschreibbar(Path ordner) {
        try {
            Path probe = Files.createTempFile(ordner, "probe-", ".tmp");
            Files.deleteIfExists(probe);
            return true;
        } catch (IOException | RuntimeException nein) {
            return false;
        }
    }

    /** Zahl der Zeilen in STUDIENGANG; nur lesend geöffnet. Leer bei jedem Fehler (gesperrt, andere Version, fremde Datei). */
    static Optional<Integer> profileZaehlen(Path ordner) {
        String url = DatenPfad.URL_VORSATZ + DatenPfad.schraegstriche(ordner.toString()) + "/" + DatenPfad.DB_NAME
                + ";IFEXISTS=TRUE;ACCESS_MODE_DATA=r;DB_CLOSE_ON_EXIT=FALSE";
        try (Connection c = DriverManager.getConnection(url, "sa", "");
             Statement s = c.createStatement();
             ResultSet r = s.executeQuery("SELECT COUNT(*) FROM STUDIENGANG")) {
            return r.next() ? Optional.of(r.getInt(1)) : Optional.empty();
        } catch (SQLException | RuntimeException nichtLesbar) {
            return Optional.empty();
        }
    }
}
