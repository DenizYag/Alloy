package de.studienplaner.service;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Läufe vergleichen (rein, ohne JavaFX und Spring). Damit Läufe verschiedener Länge vergleichbar sind, wird jeder Lauf mit der Riegel-Formel auf
 * 5 km umgerechnet: Zeit × (5 ÷ Strecke) hoch 1,06 (ein längerer Lauf ist je Kilometer etwas langsamer; der Exponent gleicht das aus). Daraus:
 * <ul>
 *   <li>Vergleich eines Laufs mit dem letzten ähnlich langen (Strecke höchstens 20 % anders): Tempo-Unterschied in Sekunden je Kilometer;</li>
 *   <li>Bestleistung: die bisher beste 5-km-Vergleichszeit;</li>
 *   <li>Entwicklung: Mittel der 5-km-Vergleichszeit der letzten 4 Wochen gegen die 4 Wochen davor, dazu die Steigung der Ausgleichsgeraden über
 *       8 Wochen (Sekunden je Woche; negativ = schneller);</li>
 *   <li>Bestes Tempo je Streckenklasse und Kilometer je Woche.</li>
 * </ul>
 * Keine Trainingsempfehlungen.
 */
public final class LaufRechnung {

    public record Lauf(LocalDate datum, double km, int sekunden) { }

    public static final double RIEGEL = 1.06;
    public static final double VERGLEICH_KM = 5;
    public static final double KM_MIN = 0.2;
    public static final double KM_MAX = 300;
    /** Schneller als 2:00 Minuten je Kilometer läuft niemand eine ganze Strecke. */
    public static final int TEMPO_MIN = 120;
    /** Ein ähnlich langer Lauf: Strecke höchstens so viel anders (Anteil). */
    public static final double AEHNLICH = 0.20;
    public static final int FENSTER_TAGE = 28;
    /** Ab dieser Veränderung (Anteil der Vergleichszeit) zählt es als schneller oder langsamer, darunter als gleich. */
    public static final double SCHWELLE = 0.01;

    public enum Klasse {
        KURZ(Sprache.t("bis 3 km", "up to 3 km")), MITTEL(Sprache.t("3 bis 7 km", "3 to 7 km")), LANG(Sprache.t("7 bis 15 km", "7 to 15 km")),
        SEHR_LANG(Sprache.t("über 15 km", "over 15 km"));

        private final String text;

        Klasse(String text) {
            this.text = text;
        }

        public String text() {
            return text;
        }

        public static Klasse von(double km) {
            return km <= 3 ? KURZ : km <= 7 ? MITTEL : km <= 15 ? LANG : SEHR_LANG;
        }
    }

    public enum Richtung { SCHNELLER, GLEICH, LANGSAMER, UNKLAR }

    /**
     * @param mit              der letzte ähnlich lange Lauf davor (null = keiner)
     * @param tempoUnterschied Sekunden je Kilometer gegenüber diesem Lauf (negativ = schneller); 0 ohne Vergleichslauf
     * @param bestleistung     die beste 5-km-Vergleichszeit bis zu diesem Lauf (nur mit mindestens einem Lauf davor)
     */
    public record Vergleich(LocalDate mit, int tempoUnterschied, boolean bestleistung) { }

    /**
     * @param mittelJetzt  Mittel der 5-km-Vergleichszeit der letzten 4 Wochen (Sekunden; null ohne Lauf)
     * @param mittelVorher dasselbe für die 4 Wochen davor
     * @param sekJeWoche   Steigung der Ausgleichsgeraden der Vergleichszeit über 8 Wochen (null bei weniger als 3 Läufen)
     */
    public record Entwicklung(Integer mittelJetzt, Integer mittelVorher, Double sekJeWoche, double kmJetzt, double kmVorher, int laeufeJetzt,
                              int laeufeVorher, Richtung richtung) { }

    private LaufRechnung() {
    }

