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
    public record Ergebnis(BigDecimal aktuell, BigDecimal tief, BigDecimal schnitt, boolean guterPreis, Optional<LocalDate> lohntSichAb, String satz,
                           BigDecimal hoch, boolean genugDaten, Optional<LocalDate> zeitpunkt) {

        /** Runde 10: der Tag, bis zu dem man sparen sollte (Trend zum Wunschpreis, sonst eine bekannte Rabattzeit); leer = keiner. */
        public Optional<LocalDate> sparenBis() {
            return lohntSichAb.or(() -> zeitpunkt);
        }
    }

    /** Runde 10: genug Daten für Tief, Schnitt und Hoch: Preise an mindestens 5 Tagen über mindestens 14 Tage. */
    static final int GENUG_TAGE = 5;
    static final int GENUG_SPANNE = 14;

    /**
     * Runde 10: bekannte Rabattzeiten als ehrliche Schätzung (Monat, Tag des Höhepunkts, Satz). Kein Shop-Name: „Rabattaktionen Ende
     * November“, Winter- und Sommerschlussverkauf.
     */
    private static final List<Object[]> RABATT = List.of(new Object[]{11, 28, Sprache.t("Ende November (Rabattaktionen)", "end of November (sales events)")},
            new Object[]{1, 5, Sprache.t("Anfang Januar (Winterschlussverkauf)", "early January (winter sales)")},
            new Object[]{7, 15, Sprache.t("Mitte Juli (Sommerschlussverkauf)", "mid July (summer sales)")});

    /** Die nächste Rabattzeit innerhalb von 120 Tagen; leer, wenn keine kommt. */
    static Optional<Object[]> naechsteRabattzeit(LocalDate heute) {
        Object[] best = null;
        LocalDate bestTag = null;
        for (Object[] r : RABATT) {
            LocalDate t = LocalDate.of(heute.getYear(), (int) r[0], (int) r[1]);
            if (t.isBefore(heute)) {
                t = t.plusYears(1);
            }
            if (!t.isAfter(heute.plusDays(120)) && (bestTag == null || t.isBefore(bestTag))) {
                best = new Object[]{t, r[2]};
                bestTag = t;
            }
        }
        return Optional.ofNullable(best);
    }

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
        BigDecimal hoch = zeit.stream().map(Punkt::preis).max(BigDecimal::compareTo).orElseThrow();
        long preisTage = zeit.stream().map(Punkt::datum).distinct().count();
        boolean genug = preisTage >= GENUG_TAGE && ChronoUnit.DAYS.between(zeit.get(0).datum(), zeit.get(zeit.size() - 1).datum()) >= GENUG_SPANNE;
        Optional<Object[]> rabatt = naechsteRabattzeit(heute);
        Optional<LocalDate> zeitpunkt = rabatt.map(x -> (LocalDate) x[0]);
        double schnitt = zeit.stream().mapToDouble(p -> p.preis().doubleValue()).average().orElse(0);
        double a = aktuell.doubleValue();
        boolean amWunsch = wunschpreis != null && aktuell.compareTo(wunschpreis) <= 0;
        // am Tief „gut“, wenn der Preis nicht weiter fällt oder deutlich (10 %) unter dem Schnitt liegt (Angebot); sonst lohnt Warten
        boolean nahAmTief = zeit.size() >= 3 && a <= tief.doubleValue() * 1.02 && a < schnitt && (steigungJeTag(zeit) >= 0 || a <= schnitt * 0.9);
        Optional<LocalDate> ab = Optional.empty();
        String satz;
        if (amWunsch || nahAmTief) {
            double unter = schnitt <= 0 ? 0 : (schnitt - a) * 100 / schnitt;
            satz = amWunsch ? Sprache.t("Am Wunschpreis: jetzt ein guter Moment zum Kaufen.", "At your target price: a good moment to buy.")
                    : Sprache.englisch() ? "A good price now (▼ " + LebenRechnung.zahl(unter, 0) + " % below average)."
                    : "Jetzt ein guter Preis (▼ " + LebenRechnung.zahl(unter, 0) + " % unter dem Schnitt).";
        } else if (zeit.size() < 2) {
            satz = rabatt.map(x -> Sprache.englisch() ? "A good time is about " + x[1] + ". Estimate; the trend appears after a few days."
                            : "Guter Zeitpunkt etwa " + x[1] + ". Schätzung; der Verlauf erscheint nach ein paar Tagen.")
                    .orElse(Sprache.t("Noch zu wenig Preise für eine Prognose. Der Verlauf erscheint nach ein paar Tagen.",
                            "Not enough prices for a forecast yet. The trend appears after a few days."));
        } else {
            double steigung = steigungJeTag(zeit);
            if (wunschpreis != null && steigung < 0) {
                long tage = (long) Math.ceil((a - wunschpreis.doubleValue()) / -steigung);
                if (tage <= 365) {
                    ab = Optional.of(heute.plusDays(tage));
                }
            }
            boolean en = Sprache.englisch();
            satz = ab.map(d -> en ? "Worth it from about " + TAG.format(d) + " (trend ▼ " + LebenRechnung.zahl(-steigung * 7, 2) + " € per week)."
                            : "Lohnt sich etwa ab " + TAG.format(d) + " (Trend ▼ " + LebenRechnung.zahl(-steigung * 7, 2) + " € je Woche).")
                    .orElse(rabatt.isPresent() && wunschpreis == null
                            ? (en ? "A good time is about " + rabatt.get()[1] + " (estimate)." : "Guter Zeitpunkt etwa " + rabatt.get()[1] + " (Schätzung).")
                            : steigung < 0 ? Sprache.t("Der Preis fällt langsam; der Wunschpreis ist in einem Jahr noch nicht erreicht.",
                                    "The price is falling slowly; the target price will not be reached within a year.")
                            : en ? "No falling trend. Lowest price of the last " + TAGE + " days: " + LebenRechnung.euro(tief, false) + "."
                            : "Kein fallender Trend. Tiefstpreis der letzten " + TAGE + " Tage: " + LebenRechnung.euro(tief, false) + ".");
        }
        return Optional.of(new Ergebnis(aktuell, tief, BigDecimal.valueOf(Math.round(schnitt * 100) / 100.0), amWunsch || nahAmTief, ab, satz,
                hoch, genug, amWunsch || nahAmTief ? Optional.empty() : zeitpunkt));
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
