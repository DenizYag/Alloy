package de.studienplaner.service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/** Runde 15 (12): die Texte zu Verträgen und Kündigungsfristen (Texte mit Zahlen als Methoden). */
public final class VertragText {

    public static final String ERINNERUNG_TITEL = Sprache.t("Kündigungsfrist", "Notice period");
    /** Runde 17: steht unter „Einnahmen und Ausgaben“ bei monatlichen Einträgen; Vertragsdaten gibt es nur an einem Ort. */
    public static final String HINWEIS_FINANZEN = Sprache.t("Mindestlaufzeit und Kündigungsfrist bearbeitest du unter „Verträge“.",
            "You edit the minimum term and notice period under “Contracts”.");
    public static final String ABSCHNITT = Sprache.t("Verträge", "Contracts");
    // bleibt deutsch: Datumsmuster (Format), kein Text
    private static final DateTimeFormatter TAG = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private VertragText() {
    }

    /** „Handy: kündbar bis 30.11.2026 (in 12 Tagen)“ */
    public static String erinnerung(String name, LocalDate bis, long tage) {
        return name + Sprache.t(": kündbar bis ", ": can be cancelled until ") + TAG.format(bis) + " (" + inTagen(tage) + ")";
    }

    /** Für „Nächster Schritt“: „Vertrag Handy kündbar bis 30.11. (in 12 Tagen)“ */
    public static String naechsterSchritt(String name, LocalDate bis, long tage) {
        return Sprache.englisch()
                ? "Contract " + name + " can be cancelled until " + DateTimeFormatter.ofPattern("dd.MM.").format(bis) + " (" + inTagen(tage) + ")"
                : "Vertrag " + name + " kündbar bis " + DateTimeFormatter.ofPattern("dd.MM.").format(bis) + " (" + inTagen(tage) + ")";
    }

    /** Tooltip einer Zeile der Liste. */
    public static String zeile(LocalDate laufzeitEnde, int verlaengerung) {
        int n = Math.max(1, verlaengerung);
        return Sprache.englisch()
                ? "Term until " + TAG.format(laufzeitEnde) + ", then renews by " + n + (n == 1 ? " month." : " months.")
                : "Laufzeit bis " + TAG.format(laufzeitEnde) + ", danach " + n + (n == 1 ? " Monat" : " Monate") + " Verlängerung.";
    }

    public static String baldTooltip() {
        return Sprache.englisch() ? "The notice period ends within " + VertragsFrist.WARN_TAGE + " days."
                : "Die Kündigungsfrist endet in höchstens " + VertragsFrist.WARN_TAGE + " Tagen.";
    }

    public static final String REITER = Sprache.t("Verträge", "Contracts");
    public static final String LEER = Sprache.t("Noch kein Vertrag: Lege mit „Neuer Vertrag“ einen an oder übernimm unten einen Vorschlag.",
            "No contract yet: create one with “New contract” or take a suggestion below.");
    public static final String BEARBEITEN = Sprache.t("Vertrag bearbeiten", "Edit contract");

    public static final String VORSCHLAEGE = Sprache.t("Mögliche Verträge", "Possible contracts");
    public static final String VORSCHLAEGE_LEER = Sprache.t("Keine Vorschläge: Wiederkehrende Zahlungen, die die App erkennt, und monatliche Ausgaben ohne Laufzeit"
            + " erscheinen hier.", "No suggestions: recurring payments the app detects and monthly expenses without a term"
            + " appear here.");
    public static final String UEBERNEHMEN = Sprache.t("Übernehmen", "Accept");
    public static final String AUSBLENDEN = Sprache.t("Ausblenden", "Hide");
    public static final String GRUND_LAUFZEIT = Sprache.t("Laufzeit fehlt", "Term missing");
    public static final String GRUND_ERKANNT = Sprache.t("Wiederkehrende Zahlung erkannt", "Recurring payment detected");
    public static final String UEBERNEHMEN_LAUFZEIT_HILFE = Sprache.t("Öffnet den Eintrag als Vertrag, damit du Laufzeit und Kündigungsfrist ergänzt.",
            "Opens the entry as a contract so you can add the term and notice period.");
    public static final String UEBERNEHMEN_ERKANNT_HILFE = Sprache.t("Legt einen monatlichen Eintrag an und öffnet ihn als Vertrag.",
            "Creates a monthly entry and opens it as a contract.");
    public static final String AUSBLENDEN_HILFE = Sprache.t("Der Vorschlag erscheint nicht wieder. Deine Buchungen bleiben unverändert.",
            "The suggestion will not appear again. Your entries stay unchanged.");