    // ---------- ein Lauf

    /** Sekunden je Kilometer (gerundet). */
    public static int tempo(Lauf l) {
        return (int) Math.round(l.sekunden() / l.km());
    }

    /** Die Zeit, die dieser Lauf auf 5 km entspricht (Riegel), in Sekunden. */
    public static int aufFuenfKm(Lauf l) {
        return (int) Math.round(l.sekunden() * Math.pow(VERGLEICH_KM / l.km(), RIEGEL));
    }

    /** Unmögliche Werte (werden nicht gespeichert); leer = in Ordnung. */
    public static Optional<String> fehler(double km, int sekunden) {
        if (km < KM_MIN || km > KM_MAX) {
            return Optional.of(Sprache.t("Die Strecke liegt zwischen 0,2 und 300 km.", "The distance is between 0.2 and 300 km."));
        }
        if (sekunden <= 0) {
            return Optional.of(Sprache.t("Gib die Zeit an.", "Enter the time."));
        }
        if (sekunden / km < TEMPO_MIN) {
            return Optional.of(Sprache.t("Schneller als 2:00 Minuten je Kilometer ist nicht möglich. Prüfe Strecke und Zeit.",
                    "Faster than 2:00 minutes per kilometer is not possible. Check distance and time."));
        }
        return Optional.empty();
    }

    /** Ungewöhnlich: Das Tempo weicht mehr als 25 % vom Mittel der letzten fünf Läufe davor ab (Hinweis vor dem Speichern). */
    public static Optional<String> hinweis(List<Lauf> liste, Lauf lauf) {
        List<Lauf> davor = liste.stream().filter(l -> l.datum().isBefore(lauf.datum())).sorted(Comparator.comparing(Lauf::datum).reversed()).limit(5)
                .toList();
        if (davor.size() < 2) {
            return Optional.empty();
        }
        double mittel = davor.stream().mapToInt(LaufRechnung::tempo).average().orElse(0);
        return Math.abs(tempo(lauf) - mittel) > mittel * 0.25
                ? Optional.of(Sprache.t("Das Tempo weicht stark von deinen letzten Läufen ab (" + tempoText((int) Math.round(mittel)) + "). Stimmen Strecke und Zeit?",
                "The pace differs a lot from your last runs (" + tempoText((int) Math.round(mittel)) + "). Are distance and time correct?"))
                : Optional.empty();
    }

    // ---------- Vergleich und Entwicklung

    /** Vergleich mit dem letzten ähnlich langen Lauf davor und mit der bisherigen Bestleistung. */
    public static Vergleich vergleich(List<Lauf> liste, Lauf lauf) {
        List<Lauf> davor = liste.stream().filter(l -> l.datum().isBefore(lauf.datum())).toList();
        Optional<Lauf> aehnlich = davor.stream().filter(l -> Math.abs(l.km() - lauf.km()) <= lauf.km() * AEHNLICH)
                .max(Comparator.comparing(Lauf::datum));
        boolean best = !davor.isEmpty() && davor.stream().mapToInt(LaufRechnung::aufFuenfKm).min().orElse(Integer.MAX_VALUE) > aufFuenfKm(lauf);
        return new Vergleich(aehnlich.map(Lauf::datum).orElse(null), aehnlich.map(l -> tempo(lauf) - tempo(l)).orElse(0), best);
    }

