package de.studienplaner.service;

/** Die festen Texte der Checkliste „Erste Schritte“ im Menü. */
public final class ErsteSchritteText {

    public static final String TITEL = "Erste Schritte";

    private ErsteSchritteText() {
    }

    /** Fortschritt in der Überschrift, z. B. „2 von 5“. */
    public static String fortschritt(int erledigt, int gesamt) {
        return erledigt + " von " + gesamt;
    }

    public static String titel(ErsteSchritte.Punkt punkt) {
        return switch (punkt) {
            case MODULBEREICHE -> "Modulbereiche anlegen";
            case MODULE -> "Module anlegen";
            case PRUEFUNG -> "Eine Prüfung einplanen";
            case KALENDER -> "Einen Kalendertermin eintragen";
            case LERNPLAN -> "Einen Lernplan erstellen";
            case JOB -> "Einen Job anlegen";
        };
    }

    public static String tooltip(ErsteSchritte.Punkt punkt) {
        return "Öffnet „" + punkt.ziel().getTitel() + "“.";
    }
}