    public static String vorschlaege(int n) {
        return Sprache.englisch() ? n + (n == 1 ? " suggestion" : " suggestions") : n + (n == 1 ? " Vorschlag" : " Vorschläge");
    }

    public static String seit(LocalDate seit) {
        return Sprache.t("seit ", "since ") + TAG.format(seit);
    }
    public static final String GEKUENDIGT = Sprache.t("gekündigt", "cancelled");

    public static final String UEBERSICHT = Sprache.t("Übersicht", "Overview");
    public static final String NAECHSTE_FRIST = Sprache.t("Nächste Kündigungsfrist", "Next notice deadline");
    public static final String KEINE_FRIST = Sprache.t("keine", "none");

    public static String anzahl(int n) {
        return Sprache.englisch() ? n + (n == 1 ? " contract" : " contracts") : n + (n == 1 ? " Vertrag" : " Verträge");
    }

    public static String proJahr(String betrag) {
        return betrag + Sprache.t(" pro Jahr", " per year");
    }

    public static String betragMonat(String betrag) {
        return betrag + Sprache.t(" pro Monat", " per month");
    }

    public static String laufzeitBis(LocalDate ende) {
        return Sprache.t("Laufzeit bis ", "Term until ") + TAG.format(ende);
    }

    /** „Kündigungsfrist 1 Monat“, „Kündigungsfrist 2 Wochen“ oder „jederzeit kündbar“. */
    public static String frist(java.time.Period frist) {
        int monate = (int) frist.toTotalMonths();
        int wochen = frist.getDays() / 7;
        if (Sprache.englisch()) {
            return frist.isZero() ? "cancellable anytime" : "Notice period " + (monate > 0 ? monate + (monate == 1 ? " month" : " months")
                    : wochen + (wochen == 1 ? " week" : " weeks"));
        }
        return frist.isZero() ? "jederzeit kündbar" : "Kündigungsfrist " + (monate > 0 ? monate + (monate == 1 ? " Monat" : " Monate")
                : wochen + (wochen == 1 ? " Woche" : " Wochen"));
    }

    // ---------- Runde 17: Vertragsfenster

