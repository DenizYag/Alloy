package de.studienplaner.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;

/**
 * Runde 9 (F1): Brutto im Jahr aus den Job-Profilen (rein, ohne JavaFX und Spring). Je Job zählen nur die Monate in „beschäftigt seit … bis“.
 * <ul>
 *   <li>Vergangene Monate: was tatsächlich verdient ist (Einsätze × Lohn bzw. das Gehalt des Monats, aus der Monatsstatistik).</li>
 *   <li>Laufender und künftige Monate: festes Monatsgehalt (im ersten und letzten Monat anteilig); bei Lohn Soll-Stunden je Woche × Wochen je
 *   Monat × Lohn; sonst die geplanten Einsätze bzw. das Gehalt des Monats aus {@code ist} (so rechnet der JobService jedes Gehalt, P1).</li>
 * </ul>
 * Mehrere Jobs werden addiert.
 */
public final class JobBrutto {

    /** Wochen je Monat, wenn das Job-Profil keine eigene Zahl hat (52 ÷ 12). */
    public static final BigDecimal WOCHEN_JE_MONAT = new BigDecimal("4.33");

    /** Ein Job: Zeitraum, Lohn oder Gehalt, Soll; {@code ist} = verdient (vergangen) bzw. geplant (künftig) je Monat. */
    public record Job(LocalDate seit, LocalDate bis, BigDecimal stundenlohn, BigDecimal monatsgehalt, BigDecimal sollWoche, BigDecimal wochenProMonat,
                      Map<YearMonth, BigDecimal> ist) { }

    private JobBrutto() {
    }

    public static double jahr(int jahr, YearMonth jetzt, List<Job> jobs) {
        BigDecimal summe = BigDecimal.ZERO;
        for (Job j : jobs) {
            for (int m = 1; m <= 12; m++) {
                YearMonth monat = YearMonth.of(jahr, m);
                if (!beschaeftigt(j, monat)) {
                    continue;
                }
                summe = summe.add(monat.isBefore(jetzt) ? ist(j, monat) : geplant(j, monat));
            }
        }
        return summe.setScale(2, java.math.RoundingMode.HALF_UP).doubleValue();
    }

    /** P1: Monate des Jahres, in denen mindestens ein Job beschäftigt ist (Monatsbrutto = Jahresbrutto ÷ diese Monate). */
    public static int monate(int jahr, List<Job> jobs) {
        return (int) java.util.stream.IntStream.rangeClosed(1, 12)
                .filter(m -> jobs.stream().anyMatch(j -> beschaeftigt(j, YearMonth.of(jahr, m)))).count();
    }

    private static BigDecimal ist(Job j, YearMonth m) {
        return j.ist().getOrDefault(m, BigDecimal.ZERO);
    }

    private static BigDecimal geplant(Job j, YearMonth m) {
        if (j.monatsgehalt() != null && j.monatsgehalt().signum() > 0) {
            return Stundenkonto.anteilig(j.monatsgehalt(), m, j.seit(), j.bis()); // P1: erster und letzter Monat anteilig wie das Soll
        }
        if (j.stundenlohn() != null && j.sollWoche() != null && j.sollWoche().signum() > 0) {
            BigDecimal wochen = j.wochenProMonat() == null || j.wochenProMonat().signum() <= 0 ? WOCHEN_JE_MONAT : j.wochenProMonat();
            return j.sollWoche().multiply(wochen).multiply(j.stundenlohn());
        }
        return ist(j, m);
    }

    private static boolean beschaeftigt(Job j, YearMonth m) {
        return (j.seit() == null || !YearMonth.from(j.seit()).isAfter(m)) && (j.bis() == null || !YearMonth.from(j.bis()).isBefore(m));
    }
}
