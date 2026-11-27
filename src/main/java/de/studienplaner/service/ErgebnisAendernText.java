package de.studienplaner.service;

import de.studienplaner.model.Versuchsergebnis;

/** Die Texte der Regel "Ergebnis ändern" an einer Stelle: Wer einen Eintrag mit Ergebnis ändert, löscht das Ergebnis. */
public final class ErgebnisAendernText {

    private ErgebnisAendernText() {
    }

    public static final String TITEL = "Ergebnis ändern?"; // Runde 13c: die Frage ist der Titel
    public static final String WEITER = "Weiter";
    public static final String ZEILE_ZURUECKSETZEN = "Zeile zurücksetzen";
    public static final String STATUS_KURZ = "Ergebnis wird gelöscht";

    /** "Bestanden, 2,0" bzw. "Nicht bestanden" (Note nur bei Bestanden); null bei einem Versuch ohne Ergebnis. */
    public static String ergebnis(Versuchsergebnis ergebnis, Double note) {
        if (ergebnis == null || ergebnis == Versuchsergebnis.GEPLANT) {
            return null;
        }
        String text = ergebnis.getAnzeigename();
        return ergebnis == Versuchsergebnis.BESTANDEN && note != null ? text + ", " + String.format(java.util.Locale.GERMANY, "%.1f", note) : text;
    }

    public static String frage(String ergebnis) {
        return "Das Ergebnis (" + ergebnis + ") wird gelöscht, der Versuch ist wieder geplant.\n\n"
                + Leistungseinheit.name() + ", Notendurchschnitt und Statistik ändern sich.";
    }

    public static String wirdGeloescht(String ergebnis) {
        return "Das Ergebnis (" + ergebnis + ") wird beim Übernehmen gelöscht. Der Versuch ist danach wieder geplant.";
    }
}
