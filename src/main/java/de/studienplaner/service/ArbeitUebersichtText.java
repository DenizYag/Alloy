package de.studienplaner.service;

import java.time.Month;
import java.time.format.TextStyle;
import java.util.Locale;

/** Runde 15d: Texte der Arbeit-Übersicht „Auf einen Blick“ und „Deine Werte“ (Texte mit Zahlen sind Methoden). */
public final class ArbeitUebersichtText {

    public static final String BLICK = "Auf einen Blick";
    public static final String WERTE = "Deine Werte";
    public static final String BLICK_LEER = "Noch nichts Besonderes. Je mehr du einträgst, desto mehr sagt die Übersicht.";

    public static final String ARBEIT = "Arbeit";
    public static final String BEWERBUNG = "Bewerbung";
    public static final String STUNDENKONTO = "Stundenkonto";
    public static final String EINSAETZE = "Einsätze";
    public static final String BEWERBUNGSZIEL = "Bewerbungsziel";
    public static final String JOBS = "Jobs";
    public static final String OFFEN = "Bewerbungen offen";
    public static final String ZUSAGEN = "Zusagen";
    public static final String TIPP_EINSAETZE = "Deine Arbeitsstunden in diesem Monat, verglichen mit dem Vormonat.";
    public static final String TIPP_KONTO = "Plus- und Minusstunden über alle Jobs.";
    public static final String TIPP_JOBS = "So viele Jobs sind angelegt.";
    public static final String TIPP_OFFEN = "Abgeschickt und noch ohne Antwort.";
    public static final String TIPP_ZUSAGEN = "Bewerbungen mit Zusage.";

    private ArbeitUebersichtText() {
    }

    /** Auf eine Nachkommastelle gerundet; ganze Stunden ohne Komma. */
    static String stunden(int minuten) {
        double h = Math.round(Math.abs(minuten) / 6.0) / 10.0;
        return (h == Math.rint(h) ? String.valueOf((long) h) : String.valueOf(h).replace('.', ',')) + " Std.";
    }

    /** Saldo mit Vorzeichen-Symbol (nie nur Farbe). */
    public static String saldo(int minuten) {
        return (minuten > 0 ? "+" : minuten < 0 ? "−" : "±") + stunden(minuten);
    }

    public static String imMonat(Month monat) {
        return "im " + monat.getDisplayName(TextStyle.FULL, Locale.GERMAN);
    }

    /** Veränderung zum Vormonat mit Pfeil (nie nur Farbe). */
    public static String aenderung(int diffMinuten) {
        return (diffMinuten > 0 ? "▲ " : "▼ ") + stunden(diffMinuten) + " zum Vormonat";
    }

    public static String frist(long tage) {
        return "Bewerbungsfrist " + (tage <= 0 ? "heute" : tage == 1 ? "morgen" : "in " + tage + " Tagen") + ".";
    }

    public static String imMinus(int minuten) {
        return "Du liegst " + stunden(minuten) + " im Minus.";
    }

    public static String imPlus(int minuten) {
        return "Du hast " + stunden(minuten) + " Plus.";
    }

    public static String monatsVergleich(int monat, int vormonat) {
        return stunden(monat) + " diesen Monat, " + stunden(vormonat) + " im Vormonat.";
    }

    public static String ziel(int gezaehlt, int anzahl) {
        return gezaehlt >= anzahl ? "Ziel erreicht: " + gezaehlt + " von " + anzahl + "."
                : "Noch " + (anzahl - gezaehlt) + " bis zum Ziel (" + gezaehlt + " von " + anzahl + ").";
    }
}
