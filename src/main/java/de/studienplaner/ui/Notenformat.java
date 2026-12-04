package de.studienplaner.ui;

import de.studienplaner.service.Leistungseinheit;
import de.studienplaner.service.Sprache;
import de.studienplaner.model.Versuchsergebnis;

import java.math.BigDecimal;
import java.util.Locale;

/**
 * Noten anzeigen und einlesen, immer mit Komma ("1,7"), egal welche Sprache der Rechner hat.
 * <p>
 * Ohne JavaFX, deshalb mit einem einfachen JUnit-Test prüfbar. Die einzige Stelle in der
 * Oberfläche, an der Noten formatiert oder aus Text gelesen werden.
 */
final class Notenformat {

    private Notenformat() {
        // Nur statische Methoden.
    }

    /**
     * Eine Nachkommastelle mit Komma: 4 → "4,0", 1.7 → "1,7". null → "".
     * Number statt Double: So geht auch eine ganze Zahl wie 4.
     */
    static String formatieren(Number note) {
        if (note == null) {
            return "";
        }
        // Locale.GERMANY: Komma als Dezimaltrennzeichen, auch auf einem englischen Windows.
        return String.format(Locale.GERMANY, "%.1f", note.doubleValue());
    }

    /** Grauer Hinweis im leeren Notenfeld: Leer lassen heißt "B" (bestanden ohne Note). */

    /** Tooltip am Notenfeld. */
    static String noteTooltip() {
        return Sprache.englisch()
                ? "Leave empty = passed without a grade (P). Counts towards " + Leistungseinheit.name() + ", not towards the grade average."
                : "Leer lassen = bestanden ohne Note (B). Zählt zu den " + Leistungseinheit.name() + ", nicht zum Notendurchschnitt.";
    }

    /**
     * Die zentrale Notenanzeige für Tabellen, Kopfzeilen und Meldungen:
     * bestanden mit Note → "1,7", bestanden ohne Note → "B", nicht bestanden oder offen → "".
     * Ob bestanden ist, kommt aus dem Ergebnis bzw. Status (vom Service), nicht aus der Note.
     */
    static String anzeige(boolean bestanden, Double note) {
        if (!bestanden) {
            return "";
        }
        return note == null ? Sprache.t("B", "P") : formatieren(note);
    }

    /**
     * Spalte "Ergebnis" im Planer: bestanden zeigt nur die Note ("3,0") bzw. "B",
     * sonst den Namen des Ergebnisses ("Nicht bestanden", "Geplant").
     */
    static String ergebnisAnzeige(Versuchsergebnis ergebnis, Double note) {
        if (ergebnis == Versuchsergebnis.BESTANDEN) {
            return anzeige(true, note);
        }
        return ergebnis.getAnzeigename();
    }

    /**
     * Kurzform in allen Tabellen: "✓ 2,0", "✓ B" (bestanden ohne Note), "✗" (nicht bestanden), "–" (geplant).
     */
    static String ergebnisKurz(Versuchsergebnis ergebnis, Double note) {
        return switch (ergebnis) {
            case BESTANDEN -> "✓ " + anzeige(true, note);
            case NICHT_BESTANDEN -> "✗";
            case GEPLANT -> "–";
        };
    }

    /**
     * Ergebnis mit Note für Sätze und Listen: "Bestanden 2,0", "Bestanden (B)", "Nicht bestanden",
     * "Geplant" (z. B. in der Rückfrage "Diese Versuche werden gelöscht: …").
     */
    static String ergebnisAnzeigeLang(Versuchsergebnis ergebnis, Double note) {
        if (ergebnis == Versuchsergebnis.BESTANDEN) {
            return ergebnis.getAnzeigename() + (note == null ? Sprache.t(" (B)", " (P)") :" " + formatieren(note));
        }
        return ergebnis.getAnzeigename();
    }

    /**
     * Zwei Nachkommastellen mit Komma, für den Notendurchschnitt: 1,85 → "1,85", 1,8 → "1,80".
     * null → "". BigDecimal statt Number: Der Wert wird exakt formatiert, ohne Umweg über double.
     * Gekürzt hat schon der StatistikService; hier wird nur noch angezeigt.
     */
    static String formatierenZweiStellen(BigDecimal schnitt) {
        if (schnitt == null) {
            return "";
        }
        return String.format(Locale.GERMANY, "%.2f", schnitt);
    }

    /**
     * Liest "4", "4.0", "4,0", "1,7" oder "1.7" (Leerzeichen am Rand egal).
     * Leer oder null → null. Ob die Note gültig ist (1,0 bis 4,0), prüft der Service.
     *
     * @throws IllegalArgumentException wenn der Text keine Zahl ist
     */
    static Double parsen(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        try {
            // Java erwartet einen Punkt als Dezimaltrennzeichen.
            return Double.parseDouble(text.strip().replace(',', '.'));
        } catch (NumberFormatException fehler) {
            throw new IllegalArgumentException(Sprache.t("Bitte eine Note wie 1,7 eingeben.", "Please enter a grade like 1.7."));
        }
    }
}
