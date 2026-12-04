package de.studienplaner.service;

/** Die festen Texte der Checkliste „Erste Schritte“ im Menü. */
public final class ErsteSchritteText {

    public static final String TITEL = Sprache.t("Erste Schritte", "Getting started");

    private ErsteSchritteText() {
    }

    /** Fortschritt in der Überschrift, z. B. „2 von 5“. */
    public static String fortschritt(int erledigt, int gesamt) {
        return erledigt + Sprache.t(" von ", " of ") + gesamt;
    }

    public static String titel(ErsteSchritte.Punkt punkt) {
        return switch (punkt) {
            case MODULBEREICHE -> Sprache.t("Modulbereiche anlegen", "Create module areas");
            case MODULE -> Sprache.t("Module anlegen", "Create modules");
            case PRUEFUNG -> Sprache.t("Eine Prüfung einplanen", "Schedule an exam");
            case KALENDER -> Sprache.t("Einen Kalendertermin eintragen", "Add a calendar event");
            case LERNPLAN -> Sprache.t("Einen Lernplan erstellen", "Create a study plan");
            case JOB -> Sprache.t("Einen Job anlegen", "Add a job");
        };
    }

    public static String tooltip(ErsteSchritte.Punkt punkt) {
        return Sprache.englisch() ? "Opens “" + punkt.ziel().getTitel() + "”." : "Öffnet „" + punkt.ziel().getTitel() + "“.";
    }
}
