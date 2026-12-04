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
        return DialogFrage.von(Sprache.englisch() ? "Delete module “" + name + "”?" : "Modul „" + name + "“ löschen?",
                zahl(eingeplant, Sprache.t("eingeplanter Versuch", "planned attempt"), Sprache.t("eingeplante Versuche", "planned attempts")),
                zahl(offeneEinheiten, Sprache.t("offene Lerneinheit", "open study session"), Sprache.t("offene Lerneinheiten", "open study sessions")),
                voraussetzungHinweis != null ? punkt(voraussetzungHinweis)
                        : leise(Sprache.t("Versuche und Kommentare werden mit gelöscht. Erledigte Lerneinheiten bleiben im Kalender.",
                                "Attempts and comments are deleted too. Completed study sessions stay in the calendar.")));
    }

    public static DialogFrage bereichLoeschen(String name) {
        return DialogFrage.von(Sprache.englisch() ? "Delete area “" + name + "”?" : "Bereich „" + name + "“ löschen?",
                leise(Sprache.t("Die Module bleiben, danach ohne Bereich.", "The modules stay, afterwards without an area.")));
    }

    public static DialogFrage profilLoeschen(String name) {
        return DialogFrage.von(Sprache.englisch() ? "Delete profile “" + name + "”?" : "Profil „" + name + "“ löschen?",
                leise(Sprache.t("Bereiche, Module und Versuche werden mit gelöscht.", "Areas, modules and attempts are deleted too.")));
    }

    public static String jobLoeschen(String name) {
        return Sprache.englisch() ? "Delete job profile “" + name + "”?" : "Job-Profil „" + name + "“ löschen?";
    }

    /** Kalendereintrag ohne Serie oder mit allen Wiederholungen. */
    public static DialogFrage eintragLoeschen(String titel) {
        return DialogFrage.von(Sprache.englisch() ? "Delete “" + titel + "”?" : "„" + titel + "“ löschen?",
                leise(Sprache.t("Mit allen Wiederholungen.", "With all repeats.")));
    }

    public static String einsatzLoeschen(String titel, String datum) {
        return Sprache.englisch() ? "Delete shift “" + titel + "” on " + datum + "?" : "Einsatz „" + titel + "“ am " + datum + " löschen?";
    }

    /** Eintrag einer Serie: zwei Wege, jeder in einem Punkt. */
    public static DialogFrage serieLoeschen(String begriff, String titel, String datum, String nurDieser, String nurDieserFolge,
                                            String mehrzahl, boolean mitStatus) {
        return DialogFrage.von(Sprache.englisch() ? "Delete " + begriff + " “" + titel + "” on " + datum + "?"
                        : begriff + " „" + titel + "“ am " + datum + " löschen?",
                punkt(nurDieser + ": " + nurDieserFolge),
                punkt(Sprache.englisch() ? "Whole series: all " + mehrzahl + " with exceptions" + (mitStatus ? " and status" : "") + " gone."
                        : "Ganze Serie: alle " + mehrzahl + " mit Ausnahmen" + (mitStatus ? " und Status" : "") + " weg."));
    }

    public static String buchungLoeschen(String grund, String stunden, String datum) {
        return Sprache.englisch() ? "Delete entry “" + grund + " " + stunden + "” from " + datum + "?"
                : "Buchung „" + grund + " " + stunden + "“ vom " + datum + " löschen?";
    }

    /** Eintrag eines Tages (Gewicht, Schlaf, Schritte, Lauf, Training): "Gewicht vom 03.05.2026 löschen?". */
    public static String tagLoeschen(String was, String datum) {
        return Sprache.englisch() ? "Delete " + was + " from " + datum + "?" : was + " vom " + datum + " löschen?";
    }

    /** Benannter Eintrag (Notiz, To-do, Sparplan): "„Mathe lernen“ löschen?". */
    public static String nameLoeschen(String name) {
        return Sprache.englisch() ? "Delete “" + name + "”?" : "„" + name + "“ löschen?";
    }

    public static DialogFrage artikelLoeschen(String name) {
        return DialogFrage.von(nameLoeschen(name), leise(Sprache.t("Mit Preisverlauf.", "With price history.")));
    }

    public static DialogFrage buendelAufloesen(String name) {
        return DialogFrage.von(Sprache.englisch() ? "Dissolve “" + name + "”?" : "„" + name + "“ auflösen?",
                leise(Sprache.t("Die Buchungen bleiben Fixkosten.", "The entries stay fixed costs.")));
    }

    public static final DialogFrage FESTE_ZEITEN_VERWERFEN = DialogFrage.von(Sprache.t("Feste Zeiten verwerfen?", "Discard fixed times?"),
            leise(Sprache.t("Wochentage, Zeiten und Ort gehen verloren.", "Weekdays, times and place will be lost.")));

    /** Planer: eingeplanten Versuch rausnehmen. */
    public static DialogFrage versuchRausnehmen(String modul, String semester) {
        return DialogFrage.von(Sprache.englisch() ? "Remove attempt “" + modul + "” from " + semester + "?"
                        : "Versuch „" + modul + "“ aus " + semester + " rausnehmen?",
                leise(Sprache.t("Andere Versuche bleiben.", "Other attempts stay.")));
    }
}
