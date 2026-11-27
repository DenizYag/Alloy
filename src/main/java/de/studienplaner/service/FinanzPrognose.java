package de.studienplaner.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Finanz-Prognose (rein, ohne JavaFX und Spring): Kredite tilgen und Vermögen aufbauen, Monat für Monat gerechnet.
 * <ul>
 *   <li>Kredit: Zinsen des Monats = Restschuld × Sollzins ÷ 12; der Rest der Rate tilgt. Deckt die Rate die Zinsen nicht, wird der Kredit nie
 *       kleiner (Fehler).</li>
 *   <li>Mehrere Kredite mit einem Zusatzbetrag: Der Zusatz geht jeden Monat an den Kredit mit dem höchsten Zins; ist einer getilgt, fließt
 *       seine Rate mit zum nächsten. Verglichen wird mit „jeder Kredit für sich, ohne Zusatz“.</li>
 *   <li>Sparen: Das Kapital wächst jeden Monat um Rendite ÷ 12, dann kommt die Sparrate dazu. Mit Ziel: Monate, bis es erreicht ist.</li>
 * </ul>
 * Eine Rechnung, keine Anlageberatung: keine Empfehlungen, keine Steuern, Zinsen bleiben über die Laufzeit gleich.
 */
public final class FinanzPrognose {

    /** Länger als 100 Jahre wird nicht gerechnet. */
    public static final int MAX_MONATE = 1200;

    public record Kredit(String name, double restschuld, double zinsProzent, double rate) {
        /** Zinsen des ersten Monats in Euro. */
        public double zinsenImMonat() {
            return cent(restschuld * zinsProzent / 1200);
        }

        /** Tilgung des ersten Monats in Euro (Rate minus Zinsen). */
        public double tilgungImMonat() {
            return cent(Math.min(restschuld, rate - zinsenImMonat()));
        }
    }

    /**
     * @param monate  Monate bis zur letzten Rate
     * @param zinsen  alle gezahlten Zinsen
     * @param verlauf Restschuld nach jedem Monat (Index 0 = heute)
     */
    public record Tilgung(int monate, double zinsen, List<Double> verlauf) { }

    /** Alle Kredite zusammen: Monate je Kredit (Reihenfolge der Eingabe), bis alle getilgt sind, alle Zinsen, Summe der Restschulden je Monat. */
    public record Gesamt(List<Integer> monateJeKredit, int monate, double zinsen, List<Double> verlauf) { }

    /** @param ziel null = kein Ziel (reiner Vermögensaufbau) */
    public record Sparplan(String name, Double ziel, double startkapital, double renditeProzent, double rate, double kaufkosten, double laufendeKosten) {
        /** Ohne Kosten. */
        public Sparplan(String name, Double ziel, double startkapital, double renditeProzent, double rate) {
            this(name, ziel, startkapital, renditeProzent, rate, 0, 0);
        }
    }

    /**
     * @param monate       Monate bis zum Ziel; leer = ohne Ziel oder in 100 Jahren nicht erreichbar
     * @param eingezahlt   Startkapital plus alle Sparraten bis dahin (ohne Ziel: nach {@code jahre})
     * @param ertrag       Zinsen und Erträge bis dahin
     * @param verlauf      Kapital nach jedem Jahr (Index 0 = heute)
     */
    public record Sparergebnis(Optional<Integer> monate, double eingezahlt, double ertrag, List<Double> verlauf) { }

    /** P6: Summen der Kredite für die Kacheln: Raten im Monat, Zinsen im laufenden Monat, Restschuld heute. */
    public record KreditSummen(double raten, double zinsenImMonat, double restschuld) { }

    private FinanzPrognose() {
    }

    public static KreditSummen summen(List<Kredit> kredite) {
        return new KreditSummen(kredite.stream().mapToDouble(Kredit::rate).sum(), kredite.stream().mapToDouble(Kredit::zinsenImMonat).sum(),
                kredite.stream().mapToDouble(Kredit::restschuld).sum());
    }

    /** P6: Sparrate aller Pläne im Monat. */
    public static double sparrate(List<Sparplan> plaene) {
        return plaene.stream().mapToDouble(Sparplan::rate).sum();
    }

