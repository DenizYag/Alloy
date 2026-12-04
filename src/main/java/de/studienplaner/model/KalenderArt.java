package de.studienplaner.model;

import de.studienplaner.service.Sprache;

/**
 * Art eines Kalendereintrags. Der Typ ergibt sich aus der Art (jede Art gehört zu genau einem Typ).
 * Die Reihenfolge der Konstanten ist die Reihenfolge in Auswahlliste und Tabelle ("Sonstige" ganz unten).
 */
public enum KalenderArt {
    VORLESUNG(Sprache.t("Vorlesung", "Lecture"), KalenderTyp.FESTER_TERMIN, true, true),
    UEBUNG(Sprache.t("Übung", "Tutorial"), KalenderTyp.FESTER_TERMIN, true, true),
    ARBEIT(Sprache.t("Arbeit", "Work"), KalenderTyp.FESTER_TERMIN, false, true),
    SONSTIGES_TERMIN(Sprache.t("Sonstiger Termin", "Other event"), KalenderTyp.FESTER_TERMIN, false, true),
    // Block H: eigener Sporttermin (fester Termin, zählt als Pause zwischen zwei Modulen); importierte Trainings kommen nie in den Kalender.
    SPORT(Sprache.t("Sport", "Sports"), KalenderTyp.FESTER_TERMIN, false, true),
    // Eine Lerneinheit ist ein einzelner fester Termin zu einem Modul (Lernplaner, Entscheidung y); sie hat den Erledigt-Haken.
    LERNEINHEIT("Lerneinheit", "Study session", KalenderTyp.FESTER_TERMIN, true, false),
    UEBUNGSBLATT(Sprache.t("Übungsblatt", "Problem set"), KalenderTyp.WOECHENTLICHE_AUFGABE, true, false),
    ONLINE_TEST(Sprache.t("Online-Test", "Online test"), KalenderTyp.WOECHENTLICHE_AUFGABE, true, false),
    FOLIEN(Sprache.t("Folien", "Slides"), KalenderTyp.WOECHENTLICHE_AUFGABE, true, false),
    HAUSARBEIT(Sprache.t("Hausarbeit", "Paper"), KalenderTyp.EINMALIGE_FRIST, true, false),
    PRAESENTATION(Sprache.t("Präsentation", "Presentation"), KalenderTyp.EINMALIGE_FRIST, true, true),
    SONSTIGE_FRIST(Sprache.t("Sonstige Frist", "Other deadline"), KalenderTyp.EINMALIGE_FRIST, false, true),
    // Nur durch den Kalender-Import (ICS): nie im Formular wählbar, Zeit und Titel ändern sich nur durch einen neuen Import.
    LEHRVERANSTALTUNG(Sprache.t("Lehrveranstaltung", "Course"), KalenderTyp.FESTER_TERMIN, true, true),
    MOODLE_FRIST(Sprache.t("Moodle-Frist", "Moodle deadline"), KalenderTyp.EINMALIGE_FRIST, true, false),
    // Nur Anzeige-Art: Klausuren kommen aus den Versuchen, es gibt nie einen Kalendereintrag dieser Art.
    KLAUSUR(Sprache.t("Klausur", "Exam"), KalenderTyp.FESTER_TERMIN, true, true);

    private final String anzeigename;
    private final KalenderTyp typ;
    private final boolean modulErlaubt;
    private final boolean ortErlaubt;

    // Deutsch und Englisch getrennt, damit "Lerneinheit" als Literal im Quelltext steht (UiRegelnTest prüft das).
    KalenderArt(String de, String en, KalenderTyp typ, boolean modulErlaubt, boolean ortErlaubt) {
        this(Sprache.t(de, en), typ, modulErlaubt, ortErlaubt);
    }

    KalenderArt(String anzeigename, KalenderTyp typ, boolean modulErlaubt, boolean ortErlaubt) {
        this.anzeigename = anzeigename;
        this.typ = typ;
        this.modulErlaubt = modulErlaubt;
        this.ortErlaubt = ortErlaubt;
    }

    public String getAnzeigename() {
        return anzeigename;
    }

    /**
     * Der Standardtyp der Art. Bei Aufgaben-Arten kann der Haken "Wöchentlich" ihn ändern
     * (Übungsblatt, Online-Test und Folien: wöchentlich; Hausarbeit, Präsentation, Sonstige Frist: einmalig).
     */
    public KalenderTyp getTyp() {
        return typ;
    }

    /** Nur echte Arten sind im Formular wählbar; KLAUSUR gehört der Klausurübersicht, die Import-Arten dem Kalender-Import. */
    public boolean isWaehlbar() {
        return this != KLAUSUR && !istImportArt();
    }

    /** Arten, die nur der Kalender-Import (ICS) anlegt. */
    public boolean istImportArt() {
        return this == LEHRVERANSTALTUNG || this == MOODLE_FRIST;
    }

    /** Eine Lerneinheit ist ein Einzeltermin: genau ein Tag, kein Wochentag und kein Zeitraum im Formular. */
    public boolean isEinzeltermin() {
        return this == LERNEINHEIT;
    }

    /** Hat der Eintrag den Abhak-Kreis? Aufgaben, Fristen und Lerneinheiten (nicht Klausuren, nicht die übrigen festen Termine). */
    public boolean hatErledigtHaken() {
        return this != KLAUSUR && (typ != KalenderTyp.FESTER_TERMIN || this == LERNEINHEIT);
    }

    /** Aufgaben-Arten haben den Haken "Wöchentlich". */
    public boolean hatWoechentlichHaken() {
        return typ != KalenderTyp.FESTER_TERMIN;
    }

    /** Arten, deren Termin als Pause zwischen zwei Modulen zählt (reine Konstante, kein Datenbankfeld; Sport). */
    private static final java.util.Set<KalenderArt> PAUSEN = java.util.EnumSet.of(SPORT);

    /** Zählt ein Termin dieser Art als Pause zwischen zwei Modulen (das nächste Modul braucht dann nur 60 Minuten Abstand)? */
    public boolean zaehltAlsPause() {
        return PAUSEN.contains(this);
    }

    /** Darf der Eintrag einem Modul zugeordnet werden? */
    public boolean isModulErlaubt() {
        return modulErlaubt;
    }

    /** Hat die Art einen Ort? */
    public boolean isOrtErlaubt() {
        return ortErlaubt;
    }
}
