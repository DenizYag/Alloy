package de.studienplaner.service;

import java.math.BigDecimal;
import java.time.Month;

/** Die festen Texte der Seite „Dein Jahr“ und des Links dorthin. */
public final class JahresrueckblickText {

    public static final String TITEL = Sprache.t("Dein Jahr", "Your year");
    public static final String LINK = TITEL + " ›";
    public static final String NOTE = Sprache.t("Ø Note", "Avg. grade");
    public static final String LERNEN = Sprache.t("Gelernt", "Studied");
    public static final String ARBEIT = Sprache.t("Gearbeitet", "Worked");
    public static final String ERSPARNIS = Sprache.t("Ersparnis", "Savings");
    public static final String ERFOLGE = Sprache.t("Achievements dieses Jahres", "Achievements this year");
    public static final String KEINE_ERFOLGE = Sprache.t("In diesem Jahr kam noch kein neues Achievement dazu.",
            "No new achievement this year yet.");
    public static final String KEINE_NOTE = "–"; // bleibt deutsch: reines Symbol, in beiden Sprachen gleich
    public static final String ERSPARNIS_TOOLTIP = Sprache.t("Einnahmen minus Ausgaben bis heute. Umbuchungen und Sparen zählen nicht mit.",
            "Income minus expenses to date. Transfers and savings are not counted.");

    public static final String HOEHEPUNKTE = Sprache.t("Höhepunkte", "Highlights");
    public static final String KEINE_HOEHEPUNKTE = Sprache.t("Noch nichts, was hier stehen könnte.", "Nothing to show here yet.");
    public static final String BESTER_LERNMONAT = Sprache.t("Bester Lernmonat", "Best study month");
    public static final String BESTER_ARBEITSMONAT = Sprache.t("Bester Arbeitsmonat", "Best work month");
    public static final String ACHIEVEMENTS = "Achievements"; // gleich in beiden Sprachen

    private JahresrueckblickText() {
    }

    public static String ueberschrift(int jahr) {
        return TITEL + " " + jahr;
    }

    /** Beschriftung der Punkte-Kachel mit der Bezeichnung des Profils (LP, CP, ECTS, Credits). */
    public static String punkte() {
        return Leistungseinheit.name() + Sprache.t(" bestanden", " passed");
    }

    public static String note(BigDecimal schnitt) {
        return schnitt == null ? KEINE_NOTE : PrognoseText.durchschnitt(schnitt);
    }

    public static String stunden(int minuten) {
        return ArbeitRechnung.stundenText(minuten);
    }

    /** „+ 120,00 €“ oder „− 40,00 €“; das Vorzeichen steht immer da, nie nur die Farbe. */
    public static String geld(BigDecimal betrag) {
        return LebenRechnung.euro(betrag, true);
    }

    /** „in 3 Modulen“ (Zusatz der Punkte-Kachel). */
    public static String inModulen(int anzahl) {
        return Sprache.englisch() ? "in " + anzahl + (anzahl == 1 ? " module" : " modules")
                : "in " + anzahl + (anzahl == 1 ? " Modul" : " Modulen");
    }

    /** „an 9 Lerntagen“ (Zusatz der Lern-Kachel). */
    public static String anLerntagen(int tage) {
        return Sprache.englisch() ? "on " + tage + (tage == 1 ? " study day" : " study days")
                : "an " + tage + (tage == 1 ? " Lerntag" : " Lerntagen");
    }

    /** „November · 12 Std.“ für Höhepunkte; null ohne Monat. */
    public static String monat(Jahresrueckblick.Monatsbest best) {
        return best == null ? null : ArbeitRechnung.monatName(Month.of(best.monat().getMonthValue())) + " · " + stunden(best.minuten());
    }

    public static String anzahlAchievements(int n) {
        return Sprache.englisch() ? n + (n == 1 ? " new achievement" : " new achievements")
                : n + (n == 1 ? " neues Achievement" : " neue Achievements");
    }
}
