package de.studienplaner.service;

import java.util.List;

/** Alle Texte der Bereiche (Abschnitt „Bereiche“ auf der Seite „Anzeige“ der Einstellungen, Meldungen, Tooltips) an einer Stelle. */
public final class BereichText {

    public static final String ABSCHNITT = "Bereiche";
    public static final String INFO = "Ausgeschaltete Bereiche behalten ihre Daten.";
    public static final String LETZTER = "Mindestens ein Bereich bleibt an.";
    public static final String SEITE_AUS = "Diese Seite gehört zu einem ausgeschalteten Bereich. Du bist jetzt im Menü.";

    public static final String STUDIUM = "Module, Klausuren, Klausur-Planer und Prognose.";
    public static final String KALENDER = "Termine, Aufgaben und Fristen.";
    public static final String LERNEN = "Lern-Planer, Materialplan, Nachholen und Lernfortschritt.";
    public static final String ARBEIT = "Jobs, Einsätze, Stundenkonto und PDF-Export.";
    /** Runde 10: Planung = früher Lernen und Produktivität. */
    public static final String PLANUNG = "To-dos, Notizen, Lern-Planer und Lern-Timer.";
    public static final String LEBEN = "Sport, Gewicht, Schlaf und Finanzen.";

    private BereichText() {
    }

    /** Runde 15b: der eine Satz auf der Kachel einer Seite in der Bereichs-Übersicht (die Zeile der Menü-Kachel, sonst ein eigener Satz). */
    public static String uebersichtSatz(Navigationsziel ziel) {
        return AppBereiche.kacheln().stream().filter(k -> k.ziel() == ziel).findFirst().map(k -> Leistungseinheit.text(k.zeile()))
                .orElseGet(() -> switch (ziel) {
                    case ARBEIT_EINSAETZE -> "Arbeitszeiten und Honorar"; // die Menü-Kachel führt seit 15c zur Übersicht
                    case ARBEIT_JOBPROFILE -> "Jobs mit Lohn, Vertrag und Beschäftigungszeit";
                    case ARBEIT_STUNDENKONTO -> "Stunden, Soll und Saldo je Monat";
                    default -> "";
                });
    }

    /** Tooltip am gesperrten Schalter eines Bereichs, der einen anderen braucht. */
    public static String braucht(String name, List<String> fehlt) {
        String liste = String.join(" und ", fehlt);
        return name + " braucht " + liste + ". Schalte zuerst " + liste + " ein.";
    }

    /** Tooltip am Schalter: was ein Klick tut. */
    public static String schalterTipp(String name, boolean an) {
        return an ? "Klicke, um " + name + " auszuschalten." : "Klicke, um " + name + " einzuschalten.";
    }

    /** Die grüne Meldung nach dem Umschalten. */
    public static String geschaltet(String name, boolean an) {
        return an ? name + " ist an." : name + " ist aus. Deine Daten bleiben erhalten.";
    }

    /** Der Tooltip am „?“ einer Bereichszeile: was dazugehört, dass die Daten bleiben, was immer an ist. */
    public static String erklaerung(String beschreibung, List<String> feste) {
        return beschreibung + "\n" + INFO + "\n" + immerAn(feste);
    }

    /** Welche Teile immer an sind. */
    public static String immerAn(List<String> feste) {
        List<String> alle = new java.util.ArrayList<>(feste);
        alle.addAll(List.of("Menü", "Profil", "Einstellungen"));
        String letzter = alle.remove(alle.size() - 1);
        return "Immer an: " + String.join(", ", alle) + " und " + letzter + ".";
    }
}
