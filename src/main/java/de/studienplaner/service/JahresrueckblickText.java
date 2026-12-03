package de.studienplaner.service;

import java.math.BigDecimal;
import java.time.Month;

/** Die festen Texte der Seite „Dein Jahr“ und des Links dorthin. */
public final class JahresrueckblickText {

    public static final String TITEL = "Dein Jahr";
    public static final String LINK = TITEL + " ›";
    public static final String NOTE = "Ø Note";
    public static final String LERNEN = "Gelernt";
    public static final String ARBEIT = "Gearbeitet";
    public static final String ERSPARNIS = "Ersparnis";
    public static final String ERFOLGE = "Achievements dieses Jahres";
    public static final String KEINE_ERFOLGE = "In diesem Jahr kam noch kein neues Achievement dazu.";
    public static final String KEINE_NOTE = "–";
    public static final String ERSPARNIS_TOOLTIP = "Einnahmen minus Ausgaben bis heute. Umbuchungen und Sparen zählen nicht mit.";

    public static final String HOEHEPUNKTE = "Höhepunkte";
    public static final String KEINE_HOEHEPUNKTE = "Noch nichts, was hier stehen könnte.";
    public static final String BESTER_LERNMONAT = "Bester Lernmonat";
    public static final String BESTER_ARBEITSMONAT = "Bester Arbeitsmonat";
    public static final String ACHIEVEMENTS = "Achievements";

    private JahresrueckblickText() {
    }

    public static String ueberschrift(int jahr) {
        return TITEL + " " + jahr;
    }

    /** Beschriftung der Punkte-Kachel mit der Bezeichnung des Profils (LP, CP, ECTS, Credits). */
    public static String punkte() {
        return Leistungseinheit.name() + " bestanden";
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
        return "in " + anzahl + (anzahl == 1 ? " Modul" : " Modulen");
    }

    /** „an 9 Lerntagen“ (Zusatz der Lern-Kachel). */
    public static String anLerntagen(int tage) {
        return "an " + tage + (tage == 1 ? " Lerntag" : " Lerntagen");
    }

    /** „November · 12 Std.“ für Höhepunkte; null ohne Monat. */
    public static String monat(Jahresrueckblick.Monatsbest best) {
        return best == null ? null : ArbeitRechnung.monatName(Month.of(best.monat().getMonthValue())) + " · " + stunden(best.minuten());
    }

    public static String anzahlAchievements(int n) {
        return n + (n == 1 ? " neues Achievement" : " neue Achievements");
    }
}