    /** Die letzten 4 Wochen gegen die 4 Wochen davor, dazu die Steigung über 8 Wochen. */
    public static Entwicklung entwicklung(List<Lauf> liste, LocalDate heute) {
        LocalDate grenze = heute.minusDays(FENSTER_TAGE);
        LocalDate anfang = heute.minusDays(2L * FENSTER_TAGE);
        List<Lauf> jetzt = liste.stream().filter(l -> l.datum().isAfter(grenze) && !l.datum().isAfter(heute)).toList();
        List<Lauf> vorher = liste.stream().filter(l -> l.datum().isAfter(anfang) && !l.datum().isAfter(grenze)).toList();
        Integer mJetzt = mittel(jetzt);
        Integer mVorher = mittel(vorher);
        Richtung richtung = Richtung.UNKLAR;
        if (mJetzt != null && mVorher != null) {
            double anteil = (mJetzt - mVorher) / (double) mVorher;
            richtung = anteil <= -SCHWELLE ? Richtung.SCHNELLER : anteil >= SCHWELLE ? Richtung.LANGSAMER : Richtung.GLEICH;
        }
        List<Lauf> beide = liste.stream().filter(l -> l.datum().isAfter(anfang) && !l.datum().isAfter(heute)).toList();
        return new Entwicklung(mJetzt, mVorher, steigungJeWoche(beide), km(jetzt), km(vorher), jetzt.size(), vorher.size(), richtung);
    }

    private static Integer mittel(List<Lauf> liste) {
        return liste.isEmpty() ? null : (int) Math.round(liste.stream().mapToInt(LaufRechnung::aufFuenfKm).average().orElse(0));
    }

    private static double km(List<Lauf> liste) {
        return LebenRechnung.runden(liste.stream().mapToDouble(Lauf::km).sum(), 1);
    }

    /** Unter so vielen Tagen zwischen erstem und letztem Lauf gibt es keinen Trend je Woche (drei Tage hintereinander sagen nichts über Wochen). */
    public static final int TREND_MIN_TAGE = 14;

    /**
     * Steigung der Ausgleichsgeraden (kleinste Quadrate) der 5-km-Vergleichszeit über die Tage, mal 7; null bei weniger als 3 Läufen oder
     * wenn sie weniger als {@value #TREND_MIN_TAGE} Tage auseinander liegen.
     */
    static Double steigungJeWoche(List<Lauf> liste) {
        if (liste.size() < 3) {
            return null;
        }
        LocalDate erster = liste.stream().map(Lauf::datum).min(Comparator.naturalOrder()).orElseThrow();
        LocalDate letzter = liste.stream().map(Lauf::datum).max(Comparator.naturalOrder()).orElseThrow();
        if (ChronoUnit.DAYS.between(erster, letzter) < TREND_MIN_TAGE) {
            return null;
        }
        double[] x = liste.stream().mapToDouble(l -> ChronoUnit.DAYS.between(erster, l.datum())).toArray();
        double[] y = liste.stream().mapToDouble(LaufRechnung::aufFuenfKm).toArray();
        double mx = java.util.Arrays.stream(x).average().orElse(0);
        double my = java.util.Arrays.stream(y).average().orElse(0);
        double oben = 0;
        double unten = 0;
        for (int i = 0; i < x.length; i++) {
            oben += (x[i] - mx) * (y[i] - my);
            unten += (x[i] - mx) * (x[i] - mx);
        }
        return unten == 0 ? null : LebenRechnung.runden(oben / unten * 7, 1);
    }

    /** Der Lauf mit dem besten Tempo je Streckenklasse. */
    public static Map<Klasse, Lauf> bestesTempo(List<Lauf> liste) {
        Map<Klasse, Lauf> beste = new EnumMap<>(Klasse.class);
        for (Lauf l : liste) {
            beste.merge(Klasse.von(l.km()), l, (a, b) -> tempo(b) < tempo(a) ? b : a);
        }
        return beste;
    }

    /** Kilometer je Woche (Montag der Woche), die letzten {@code wochen} Wochen bis {@code heute}, auch leere Wochen. */
    public static Map<LocalDate, Double> kmJeWoche(List<Lauf> liste, LocalDate heute, int wochen) {
        Map<LocalDate, Double> karte = new LinkedHashMap<>();
        LocalDate montag = KalenderNavigation.wochenStart(heute);
        for (int i = wochen - 1; i >= 0; i--) {
            LocalDate m = montag.minusWeeks(i);
            karte.put(m, km(liste.stream().filter(l -> !l.datum().isBefore(m) && l.datum().isBefore(m.plusWeeks(1))).toList()));
        }
        return karte;
    }

