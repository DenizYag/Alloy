package de.studienplaner.service;

/**
 * Alle Texte der Seite "Allgemeine Optionen" an einer Stelle (rein, mit Test gegen Auslassungspunkte und Kopien).
 * Klartext, kurze Sätze, keine Fachwörter.
 */
public final class OptionenText {

    private OptionenText() {
    }

    public static final String SEITE = "Allgemeine Optionen";
    public static final String ZURUECKSETZEN = "Auf Standard zurücksetzen";
    public static final String GESPEICHERT = "Gespeichert.";
    public static final String TIPP = "Die Optionen gelten nur für dieses Profil. Jede Änderung wird sofort gespeichert.";

    public static final String RUECKFRAGE_TITEL = "Auf Standard zurücksetzen";
    public static final String RUECKFRAGE_TEXT = "Alle Optionen dieses Profils auf den Standard zurücksetzen?\n\n"
            + "Deine eigenen Einstellungen gehen dabei verloren.";
    public static final String RUECKFRAGE_JA = "Zurücksetzen";
    public static final String SCHON_STANDARD = "Alle Optionen stehen schon auf dem Standard.";
    public static final String ZURUECKGESETZT = "Alle Optionen stehen wieder auf dem Standard.";

    public static final String STINE_TITEL = "Aus Stine importieren";
    public static final String STINE_KNOPF = "Importieren";
    public static final String STINE_INFO_TIPP = "Die Daten werden nur eingefügt. Du musst keine Verbindung über die App herstellen.";
    public static final String STINE_ERKLAERUNG = "Übernimmt die Datensätze aus dem Studien-Infonetz der Universität Hamburg (Stine).";

    public static String gruppe(Option.Gruppe gruppe) {
        return switch (gruppe) {
            case KALENDER -> "Kalender";
            case ANZEIGE -> "Anzeige";
        };
    }

    public static final String GRUPPE_DATEN = "Daten";

    public static String bezeichnung(Option option) {
        return switch (option) {
            case EINHEITSDAUER -> "Dauer einer Einheit";
            case EINHEIT_BEZEICHNUNG -> "Punkte heißen:";
            case ANSTEHEND_TAGE -> "Anstehend: Zeitraum";
            case ANSTEHEND_ANZAHL -> "Anstehend: Anzahl";
            case TIPPS_ANZEIGEN -> "Tipps anzeigen";
        };
    }

    public static String erklaerung(Option option) {
        return switch (option) {
            case EINHEITSDAUER -> "Standard für die geplante Bearbeitungszeit neuer Übungsblätter.";
            case EINHEIT_BEZEICHNUNG -> "So nennt die App die Punkte für Module. Wähle, was bei dir an der Uni üblich ist.";
            case ANSTEHEND_TAGE -> "So weit schaut die Liste „Anstehend“ im Kalender voraus.";
            case ANSTEHEND_ANZAHL -> "So viele Einträge zeigt die Liste „Anstehend“ höchstens.";
            case TIPPS_ANZEIGEN -> "Zeigt oben in der Leiste kurze Tipps zur App. Aus: Es erscheinen keine Tipps.";
        };
    }

    /** Anzeige eines Wertes in der Auswahl, z. B. "1,5 Stunden", "30 Tage", "20 Einträge". */
    public static String wert(Option option, int wert) {
        return switch (option) {
            case EINHEITSDAUER -> wert == 60 ? "1 Stunde" : wert == 90 ? "1,5 Stunden" : wert + " Minuten";
            case EINHEIT_BEZEICHNUNG -> Leistungseinheit.Bezeichnung.von(wert).auswahl();
            case ANSTEHEND_TAGE -> wert + " Tage";
            case ANSTEHEND_ANZAHL -> wert + " Einträge";
            case TIPPS_ANZEIGEN -> wert == 1 ? "Ein" : "Aus";
        };
    }

    /** Kleine graue Zeile unter der Erklärung: der Standardwert. */
    public static String standard(Option option) {
        return "Standard: " + wert(option, option.getStandard());
    }
}
