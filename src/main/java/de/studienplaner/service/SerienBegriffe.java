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
            return "Einsatz";
        }
        return art.getTyp() == KalenderTyp.FESTER_TERMIN ? "Termin" : "Aufgabe";
    }

    /** Der Plural mit Artikel-Endung: "Einsätze", "Aufgaben", "Termine". */
    public static String mehrzahl(KalenderArt art) {
        return switch (begriff(art)) {
            case "Einsatz" -> "Einsätze";
            case "Aufgabe" -> "Aufgaben";
            default -> "Termine";
        };
    }

    /** "Nur diesen Einsatz", "Nur diesen Termin", "Nur diese Aufgabe". */
    public static String nurDieser(KalenderArt art) {
        return "Aufgabe".equals(begriff(art)) ? "Nur diese Aufgabe" : "Nur diesen " + begriff(art);
    }

    /** "Alle Einsätze der Serie", "Alle Termine der Serie", "Alle Aufgaben der Serie". */
    public static String alle(KalenderArt art) {
        return "Alle " + mehrzahl(art) + " der Serie";
    }

    /** Tooltip an gesperrten Feldern bei "Nur dieser …". */
    public static String gesperrtGrund(KalenderArt art) {
        return "Das gilt für die ganze Serie. Wähle oben '" + alle(art) + "'.";
    }

    /** FEHLER, wenn ein Vorkommen auf einen Tag verschoben wird, an dem die Serie schon ein Vorkommen hat. */
    public static String kollision(KalenderArt art) {
        return "An diesem Tag gibt es schon " + ("Aufgabe".equals(begriff(art)) ? "eine Aufgabe" : "einen " + begriff(art))
                + " dieser Serie.";
    }

    /** Tooltip am Datum bei "Nur diesen …": Ein anderes Datum verschiebt nur dieses eine Vorkommen. */
    public static String verschiebenHinweis(KalenderArt art) {
        return "Ein anderes Datum verschiebt nur " + ("Aufgabe".equals(begriff(art)) ? "diese Aufgabe" : "diesen " + begriff(art))
                + ". Die Serie bleibt.";
    }

    /** Der Satz unter den beiden Wahlmöglichkeiten; {@code tag} ist das Datum des gewählten Vorkommens (TT.MM.JJJJ). */
    public static String hinweis(KalenderArt art, boolean nurDieser, String tag) {
        return nurDieser ? "Gilt nur für diesen Tag (" + tag + "). Die Serie bleibt."
                : "Gilt für " + (art == KalenderArt.ARBEIT ? "alle Einsätze" : "alle " + mehrzahl(art))
                + " der Serie. Ausnahmen einzelner Tage bleiben erhalten.";
    }

    /** Was "Nur diesen …" beim Löschen (✕) bewirkt. */
    public static String nurDieserLoeschen(KalenderArt art) {
        return art == KalenderArt.ARBEIT
                ? "Er wird als \"Ausgefallen\" markiert und zählt nirgends. Du kannst das rückgängig machen."
                : "Er entfällt und ist im Kalender nicht mehr sichtbar.";
    }
}
