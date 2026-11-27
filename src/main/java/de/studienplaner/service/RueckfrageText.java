package de.studienplaner.service;

import static de.studienplaner.service.DialogFrage.leise;
import static de.studienplaner.service.DialogFrage.punkt;
import static de.studienplaner.service.DialogFrage.zahl;

/**
 * Runde 13c: die Rückfragen vor dem Löschen und Verwerfen, die früher als Sätze in den Ansichten standen. Muster: die Frage zuerst
 * (Titel), darunter höchstens drei kurze Punkte mit Zahl statt Satz; nichts doppelt.
 */
public final class RueckfrageText {

    private RueckfrageText() {
    }

    /** Modul löschen: was mit verschwindet (eingeplante Versuche, offene Lerneinheiten, Voraussetzung), sonst ein leiser Nachsatz. */
    public static DialogFrage modulLoeschen(String name, int eingeplant, int offeneEinheiten, String voraussetzungHinweis) {
        return DialogFrage.von("Modul „" + name + "“ löschen?",
                zahl(eingeplant, "eingeplanter Versuch", "eingeplante Versuche"),
                zahl(offeneEinheiten, "offene Lerneinheit", "offene Lerneinheiten"),
                voraussetzungHinweis != null ? punkt(voraussetzungHinweis)
                        : leise("Versuche und Kommentare werden mit gelöscht. Erledigte Lerneinheiten bleiben im Kalender."));
    }

    public static DialogFrage bereichLoeschen(String name) {
        return DialogFrage.von("Bereich „" + name + "“ löschen?", leise("Die Module bleiben, danach ohne Bereich."));
    }

    public static DialogFrage profilLoeschen(String name) {
        return DialogFrage.von("Profil „" + name + "“ löschen?", leise("Bereiche, Module und Versuche werden mit gelöscht."));
    }

    public static String jobLoeschen(String name) {
        return "Job-Profil „" + name + "“ löschen?";
    }

    /** Kalendereintrag ohne Serie oder mit allen Wiederholungen. */
    public static DialogFrage eintragLoeschen(String titel) {
        return DialogFrage.von("„" + titel + "“ löschen?", leise("Mit allen Wiederholungen."));
    }

    public static String einsatzLoeschen(String titel, String datum) {
        return "Einsatz „" + titel + "“ am " + datum + " löschen?";
    }

    /** Eintrag einer Serie: zwei Wege, jeder in einem Punkt. */
    public static DialogFrage serieLoeschen(String begriff, String titel, String datum, String nurDieser, String nurDieserFolge,
                                            String mehrzahl, boolean mitStatus) {
        return DialogFrage.von(begriff + " „" + titel + "“ am " + datum + " löschen?",
                punkt(nurDieser + ": " + nurDieserFolge),
                punkt("Ganze Serie: alle " + mehrzahl + " mit Ausnahmen" + (mitStatus ? " und Status" : "") + " weg."));
    }

    public static String buchungLoeschen(String grund, String stunden, String datum) {
        return "Buchung „" + grund + " " + stunden + "“ vom " + datum + " löschen?";
    }

    /** Eintrag eines Tages (Gewicht, Schlaf, Schritte, Lauf, Training): "Gewicht vom 03.05.2026 löschen?". */
    public static String tagLoeschen(String was, String datum) {
        return was + " vom " + datum + " löschen?";
    }

    /** Benannter Eintrag (Notiz, To-do, Sparplan): "„Mathe lernen“ löschen?". */
    public static String nameLoeschen(String name) {
        return "„" + name + "“ löschen?";
    }

    public static DialogFrage artikelLoeschen(String name) {
        return DialogFrage.von(nameLoeschen(name), leise("Mit Preisverlauf."));
    }

    public static DialogFrage buendelAufloesen(String name) {
        return DialogFrage.von("„" + name + "“ auflösen?", leise("Die Buchungen bleiben Fixkosten."));
    }

    public static final DialogFrage FESTE_ZEITEN_VERWERFEN = DialogFrage.von("Feste Zeiten verwerfen?",
            leise("Wochentage, Zeiten und Ort gehen verloren."));

    /** Planer: eingeplanten Versuch rausnehmen. */
    public static DialogFrage versuchRausnehmen(String modul, String semester) {
        return DialogFrage.von("Versuch „" + modul + "“ aus " + semester + " rausnehmen?", leise("Andere Versuche bleiben."));
    }
}