    public static final String NEU = Sprache.t("Neuer Vertrag", "New contract");
    public static final String NEU_HILFE = Sprache.t("Legt einen Vertrag an; er steht danach auch als monatliche Ausgabe unter „Einnahmen und Ausgaben“.",
            "Creates a contract; it then also appears as a monthly expense under “Income and expenses”.");
    public static final String FENSTER_NEU = Sprache.t("Neuer Vertrag", "New contract");
    public static final String FENSTER_BEARBEITEN = Sprache.t("Vertrag bearbeiten", "Edit contract");
    public static final String NAME = Sprache.t("Anbieter", "Provider");
    public static final String BETRAG = Sprache.t("Betrag (€)", "Amount (€)");
    public static final String RHYTHMUS = Sprache.t("Rhythmus", "Frequency");
    public static final String RHYTHMUS_HILFE = Sprache.t("Bei vierteljährlich und jährlich rechnen die Finanzen mit dem Monatsanteil.",
            "For quarterly and yearly payments, finances use the monthly share.");
    public static final String KATEGORIE = Sprache.t("Kategorie", "Category");
    public static final String KATEGORIE_WAEHLEN = Sprache.t("Kategorie wählen", "Choose category");
    public static final String BEGINN = Sprache.t("Beginn", "Start");
    public static final String MINDEST = Sprache.t("Mindestlaufzeit bis", "Minimum term until");
    public static final String MINDEST_HILFE = Sprache.t("Leer: jederzeit kündbar.", "Empty: cancellable anytime.");
    public static final String KUENDIGUNG = Sprache.t("Kündigungsfrist", "Notice period");
    public static final String DANACH = Sprache.t("Danach", "Afterwards");
    public static final String DANACH_HILFE = Sprache.t("Was nach der Mindestlaufzeit gilt.", "What applies after the minimum term.");
    public static final String KUENDIGEN_BIS = Sprache.t("Kündigen bis", "Cancel by");
    public static final String VERLAENGERUNG = Sprache.t("Nächste Verlängerung", "Next renewal");
    public static final String NOCH_OFFEN = Sprache.t("erst mit Beginn", "from the start");
    public static final String ENTFERNEN = Sprache.t("Vertrag entfernen (die Buchung bleibt)", "Remove contract (the entry stays)");
    public static final String ENTFERNEN_KNOPF = Sprache.t("Entfernen", "Remove");
    public static final String GESPEICHERT = Sprache.t("Vertrag gespeichert.", "Contract saved.");
    public static final String ENTFERNT = Sprache.t("Vertrag entfernt. Die Buchung bleibt unter „Einnahmen und Ausgaben“.",
            "Contract removed. The entry stays under “Income and expenses”.");
    public static final String NAME_FEHLT = Sprache.t("Gib den Anbieter ein.", "Enter the provider.");
    public static final String BETRAG_FEHLT = Sprache.t("Gib den Betrag ein, zum Beispiel 9,99.", "Enter the amount, for example 9.99.");
    public static final String KATEGORIE_FEHLT = Sprache.t("Wähle eine Kategorie.", "Choose a category.");
    public static final String BEGINN_FEHLT = Sprache.t("Wähle den Beginn.", "Choose the start.");
    public static final String AUSWAHL_FEHLT = Sprache.t("Wähle Kündigungsfrist und was danach gilt.", "Choose the notice period and what applies afterwards.");
    public static final String MINDEST_VOR_BEGINN = Sprache.t("Die Mindestlaufzeit endet nach dem Beginn.", "The minimum term must end after the start.");

    public static String kuendigung(de.studienplaner.model.VertragKuendigung k) {
        return switch (k) {
            case JEDERZEIT -> Sprache.t("jederzeit", "anytime");
            case ZWEI_WOCHEN -> Sprache.t("2 Wochen", "2 weeks");
            case EIN_MONAT -> Sprache.t("1 Monat", "1 month");
            case DREI_MONATE -> Sprache.t("3 Monate", "3 months");
        };
    }

    public static String danach(de.studienplaner.model.VertragDanach d) {
        return d == de.studienplaner.model.VertragDanach.ZWOELF_MONATE
                ? Sprache.t("verlängert sich um 12 Monate", "renews for 12 months")
                : Sprache.t("monatlich kündbar", "cancellable monthly");
    }

    public static String datum(LocalDate tag) {
        return TAG.format(tag);
    }

    /** Rückfrage vor dem Entfernen. */
    public static String entfernenFrage(String name) {
        return Sprache.englisch() ? "Remove contract “" + name + "”? The monthly entry stays under “Income and expenses”."
                : "Vertrag „" + name + "“ entfernen? Die monatliche Buchung bleibt unter „Einnahmen und Ausgaben“.";
    }

    private static String inTagen(long tage) {
        if (Sprache.englisch()) {
            return tage == 0 ? "today" : tage == 1 ? "tomorrow" : "in " + tage + " days";
        }
        return tage == 0 ? "heute" : tage == 1 ? "morgen" : "in " + tage + " Tagen";
    }
}
