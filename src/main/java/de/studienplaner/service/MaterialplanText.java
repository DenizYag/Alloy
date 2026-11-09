package de.studienplaner.service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/** Alle Texte des Materialplans (Eingabe, Fehler, Einträge, Fortschritt); Texte mit Zahlen sind Methoden. */
public final class MaterialplanText {

    private MaterialplanText() {
    }

    public static final String LINK = "Materialplan ›";
    public static final String TITEL = "Materialplan";
    public static final String ERKLAERUNG = "Trage ein, wie viele Foliensätze und Übungsblätter es gibt und wann sie erscheinen. "
            + "Die App legt alle Termine im Kalender an und plant Lerneinheiten dazu. Vorlesungen werden nicht angelegt.";
    public static final String FOLIEN = "Foliensätze";
    public static final String BLAETTER = "Übungsblätter";
    public static final String ERSTE = "Erste Freigabe";
    public static final String LETZTE = "Letzte Freigabe";
    public static final String WOCHENTAG = "Wochentag";
    public static final String UHRZEIT = "Uhrzeit";
    public static final String RHYTHMUS = "Rhythmus";
    public static final String JEDE_WOCHE = "Jede Woche";
    public static final String ALLE_ZWEI = "Alle 2 Wochen";
    public static final String FRIST = "Abgabe nach Tagen";
    public static final String FRIST_TIPP = "So viele Tage nach der Freigabe ist ein Übungsblatt fällig. Standard: 7 Tage.";
    public static final String AUSFALL = "Ausfallwochen";
    public static final String AUSFALL_TIPP = "Zeiträume ohne Freigabe, zum Beispiel Feiertage oder vorlesungsfreie Zeit. Ein Termin darin entfällt, die Zählung geht danach weiter.";
    public static final String AUSFALL_NEU = "Zeitraum hinzufügen";
    public static final String SPEICHERN = "Speichern";
    public static final String LOESCHEN = "Plan löschen";
    public static final String SCHLIESSEN = "Schließen";
    public static final String LOESCHEN_FRAGE = "Materialplan löschen? Nicht abgehakte Folien, Blätter und Lerneinheiten dazu verschwinden aus dem Kalender, abgehakte bleiben.";
    public static final String NICHTS = "Gib mindestens einen Foliensatz oder ein Übungsblatt an.";
    public static final String DATUM_FEHLT = "Gib die erste und die letzte Freigabe an.";
    public static final String LETZTES_VOR_ERSTEM = "Die letzte Freigabe liegt vor der ersten.";
    public static final String WOCHENTAG_FEHLT = "Wähle Wochentag und Uhrzeit der Freigabe.";
    public static final String RHYTHMUS_FALSCH = "Wähle jede Woche oder alle 2 Wochen.";

    private static final DateTimeFormatter TAG = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    public static String anzahlFalsch(int max) {
        return "Die Anzahl muss zwischen 0 und " + max + " liegen.";
    }

    public static String fristFalsch(int max) {
        return "Die Abgabe liegt zwischen 1 und " + max + " Tagen nach der Freigabe.";
    }

    public static String zuWenigeTermine(int moeglich, int noetig) {
        return "Nur " + moeglich + " Freigabetermine möglich, gebraucht werden " + noetig
                + ". Wähle ein späteres letztes Datum, weniger Ausfallwochen oder jede Woche.";
    }

    public static String folie(int nummer) {
        return "Folien " + nummer;
    }

    public static String blatt(int nummer) {
        return "Blatt " + nummer;
    }

    public static String folieLernen(int nummer) {
        return "Folien " + nummer + " durcharbeiten";
    }

    public static String blattLernen(int nummer) {
        return "Blatt " + nummer + " bearbeiten";
    }

    /** Meldung nach dem Speichern: was entstanden ist und was nicht gelegt werden konnte. */
    public static String gespeichert(int folien, int blaetter, int einheiten, int ohnePlatz) {
        String text = "Materialplan gespeichert: " + folien + " Foliensätze, " + blaetter + " Übungsblätter, " + einheiten + " Lerneinheiten.";
        return ohnePlatz == 0 ? text : text + " Für " + ohnePlatz + " Lerneinheiten gab es keinen freien Platz, sie fehlen.";
    }

    /** Der Fortschritt: "Folien 3 von 12, Blätter 2 von 10". */
    public static String fortschritt(int foliengeschafft, int folien, int blaetterGeschafft, int blaetter) {
        return "Folien " + foliengeschafft + " von " + folien + ", Blätter " + blaetterGeschafft + " von " + blaetter;
    }

    public static String tag(LocalDate datum) {
        return datum.format(TAG);
    }
}
