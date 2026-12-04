package de.studienplaner.service;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * Kraft-Training nach Abschnitten (rein, ohne JavaFX und Spring; „heute“ als Parameter): je Woche oder Monat die Last (Gewicht × Wdh. × Sätze),
 * die Sätze und die Trainingstage, auch leere Abschnitte. Der Vergleich stellt den aktuellen Abschnitt (läuft noch) dem davor gegenüber.
 */
public final class TrainingZeitraum {

    public enum Einheit {
        WOCHE(Sprache.t("Wochen", "Weeks"), Sprache.t("diese Woche", "this week"), Sprache.t("zu letzter Woche", "vs. last week")),
        MONAT(Sprache.t("Monate", "Months"), Sprache.t("diesen Monat", "this month"), Sprache.t("zum letzten Monat", "vs. last month"));

        private final String mehrzahl;
        private final String jetzt;
        private final String vorher;

        Einheit(String mehrzahl, String jetzt, String vorher) {
            this.mehrzahl = mehrzahl;
            this.jetzt = jetzt;
            this.vorher = vorher;
        }

        public String mehrzahl() {
            return mehrzahl;
        }

        public String jetzt() {
            return jetzt;
        }

        public String vorher() {
            return vorher;
        }
    }

    /** Ein Abschnitt: erster und letzter Tag, Beschriftung (zwei Zeilen), Last in kg, Sätze, Trainingstage. */
    public record Abschnitt(LocalDate von, LocalDate bis, String text, double kg, int saetze, int tage) { }

    /** Veränderung eines Werts zum Abschnitt davor: Prozent (null, wenn es davor nichts gab) und ob es mehr geworden ist. */
    public record Veraenderung(double jetzt, double vorher, Integer prozent) {
        public String text() {
            if (prozent == null) {
                return jetzt > 0 ? Sprache.t("neu", "new") : "–";
            }
            return prozent > 0 ? "▲ +" + prozent + " %" : prozent < 0 ? "▼ −" + -prozent + " %" : Sprache.t("● gleich", "● same");
        }
    }

    private static final DateTimeFormatter MONAT = DateTimeFormatter.ofPattern("MMM", Sprache.locale());

    private TrainingZeitraum() {
    }

    /** Die letzten {@code anzahl} Abschnitte bis heute, der älteste zuerst; der letzte enthält heute. */
    public static List<Abschnitt> abschnitte(List<LebenRechnung.Satz> saetze, LocalDate heute, Einheit einheit, int anzahl) {
        List<Abschnitt> liste = new ArrayList<>();
        for (int i = anzahl - 1; i >= 0; i--) {
            LocalDate von;
            LocalDate bis;
            String text;
            if (einheit == Einheit.WOCHE) {
                von = KalenderNavigation.wochenStart(heute).minusWeeks(i);
                bis = von.plusDays(6);
                text = LebenRechnung.wochenText(von);
            } else {
                YearMonth m = YearMonth.from(heute).minusMonths(i);
                von = m.atDay(1);
                bis = m.atEndOfMonth();
                text = MONAT.format(m).replace(".", "") + "\n" + m.getYear();
            }
            double kg = 0;
            int anzahlSaetze = 0;
            Set<LocalDate> tage = new HashSet<>();
            for (LebenRechnung.Satz s : saetze) {
                if (!s.datum().isBefore(von) && !s.datum().isAfter(bis)) {
                    kg += s.kg() * s.wiederholungen() * s.saetze();
                    anzahlSaetze += s.saetze();
                    tage.add(s.datum());
                }
            }
            liste.add(new Abschnitt(von, bis, text, LebenRechnung.runden(kg, 0), anzahlSaetze, tage.size()));
        }
        return liste;
    }

    /** Veränderung vom vorletzten zum letzten Abschnitt; leer bei weniger als zwei Abschnitten. */
    public static Optional<Veraenderung[]> vergleich(List<Abschnitt> abschnitte) {
        if (abschnitte.size() < 2) {
            return Optional.empty();
        }
        Abschnitt jetzt = abschnitte.get(abschnitte.size() - 1);
        Abschnitt vorher = abschnitte.get(abschnitte.size() - 2);
        return Optional.of(new Veraenderung[] {veraenderung(jetzt.kg(), vorher.kg()), veraenderung(jetzt.saetze(), vorher.saetze()),
                veraenderung(jetzt.tage(), vorher.tage())});
    }

    /**
     * Runde 6: wie viel stärker (Prozent) du in einem Abschnitt bist als im Abschnitt davor. Je Übung, die in beiden Abschnitten vorkommt, zählt
     * der beste Satz (geschätztes Maximum nach Epley aus Gewicht und Wiederholungen); das Ergebnis ist das Mittel dieser Veränderungen.
     * @param prozent    Mittel über die Übungen, auf eine Stelle gerundet; null, wenn keine Übung in beiden Abschnitten vorkommt
     * @param jeUebung   Veränderung je Übung in Prozent (gerundet), alphabetisch
     */
    public record Verbesserung(Double prozent, java.util.Map<String, Integer> jeUebung) { }

    public static Verbesserung verbesserung(List<LebenRechnung.Satz> saetze, Abschnitt jetzt, Abschnitt vorher) {
        java.util.Map<String, Double> bestJetzt = bestJeUebung(saetze, jetzt);
        java.util.Map<String, Double> bestVorher = bestJeUebung(saetze, vorher);
        java.util.Map<String, Integer> je = new java.util.TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        double summe = 0;
        for (java.util.Map.Entry<String, Double> e : bestJetzt.entrySet()) {
            Double alt = bestVorher.get(e.getKey());
            if (alt != null && alt > 0) {
                double p = (e.getValue() - alt) * 100 / alt;
                summe += p;
                je.put(e.getKey(), (int) Math.round(p));
            }
        }
        return new Verbesserung(je.isEmpty() ? null : LebenRechnung.runden(summe / je.size(), 1), je);
    }

    private static java.util.Map<String, Double> bestJeUebung(List<LebenRechnung.Satz> saetze, Abschnitt a) {
        java.util.Map<String, Double> best = new java.util.HashMap<>();
        for (LebenRechnung.Satz s : saetze) {
            if (!s.datum().isBefore(a.von()) && !s.datum().isAfter(a.bis()) && s.kg() > 0) {
                best.merge(s.uebung(), LebenRechnung.epley(s.kg(), s.wiederholungen()), Math::max);
            }
        }
        return best;
    }

    /** Runde 6: Dauer je Einheit im Abschnitt in Minuten (Mittel über die Tage mit angegebener Dauer); leer, wenn keine angegeben ist. */
    public static Optional<Integer> dauerJeEinheit(List<LebenRechnung.Satz> saetze, Abschnitt a) {
        java.util.Map<LocalDate, Integer> jeTag = new java.util.HashMap<>();
        for (LebenRechnung.Satz s : saetze) {
            if (s.dauerMin() != null && !s.datum().isBefore(a.von()) && !s.datum().isAfter(a.bis())) {
                jeTag.merge(s.datum(), s.dauerMin(), Math::max);
            }
        }
        return jeTag.values().stream().mapToInt(Integer::intValue).average().stream().mapToObj(m -> (int) Math.round(m)).findFirst();
    }

    static Veraenderung veraenderung(double jetzt, double vorher) {
        return new Veraenderung(jetzt, vorher, vorher <= 0 ? null : (int) Math.round((jetzt - vorher) * 100 / vorher));
    }
}
