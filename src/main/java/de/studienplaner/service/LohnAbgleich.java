package de.studienplaner.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Lohneingang-Abgleich (rein, ohne JavaFX und Spring): Welche Einnahme auf dem Konto ist der Lohn oder das Gehalt eines Job-Monats?
 * <ul>
 *   <li>Kandidat: Einnahme der Kategorie „Job“ (Standard-Kategorie, dorthin sortiert der Kontoauszug „Gehalt“ und „Lohn“), keine monatlich
 *   wiederholte Buchung (das ist ein Plan, kein Eingang), und sie zählt ({@link FinanzKategorien#zaehlt}: nie Umbuchung oder Sparen).</li>
 *   <li>Fenster: Buchungsdatum im Monat oder bis einschließlich zum 15. des Folgemonats.</li>
 *   <li>Toleranz: ±15 % des erwarteten Betrags, mindestens ±50 €. Das Soll der Arbeit ist brutto, auf dem Konto kommt netto an: 15 % decken
 *   die Rentenversicherung eines Werkstudenten (etwa 9,3 %) und schwankende Stunden; die 50 € fangen kleine Minijob-Beträge ab.</li>
 *   <li>Zuordnung: alle passenden Paare (Job-Monat, Buchung). Paare mit einer Buchung in der ersten Hälfte des eigenen Monats kommen zuletzt
 *   dran (das ist meist der Lohn des Vormonats); sonst der nächste Betrag zuerst (mehrere Jobs), bei gleichem Betrag die Buchung näher am
 *   Monatsende. Jede Buchung und jeder Job-Monat höchstens einmal. Grenze: wer den Lohn Mitte des laufenden Monats bekommt, landet einen
 *   Monat früher.</li>
 *   <li>Runde 13b: Ist eine Buchung einem Job-Profil zugeordnet ({@code jobJeBuchung}), gehört sie nur diesem Job und nur dem Monat des Eingangs
 *   ({@link #monatDesEingangs}); sie zählt ohne Toleranz und vor allen geratenen Paaren.</li>
 * </ul>
 */
public final class LohnAbgleich {

    /** Die Kategorie für Lohn und Gehalt ({@link LebenService#STANDARD_KATEGORIEN}, {@link KontoauszugLeser#REGELN}). */
    public static final String KATEGORIE = "Job";
    static final BigDecimal TOLERANZ_ANTEIL = new BigDecimal("0.15");
    static final BigDecimal TOLERANZ_MIN = new BigDecimal("50");
    /** Bis zu diesem Tag des Folgemonats zählt ein Eingang noch zum Monat. */
    static final int FOLGEMONAT_BIS = 15;

    /** Was ein Job in einem Monat bringen soll. */
    public record Erwartung(Long jobId, YearMonth monat, BigDecimal soll) { }

    /** Eine zugeordnete Buchung; Abweichung = Ist minus Soll (+ = mehr bekommen). */
    public record Treffer(Erwartung erwartung, LebenRechnung.Buchung buchung) {
        public BigDecimal abweichung() {
            return buchung.betrag().subtract(erwartung.soll()).setScale(2, RoundingMode.HALF_UP);
        }
    }

    /** Für die Anzeige der Arbeit: der Eingang eines Job-Monats; {@code markierbar} = Gehalt, das noch nicht Erhalten ist. */
    public record Eingang(Long jobId, String jobName, YearMonth monat, LocalDate datum, BigDecimal betrag, BigDecimal abweichung,
                          boolean markierbar) { }

    private LohnAbgleich() {
    }

    public static boolean kandidat(LebenRechnung.Buchung b) {
        return b.einnahme() && !b.monatlich() && b.rubrik() != null && KATEGORIE.equalsIgnoreCase(b.rubrik().strip()) && FinanzKategorien.zaehlt(b);
    }

    public static boolean imFenster(LocalDate tag, YearMonth monat) {
        return !tag.isBefore(monat.atDay(1)) && !tag.isAfter(monat.plusMonths(1).atDay(FOLGEMONAT_BIS));
    }

    public static BigDecimal toleranz(BigDecimal soll) {
        return soll.abs().multiply(TOLERANZ_ANTEIL).max(TOLERANZ_MIN);
    }

    /** Runde 13b: Zu welchem Job-Monat gehört ein Eingang? Bis zum 15. zum Vormonat, danach zum eigenen Monat. */
    public static YearMonth monatDesEingangs(LocalDate datum) {
        YearMonth m = YearMonth.from(datum);
        return datum.getDayOfMonth() <= FOLGEMONAT_BIS ? m.minusMonths(1) : m;
    }

    public static List<Treffer> zuordnen(List<Erwartung> erwartungen, List<LebenRechnung.Buchung> buchungen) {
        return zuordnen(erwartungen, buchungen, Map.of());
    }

    /** @param jobJeBuchung Runde 13b: Buchungsnummer → zugeordnetes Job-Profil (fehlt = geraten wie bisher) */
    public static List<Treffer> zuordnen(List<Erwartung> erwartungen, List<LebenRechnung.Buchung> buchungen, Map<Long, Long> jobJeBuchung) {
        List<Treffer> paare = new ArrayList<>();
        for (Erwartung e : erwartungen) {
            for (LebenRechnung.Buchung b : buchungen) {
                Long job = b.id() == null ? null : jobJeBuchung.get(b.id());
                boolean passt = job != null ? job.equals(e.jobId()) && e.monat().equals(monatDesEingangs(b.datum()))
                        : imFenster(b.datum(), e.monat()) && b.betrag().subtract(e.soll()).abs().compareTo(toleranz(e.soll())) <= 0;
                if (kandidat(b) && passt) {
                    paare.add(new Treffer(e, b));
                }
            }
        }
        paare.sort(Comparator.comparing((Treffer t) -> t.buchung().id() == null || !jobJeBuchung.containsKey(t.buchung().id()))
                .thenComparing(t -> fruehImMonat(t))
                .thenComparing(t -> t.abweichung().abs())
                .thenComparingLong(t -> Math.abs(ChronoUnit.DAYS.between(t.erwartung().monat().atEndOfMonth(), t.buchung().datum())))
                .thenComparing(t -> t.erwartung().monat())
                .thenComparing(t -> t.buchung().id(), Comparator.nullsLast(Comparator.naturalOrder())));
        Set<Erwartung> vergeben = new HashSet<>();
        Set<LebenRechnung.Buchung> benutzt = new HashSet<>();
        List<Treffer> treffer = new ArrayList<>();
        for (Treffer t : paare) {
            if (!vergeben.contains(t.erwartung()) && !benutzt.contains(t.buchung())) {
                vergeben.add(t.erwartung());
                benutzt.add(t.buchung());
                treffer.add(t);
            }
        }
        return treffer;
    }

    /** Eine Buchung in der ersten Monatshälfte ist eher der Lohn des Vormonats: solche Paare kommen nach allen anderen dran. */
    private static boolean fruehImMonat(Treffer t) {
        return YearMonth.from(t.buchung().datum()).equals(t.erwartung().monat()) && t.buchung().datum().getDayOfMonth() <= FOLGEMONAT_BIS;
    }

    public static Optional<Treffer> fuer(List<Treffer> treffer, Long jobId, YearMonth monat) {
        return treffer.stream().filter(t -> t.erwartung().jobId().equals(jobId) && t.erwartung().monat().equals(monat)).findFirst();
    }

}
