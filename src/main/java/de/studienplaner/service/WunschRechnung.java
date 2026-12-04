package de.studienplaner.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/**
 * Runde 9 (6W): Wie viel man je Monat zur Seite legen sollte, um einen Wunsch zu kaufen (rein, ohne JavaFX und Spring). Grundlage ist,
 * was je Monat frei ist: übrig nach allen Ausgaben ({@link FinanzMuster#schnitt}; Umbuchung und Sparen zählen nicht) minus die Raten der
 * Sparpläne. Artikel mit Kaufdatum bekommen eine feste Rate (Rest ÷ Monate bis dahin); Artikel ohne Datum teilen sich, was danach frei
 * bleibt, in der Reihenfolge der Liste nacheinander.
 */
public final class WunschRechnung {

    private static final DateTimeFormatter TAG = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final String SCHON_ZUSAMMEN = Sprache.t("Schon zusammen: du kannst es kaufen.", "Already saved up: you can buy it.");

    /** Ein Wunsch: Preis, schon gespart, Kaufdatum (null = so bald wie möglich). */
    public record Artikel(Long id, String name, BigDecimal preis, BigDecimal gespart, LocalDate kaufdatum) { }

    /** Was die App zu einem Artikel sagt; {@code passt} = die Rate geht sich mit dem Freien aus. */
    public record Plan(Long id, BigDecimal rest, BigDecimal jeMonat, LocalDate datum, boolean passt, String satz) { }

    private WunschRechnung() {
    }

    public static List<Plan> planen(List<Artikel> artikel, BigDecimal freiJeMonat, LocalDate heute) {
        BigDecimal frei = freiJeMonat == null ? BigDecimal.ZERO : freiJeMonat.max(BigDecimal.ZERO);
        BigDecimal festeRaten = BigDecimal.ZERO;
        List<Plan> plaene = new ArrayList<>();
        // 1. Artikel mit Datum: feste Rate
        for (Artikel a : artikel) {
            if (a.kaufdatum() == null) {
                continue;
            }
            BigDecimal rest = rest(a);
            long monate = Math.max(1, (long) Math.ceil(ChronoUnit.DAYS.between(heute, a.kaufdatum()) / 30.44));
            BigDecimal rate = rest.divide(BigDecimal.valueOf(monate), 2, RoundingMode.UP);
            festeRaten = festeRaten.add(rate);
            boolean passt = festeRaten.compareTo(frei) <= 0;
            boolean en = Sprache.englisch();
            String satz = rest.signum() == 0 ? SCHON_ZUSAMMEN
                    : passt ? (en ? "Put aside " + euro(rate) + " every month, then you can buy it on " + TAG.format(a.kaufdatum()) + "."
                            : "Leg jeden Monat " + euro(rate) + " zur Seite, dann kannst du es am " + TAG.format(a.kaufdatum()) + " kaufen.")
                    : (en ? euro(rate) + " per month needed, " + euro(festeRaten.subtract(frei)) + " more than is free."
                            : euro(rate) + " im Monat nötig, " + euro(festeRaten.subtract(frei)) + " mehr als frei.");
            plaene.add(new Plan(a.id(), rest, rate, a.kaufdatum(), passt, satz));
        }
        // 2. Artikel ohne Datum: nacheinander aus dem, was danach frei ist
        BigDecimal rest = frei.subtract(festeRaten);
        BigDecimal kumuliert = BigDecimal.ZERO;
        for (Artikel a : artikel) {
            if (a.kaufdatum() != null) {
                continue;
            }
            BigDecimal r = rest(a);
            kumuliert = kumuliert.add(r);
            if (r.signum() == 0) {
                plaene.add(new Plan(a.id(), r, BigDecimal.ZERO, heute, true, SCHON_ZUSAMMEN));
            } else if (rest.signum() <= 0) {
                plaene.add(new Plan(a.id(), r, BigDecimal.ZERO, null, false,
                        Sprache.t("Gerade ist nichts frei. Leg ein Kaufdatum fest oder spar woanders.",
                                "Nothing is free right now. Set a purchase date or save elsewhere.")));
            } else {
                long monate = kumuliert.divide(rest, 0, RoundingMode.UP).longValue();
                LocalDate datum = heute.plusMonths(monate);
                plaene.add(new Plan(a.id(), r, rest.min(r), datum, true, Sprache.englisch()
                        ? "With what is free (" + euro(rest) + " per month), around "
                                + datum.format(DateTimeFormatter.ofPattern("MMMM yyyy", Sprache.locale())) + "."
                        : "Mit dem, was frei ist (" + euro(rest) + " im Monat), etwa im "
                                + datum.format(DateTimeFormatter.ofPattern("MMMM yyyy", Sprache.locale())) + "."));
            }
        }
        // in der Reihenfolge der Liste zurück
        List<Plan> sortiert = new ArrayList<>();
        for (Artikel a : artikel) {
            plaene.stream().filter(p -> p.id().equals(a.id())).findFirst().ifPresent(sortiert::add);
        }
        return sortiert;
    }

    private static BigDecimal rest(Artikel a) {
        BigDecimal gespart = a.gespart() == null ? BigDecimal.ZERO : a.gespart();
        return a.preis().subtract(gespart).max(BigDecimal.ZERO);
    }

    private static String euro(BigDecimal b) {
        return LebenRechnung.euro(b, false);
    }
}
