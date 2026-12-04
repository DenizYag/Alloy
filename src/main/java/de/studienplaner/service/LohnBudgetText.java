package de.studienplaner.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Texte für Lohneingang ({@link LohnAbgleich}, {@link LohnTeilsumme}) und Budgets ({@link BudgetRechnung}). Texte mit Zahlen sind Methoden.
 * Meldungen im Statusband nennen nie einen Betrag.
 */
public final class LohnBudgetText {

    private static final DateTimeFormatter TAG = DateTimeFormatter.ofPattern("dd.MM.");
    private static final DateTimeFormatter DATUM = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private LohnBudgetText() {
    }

    // ---------- Lohneingang in der Arbeit-Statistik

    public static final String ALS_ERHALTEN = Sprache.t("Als erhalten markieren", "Mark as received");
    public static final String ALS_ERHALTEN_TIPP = Sprache.t("Setzt die Gehaltszahlung auf Erhalten mit dem Buchungsdatum (rückgängig im Statusmenü).",
            "Sets the salary payment to Received with the booking date (undo in the status menu).");

    /** „Eingang laut Konto: 28.10. · 1.234,56 €“; mit Job-Namen, wenn mehrere Jobs angezeigt werden. */
    public static String eingangText(String jobName, LocalDate datum, BigDecimal betrag) {
        return Sprache.t("Eingang laut Konto", "Received per account") + (jobName == null ? "" : " (" + jobName + ")") + ": " + TAG.format(datum) + " · "
                + LebenRechnung.euro(betrag, false);
    }

    /** „Abweichung zum Soll: −12,34 €“ (Ist minus Soll, immer mit Vorzeichen). */
    public static String abweichungText(BigDecimal abweichung) {
        return Sprache.t("Abweichung zum Soll: ", "Difference from target: ") + (abweichung.signum() == 0 ? "±" : "") + LebenRechnung.euro(abweichung, true);
    }

    // ---------- Runde 13b: Einnahme einem Job-Profil zuordnen

    public static final String NUR_JOB_EINNAHME = Sprache.t("Ein Job-Profil gibt es nur für Einnahmen der Kategorie „" + LohnAbgleich.KATEGORIE + "“.",
            "A job profile exists only for income in the category “" + LohnAbgleich.KATEGORIE + "”.");
    public static final String DIALOG_TITEL = Sprache.t("Lohneingang abgleichen", "Match salary payment");
    public static final String DIALOG_FRAGE = Sprache.t("Gehört dieser Eingang zu diesen offenen Posten?", "Does this payment belong to these open items?");
    public static final String UEBERNEHMEN = Sprache.t("Übernehmen", "Apply");
    public static final String UEBERNEHMEN_TIPP = Sprache.t("Setzt die gewählten Einsätze auf Erhalten, mit dem Buchungsdatum als „Erhalten am“.",
            "Sets the selected shifts to Received, with the booking date as “Received on”.");
    public static final String NICHT_DAZU = Sprache.t("Gehört nicht dazu", "Does not belong");
    public static final String NICHT_DAZU_TIPP = Sprache.t("Die App fragt bei diesem Eingang nicht wieder.", "The app will not ask about this payment again.");
    public static final String NICHT_JETZT = Sprache.t("Nicht jetzt", "Not now");
    public static final String NICHT_JETZT_TIPP = Sprache.t("Die App fragt beim nächsten Öffnen der Auswertung wieder.",
            "The app asks again the next time you open the statistics.");
    public static final String KEINE_WAHL = Sprache.t("Wähle mindestens einen Posten.", "Select at least one item.");
    public static final String KEIN_VORSCHLAG = Sprache.t("Keine Auswahl ergibt genau diesen Betrag. Wähle selbst, was dazugehört.",
            "No selection adds up to exactly this amount. Choose yourself what belongs.");
    public static final String KEINE_OFFENEN = Sprache.t("Für dieses Job-Profil ist nichts mehr offen.", "Nothing is open for this job profile anymore.");
    public static final String ZUGEORDNET = Sprache.t("Job-Profil zugeordnet.", "Job profile assigned.");
    // Runde 15: „Job ›“ klappt die Job-Profile aus
    public static final String KEIN_JOB_PROFIL = Sprache.t("Noch kein Job-Profil", "No job profile yet");
    public static final String JOB_PROFILE_OEFFNEN = Sprache.t("Job-Profil anlegen ›", "Create job profile ›");
    public static final String NUR_EINMALIGE_EINNAHME = Sprache.t("Nur für einmalige Einnahmen", "Only for one-off income");
    public static final String JOB_PROFIL_WAEHLEN = Sprache.t("Wähle unter „" + LohnAbgleich.KATEGORIE + " ›“ ein Job-Profil.",
            "Choose a job profile under “" + LohnAbgleich.KATEGORIE + " ›”.");

