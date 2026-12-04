package de.studienplaner.service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/** Die Texte der Regel "ein geplanter Versuch je Modul" an einer Stelle. */
public final class GeplantText {

    private GeplantText() {
    }

    public static final String TITEL = Sprache.t("Fehlversuch eintragen?", "Record a failed attempt?"); // Runde 13c: die Frage ist der Titel
    public static final String WEITER = Sprache.t("Weiter", "Continue");
    public static final String ALTEN_ABSCHLIESSEN = Sprache.t("Alten auf Nicht bestanden setzen", "Mark the old one as failed");
    public static final String BEIDE_LASSEN = Sprache.t("Beide geplant lassen", "Keep both planned");
    public static final String ABBRECHEN = Sprache.t("Abbrechen", "Cancel");
    public static final String VERMERK = Sprache.t("Automatisch auf 'Nicht bestanden' gesetzt, weil ein späterer Termin eingetragen wurde.",
            "Automatically set to 'Failed' because a later exam date was added.");
    public static final String VERMERK_IMPORT = Sprache.t("Beim Import als 'Nicht bestanden' eingetragen, weil der spätere Termin schon ein Ergebnis hat.",
            "Recorded as 'Failed' on import because the later exam date already has a result.");
    public static final String KNOPF_FRUEHERER = Sprache.t("Früheren Termin auf Nicht bestanden setzen", "Mark the earlier exam date as failed");
    public static final String EIN_GEPLANTER = Sprache.t("Pro Modul kann nur ein geplanter Termin übernommen werden.",
            "Only one planned exam date per module can be imported.");
    public static final String WIRD_FEHLVERSUCH = Sprache.t("Alter Termin fällt durch", "Old exam date is failed");
    public static final String VERSCHIEBT = Sprache.t("Verschiebt den geplanten Termin", "Moves the planned exam date");

    private static final DateTimeFormatter TAG = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    public static String durchfallen(int termin, LocalDate datum, int verbraucht, int max) {
        return Sprache.englisch()
                ? "Exam date " + termin + " (" + TAG.format(datum) + ") will be marked as failed. This counts as a failed attempt ("
                        + verbraucht + " of " + max + " used)."
                : "Der " + termin + ". Termin (" + TAG.format(datum) + ") wird auf Nicht bestanden gesetzt. Das zählt als Fehlversuch ("
                        + verbraucht + " von " + max + " verbraucht).";
    }

    /** Orange Warnung (sperrt nie): Derselbe Termin steht schon in einem anderen Semester desselben Moduls; {@code wo} ist zum Beispiel "S2 SoSe 27 · 1. Termin". */
    public static String gleicherTermin(String wo) {
        return Sprache.englisch()
                ? "This exam date is already in " + wo + ". Check whether an entry is duplicated."
                : "Dieser Termin steht schon in " + wo + ". Prüfe, ob ein Eintrag doppelt ist.";
    }

    /** Ergebnis löschen (Import): Der Versuch ist danach wieder geplant, dadurch fällt der frühere geplante Termin durch. Orange Warnung. */
    public static String loeschenFaelltDurch(int termin, LocalDate datum, int verbraucht, int max) {
        return Sprache.englisch()
                ? "If the result is deleted, this attempt is planned again. Then exam date " + termin + " (" + TAG.format(datum)
                        + ") will be marked as failed. This counts as a failed attempt (" + verbraucht + " of " + max + " used)."
                : "Wenn das Ergebnis gelöscht wird, ist dieser Versuch wieder geplant. Dann wird der " + termin + ". Termin (" + TAG.format(datum)
                        + ") auf Nicht bestanden gesetzt. Das zählt als Fehlversuch (" + verbraucht + " von " + max + " verbraucht).";
    }

    /** Wie oben, aber alle Versuche wären verbraucht: Der Termin kann nicht durchfallen, die Zeile lässt sich so nicht übernehmen. */
    public static String loeschenBlockiert(int termin, LocalDate datum, int max) {
        return Sprache.englisch()
                ? "The result cannot be deleted this way: exam date " + termin + " (" + TAG.format(datum) + ") would have to be marked as failed, "
                        + "but all " + max + " attempts would be used. Pick another date or untick the row."
                : "Das Ergebnis lässt sich so nicht löschen: Der " + termin + ". Termin (" + TAG.format(datum) + ") müsste auf Nicht bestanden "
                        + "gesetzt werden, aber alle " + max + " Versuche wären verbraucht. Wähle ein anderes Datum oder nimm den Haken der Zeile weg.";
    }

    public static final String NEUER_FEHLVERSUCH = Sprache.t("Neu als Fehlversuch", "New failed attempt");
    public static final String SPAETER_GEPLANT = Sprache.t("Später geplant", "Planned later");

    /** Regel X: der neue frühere Termin liegt vor einem späteren mit Ergebnis und wird Nicht bestanden. */
    public static String neuerFehlversuch(int termin, LocalDate datum, int verbraucht, int max) {
        return Sprache.englisch()
                ? "The new exam date " + termin + " (" + TAG.format(datum) + ") will be marked as failed because the later date already has a result. "
                        + "This counts as a failed attempt (" + verbraucht + " of " + max + " used)."
                : "Der neue " + termin + ". Termin (" + TAG.format(datum) + ") wird auf Nicht bestanden gesetzt, weil der spätere Termin schon ein Ergebnis hat. "
                        + "Das zählt als Fehlversuch (" + verbraucht + " von " + max + " verbraucht).";
    }

    /** Regel X: der spätere Termin ist noch geplant; nur ein Hinweis. */
    public static String spaeterGeplant(int termin, LocalDate datum) {
        String tag = datum == null ? "" : " (" + TAG.format(datum) + ")";
        return Sprache.englisch()
                ? "Exam date " + termin + tag + " is still planned and comes after this " + (termin == 2 ? "1st" : "earlier") + " exam date."
                : "Der " + termin + ". Termin" + tag + " ist noch geplant und liegt nach diesem "
                        + (termin == 2 ? "1" : "früheren") + ". Termin.";
    }

    /** Statusleiste und ⚠: zwei geplante Versuche sind erlaubt, nur ein Hinweis. */
    public static String zweiGeplant(String modul) {
        return modul + Sprache.t(" hat 2 geplante Versuche", " has 2 planned attempts");
    }

    public static String nochGeplant(int termin) {
        return Sprache.englisch()
                ? "Exam date " + termin + " is still planned even though a later date has been added"
                : "Der " + termin + ". Termin ist noch geplant, obwohl ein späterer Termin eingetragen ist";
    }
}
