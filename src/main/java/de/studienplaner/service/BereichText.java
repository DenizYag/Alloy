package de.studienplaner.service;

import java.util.List;

/** Alle Texte der Bereiche (Abschnitt „Bereiche“ auf der Seite „Anzeige“ der Einstellungen, Meldungen, Tooltips) an einer Stelle. */
public final class BereichText {

    public static final String ABSCHNITT = Sprache.t("Bereiche", "Areas");
    public static final String INFO = Sprache.t("Ausgeschaltete Bereiche behalten ihre Daten.", "Areas you switch off keep their data.");
    public static final String LETZTER = Sprache.t("Mindestens ein Bereich bleibt an.", "At least one area stays on.");
    public static final String SEITE_AUS = Sprache.t("Diese Seite gehört zu einem ausgeschalteten Bereich. Du bist jetzt im Menü.",
            "This page belongs to an area that is switched off. You are now in the menu.");

    public static final String STUDIUM = Sprache.t("Module, Klausuren, Klausur-Planer und Prognose.", "Modules, exams, exam planner and forecast.");
    public static final String KALENDER = Sprache.t("Termine, Aufgaben und Fristen.", "Events, tasks and deadlines.");
    public static final String LERNEN = Sprache.t("Lern-Planer, Materialplan, Nachholen und Lernfortschritt.", "Study planner, material plan, catch-up and study progress.");
    public static final String ARBEIT = Sprache.t("Jobs, Einsätze, Stundenkonto und PDF-Export.", "Jobs, shifts, hour balance and PDF export.");
    /** Runde 10: Planung = früher Lernen und Produktivität. */
    public static final String PLANUNG = Sprache.t("To-dos, Notizen, Lern-Planer und Lern-Timer.", "To-dos, notes, study planner and study timer.");
    public static final String LEBEN = Sprache.t("Sport, Gewicht, Schlaf und Finanzen.", "Sport, weight, sleep and finances.");

    private BereichText() {
    }

    /** Runde 15b: der eine Satz auf der Kachel einer Seite in der Bereichs-Übersicht (die Zeile der Menü-Kachel, sonst ein eigener Satz). */
    public static String uebersichtSatz(Navigationsziel ziel) {
        return AppBereiche.kacheln().stream().filter(k -> k.ziel() == ziel).findFirst().map(k -> Leistungseinheit.text(k.zeile()))
                .orElseGet(() -> switch (ziel) {
                    case ARBEIT_EINSAETZE -> Sprache.t("Arbeitszeiten und Honorar", "Working hours and pay"); // die Menü-Kachel führt seit 15c zur Übersicht
                    case ARBEIT_JOBPROFILE -> Sprache.t("Jobs mit Lohn, Vertrag und Beschäftigungszeit", "Jobs with pay, contract and employment period");
                    case ARBEIT_STUNDENKONTO -> Sprache.t("Stunden, Soll und Saldo je Monat", "Hours, target and balance per month");
                    default -> "";
                });
    }

    /** Tooltip am gesperrten Schalter eines Bereichs, der einen anderen braucht. */
    public static String braucht(String name, List<String> fehlt) {
        String liste = String.join(Sprache.t(" und ", " and "), fehlt);
        return Sprache.englisch() ? name + " needs " + liste + ". Switch on " + liste + " first."
                : name + " braucht " + liste + ". Schalte zuerst " + liste + " ein.";
    }

    /** Tooltip am Schalter: was ein Klick tut. */
    public static String schalterTipp(String name, boolean an) {
        if (Sprache.englisch()) {
            return an ? "Click to switch " + name + " off." : "Click to switch " + name + " on.";
        }
        return an ? "Klicke, um " + name + " auszuschalten." : "Klicke, um " + name + " einzuschalten.";
    }

    /** Die grüne Meldung nach dem Umschalten. */
    public static String geschaltet(String name, boolean an) {
        if (Sprache.englisch()) {
            return an ? name + " is on." : name + " is off. Your data is kept.";
        }
        return an ? name + " ist an." : name + " ist aus. Deine Daten bleiben erhalten.";
    }

    /** Der Tooltip am „?“ einer Bereichszeile: was dazugehört, dass die Daten bleiben, was immer an ist. */
    public static String erklaerung(String beschreibung, List<String> feste) {
        return beschreibung + "\n" + INFO + "\n" + immerAn(feste);
    }

    /** Welche Teile immer an sind. */
    public static String immerAn(List<String> feste) {
        List<String> alle = new java.util.ArrayList<>(feste);
        alle.addAll(List.of(Sprache.t("Menü", "Menu"), Sprache.t("Profil", "Profile"), Sprache.t("Einstellungen", "Settings")));
        String letzter = alle.remove(alle.size() - 1);
        return Sprache.t("Immer an: ", "Always on: ") + String.join(", ", alle) + Sprache.t(" und ", " and ") + letzter + ".";
    }
}