    /** P6: Summe der Ziele; Pläne ohne Ziel zählen nicht. */
    public static double zielSumme(List<Sparplan> plaene) {
        return plaene.stream().map(Sparplan::ziel).filter(java.util.Objects::nonNull).mapToDouble(Double::doubleValue).sum();
    }

    // ---------- Kredite

    /** Warum der Kredit so nicht geht; leer = in Ordnung. */
    public static Optional<String> kreditFehler(double restschuld, double zinsProzent, double rate) {
        if (restschuld <= 0 || restschuld > 10_000_000) {
            return Optional.of("Die Restschuld liegt über 0 und höchstens bei 10.000.000 €.");
        }
        if (zinsProzent < 0 || zinsProzent > 30) {
            return Optional.of("Der Zins liegt zwischen 0 und 30 Prozent im Jahr.");
        }
        if (rate <= 0) {
            return Optional.of("Gib die monatliche Rate an.");
        }
        double zinsen = cent(restschuld * zinsProzent / 1200);
        if (rate <= zinsen) {
            return Optional.of("Die Rate deckt die Zinsen nicht (" + LebenRechnung.zahl(zinsen, 2) + " € im Monat): Der Kredit würde nie kleiner.");
        }
        return Optional.empty();
    }

    /** Ein Kredit für sich mit seiner Rate. */
    public static Tilgung tilgen(Kredit k) {
        Gesamt g = tilgen(List.of(k), 0);
        return new Tilgung(g.monate(), g.zinsen(), g.verlauf());
    }