    /** „Eingang vom 01.10.2026 · 250,00 € (Beispielcafé)“ (im Dialog, nicht im Statusband). */
    public static String eingang(LocalDate datum, BigDecimal betrag, String jobName) {
        return Sprache.t("Eingang vom ", "Payment from ") + DATUM.format(datum) + " · " + LebenRechnung.euro(betrag, false) + (jobName == null ? "" : " (" + jobName + ")");
    }

    public static final String HAKEN_KOPF = Sprache.t("Gehört dazu", "Belongs");
    public static final String HAKEN_KOPF_TIPP = Sprache.t("Alle Posten an oder aus.", "Select or clear all items.");
    /** Runde 13c: der Haken über der Tabelle. */
    public static final String ALLE_AUSWAEHLEN = Sprache.t("Alle auswählen", "Select all");

    /** Das Datum eines Postens: „Mo 05.10.2026“. */
    public static String tag(LocalDate datum) {
        return KalenderText.kurz(datum.getDayOfWeek()) + " " + DATUM.format(datum);
    }

    /** „Gewählt: 250,00 € von 250,00 €“. */
    public static String summe(BigDecimal gewaehlt, BigDecimal eingang) {
        return Sprache.englisch() ? "Selected: " + LebenRechnung.euro(gewaehlt, false) + " of " + LebenRechnung.euro(eingang, false)
                : "Gewählt: " + LebenRechnung.euro(gewaehlt, false) + " von " + LebenRechnung.euro(eingang, false);
    }

    /** Statusband (ohne Betrag): „2 Einsätze als erhalten markiert.“ */
    public static String erhaltenMarkiert(int einsaetze) {
        return Sprache.englisch() ? (einsaetze == 1 ? "1 shift" : einsaetze + " shifts") + " marked as received."
                : (einsaetze == 1 ? "1 Einsatz" : einsaetze + " Einsätze") + " als erhalten markiert.";
    }

    /** Statusband (ohne Betrag): „Gehalt Oktober als erhalten markiert.“ */
    public static String gehaltMarkiert(YearMonth monat) {
        String name = monat.getMonth().getDisplayName(java.time.format.TextStyle.FULL, Sprache.locale());
        return Sprache.englisch() ? "Salary for " + name + " marked as received." : "Gehalt " + name + " als erhalten markiert.";
    }

    // ---------- Budgets

    public static final String BUDGET_NICHT_POSITIV = Sprache.t("Ein Budget ist größer als 0 €. Leer lassen heißt: kein Budget.",
            "A budget is greater than 0 €. Leaving it empty means: no budget.");
    public static final String BUDGET_ZU_HOCH = Sprache.t("Höchstens 1.000.000 € je Kategorie.", "At most 1,000,000 € per category.");

    /** „Essen: 230,00 € von 250,00 €“, ab 90 % „(fast erreicht)“, darüber „⚠ … (15,50 € drüber)“. */
    public static String budget(BudgetRechnung.Stand s) {
        boolean en = Sprache.englisch();
        String grund = s.kategorie() + ": " + LebenRechnung.euro(s.ausgegeben(), false) + (en ? " of " : " von ") + LebenRechnung.euro(s.budget(), false);
        return switch (s.stufe()) {
            case UEBER -> "⚠ " + grund + " (" + LebenRechnung.euro(s.ausgegeben().subtract(s.budget()), false) + (en ? " over)" : " drüber)");
            case FAST -> grund + (en ? " (almost reached)" : " (fast erreicht)");
            case IM_RAHMEN -> grund;
        };
    }

    /** Der Satz für „Auf einen Blick“ zu den überschrittenen Kategorien (mindestens eine). */
    public static String budgetUeberschritten(List<String> drueber) {
        if (Sprache.englisch()) {
            return drueber.size() == 1 ? "Budget for " + drueber.get(0) + " exceeded."
                    : "Budget exceeded: " + drueber.get(0) + " and " + (drueber.size() - 1) + " more.";
        }
        return drueber.size() == 1 ? "Budget für " + drueber.get(0) + " überschritten."
                : "Budget überschritten: " + drueber.get(0) + " und " + (drueber.size() - 1) + " weitere.";
    }
}
