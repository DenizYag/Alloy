package de.studienplaner.service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/** Runde 15 (12): die Texte zu Verträgen und Kündigungsfristen (Texte mit Zahlen als Methoden). */
public final class VertragText {

    public static final String ERINNERUNG_TITEL = "Kündigungsfrist";
    public static final String SCHALTER = "Vertrag mit Laufzeit";
    public static final String SCHALTER_HILFE = "Mit Mindestlaufzeit und Kündigungsfrist erinnert dich die App rechtzeitig, bevor sich der Vertrag"
            + " verlängert.";
    public static final String ABSCHNITT = "Verträge";
    private static final DateTimeFormatter TAG = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private VertragText() {
    }

    /** „Handy: kündbar bis 30.11.2026 (in 12 Tagen)“ */
    public static String erinnerung(String name, LocalDate bis, long tage) {
        return name + ": kündbar bis " + TAG.format(bis) + " (" + inTagen(tage) + ")";
    }

    /** Für „Nächster Schritt“: „Vertrag Handy kündbar bis 30.11. (in 12 Tagen)“ */
    public static String naechsterSchritt(String name, LocalDate bis, long tage) {
        return "Vertrag " + name + " kündbar bis " + DateTimeFormatter.ofPattern("dd.MM.").format(bis) + " (" + inTagen(tage) + ")";
    }

    /** Tooltip einer Zeile der Liste. */
    public static String zeile(LocalDate laufzeitEnde, int verlaengerung) {
        return "Laufzeit bis " + TAG.format(laufzeitEnde) + ", danach " + Math.max(1, verlaengerung) + (Math.max(1, verlaengerung) == 1 ? " Monat"
                : " Monate") + " Verlängerung.";
    }

    public static String baldTooltip() {
        return "Die Kündigungsfrist endet in höchstens " + VertragsFrist.WARN_TAGE + " Tagen.";
    }

    public static final String REITER = "Verträge";
    public static final String LEER = "Noch kein Vertrag: Lege unter „Einnahmen und Ausgaben“ einen monatlichen Eintrag an und schalte „"
            + SCHALTER + "“ ein.";
    public static final String BEARBEITEN = "Vertrag bearbeiten";

    public static final String VORSCHLAEGE = "Mögliche Verträge";
    public static final String VORSCHLAEGE_LEER = "Keine Vorschläge: Wiederkehrende Zahlungen, die die App erkennt, und monatliche Ausgaben ohne Laufzeit"
            + " erscheinen hier.";
    public static final String UEBERNEHMEN = "Übernehmen";
    public static final String AUSBLENDEN = "Ausblenden";
    public static final String GRUND_LAUFZEIT = "Laufzeit fehlt";
    public static final String GRUND_ERKANNT = "Wiederkehrende Zahlung erkannt";
    public static final String UEBERNEHMEN_LAUFZEIT_HILFE = "Öffnet den Eintrag, damit du „" + SCHALTER + "“ einschalten kannst.";
    public static final String UEBERNEHMEN_ERKANNT_HILFE = "Legt einen monatlichen Eintrag an und öffnet ihn.";
    public static final String AUSBLENDEN_HILFE = "Der Vorschlag erscheint nicht wieder. Deine Buchungen bleiben unverändert.";

    public static String vorschlaege(int n) {
        return n + (n == 1 ? " Vorschlag" : " Vorschläge");
    }

    public static String seit(LocalDate seit) {
        return "seit " + TAG.format(seit);
    }
    public static final String GEKUENDIGT = "gekündigt";

    public static final String UEBERSICHT = "Übersicht";
    public static final String NAECHSTE_FRIST = "Nächste Kündigungsfrist";
    public static final String KEINE_FRIST = "keine";

    public static String anzahl(int n) {
        return n + (n == 1 ? " Vertrag" : " Verträge");
    }

    public static String proJahr(String betrag) {
        return betrag + " pro Jahr";
    }

    public static String betragMonat(String betrag) {
        return betrag + " pro Monat";
    }

    public static String laufzeitBis(LocalDate ende) {
        return "Laufzeit bis " + TAG.format(ende);
    }

    public static String frist(int monate) {
        return "Kündigungsfrist " + monate + (monate == 1 ? " Monat" : " Monate");
    }

    private static String inTagen(long tage) {
        return tage == 0 ? "heute" : tage == 1 ? "morgen" : "in " + tage + " Tagen";
    }
}
