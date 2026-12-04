package de.studienplaner.service;

import java.time.Month;
import java.time.format.TextStyle;

/** Runde 15d: Texte der Arbeit-Übersicht „Auf einen Blick“ und „Deine Werte“ (Texte mit Zahlen sind Methoden). */
public final class ArbeitUebersichtText {

    public static final String BLICK = Sprache.t("Auf einen Blick", "At a glance");
    public static final String WERTE = Sprache.t("Deine Werte", "Your figures");
    public static final String BLICK_LEER = Sprache.t("Noch nichts Besonderes. Je mehr du einträgst, desto mehr sagt die Übersicht.",
            "Nothing special yet. The more you enter, the more the overview tells you.");

    public static final String ARBEIT = Sprache.t("Arbeit", "Work");
    public static final String BEWERBUNG = Sprache.t("Bewerbung", "Application");
    public static final String STUNDENKONTO = Sprache.t("Stundenkonto", "Hour balance");
    public static final String EINSAETZE = Sprache.t("Einsätze", "Shifts");
    public static final String BEWERBUNGSZIEL = Sprache.t("Bewerbungsziel", "Application goal");
    public static final String JOBS = Sprache.t("Jobs", "Jobs");
    public static final String OFFEN = Sprache.t("Bewerbungen offen", "Open applications");
    public static final String ZUSAGEN = Sprache.t("Zusagen", "Offers");
    public static final String TIPP_EINSAETZE = Sprache.t("Deine Arbeitsstunden in diesem Monat, verglichen mit dem Vormonat.",
            "Your working hours this month, compared with last month.");
    public static final String TIPP_KONTO = Sprache.t("Plus- und Minusstunden über alle Jobs.", "Plus and minus hours across all jobs.");
    public static final String TIPP_JOBS = Sprache.t("So viele Jobs sind angelegt.", "This many jobs are set up.");
    public static final String TIPP_OFFEN = Sprache.t("Abgeschickt und noch ohne Antwort.", "Sent and not answered yet.");
    public static final String TIPP_ZUSAGEN = Sprache.t("Bewerbungen mit Zusage.", "Applications with an offer.");

    public static final String VERLAUF = Sprache.t("Die letzten 6 Monate", "The last 6 months");
    public static final String MINIJOB = Sprache.t("Minijob", "Minijob");
    public static final String WOCHENSTUNDEN = Sprache.t("Ø Stunden pro Woche", "Avg. hours per week");
    public static final String NAECHSTER = Sprache.t("Nächster Einsatz", "Next shift");
    public static final String AUSZAHLUNG = Sprache.t("Offene Auszahlung", "Open payout");
    public static final String VERDIENST = Sprache.t("Verdienst", "Earnings");
    public static final String STUNDENLOHN = Sprache.t("Ø Stundenlohn", "Avg. hourly wage");
    public static final String ANTWORTQUOTE = Sprache.t("Antwortquote", "Response rate");
    public static final String TIPP_VERDIENST = Sprache.t("Brutto aus deinen Einsätzen dieses Monats, auch geplante. Der Pfeil vergleicht mit dem Vormonat.",
            "Gross from your shifts this month, including planned ones. The arrow compares with last month.");
    public static final String TIPP_VERDIENST_JAHR = Sprache.t("Brutto aus allen Jobs im Jahr: vergangene Monate tatsächlich, künftige nach Plan.",
            "Gross from all jobs this year: past months actual, future months as planned.");
    public static final String TIPP_WOCHENSTUNDEN = Sprache.t("Durchschnitt der letzten 4 Wochen. Als Werkstudent gelten in der Vorlesungszeit höchstens 20 Stunden.",
            "Average of the last 4 weeks. As a working student, at most 20 hours apply during the lecture period.");
    public static final String TIPP_STUNDENLOHN = Sprache.t("Mittelwert der Stundenlöhne deiner aktiven Jobs mit Lohn.",
            "Average of the hourly wages of your active jobs with pay.");
    public static final String TIPP_AUSZAHLUNG = Sprache.t("Erledigt oder abgeschickt, aber noch nicht bezahlt (letzte 6 Monate).",
            "Done or submitted, but not paid yet (last 6 months).");
    public static final String TIPP_ANTWORTQUOTE = Sprache.t("So viele deiner abgeschickten Bewerbungen haben eine Antwort bekommen (Einladung, Zusage oder Absage).",
            "How many of your sent applications got a reply (invitation, offer or rejection).");

    private static final java.time.format.DateTimeFormatter TAG = java.time.format.DateTimeFormatter.ofPattern("EEE dd.MM.", Sprache.locale());

    private ArbeitUebersichtText() {
    }

