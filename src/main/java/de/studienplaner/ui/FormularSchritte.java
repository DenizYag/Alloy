package de.studienplaner.ui;

import de.studienplaner.service.Sprache;

import java.util.EnumSet;
import java.util.Set;

/**
 * Reine Freigabelogik des Versuch-Formulars (ohne JavaFX): Die Felder werden nacheinander freigegeben.
 * <ol>
 *   <li>Modul. Ohne Modul ist alles andere gesperrt.</li>
 *   <li>Semester; der Termin erst nach der Semesterwahl; der Kommentar nach dem Modul.</li>
 *   <li>Datum und Ergebnis: erst wenn Semester und Termin gewählt sind.</li>
 *   <li>Uhrzeit und Ort: erst wenn ein Datum gesetzt ist. Sie gibt es nie ohne Datum.</li>
 * </ol>
 * "Einplanen" bzw. "Aktualisieren" sind aktiv, sobald Modul, Semester und Termin gewählt sind.
 */
final class FormularSchritte {

    /** Die Felder (und der Speichern-Knopf), die freigegeben oder gesperrt werden. */
    enum Feld { SEMESTER, TERMIN, DATUM, UHRZEIT, ORT, ERGEBNIS, KOMMENTAR, SPEICHERN }

    private FormularSchritte() {
    }

    /**
     * @param modul    ein Modul ist gewählt
     * @param semester ein Semester ist gewählt ("unbekannt" zählt, es braucht dann keinen Termin)
     * @param termin   ein Termin ist gewählt (bei "unbekannt" nicht nötig, das übergibt der Aufrufer als true)
     * @param datum    ein Datum ist eingetragen
     */
    static Set<Feld> freigegeben(boolean modul, boolean semester, boolean termin, boolean datum) {
        Set<Feld> frei = EnumSet.noneOf(Feld.class);
        if (!modul) {
            return frei;
        }
        frei.add(Feld.SEMESTER);
        frei.add(Feld.KOMMENTAR);
        if (!semester) {
            return frei;
        }
        frei.add(Feld.TERMIN);
        if (!termin) {
            return frei;
        }
        frei.add(Feld.DATUM);
        frei.add(Feld.ERGEBNIS);
        frei.add(Feld.SPEICHERN);
        if (datum) {
            frei.add(Feld.UHRZEIT);
            frei.add(Feld.ORT);
        }
        return frei;
    }

    /** Der Grund, warum ein Feld gesperrt ist (Tooltip); null, wenn es frei ist. */
    static String grund(Feld feld, boolean modul, boolean semester, boolean termin, boolean datum) {
        if (freigegeben(modul, semester, termin, datum).contains(feld)) {
            return null;
        }
        return switch (feld) {
            case SEMESTER, KOMMENTAR -> Sprache.t("Wähle zuerst ein Modul.", "Choose a module first.");
            case TERMIN -> !modul ? Sprache.t("Wähle zuerst ein Modul.", "Choose a module first.")
                    : Sprache.t("Wähle zuerst ein Semester.", "Choose a semester first.");
            case DATUM, ERGEBNIS, SPEICHERN -> !modul ? Sprache.t("Wähle zuerst ein Modul.", "Choose a module first.")
                    : Sprache.t("Wähle zuerst Semester und Termin.", "Choose a semester and event first.");
            case UHRZEIT, ORT -> !modul || !semester || !termin ? Sprache.t("Wähle zuerst Semester und Termin.", "Choose a semester and event first.")
                    : Sprache.t("Trage zuerst ein Datum ein.", "Enter a date first.");
        };
    }
}
