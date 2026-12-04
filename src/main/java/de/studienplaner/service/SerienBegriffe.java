package de.studienplaner.service;

import de.studienplaner.model.KalenderArt;
import de.studienplaner.model.KalenderTyp;

/**
 * Reine Texte der Serien-Bearbeitung ("Nur dieser … / Alle … der Serie"), passend zur Art: bei Arbeit "Einsatz", bei
 * Aufgaben (Übungsblatt, Folien) "Aufgabe", bei allen anderen wiederholenden Einträgen "Termin". Das Formular, die Sperren
 * mit ihrem Tooltip, der Hinweis und der ✕-Dialog benutzen dieselben Wörter.
 */
public final class SerienBegriffe {

    private SerienBegriffe() {
    }

    /** "Einsatz", "Aufgabe" oder "Termin". */
    public static String begriff(KalenderArt art) {
        if (art == KalenderArt.ARBEIT) {
            return Sprache.t("Einsatz", "shift");
        }
        return art.getTyp() == KalenderTyp.FESTER_TERMIN ? Sprache.t("Termin", "event") : Sprache.t("Aufgabe", "task");
    }

    private static boolean aufgabe(KalenderArt art) {
        return art != KalenderArt.ARBEIT && art.getTyp() != KalenderTyp.FESTER_TERMIN;
    }

    /** Der Plural mit Artikel-Endung: "Einsätze", "Aufgaben", "Termine". */
    public static String mehrzahl(KalenderArt art) {
        if (art == KalenderArt.ARBEIT) {
            return Sprache.t("Einsätze", "shifts");
        }
        return aufgabe(art) ? Sprache.t("Aufgaben", "tasks") : Sprache.t("Termine", "events");
    }

    /** "Nur diesen Einsatz", "Nur diesen Termin", "Nur diese Aufgabe". */
    public static String nurDieser(KalenderArt art) {
        if (Sprache.englisch()) {
            return "Only this " + begriff(art);
        }
        return aufgabe(art) ? "Nur diese Aufgabe" : "Nur diesen " + begriff(art);
    }

    /** "Alle Einsätze der Serie", "Alle Termine der Serie", "Alle Aufgaben der Serie". */
    public static String alle(KalenderArt art) {
        return Sprache.englisch() ? "All " + mehrzahl(art) + " in the series" : "Alle " + mehrzahl(art) + " der Serie";
    }

    /** Tooltip an gesperrten Feldern bei "Nur dieser …". */
    public static String gesperrtGrund(KalenderArt art) {
        return Sprache.englisch() ? "This applies to the whole series. Choose '" + alle(art) + "' above."
                : "Das gilt für die ganze Serie. Wähle oben '" + alle(art) + "'.";
    }

    /** FEHLER, wenn ein Vorkommen auf einen Tag verschoben wird, an dem die Serie schon ein Vorkommen hat. */
    public static String kollision(KalenderArt art) {
        if (Sprache.englisch()) {
            return "This series already has a " + begriff(art) + " on this day.";
        }
        return "An diesem Tag gibt es schon " + (aufgabe(art) ? "eine Aufgabe" : "einen " + begriff(art))
                + " dieser Serie.";
    }

    /** Tooltip am Datum bei "Nur diesen …": Ein anderes Datum verschiebt nur dieses eine Vorkommen. */
    public static String verschiebenHinweis(KalenderArt art) {
        if (Sprache.englisch()) {
            return "A different date moves only this " + begriff(art) + ". The series stays.";
        }
        return "Ein anderes Datum verschiebt nur " + (aufgabe(art) ? "diese Aufgabe" : "diesen " + begriff(art))
                + ". Die Serie bleibt.";
    }

    /** Der Satz unter den beiden Wahlmöglichkeiten; {@code tag} ist das Datum des gewählten Vorkommens (TT.MM.JJJJ). */
    public static String hinweis(KalenderArt art, boolean nurDieser, String tag) {
        if (Sprache.englisch()) {
            return nurDieser ? "Applies only to this day (" + tag + "). The series stays."
                    : "Applies to all " + mehrzahl(art) + " in the series. Exceptions for single days are kept.";
        }
        return nurDieser ? "Gilt nur für diesen Tag (" + tag + "). Die Serie bleibt."
                : "Gilt für " + (art == KalenderArt.ARBEIT ? "alle Einsätze" : "alle " + mehrzahl(art))
                + " der Serie. Ausnahmen einzelner Tage bleiben erhalten.";
    }

    /** Was "Nur diesen …" beim Löschen (✕) bewirkt. */
    public static String nurDieserLoeschen(KalenderArt art) {
        return art == KalenderArt.ARBEIT
                ? Sprache.t("Er wird als \"Ausgefallen\" markiert und zählt nirgends. Du kannst das rückgängig machen.",
                        "It is marked as \"Cancelled\" and counts nowhere. You can undo this.")
                : Sprache.t("Er entfällt und ist im Kalender nicht mehr sichtbar.", "It is removed and no longer visible in the calendar.");
    }
}