    /** Auf eine Nachkommastelle gerundet; ganze Stunden ohne Komma. */
    static String stunden(int minuten) {
        double h = Math.round(Math.abs(minuten) / 6.0) / 10.0;
        String zahl = h == Math.rint(h) ? String.valueOf((long) h) : Sprache.englisch() ? String.valueOf(h) : String.valueOf(h).replace('.', ',');
        return zahl + Sprache.t(" Std.", " h");
    }

    /** Saldo mit Vorzeichen-Symbol (nie nur Farbe). */
    public static String saldo(int minuten) {
        return (minuten > 0 ? "+" : minuten < 0 ? "−" : "±") + stunden(minuten);
    }

    public static String imMonat(Month monat) {
        return Sprache.t("im ", "in ") + monat.getDisplayName(TextStyle.FULL, Sprache.locale());
    }

    /** Veränderung zum Vormonat mit Pfeil (nie nur Farbe). */
    public static String aenderung(int diffMinuten) {
        return (diffMinuten > 0 ? "▲ " : "▼ ") + stunden(diffMinuten) + Sprache.t(" zum Vormonat", " vs. last month");
    }

    public static String frist(long tage) {
        if (Sprache.englisch()) {
            return "Application deadline " + (tage <= 0 ? "today" : tage == 1 ? "tomorrow" : "in " + tage + " days") + ".";
        }
        return "Bewerbungsfrist " + (tage <= 0 ? "heute" : tage == 1 ? "morgen" : "in " + tage + " Tagen") + ".";
    }

    public static String imMinus(int minuten) {
        return Sprache.englisch() ? "You are " + stunden(minuten) + " in the red." : "Du liegst " + stunden(minuten) + " im Minus.";
    }

    public static String imPlus(int minuten) {
        return Sprache.englisch() ? "You have " + stunden(minuten) + " extra." : "Du hast " + stunden(minuten) + " Plus.";
    }

    public static String monatKurz(Month monat) {
        return monat.getDisplayName(TextStyle.SHORT, Sprache.locale()).replace(".", "");
    }

    /** Veränderung des Verdienstes zum Vormonat mit Pfeil (nie nur Farbe). */
    public static String verdienstAenderung(double diff) {
        return (diff > 0 ? "▲ " : "▼ ") + FinanzPrognose.euro(Math.abs(diff)) + Sprache.t(" zum Vormonat", " vs. last month");
    }

    public static String ueberMonatsgrenze(double brutto, double grenze) {
        return Sprache.englisch()
                ? "This month " + FinanzPrognose.euro(brutto) + ", limit " + FinanzPrognose.euro(grenze) + "."
                : "Diesen Monat " + FinanzPrognose.euro(brutto) + ", Grenze " + FinanzPrognose.euro(grenze) + ".";
    }

    public static String ueberJahresgrenze(double brutto, double grenze) {
        return Sprache.englisch()
                ? "This year " + FinanzPrognose.euro(brutto) + ", limit " + FinanzPrognose.euro(grenze) + "."
                : "Im Jahr " + FinanzPrognose.euro(brutto) + ", Grenze " + FinanzPrognose.euro(grenze) + ".";
    }

    public static String bisJahresgrenze(double rest) {
        return Sprache.englisch()
                ? FinanzPrognose.euro(rest) + " left until the annual limit."
                : "Bis zur Jahresgrenze bleiben " + FinanzPrognose.euro(rest) + ".";
    }

    public static String wochenSchnitt(int minuten, int grenzeStunden) {
        if (Sprache.englisch()) {
            return "Ø " + stunden(minuten) + (minuten > grenzeStunden * 60 ? ", allowed: " + grenzeStunden + "." : " (limit " + grenzeStunden + ").");
        }
        return "Ø " + stunden(minuten) + (minuten > grenzeStunden * 60 ? ", erlaubt sind " + grenzeStunden + "." : " (Grenze " + grenzeStunden + ").");
    }

    public static String naechster(java.time.LocalDate datum, String job) {
        return TAG.format(datum) + " " + job + ".";
    }

    /** Tooltip einer Säule im Verlauf: Monat, Stunden und, wenn vorhanden, Brutto. */
    public static String verlaufTipp(String monat, String stunden, String brutto) {
        return monat + ": " + stunden + (brutto.isEmpty() ? "" : ", " + brutto + Sprache.t(" brutto", " gross"));
    }

    public static String ziel(int gezaehlt, int anzahl) {
        if (Sprache.englisch()) {
            return gezaehlt >= anzahl ? "Goal reached: " + gezaehlt + " of " + anzahl + "."
                    : (anzahl - gezaehlt) + " to go (" + gezaehlt + " of " + anzahl + ").";
        }
        return gezaehlt >= anzahl ? "Ziel erreicht: " + gezaehlt + " von " + anzahl + "."
                : "Noch " + (anzahl - gezaehlt) + " bis zum Ziel (" + gezaehlt + " von " + anzahl + ").";
    }
}
