package de.studienplaner.service;

import de.studienplaner.service.Stundenkonto.Monat;

import java.time.YearMonth;
import java.util.Comparator;
import java.util.List;

/**
 * Reine Logik (ohne JavaFX) für das Mini-Balkendiagramm des Stundenkontos: Differenz pro Monat für die letzten
 * {@value #ABGESCHLOSSENE} abgeschlossenen Monate plus den laufenden Monat (Prognose). Die Skalierung ist für alle Balken gleich:
 * Die Fläche teilt sich im Verhältnis des größten Pluswerts zum größten Minuswert, die Nulllinie liegt an der Grenze.
 */
public final class KontoBalken {

    /** Wie viele abgeschlossene Monate das Diagramm zeigt. */
    public static final int ABGESCHLOSSENE = 6;

    private static final String[] KUERZEL = Sprache.englisch()
            ? new String[] {"Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"}
            : new String[] {"Jan", "Feb", "Mär", "Apr", "Mai", "Jun", "Jul", "Aug", "Sep", "Okt", "Nov", "Dez"};

    /**
     * Ein Balken.
     *
     * @param minuten die Differenz des Monats (Angerechnet minus Vereinbart)
     * @param laeuft  der laufende Monat (Prognose: heller, gestrichelter Rand)
     */
    public record Balken(YearMonth monat, int minuten, boolean laeuft) {

        /** "Okt" */
        public String kuerzel() {
            return KontoBalken.kuerzel(monat);
        }

        /** Tooltip: "Oktober 2026: −54,17 h" bzw. mit Zusatz "(Prognose)" im laufenden Monat. */
        public String tooltip() {
            return ArbeitRechnung.monatText(monat) + ": " + Stundenkonto.vorzeichenText(minuten) + (laeuft ? Sprache.t(" (Prognose)", " (forecast)") : "");
        }
    }

    /** Die Balken (ältester zuerst) und die größten Ausschläge nach oben und unten (jeweils in Minuten, nie negativ). */
    public record Daten(List<Balken> balken, int maxPlusMinuten, int maxMinusMinuten) {

        /** Anteil der Fläche über der Nulllinie (0 bis 1); ohne Ausschlag die Mitte. */
        public double nullLinie() {
            int summe = maxPlusMinuten + maxMinusMinuten;
            return summe == 0 ? 0.5 : (double) maxPlusMinuten / summe;
        }

        /** Höhe eines Balkens als Anteil der ganzen Fläche (0 bis 1); das Vorzeichen bestimmt die Richtung. */
        public double hoehe(Balken balken) {
            int summe = maxPlusMinuten + maxMinusMinuten;
            return summe == 0 ? 0 : (double) Math.abs(balken.minuten()) / summe;
        }
    }

    private KontoBalken() {
    }

    /** Der Monatsname mit drei Buchstaben ("Jul", "Okt"). */
    public static String kuerzel(YearMonth monat) {
        return KUERZEL[monat.getMonthValue() - 1];
    }

    /** Baut die Daten aus den Monaten des Stundenkontos (in beliebiger Reihenfolge). */
    public static Daten berechnen(List<Monat> monate) {
        List<Monat> sortiert = monate.stream().sorted(Comparator.comparing(Monat::monat)).toList();
        List<Monat> abgeschlossen = sortiert.stream().filter(m -> !m.laufend()).toList();
        List<Monat> letzte = abgeschlossen.subList(Math.max(0, abgeschlossen.size() - ABGESCHLOSSENE), abgeschlossen.size());
        List<Balken> balken = new java.util.ArrayList<>(letzte.stream()
                .map(m -> new Balken(m.monat(), m.differenzMinuten(), false)).toList());
        sortiert.stream().filter(Monat::laufend).findFirst()
                .ifPresent(m -> balken.add(new Balken(m.monat(), m.differenzMinuten(), true)));
        int plus = balken.stream().mapToInt(b -> Math.max(0, b.minuten())).max().orElse(0);
        int minus = balken.stream().mapToInt(b -> Math.max(0, -b.minuten())).max().orElse(0);
        return new Daten(List.copyOf(balken), plus, minus);
    }
}