    /**
     * Alle Kredite Monat für Monat. Ohne Zusatz ({@code extra} 0) zahlt jeder Kredit nur seine eigene Rate. Mit Zusatz geht er an den Kredit mit
     * dem höchsten Zins, und die Rate eines getilgten Kredits fließt ab dem nächsten Monat mit dorthin.
     */
    public static Gesamt tilgen(List<Kredit> kredite, double extra) {
        int n = kredite.size();
        double[] rest = kredite.stream().mapToDouble(Kredit::restschuld).toArray();
        int[] monate = new int[n];
        List<Integer> nachZins = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            nachZins.add(i);
        }
        nachZins.sort(Comparator.comparingDouble((Integer i) -> kredite.get(i).zinsProzent()).reversed());
        List<Double> verlauf = new ArrayList<>();
        verlauf.add(cent(summe(rest)));
        double zinsen = 0;
        double frei = 0; // Raten schon getilgter Kredite (nur mit Zusatz weitergeleitet)
        int monat = 0;
        while (summe(rest) > 0.004 && monat < MAX_MONATE) {
            monat++;
            double topf = extra > 0 ? extra + frei : 0;
            for (int i = 0; i < n; i++) {
                if (rest[i] <= 0.004) {
                    continue;
                }
                Kredit k = kredite.get(i);
                double z = cent(rest[i] * k.zinsProzent() / 1200);
                zinsen += z;
                double zahlung = Math.min(k.rate(), rest[i] + z);
                rest[i] = cent(rest[i] + z - zahlung);
                if (rest[i] <= 0.004) {
                    rest[i] = 0;
                    monate[i] = monat;
                    frei += k.rate();
                }
            }
            for (int i : nachZins) {
                if (topf <= 0.004) {
                    break;
                }
                if (rest[i] > 0.004) {
                    double zahlung = Math.min(topf, rest[i]);
                    rest[i] = cent(rest[i] - zahlung);
                    topf -= zahlung;
                    if (rest[i] <= 0.004) {
                        rest[i] = 0;
                        monate[i] = monat;
                        frei += kredite.get(i).rate();
                    }
                }
            }
            verlauf.add(cent(summe(rest)));
        }
        List<Integer> jeKredit = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            jeKredit.add(rest[i] > 0.004 ? MAX_MONATE : monate[i]);
        }
        return new Gesamt(jeKredit, monat, cent(zinsen), verlauf);
    }

    // ---------- Vermögensaufbau

    /**
     * Die Rate, mit der ein Kredit nach {@code monate} Monaten getilgt ist (Annuität: R = S · r ÷ (1 − (1 + r)^−n), r = Zins ÷ 12; ohne Zins
     * S ÷ n), auf den Cent aufgerundet; leer, wenn {@code monate} kleiner als 1 ist.
     */
    public static Optional<Double> rateFuer(double restschuld, double zinsProzent, int monate) {
        if (monate < 1 || restschuld <= 0) {
            return Optional.empty();
        }
        double r = zinsProzent / 100.0 / 12.0;
        double rate = r == 0 ? restschuld / monate : restschuld * r / (1 - Math.pow(1 + r, -monate));
        return Optional.of(Math.ceil(rate * 100 - 1e-9) / 100.0);
    }

    /**
     * Schätzt den Sollzins (Prozent im Jahr), wenn man ihn nicht weiß: aus der Restschuld vor {@code monate} Monaten, der Restschuld heute und der
     * Rate (Halbierungsverfahren auf der Restschuld-Formel). Leer, wenn die Werte nicht zueinander passen (z. B. mehr getilgt als gezahlt).
     */
    public static Optional<Double> zinsSchaetzen(double restschuldFrueher, double restschuldJetzt, double rate, int monate) {
        if (monate < 1 || rate <= 0 || restschuldFrueher <= restschuldJetzt || restschuldJetzt < 0) {
            return Optional.empty();
        }
        java.util.function.DoubleUnaryOperator rest = r -> r == 0 ? restschuldFrueher - rate * monate
                : restschuldFrueher * Math.pow(1 + r, monate) - rate * (Math.pow(1 + r, monate) - 1) / r;
        double unten = 0;
        double oben = 0.05; // 60 % im Jahr: darüber ist es kein Ratenkredit mehr
        if (rest.applyAsDouble(unten) > restschuldJetzt + 0.5 || rest.applyAsDouble(oben) < restschuldJetzt - 0.5) {
            return Optional.empty(); // passt zu keinem Zins zwischen 0 und 60 %
        }
        for (int i = 0; i < 100; i++) {
            double mitte = (unten + oben) / 2;
            if (rest.applyAsDouble(mitte) < restschuldJetzt) {
                unten = mitte;
            } else {
                oben = mitte;
            }
        }
        return Optional.of(Math.round((unten + oben) / 2 * 12 * 100 * 100) / 100.0);
    }

    /** Anlagearten mit einer vorsichtigen Rendite als Vorschlag (Prozent im Jahr, langfristiger Durchschnitt, keine Zusage). */
    public enum Anlageart {
        SPAREN("Selbst sparen (ohne Zinsen)", 0), TAGESGELD("Tagesgeld", 2), FESTGELD("Festgeld", 2.5), ETF("ETF (breit gestreut)", 6),
        AKTIEN("Einzelaktien", 6), ANLEIHEN("Anleihen", 3), KRYPTO("Krypto", 0),
        ALTERSVORSORGE_DEPOT("Altersvorsorge-Depot (privat)", 6), ALTERSVORSORGE_GEFOERDERT("Altersvorsorgedepot (staatlich gefördert)", 6),
        SONSTIGES("Sonstiges", 0);

        private final String text;
        private final double rendite;

        Anlageart(String text, double rendite) {
            this.text = text;
            this.rendite = rendite;
        }

        public String text() {
            return text;
        }

        public double rendite() {
            return rendite;
        }

        /** Vorschlag Kosten je Kauf in Euro (Sparplan bei Neobrokern oft 0 €, Einzelorder etwa 1 €; prüfe deinen Anbieter). */
        public double kaufkosten() {
            return switch (this) {
                case AKTIEN, ANLEIHEN, KRYPTO -> 1.0;
                default -> 0.0;
            };
        }

        /** Vorschlag laufende Kosten in Prozent im Jahr (ETF etwa 0,2 % TER; geförderte Depots mit Verwaltung höher). */
        public double laufendeKosten() {
            return switch (this) {
                case ETF, ALTERSVORSORGE_DEPOT -> 0.2;
                case ALTERSVORSORGE_GEFOERDERT -> 0.5;
                default -> 0.0;
            };
        }

        /** Hinweis zur Art (Schwankung, Sicherung); leer, wenn nichts Besonderes. */
        public Optional<String> hinweis() {
            return switch (this) {
                case ETF, AKTIEN -> Optional.of("Schwankt stark; Durchschnitt nur über viele Jahre. Einzelaktien schwanken mehr als ein breiter ETF.");
                case KRYPTO -> Optional.of("Keine verlässliche Durchschnittsrendite; die Rechnung nimmt nur, was du einträgst.");
                case TAGESGELD, FESTGELD -> Optional.of("Zins ändert sich mit dem Markt; bis 100.000 € je Bank gesetzlich gesichert.");
                case ALTERSVORSORGE_DEPOT -> Optional.of("Ein Depot nur für die Rente (z. B. ETF-Sparplan). Schwankt wie ein ETF; du kommst"
                        + " jederzeit an das Geld.");
                case ALTERSVORSORGE_GEFOERDERT -> Optional.of("Der Staat gibt Zulagen auf deine Einzahlungen; dafür ist das Geld bis zur Rente gebunden."
                        + " Die Zulagen rechnet die App nicht selbst: Zähl sie zur Sparrate dazu, wenn du sie kennst.");
                default -> Optional.empty();
            };
        }
    }

    /** Kosten eines Sparplans: je Kauf 0 bis 100 €, laufend 0 bis 5 % im Jahr. */
    public static Optional<String> kostenFehler(double kaufkosten, double laufendeKosten, double rate) {
        if (kaufkosten < 0 || kaufkosten > 100) {
            return Optional.of("Die Kosten je Kauf liegen zwischen 0 und 100 €.");
        }
        if (laufendeKosten < 0 || laufendeKosten > 5) {
            return Optional.of("Die laufenden Kosten liegen zwischen 0 und 5 % im Jahr.");
        }
        if (rate > 0 && kaufkosten >= rate) {
            return Optional.of("Die Kosten je Kauf sind so hoch wie die Sparrate: Es würde nichts angelegt.");
        }
        return Optional.empty();
    }

    public static Optional<String> sparFehler(Double ziel, double startkapital, double renditeProzent, double rate) {
        if (ziel != null && (ziel <= 0 || ziel > 100_000_000)) {
            return Optional.of("Das Ziel liegt über 0 und höchstens bei 100.000.000 €.");
        }
        if (startkapital < 0 || rate < 0) {
            return Optional.of("Startkapital und Sparrate sind nicht negativ.");
        }
        if (renditeProzent < 0 || renditeProzent > 30) {
            return Optional.of("Die Rendite liegt zwischen 0 und 30 Prozent im Jahr.");
        }
        if (startkapital == 0 && rate == 0) {
            return Optional.of("Gib ein Startkapital oder eine Sparrate an.");
        }
        return Optional.empty();
    }

    /**
     * Rechnet den Sparplan. Mit Ziel: bis es erreicht ist (höchstens 100 Jahre). Ohne Ziel: über {@code jahre} Jahre.
     */
    public static Sparergebnis sparen(Sparplan p, int jahre) {
        double kapital = p.startkapital();
        double eingezahlt = p.startkapital();
        List<Double> verlauf = new ArrayList<>();
        verlauf.add(cent(kapital));
        boolean mitZiel = p.ziel() != null;
        int grenze = mitZiel ? MAX_MONATE : jahre * 12;
        Integer erreicht = mitZiel && kapital >= p.ziel() ? Integer.valueOf(0) : null;
        for (int monat = 1; monat <= grenze && erreicht == null; monat++) {
            // laufende Kosten mindern die Rendite, Kaufkosten gehen von jeder Sparrate ab (eingezahlt bleibt die volle Rate)
            double angelegt = p.rate() > 0 ? Math.max(0, p.rate() - p.kaufkosten()) : 0;
            kapital = cent(kapital * (1 + (p.renditeProzent() - p.laufendeKosten()) / 1200) + angelegt);
            eingezahlt += p.rate();
            if (monat % 12 == 0) {
                verlauf.add(kapital);
            }
            if (mitZiel && kapital >= p.ziel()) {
                erreicht = monat;
                if (monat % 12 != 0) {
                    verlauf.add(kapital);
                }
            }
        }
        return new Sparergebnis(Optional.ofNullable(erreicht), cent(eingezahlt), cent(kapital - eingezahlt), verlauf);
    }

    /** Wie weit das Diagramm im Vermögensaufbau reicht und wie dicht seine Punkte sind (Runde 5). */
    public enum Horizont {
        /** Runde 7: bis der Zielbetrag erreicht ist (die Monate rechnet {@link #monateBisZiel}); nur mit Ziel wählbar. */
        ZIEL(0, 0, "Zielbetrag erreicht"),
        EIN_JAHR(1, 1, "1 Jahr, je Monat"), FUENF_JAHRE(5, 3, "5 Jahre, je Quartal"), ZEHN_JAHRE(10, 12, "10 Jahre, je Jahr"),
        ZWANZIG_JAHRE(20, 12, "20 Jahre, je Jahr"), VIERZIG_JAHRE(40, 60, "40 Jahre, je 5 Jahre");

        private final int jahre;
        private final int schrittMonate;
        private final String text;

        Horizont(int jahre, int schrittMonate, String text) {
            this.jahre = jahre;
            this.schrittMonate = schrittMonate;
            this.text = text;
        }

        public int jahre() {
            return jahre;
        }

        public int schrittMonate() {
            return schrittMonate;
        }

        public String text() {
            return text;
        }
    }

    /** Ein Punkt im Vermögensverlauf: nach so vielen Monaten das Vermögen und was bis dahin eingezahlt ist (beides über alle Pläne). */
    public record Stand(int monat, double vermoegen, double eingezahlt) {
        public double ertrag() {
            return cent(vermoegen - eingezahlt);
        }
    }

    /** Vermögen und Eingezahltes aller Pläne (ohne Ziel gerechnet, sie sparen weiter) von heute bis zum Horizont, im Abstand des Horizonts. */
    public static List<Stand> verlauf(List<Sparplan> plaene, Horizont h) {
        return verlauf(plaene, h.jahre() * 12, h.schrittMonate());
    }

    /**
     * Runde 7: Monate, bis jeder gewählte Sparplan sein Ziel erreicht hat (der späteste zählt); leer, wenn einer kein Ziel hat oder es in
     * 100 Jahren nicht erreicht.
     */
    public static java.util.OptionalInt monateBisZiel(List<Sparplan> plaene) {
        int spaetester = 0;
        for (Sparplan p : plaene) {
            if (p.ziel() == null || p.ziel() <= 0) {
                return java.util.OptionalInt.empty();
            }
            Optional<Integer> m = sparen(p, MAX_MONATE / 12).monate();
            if (m.isEmpty()) {
                return java.util.OptionalInt.empty();
            }
            spaetester = Math.max(spaetester, m.get());
        }
        return plaene.isEmpty() ? java.util.OptionalInt.empty() : java.util.OptionalInt.of(spaetester);
    }

    /** Wie oben bis zum Ziel: höchstens etwa 24 Punkte, der letzte genau im Monat, in dem das Ziel erreicht ist. */
    public static List<Stand> verlaufBisZiel(List<Sparplan> plaene, int monate) {
        int schritt = Math.max(1, (int) Math.ceil(monate / 24.0));
        List<Stand> liste = new ArrayList<>(verlauf(plaene, monate, schritt));
        if (liste.get(liste.size() - 1).monat() != monate) {
            liste.add(verlauf(plaene, monate, monate).get(1));
        }
        return liste;
    }

    /** Runde 9: jeder Monat von heute (0) bis {@code monate}; das Diagramm wählt daraus die Punkte auf den Achsenstrichen. */
    public static List<Stand> verlaufMonatlich(List<Sparplan> plaene, int monate) {
        return verlauf(plaene, monate, 1);
    }

    private static List<Stand> verlauf(List<Sparplan> plaene, int monate, int schrittMonate) {
        double[] kapital = new double[monate + 1];
        double[] eingezahlt = new double[monate + 1];
        for (Sparplan p : plaene) {
            double k = p.startkapital();
            double e = p.startkapital();
            kapital[0] += k;
            eingezahlt[0] += e;
            for (int m = 1; m <= monate; m++) {
                double angelegt = p.rate() > 0 ? Math.max(0, p.rate() - p.kaufkosten()) : 0; // wie in sparen()
                k = cent(k * (1 + (p.renditeProzent() - p.laufendeKosten()) / 1200) + angelegt);
                e += p.rate();
                kapital[m] += k;
                eingezahlt[m] += e;
            }
        }
        List<Stand> liste = new ArrayList<>();
        for (int m = 0; m <= monate; m += Math.max(1, schrittMonate)) {
            liste.add(new Stand(m, cent(kapital[m]), cent(eingezahlt[m])));
        }
        return liste;
    }

    /** Was bis dahin eingezahlt ist: Startkapital plus Sparrate × 12 × Jahre (ohne Ertrag). */
    public static double eingezahltNach(Sparplan p, int jahre) {
        return cent(p.startkapital() + p.rate() * 12 * jahre);
    }

    public static double kapitalNach(Sparplan p, int jahre) {
        Sparergebnis e = sparen(new Sparplan(p.name(), null, p.startkapital(), p.renditeProzent(), p.rate(), p.kaufkosten(), p.laufendeKosten()), jahre);
        return e.verlauf().get(e.verlauf().size() - 1);
    }

    // ---------- Texte und Zahlen

    /** "4 Jahre 2 Monate", "1 Jahr", "7 Monate", "sofort". */
    public static String dauer(int monate) {
        if (monate <= 0) {
            return "sofort";
        }
        int j = monate / 12;
        int m = monate % 12;
        String jahre = j == 0 ? "" : j == 1 ? "1 Jahr" : j + " Jahre";
        String rest = m == 0 ? "" : m == 1 ? "1 Monat" : m + " Monate";
        return (jahre + " " + rest).strip();
    }

    /** "in 4 Jahren 2 Monaten", "in 1 Jahr", "sofort" (Dativ nach "in"). */
    public static String dauerIn(int monate) {
        return monate <= 0 ? "sofort" : "in " + dauer(monate).replace("Jahre", "Jahren").replace("Monate", "Monaten");
    }

    /** "März 2031" für den Monat in {@code monate} Monaten ab {@code heute}. */
    public static String monatText(java.time.LocalDate heute, int monate) {
        return java.time.format.DateTimeFormatter.ofPattern("MMMM yyyy", java.util.Locale.GERMAN).format(heute.plusMonths(monate));
    }

    public static String euro(double betrag) {
        return LebenRechnung.euro(java.math.BigDecimal.valueOf(cent(betrag)), false);
    }

    /**
     * Wohin der Zusatzbetrag geht, Schritt für Schritt in Worten (so wie {@link #tilgen(List, double)} rechnet): erst an den Kredit mit dem
     * höchsten Zins; ist er getilgt, bekommt der nächste den Zusatz und die frei gewordenen Raten. Je Kredit: wann getilgt, ohne und mit Zusatz.
     */
    public static List<String> zusatzWeg(List<Kredit> kredite, double extra, java.time.LocalDate heute) {
        Gesamt ohne = tilgen(kredite, 0);
        Gesamt mit = tilgen(kredite, extra);
        List<Integer> reihenfolge = new ArrayList<>();
        for (int i = 0; i < kredite.size(); i++) {
            reihenfolge.add(i);
        }
        reihenfolge.sort(Comparator.comparingDouble((Integer i) -> kredite.get(i).zinsProzent()).reversed());
        List<String> schritte = new ArrayList<>();
        schritte.add("Jeder Kredit bekommt weiter seine eigene Rate.");
        double frei = 0;
        for (int n = 0; n < reihenfolge.size(); n++) {
            int i = reihenfolge.get(n);
            Kredit k = kredite.get(i);
            String wann = mit.monateJeKredit().get(i) >= MAX_MONATE ? "in 100 Jahren nicht getilgt"
                    : "getilgt " + monatText(heute, mit.monateJeKredit().get(i)) + " statt " + monatText(heute, ohne.monateJeKredit().get(i));
            String wieviel = n == 0 ? "Die " + euro(extra) + " gehen zusätzlich an " + k.name() + " (" + LebenRechnung.zahl(k.zinsProzent(), 2)
                    + " %, höchster Zins)" : "Danach gehen " + euro(extra + frei) + " zusätzlich an " + k.name() + " (" + euro(extra) + " plus die frei"
                    + " gewordene Rate von " + euro(frei) + ")";
            schritte.add(wieviel + ": " + wann + ".");
            frei += k.rate();
        }
        if (kredite.size() > 1) {
            schritte.add("Höchster Zins zuerst spart die meisten Zinsen.");
        }
        return schritte;
    }

    /** Der Satz zum Zusatzbetrag: Antwort zuerst. */
    public static String extraSatz(Gesamt ohne, Gesamt mit, double extra, java.time.LocalDate heute) {
        if (mit.monate() >= MAX_MONATE) {
            return "Auch mit dem Zusatzbetrag sind die Kredite in 100 Jahren nicht getilgt.";
        }
        int frueher = ohne.monate() - mit.monate();
        // Runde 7: dazu der Monat, in dem du fertig bist
        return "Mit " + euro(extra) + " mehr im Monat bist du " + dauerIn(mit.monate()) + " schuldenfrei (" + monatText(heute, mit.monate()) + ")"
                + (frueher > 0 ? ", " + dauer(frueher) + " früher" : "") + ", und zahlst " + euro(Math.max(0, ohne.zinsen() - mit.zinsen()))
                + " weniger Zinsen.";
    }

    /**
     * Runde 9 (E1): das grüne Feld in klaren Zeilen, Ergebnis zuerst. Jede Zeile in Teilen: gerade Stellen normaler Text, ungerade Stellen
     * hervorgehoben (die Zahlen; in der letzten Zeile rot). Beispiel: „Schuldenfrei im März 2029, 8 Jahre 8 Monate früher.“,
     * „4.468,69 € weniger Zinsen.“, „Ohne die 250,00 € erst im November 2037.“
     */
    public static List<List<String>> extraZeilen(Gesamt ohne, Gesamt mit, double extra, java.time.LocalDate heute) {
        if (mit.monate() >= MAX_MONATE) {
            return List.of(List.of("Auch mit " + euro(extra) + " mehr im Monat sind die Kredite in 100 Jahren nicht getilgt."));
        }
        int frueher = ohne.monate() - mit.monate();
        List<String> ergebnis = frueher > 0 ? List.of("Schuldenfrei im ", monatText(heute, mit.monate()), ", ", dauer(frueher), " früher.")
                : List.of("Schuldenfrei im ", monatText(heute, mit.monate()), ".");
        List<String> zinsen = List.of("", euro(Math.max(0, ohne.zinsen() - mit.zinsen())), " weniger Zinsen.");
        return List.of(ergebnis, zinsen, ohneZusatzSatz(ohne, extra, heute));
    }

    /**
     * Runde 8: der Satz unter dem grünen Satz, in drei Teilen (der mittlere, Monat und Jahr, steht in der Oberfläche rot):
     * „Ohne die 100,00 € wärst du erst im “ + „Juli 2031“ + „ schuldenfrei.“
     */
    public static List<String> ohneZusatzSatz(Gesamt ohne, double extra, java.time.LocalDate heute) {
        if (ohne.monate() >= MAX_MONATE) {
            return List.of("Ohne die " + euro(extra) + " ", "nie", " schuldenfrei (die Raten decken die Zinsen nicht).");
        }
        // Runde 9: kurz, Ergebnis zuerst („Ohne die 250,00 € erst im November 2037.“)
        return List.of("Ohne die " + euro(extra) + " erst im ", monatText(heute, ohne.monate()), ".");
    }

    private static double summe(double[] werte) {
        double s = 0;
        for (double w : werte) {
            s += w;
        }
        return s;
    }

    static double cent(double wert) {
        return Math.round(wert * 100) / 100.0;
    }
}
