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

    public static final String ALS_ERHALTEN = "Als erhalten markieren";
    public static final String ALS_ERHALTEN_TIPP = "Setzt die Gehaltszahlung auf Erhalten mit dem Buchungsdatum (rückgängig im Statusmenü).";

    /** „Eingang laut Konto: 28.10. · 1.234,56 €“; mit Job-Namen, wenn mehrere Jobs angezeigt werden. */
    public static String eingangText(String jobName, LocalDate datum, BigDecimal betrag) {
        return "Eingang laut Konto" + (jobName == null ? "" : " (" + jobName + ")") + ": " + TAG.format(datum) + " · "
                + LebenRechnung.euro(betrag, false);
    }

    /** „Abweichung zum Soll: −12,34 €“ (Ist minus Soll, immer mit Vorzeichen). */
    public static String abweichungText(BigDecimal abweichung) {
        return "Abweichung zum Soll: " + (abweichung.signum() == 0 ? "±" : "") + LebenRechnung.euro(abweichung, true);
    }

    // ---------- Runde 13b: Einnahme einem Job-Profil zuordnen

    public static final String NUR_JOB_EINNAHME = "Ein Job-Profil gibt es nur für Einnahmen der Kategorie „" + LohnAbgleich.KATEGORIE + "“.";
    public static final String DIALOG_TITEL = "Lohneingang abgleichen";
    public static final String DIALOG_FRAGE = "Gehört dieser Eingang zu diesen offenen Posten?";
    public static final String UEBERNEHMEN = "Übernehmen";
    public static final String UEBERNEHMEN_TIPP = "Setzt die gewählten Einsätze auf Erhalten, mit dem Buchungsdatum als „Erhalten am“.";
    public static final String NICHT_DAZU = "Gehört nicht dazu";
    public static final String NICHT_DAZU_TIPP = "Die App fragt bei diesem Eingang nicht wieder.";
    public static final String NICHT_JETZT = "Nicht jetzt";
    public static final String NICHT_JETZT_TIPP = "Die App fragt beim nächsten Öffnen der Auswertung wieder.";
    public static final String KEINE_WAHL = "Wähle mindestens einen Posten.";
    public static final String KEIN_VORSCHLAG = "Keine Auswahl ergibt genau diesen Betrag. Wähle selbst, was dazugehört.";
    public static final String KEINE_OFFENEN = "Für dieses Job-Profil ist nichts mehr offen.";
    public static final String ZUGEORDNET = "Job-Profil zugeordnet.";
    // Runde 15: „Job ›“ klappt die Job-Profile aus
    public static final String KEIN_JOB_PROFIL = "Noch kein Job-Profil";
    public static final String JOB_PROFILE_OEFFNEN = "Job-Profil anlegen ›";
    public static final String NUR_EINMALIGE_EINNAHME = "Nur für einmalige Einnahmen";
    public static final String JOB_PROFIL_WAEHLEN = "Wähle unter „" + LohnAbgleich.KATEGORIE + " ›“ ein Job-Profil.";

    /** „Eingang vom 01.10.2026 · 250,00 € (Beispielcafé)“ (im Dialog, nicht im Statusband). */
    public static String eingang(LocalDate datum, BigDecimal betrag, String jobName) {
        return "Eingang vom " + DATUM.format(datum) + " · " + LebenRechnung.euro(betrag, false) + (jobName == null ? "" : " (" + jobName + ")");
    }

    public static final String HAKEN_KOPF = "Gehört dazu";
    public static final String HAKEN_KOPF_TIPP = "Alle Posten an oder aus.";
    /** Runde 13c: der Haken über der Tabelle. */
    public static final String ALLE_AUSWAEHLEN = "Alle auswählen";

    /** Das Datum eines Postens: „Mo 05.10.2026“. */
    public static String tag(LocalDate datum) {
        return KalenderText.kurz(datum.getDayOfWeek()) + " " + DATUM.format(datum);
    }

    /** „Gewählt: 250,00 € von 250,00 €“. */
    public static String summe(BigDecimal gewaehlt, BigDecimal eingang) {
        return "Gewählt: " + LebenRechnung.euro(gewaehlt, false) + " von " + LebenRechnung.euro(eingang, false);
    }

    /** Statusband (ohne Betrag): „2 Einsätze als erhalten markiert.“ */
    public static String erhaltenMarkiert(int einsaetze) {
        return (einsaetze == 1 ? "1 Einsatz" : einsaetze + " Einsätze") + " als erhalten markiert.";
    }

    /** Statusband (ohne Betrag): „Gehalt Oktober als erhalten markiert.“ */
    public static String gehaltMarkiert(YearMonth monat) {
        return "Gehalt " + monat.getMonth().getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.GERMAN) + " als erhalten markiert.";
    }

    // ---------- Budgets

    public static final String BUDGET_NICHT_POSITIV = "Ein Budget ist größer als 0 €. Leer lassen heißt: kein Budget.";
    public static final String BUDGET_ZU_HOCH = "Höchstens 1.000.000 € je Kategorie.";

    /** „Essen: 230,00 € von 250,00 €“, ab 90 % „(fast erreicht)“, darüber „⚠ … (15,50 € drüber)“. */
    public static String budget(BudgetRechnung.Stand s) {
        String grund = s.kategorie() + ": " + LebenRechnung.euro(s.ausgegeben(), false) + " von " + LebenRechnung.euro(s.budget(), false);
        return switch (s.stufe()) {
            case UEBER -> "⚠ " + grund + " (" + LebenRechnung.euro(s.ausgegeben().subtract(s.budget()), false) + " drüber)";
            case FAST -> grund + " (fast erreicht)";
            case IM_RAHMEN -> grund;
        };
    }

    /** Der Satz für „Auf einen Blick“ zu den überschrittenen Kategorien (mindestens eine). */
    public static String budgetUeberschritten(List<String> drueber) {
        return drueber.size() == 1 ? "Budget für " + drueber.get(0) + " überschritten."
                : "Budget überschritten: " + drueber.get(0) + " und " + (drueber.size() - 1) + " weitere.";
    }
}
