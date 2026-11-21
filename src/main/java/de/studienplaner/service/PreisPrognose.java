package de.studienplaner.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

/**
 * Runde 9 (6W): Preisverlauf eines Wunsches und eine ehrliche Schätzung, wann sich der Kauf lohnt (rein). Grundlage: die Preise der letzten
 * {@link #TAGE} Tage; Tiefstpreis, Schnitt, Ausgleichsgerade (Trend je Tag). Mit Wunschpreis und fallendem Trend: Tag, an dem die Gerade ihn
 * erreicht (höchstens ein Jahr voraus). Kein Versprechen: der Satz sagt „etwa“.
 */
public final class PreisPrognose {

    public static final int TAGE = 90;
    private static final DateTimeFormatter TAG = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    public record Punkt(LocalDate datum, BigDecimal preis) { }

    /**
     * @param guterPreis jetzt kaufen lohnt sich (am Wunschpreis oder nah am Tiefstpreis); dann schlägt die App ein To-do vor
     * @param lohntSichAb Tag, an dem der Trend den Wunschpreis erreicht; leer ohne Wunschpreis oder ohne fallenden Trend
     */
    public record Ergebnis(BigDecimal aktuell, BigDecimal tief, BigDecimal schnitt, boolean guterPreis, Optional<LocalDate> lohntSichAb, String satz) { }

    private PreisPrognose() {
    }

    public static Optional<Ergebnis> rechnen(List<Punkt> verlauf, BigDecimal wunschpreis, LocalDate heute) {
        List<Punkt> zeit = verlauf.stream().filter(p -> !p.datum().isBefore(heute.minusDays(TAGE)) && !p.datum().isAfter(heute))
                .sorted(java.util.Comparator.comparing(Punkt::datum)).toList();
        if (zeit.isEmpty()) {
            return Optional.empty();
        }
        BigDecimal aktuell = zeit.get(zeit.size() - 1).preis();
        BigDecimal tief = zeit.stream().map(Punkt::preis).min(BigDecimal::compareTo).orElseThrow();
        double schnitt = zeit.stream().mapToDouble(p -> p.preis().doubleValue()).average().orElse(0);
        double a = aktuell.doubleValue();
        boolean amWunsch = wunschpreis != null && aktuell.compareTo(wunschpreis) <= 0;
        // am Tief „gut“, wenn der Preis nicht weiter fällt oder deutlich (10 %) unter dem Schnitt liegt (Angebot); sonst lohnt Warten
        boolean nahAmTief = zeit.size() >= 3 && a <= tief.doubleValue() * 1.02 && a < schnitt && (steigungJeTag(zeit) >= 0 || a <= schnitt * 0.9);
        Optional<LocalDate> ab = Optional.empty();
        String satz;
        if (amWunsch || nahAmTief) {
            double unter = schnitt <= 0 ? 0 : (schnitt - a) * 100 / schnitt;
            satz = amWunsch ? "Am Wunschpreis: jetzt ein guter Moment zum Kaufen." : "Jetzt ein guter Preis (▼ " + LebenRechnung.zahl(unter, 0)
                    + " % unter dem Schnitt).";
        } else if (zeit.size() < 2) {
            satz = "Noch zu wenig Preise für eine Prognose. Trag weitere ein oder ruf sie ab.";
        } else {
            double steigung = steigungJeTag(zeit);
            if (wunschpreis != null && steigung < 0) {
                long tage = (long) Math.ceil((a - wunschpreis.doubleValue()) / -steigung);
                if (tage <= 365) {
                    ab = Optional.of(heute.plusDays(tage));
                }
            }
            satz = ab.map(d -> "Lohnt sich etwa ab " + TAG.format(d) + " (Trend ▼ " + LebenRechnung.zahl(-steigung * 7, 2) + " € je Woche).")
                    .orElse(steigung < 0 ? "Der Preis fällt langsam; der Wunschpreis ist in einem Jahr noch nicht erreicht."
                            : "Kein fallender Trend. Tiefstpreis der letzten " + TAGE + " Tage: " + LebenRechnung.euro(tief, false) + ".");
        }
        return Optional.of(new Ergebnis(aktuell, tief, BigDecimal.valueOf(Math.round(schnitt * 100) / 100.0), amWunsch || nahAmTief, ab, satz));
    }

    /** Steigung der Ausgleichsgeraden in € je Tag. */
    static double steigungJeTag(List<Punkt> punkte) {
        LocalDate start = punkte.get(0).datum();
        double n = punkte.size();
        double sx = 0;
        double sy = 0;
        double sxx = 0;
        double sxy = 0;
        for (Punkt p : punkte) {
            double x = ChronoUnit.DAYS.between(start, p.datum());
            double y = p.preis().doubleValue();
            sx += x;
            sy += y;
            sxx += x * x;
            sxy += x * y;
        }
        double nenner = n * sxx - sx * sx;
        return nenner == 0 ? 0 : (n * sxy - sx * sy) / nenner;
    }
}
