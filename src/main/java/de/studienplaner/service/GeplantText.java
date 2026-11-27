package de.studienplaner.service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/** Die Texte der Regel "ein geplanter Versuch je Modul" an einer Stelle. */
public final class GeplantText {

    private GeplantText() {
    }

    public static final String TITEL = "Fehlversuch eintragen?"; // Runde 13c: die Frage ist der Titel
    public static final String WEITER = "Weiter";
    public static final String ALTEN_ABSCHLIESSEN = "Alten auf Nicht bestanden setzen";
    public static final String BEIDE_LASSEN = "Beide geplant lassen";
    public static final String ABBRECHEN = "Abbrechen";
    public static final String VERMERK = "Automatisch auf 'Nicht bestanden' gesetzt, weil ein späterer Termin eingetragen wurde.";
    public static final String VERMERK_IMPORT = "Beim Import als 'Nicht bestanden' eingetragen, weil der spätere Termin schon ein Ergebnis hat.";
    public static final String KNOPF_FRUEHERER = "Früheren Termin auf Nicht bestanden setzen";
    public static final String EIN_GEPLANTER = "Pro Modul kann nur ein geplanter Termin übernommen werden.";
    public static final String WIRD_FEHLVERSUCH = "Alter Termin fällt durch";
    public static final String VERSCHIEBT = "Verschiebt den geplanten Termin";

    private static final DateTimeFormatter TAG = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    public static String durchfallen(int termin, LocalDate datum, int verbraucht, int max) {
        return "Der " + termin + ". Termin (" + TAG.format(datum) + ") wird auf Nicht bestanden gesetzt. Das zählt als Fehlversuch ("
                + verbraucht + " von " + max + " verbraucht).";
    }

    /** Orange Warnung (sperrt nie): Derselbe Termin steht schon in einem anderen Semester desselben Moduls; {@code wo} ist zum Beispiel "S2 SoSe 27 · 1. Termin". */
    public static String gleicherTermin(String wo) {
        return "Dieser Termin steht schon in " + wo + ". Prüfe, ob ein Eintrag doppelt ist.";
    }

    /** Ergebnis löschen (Import): Der Versuch ist danach wieder geplant, dadurch fällt der frühere geplante Termin durch. Orange Warnung. */
    public static String loeschenFaelltDurch(int termin, LocalDate datum, int verbraucht, int max) {
        return "Wenn das Ergebnis gelöscht wird, ist dieser Versuch wieder geplant. Dann wird der " + termin + ". Termin (" + TAG.format(datum)
                + ") auf Nicht bestanden gesetzt. Das zählt als Fehlversuch (" + verbraucht + " von " + max + " verbraucht).";
    }

    /** Wie oben, aber alle Versuche wären verbraucht: Der Termin kann nicht durchfallen, die Zeile lässt sich so nicht übernehmen. */
    public static String loeschenBlockiert(int termin, LocalDate datum, int max) {
        return "Das Ergebnis lässt sich so nicht löschen: Der " + termin + ". Termin (" + TAG.format(datum) + ") müsste auf Nicht bestanden "
                + "gesetzt werden, aber alle " + max + " Versuche wären verbraucht. Wähle ein anderes Datum oder nimm den Haken der Zeile weg.";
    }

    public static final String NEUER_FEHLVERSUCH = "Neu als Fehlversuch";
    public static final String SPAETER_GEPLANT = "Später geplant";

    /** Regel X: der neue frühere Termin liegt vor einem späteren mit Ergebnis und wird Nicht bestanden. */
    public static String neuerFehlversuch(int termin, LocalDate datum, int verbraucht, int max) {
        return "Der neue " + termin + ". Termin (" + TAG.format(datum) + ") wird auf Nicht bestanden gesetzt, weil der spätere Termin schon ein Ergebnis hat. "
                + "Das zählt als Fehlversuch (" + verbraucht + " von " + max + " verbraucht).";
    }

    /** Regel X: der spätere Termin ist noch geplant; nur ein Hinweis. */
    public static String spaeterGeplant(int termin, LocalDate datum) {
        return "Der " + termin + ". Termin" + (datum == null ? "" : " (" + TAG.format(datum) + ")") + " ist noch geplant und liegt nach diesem "
                + (termin == 2 ? "1" : "früheren") + ". Termin.";
    }

    /** Statusleiste und ⚠: zwei geplante Versuche sind erlaubt, nur ein Hinweis. */
    public static String zweiGeplant(String modul) {
        return modul + " hat 2 geplante Versuche";
    }

    public static String nochGeplant(int termin) {
        return "Der " + termin + ". Termin ist noch geplant, obwohl ein späterer Termin eingetragen ist";
    }
}