    // ---------- Texte (Zahlen als Methoden)

    /** "5:30 min/km" */
    public static String tempoText(int sekJeKm) {
        return sekJeKm / 60 + ":" + String.format("%02d", sekJeKm % 60) + " min/km";
    }

    /** "27:30" bzw. "1:02:05" */
    public static String zeitText(int sekunden) {
        int h = sekunden / 3600;
        int m = (sekunden % 3600) / 60;
        int s = sekunden % 60;
        return h > 0 ? String.format("%d:%02d:%02d", h, m, s) : String.format("%d:%02d", m, s);
    }

    /** Liest "27:30", "1:02:05" oder "45" (Minuten); leer bei unlesbarem Text. */
    public static Optional<Integer> zeitLesen(String text) {
        if (text == null || text.isBlank()) {
            return Optional.empty();
        }
        String[] t = text.strip().split(":");
        try {
            int sek;
            if (t.length == 1) {
                sek = Integer.parseInt(t[0]) * 60;
            } else if (t.length == 2) {
                sek = Integer.parseInt(t[0]) * 60 + Integer.parseInt(t[1]);
            } else if (t.length == 3) {
                sek = Integer.parseInt(t[0]) * 3600 + Integer.parseInt(t[1]) * 60 + Integer.parseInt(t[2]);
            } else {
                return Optional.empty();
            }
            boolean teileGueltig = t.length == 1 || (Integer.parseInt(t[t.length - 1]) < 60 && (t.length < 3 || Integer.parseInt(t[1]) < 60));
            return sek > 0 && teileGueltig ? Optional.of(sek) : Optional.empty();
        } catch (NumberFormatException keineZahl) {
            return Optional.empty();
        }
    }

    /** Der Satz zum Vergleich eines Laufs: "▲ 12 s/km schneller als am 02.11." (nie nur Farbe: ▲ besser, ▼ langsamer, ● gleich). */
    public static String vergleichText(Vergleich v) {
        String bestText = Sprache.t("Bestleistung", "Personal best");
        String best = v.bestleistung() ? " · " + bestText : "";
        if (v.mit() == null) {
            return (v.bestleistung() ? bestText : "–");
        }
        String tag = String.format("%02d.%02d.", v.mit().getDayOfMonth(), v.mit().getMonthValue());
        if (v.tempoUnterschied() < 0) {
            return "▲ " + -v.tempoUnterschied() + Sprache.t(" s/km schneller als am ", " s/km faster than on ") + tag + best;
        }
        if (v.tempoUnterschied() > 0) {
            return "▼ " + v.tempoUnterschied() + Sprache.t(" s/km langsamer als am ", " s/km slower than on ") + tag + best;
        }
        return Sprache.t("● gleich wie am ", "● same as on ") + tag + best;
    }

    /** Kurz für die Tabelle: „★ Bestzeit“, „▲ 9 s/km“, „▼ 12 s/km“, „● gleich“ oder leer (der ganze Satz steht im Tooltip). */
    public static String kurzVergleich(Vergleich v) {
        if (v.bestleistung()) {
            return Sprache.t("★ Bestzeit", "★ Best time");
        }
        if (v.mit() == null) {
            return "";
        }
        return v.tempoUnterschied() < 0 ? "▲ " + -v.tempoUnterschied() + " s/km" : v.tempoUnterschied() > 0 ? "▼ " + v.tempoUnterschied() + " s/km"
                : Sprache.t("● gleich", "● same");
    }

