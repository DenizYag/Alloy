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

    public static final String VERLAUF = "Die letzten 6 Monate";
    public static final String MINIJOB = "Minijob";
    public static final String WOCHENSTUNDEN = "Ø Stunden pro Woche";
    public static final String NAECHSTER = "Nächster Einsatz";
    public static final String AUSZAHLUNG = "Offene Auszahlung";
    public static final String VERDIENST = "Verdienst";
    public static final String STUNDENLOHN = "Ø Stundenlohn";
    public static final String ANTWORTQUOTE = "Antwortquote";
    public static final String TIPP_VERDIENST = "Brutto aus deinen Einsätzen dieses Monats, auch geplante. Der Pfeil vergleicht mit dem Vormonat.";
    public static final String TIPP_VERDIENST_JAHR = "Brutto aus allen Jobs im Jahr: vergangene Monate tatsächlich, künftige nach Plan.";
    public static final String TIPP_WOCHENSTUNDEN = "Durchschnitt der letzten 4 Wochen. Als Werkstudent gelten in der Vorlesungszeit höchstens 20 Stunden.";
    public static final String TIPP_STUNDENLOHN = "Mittelwert der Stundenlöhne deiner aktiven Jobs mit Lohn.";
    public static final String TIPP_AUSZAHLUNG = "Erledigt oder abgeschickt, aber noch nicht bezahlt (letzte 6 Monate).";
    public static final String TIPP_ANTWORTQUOTE = "So viele deiner abgeschickten Bewerbungen haben eine Antwort bekommen (Einladung, Zusage oder Absage).";

    private static final java.time.format.DateTimeFormatter TAG = java.time.format.DateTimeFormatter.ofPattern("EEE dd.MM.", Locale.GERMAN);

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

    public static String monatKurz(Month monat) {
        return monat.getDisplayName(TextStyle.SHORT, Locale.GERMAN).replace(".", "");
    }

    /** Veränderung des Verdienstes zum Vormonat mit Pfeil (nie nur Farbe). */
    public static String verdienstAenderung(double diff) {
        return (diff > 0 ? "▲ " : "▼ ") + FinanzPrognose.euro(Math.abs(diff)) + " zum Vormonat";
    }

    public static String ueberMonatsgrenze(double brutto, double grenze) {
        return "Diesen Monat " + FinanzPrognose.euro(brutto) + ", Grenze " + FinanzPrognose.euro(grenze) + ".";
    }

    public static String ueberJahresgrenze(double brutto, double grenze) {
        return "Im Jahr " + FinanzPrognose.euro(brutto) + ", Grenze " + FinanzPrognose.euro(grenze) + ".";
    }

    public static String bisJahresgrenze(double rest) {
        return "Bis zur Jahresgrenze bleiben " + FinanzPrognose.euro(rest) + ".";
    }

    public static String wochenSchnitt(int minuten, int grenzeStunden) {
        return "Ø " + stunden(minuten) + (minuten > grenzeStunden * 60 ? ", erlaubt sind " + grenzeStunden + "." : " (Grenze " + grenzeStunden + ").");
    }

    public static String naechster(java.time.LocalDate datum, String job) {
        return TAG.format(datum) + " " + job + ".";
    }

    public static String offenesGeld(double betrag) {
        return FinanzPrognose.euro(betrag) + " warten auf Auszahlung.";
    }

    public static String ziel(int gezaehlt, int anzahl) {
        return gezaehlt >= anzahl ? "Ziel erreicht: " + gezaehlt + " von " + anzahl + "."
                : "Noch " + (anzahl - gezaehlt) + " bis zum Ziel (" + gezaehlt + " von " + anzahl + ").";
    }
}
