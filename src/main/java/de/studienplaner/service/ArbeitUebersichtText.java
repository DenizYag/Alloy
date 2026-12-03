package de.studienplaner.service;

import java.time.LocalDate;
import java.time.Month;
import java.time.format.TextStyle;
import java.util.Locale;

/** Runde 15c: die Mini-Infos auf den Kacheln der Arbeit-Übersicht (Texte mit Zahlen, daher Methoden). */
public final class ArbeitUebersichtText {

    public static final String KEIN_EINSATZ = "Noch kein Einsatz";
    public static final String KEIN_KONTO = "Kein Stundenkonto";
    public static final String KEIN_JOB = "Noch kein Job";
    public static final String KEINE_BEWERBUNG = "Noch keine Bewerbung";

    private ArbeitUebersichtText() {
    }

    /** Auf eine Nachkommastelle gerundet; ganze Stunden ohne Komma. */
    static String stunden(int minuten) {
        double h = Math.round(Math.abs(minuten) / 6.0) / 10.0;
        return (h == Math.rint(h) ? String.valueOf((long) h) : String.valueOf(h).replace('.', ',')) + " Std.";
    }

    public static String einsaetze(int minuten, Month monat) {
        return minuten <= 0 ? KEIN_EINSATZ : stunden(minuten) + " im " + monat.getDisplayName(TextStyle.FULL, Locale.GERMAN);
    }

    /** Saldo mit Vorzeichen-Symbol (nie nur Farbe). */
    public static String saldo(int minuten) {
        return (minuten > 0 ? "+" : minuten < 0 ? "−" : "±") + stunden(minuten);
    }

    public static String jobs(int anzahl) {
        return anzahl == 0 ? KEIN_JOB : anzahl == 1 ? "1 Job" : anzahl + " Jobs";
    }

    /** @param naechsteFrist null = keine Frist in Sicht */
    public static String bewerbungen(int gesamt, int offen, LocalDate naechsteFrist) {
        if (gesamt == 0) {
            return KEINE_BEWERBUNG;
        }
        String frist = naechsteFrist == null ? ""
                : " · nächste Frist " + String.format("%02d.%02d.", naechsteFrist.getDayOfMonth(), naechsteFrist.getMonthValue());
        return offen + " offen" + frist;
    }
}
