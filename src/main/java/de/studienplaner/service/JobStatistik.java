package de.studienplaner.service;

import de.studienplaner.model.ArbeitStatus;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * Statistik eines Jobs über die gesamte Laufzeit (reine Rechnung, ohne JavaFX). Alle Zahlen gelten bis heute: Termine
 * in der Zukunft zählen nicht mit (eine Serie ohne Ende hätte unendlich viele).
 * <p>
 * <b>Definition der Durchschnitte:</b> Ø pro Monat = Summe geteilt durch die Zahl aller KALENDERMONATE vom Seit-Monat
 * bis zum heutigen Monat (bzw. bis zum Bis-Monat, wenn der Job vorher endete), beide eingeschlossen. Der laufende Monat
 * zählt voll, auch wenn er noch nicht vorbei ist; ein Monat ohne Termine zählt mit. Ø Stunden: Minuten geleistet ÷ 60 ÷
 * Monate, Ø Verdienst: Gesamtverdienst ÷ Monate (jeweils HALF_UP auf zwei Stellen).
 * <ul>
 *   <li>Termine: Vorkommen mit Datum bis heute; Stunden gesamt (geleistet): deren Minuten.</li>
 *   <li>Gesamtverdienst: Lohn aller dieser Termine plus die Monatsgehälter aller Monate, die begonnen haben
 *       (unabhängig vom Status); davon erhalten = Status ERHALTEN, davon offen = FERTIG + ABGESCHICKT.</li>
 * </ul>
 *
 * @param seit      wirksamer Beginn (beschäftigt seit, sonst der erste Einsatz); null ohne beides
 * @param abgeleitet true, wenn "seit" fehlt und der Beginn vom ersten Einsatz stammt ("Erster Einsatz: …")
 * @param seitText  "seit 7 Monaten"
 * @param monate    Zahl der Kalendermonate der Rechnung (0, wenn der Job noch nicht begonnen hat)
 */
public record JobStatistik(LocalDate seit, String seitText, int termine, int minutenGesamt, int monate,
                           BigDecimal stundenProMonat, BigDecimal verdienstProMonat, BigDecimal gesamtVerdienst,
                           BigDecimal erhalten, BigDecimal offen, boolean abgeleitet) {

    /** Mit angegebenem "seit". */
    public static JobStatistik berechnen(LocalDate seit, LocalDate bis, List<ArbeitVorkommen> vorkommen,
                                         List<GehaltsMonat> gehalt, LocalDate heute) {
        return berechnen(seit, false, bis, vorkommen, gehalt, heute);
    }

    /**
     * @param bis        Ende der Beschäftigung (null = laufend)
     * @param vorkommen  die Termine des Jobs (alle, auch künftige: Zukünftige werden hier ignoriert)
     * @param gehalt     die Gehalts-Monate (nur bei Gehalt-Jobs; spätere als der heutige Monat werden ignoriert)
     */
    public static JobStatistik berechnen(LocalDate seit, boolean abgeleitet, LocalDate bis,
                                         List<ArbeitVorkommen> vorkommen, List<GehaltsMonat> gehalt, LocalDate heute) {
        YearMonth letzter = YearMonth.from(heute);
        if (bis != null && YearMonth.from(bis).isBefore(letzter)) {
            letzter = YearMonth.from(bis);
        }
        // Ohne Beginn (weder "seit" noch ein Einsatz) gibt es keine Monate.
        int monate = seit == null || letzter.isBefore(YearMonth.from(seit)) ? 0
                : (int) ChronoUnit.MONTHS.between(YearMonth.from(seit), letzter) + 1;

        int termine = 0;
        int minuten = 0;
        BigDecimal gesamt = BigDecimal.ZERO.setScale(2);
        BigDecimal erhalten = BigDecimal.ZERO.setScale(2);
        BigDecimal offen = BigDecimal.ZERO.setScale(2);
        for (ArbeitVorkommen v : vorkommen) {
            if (v.datum().isAfter(heute) || v.ausgefallen()) {
                continue; // künftige und ausgefallene Einsätze zählen nicht
            }
            termine++;
            minuten += v.krank() ? 0 : v.minuten(); // Krank zählt nicht als geleistete Stunden
            BigDecimal verdienst = v.verdienst();
            if (verdienst != null) {
                gesamt = gesamt.add(verdienst);
                erhalten = erhalten.add(v.status() == ArbeitStatus.ERHALTEN ? verdienst : BigDecimal.ZERO);
                offen = offen.add(StatusRegeln.offen(StatusRegeln.Ebene.einsatz(v.verguetung()), v.status(), v.datum(), heute)
                        ? verdienst : BigDecimal.ZERO);
            }
        }
        for (GehaltsMonat g : gehalt) {
            if (g.monat().isAfter(YearMonth.from(heute)) || g.betrag() == null) {
                continue;
            }
            gesamt = gesamt.add(g.betrag());
            erhalten = erhalten.add(g.status() == ArbeitStatus.ERHALTEN ? g.betrag() : BigDecimal.ZERO);
            offen = offen.add(StatusRegeln.offen(StatusRegeln.Ebene.MONAT_GEHALT, g.status(), g.monat().atDay(1), heute)
                    ? g.betrag() : BigDecimal.ZERO);
        }
        BigDecimal stundenProMonat = monate == 0 ? BigDecimal.ZERO.setScale(2)
                : ArbeitRechnung.stunden(BigDecimal.valueOf(minuten).divide(BigDecimal.valueOf(monate), 10,
                RoundingMode.HALF_UP));
        BigDecimal verdienstProMonat = monate == 0 ? BigDecimal.ZERO.setScale(2)
                : gesamt.divide(BigDecimal.valueOf(monate), 2, RoundingMode.HALF_UP);
        return new JobStatistik(seit, seit == null ? Sprache.t("noch keine Einsätze", "no shifts yet") : ArbeitRechnung.seitText(seit, heute),
                termine, minuten, monate, stundenProMonat, verdienstProMonat, gesamt, erhalten, offen, abgeleitet);
    }
}