    /**
     * Kurz für die Tabelle mit allen Läufen: ★ nur am Lauf, der heute die Bestzeit seiner Streckenlänge hält (nicht an jedem, der es einmal
     * war), sonst der Pfeil zum letzten ähnlich langen Lauf.
     */
    public static String kurzVergleich(List<Lauf> alle, Lauf lauf) {
        if (lauf.equals(bestesTempo(alle).get(Klasse.von(lauf.km())))) {
            return Sprache.t("★ Bestzeit", "★ Best time");
        }
        Vergleich v = vergleich(alle, lauf);
        return kurzVergleich(new Vergleich(v.mit(), v.tempoUnterschied(), false));
    }

    /** Was „ähnlich“ heißt, in einfachen Worten (Spaltenkopf „Vergleich“): die Strecke, nicht die Zeit. */
    public static String aehnlichText() {
        int prozent = (int) Math.round(AEHNLICH * 100);
        return Sprache.t("Verglichen wird mit deinem letzten Lauf mit ähnlicher Strecke: höchstens " + prozent + " % kürzer oder länger (bei 5 km also "
                + LebenRechnung.zahl(5 * (1 - AEHNLICH), 0) + " bis " + LebenRechnung.zahl(5 * (1 + AEHNLICH), 0) + " km). Die Zeit spielt dafür keine Rolle.",
                "Compared with your last run of a similar distance: at most " + prozent + " % shorter or longer (for 5 km that is "
                + LebenRechnung.zahl(5 * (1 - AEHNLICH), 0) + " to " + LebenRechnung.zahl(5 * (1 + AEHNLICH), 0) + " km). The time does not matter.");
    }

    /** Kurz für „Auf einen Blick“: „Schneller: 0:30 min weniger auf 5 km (4 Wochen).“ */
    public static String entwicklungKurz(Entwicklung e) {
        return switch (e.richtung()) {
            case SCHNELLER -> Sprache.t("Schneller: " + zeitText(e.mittelVorher() - e.mittelJetzt()) + " min weniger auf 5 km (4 Wochen).",
                    "Faster: " + zeitText(e.mittelVorher() - e.mittelJetzt()) + " min less over 5 km (4 weeks).");
            case LANGSAMER -> Sprache.t("Langsamer: " + zeitText(e.mittelJetzt() - e.mittelVorher()) + " min mehr auf 5 km (4 Wochen).",
                    "Slower: " + zeitText(e.mittelJetzt() - e.mittelVorher()) + " min more over 5 km (4 weeks).");
            case GLEICH -> Sprache.t("Tempo etwa gleich geblieben.", "Pace about the same.");
            case UNKLAR -> Sprache.t("Noch zu wenige Läufe für einen Vergleich.", "Too few runs for a comparison yet.");
        };
    }

    /** Der Satz zur Entwicklung (Antwort zuerst). */
    public static String entwicklungText(Entwicklung e) {
        return switch (e.richtung()) {
            case SCHNELLER -> Sprache.t("Du wirst schneller: " + zeitText(e.mittelVorher() - e.mittelJetzt()) + " min weniger auf 5 km als in den 4 Wochen davor.",
                    "You are getting faster: " + zeitText(e.mittelVorher() - e.mittelJetzt()) + " min less over 5 km than in the 4 weeks before.");
            case LANGSAMER -> Sprache.t("Du bist langsamer als zuvor: " + zeitText(e.mittelJetzt() - e.mittelVorher()) + " min mehr auf 5 km als in den 4 Wochen davor.",
                    "You are slower than before: " + zeitText(e.mittelJetzt() - e.mittelVorher()) + " min more over 5 km than in the 4 weeks before.");
            case GLEICH -> Sprache.t("Dein Tempo ist etwa gleich geblieben.", "Your pace stayed about the same.");
            case UNKLAR -> Sprache.t("Für den Vergleich braucht es Läufe in den letzten 4 Wochen und in den 4 Wochen davor.",
                    "The comparison needs runs in the last 4 weeks and in the 4 weeks before.");
        };
    }
}
