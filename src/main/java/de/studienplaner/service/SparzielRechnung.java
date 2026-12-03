package de.studienplaner.service;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * Runde 15 (13): Sparziel mit Betrag und Datum, rein (ohne JavaFX und Spring; heute als Parameter). Erreicht ist, was schon da ist plus die
 * Umbuchungen „Sparen“ seit dem Beginn des Ziels; die Rate ist, was pro Monat fehlt, aufgerundet auf den Cent.
 */
public final class SparzielRechnung {

    private SparzielRechnung() {
    }

    /**
     * @param monate bis zum Datum (angefangene zählen voll, 0 = Datum vorbei oder heute)
     * @param rate   nötig im Monat; bei vorbeigegangenem Datum alles, was fehlt
     * @param imPlan die geplante Sparrate reicht für die nötige
     */
    public record Stand(double ziel, double erreicht, double fehlt, double anteil, int monate, double rate, boolean geschafft, boolean abgelaufen,
                        boolean imPlan) { }

    /**
     * @param gespart       Summe der Umbuchungen „Sparen“ seit dem Beginn (Ausgaben plus, Auszahlungen minus)
     * @param geplanteRate  die Sparrate des Plans im Monat
     */
    public static Stand stand(double ziel, double startkapital, double gespart, double geplanteRate, LocalDate datum, LocalDate heute) {
        double erreicht = Math.max(0, startkapital + gespart);
        double fehlt = Math.max(0, cent(ziel - erreicht));
        boolean geschafft = fehlt == 0;
        int monate = monate(heute, datum);
        boolean abgelaufen = !geschafft && monate == 0;
        double rate = geschafft ? 0 : Math.ceil(fehlt / Math.max(1, monate) * 100 - 1e-9) / 100;
        double anteil = ziel <= 0 ? 0 : Math.min(1, erreicht / ziel);
        return new Stand(ziel, cent(erreicht), fehlt, anteil, monate, rate, geschafft, abgelaufen, geschafft || geplanteRate + 0.005 >= rate);
    }

    /** Monate von heute bis zum Datum, angefangene voll; 0, wenn das Datum nicht nach heute liegt. */
    static int monate(LocalDate heute, LocalDate datum) {
        if (!datum.isAfter(heute)) {
            return 0;
        }
        int m = (int) ChronoUnit.MONTHS.between(heute, datum);
        return heute.plusMonths(m).isBefore(datum) ? m + 1 : m;
    }

    private static double cent(double x) {
        return Math.round(x * 100) / 100.0;
    }
}
