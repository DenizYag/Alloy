package de.studienplaner.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/**
 * Alle Rechnungen des Bereichs Leben (rein, ohne JavaFX und Spring): BMI mit WHO-Einstufung, Grundumsatz nach Mifflin-St Jeor und Gesamtumsatz,
 * Gewicht (Plausibilität, 7-Tage-Mittel, Veränderung), Schlaf (Dauer über Mitternacht, Schnitt, Streuung der Einschlafzeit), Fitness (geschätztes
 * 1RM nach Epley, bestes Gewicht, Trainingstage je Woche) und Finanzen (Monat, Saldo, Kategorien, monatlich wiederkehrend). Keine Empfehlungen.
 */
public final class LebenRechnung {

    private LebenRechnung() {
    }

    // ---------------------------------------------------------------- Körper

    public enum Geschlecht {
        MAENNLICH(Sprache.t("männlich", "male"), 5), WEIBLICH(Sprache.t("weiblich", "female"), -161), DIVERS(Sprache.t("divers", "diverse"), -78);

        private final String text;
        private final int konstante;

        Geschlecht(String text, int konstante) {
            this.text = text;
            this.konstante = konstante;
        }

        public String text() {
            return text;
        }
    }

    /** Aktivitätsfaktoren (übliche Werte zum Gesamtumsatz). */
    public enum Aktivitaet {
        KAUM(1.2, Sprache.t("Kaum Bewegung (Sitzen)", "Hardly any movement (sitting)")),
        LEICHT(1.375, Sprache.t("Leicht aktiv (1 bis 3 Tage Sport)", "Lightly active (1 to 3 days of sport)")),
        MAESSIG(1.55, Sprache.t("Mäßig aktiv (3 bis 5 Tage Sport)", "Moderately active (3 to 5 days of sport)")),
        SEHR(1.725, Sprache.t("Sehr aktiv (6 bis 7 Tage Sport)", "Very active (6 to 7 days of sport)")),
        EXTREM(1.9, Sprache.t("Extrem aktiv (körperliche Arbeit und Sport)", "Extremely active (physical work and sport)"));

        private final double faktor;
        private final String text;

        Aktivitaet(double faktor, String text) {
            this.faktor = faktor;
            this.text = text;
        }

        public double faktor() {
            return faktor;
        }

        public String text() {
            return text;
        }
    }

    /** BMI = kg ÷ (m × m), eine Nachkommastelle. */
    public static double bmi(double kg, double groesseCm) {
        double m = groesseCm / 100.0;
        return runden(kg / (m * m), 1);
    }

    /** WHO-Einstufung des BMI (Erwachsene). */
    public static String whoEinstufung(double bmi) {
        if (bmi < 18.5) {
            return Sprache.t("Untergewicht", "Underweight");
        }
        if (bmi < 25) {
            return Sprache.t("Normalgewicht", "Normal weight");
        }
        if (bmi < 30) {
            return Sprache.t("Präadipositas", "Pre-obesity");
        }
        if (bmi < 35) {
            return Sprache.t("Adipositas Grad I", "Obesity class I");
        }
        return bmi < 40 ? Sprache.t("Adipositas Grad II", "Obesity class II") : Sprache.t("Adipositas Grad III", "Obesity class III");
    }

    /** Grundumsatz nach Mifflin-St Jeor in kcal pro Tag: 10 × kg + 6,25 × cm − 5 × Jahre + Konstante (männlich +5, weiblich −161). */
    public static int grundumsatz(double kg, double groesseCm, int alter, Geschlecht g) {
        return (int) Math.round(10 * kg + 6.25 * groesseCm - 5 * alter + g.konstante);
    }

    public static int gesamtumsatz(int grundumsatz, Aktivitaet a) {
        return (int) Math.round(grundumsatz * a.faktor());
    }

    // ---------------------------------------------------------------- Gewicht

    public static final double KG_MIN = 30;
    public static final double KG_MAX = 300;
    public static final double KG_SPRUNG = 3;

    public record Gewicht(LocalDate datum, double kg) { }

    public static final String GEWICHT_FEHLER = Sprache.t("Ein Gewicht unter 30 oder über 300 kg ist nicht möglich.", "A weight below 30 or above 300 kg is not possible.");
    public static final String GROESSE_FEHLER = Sprache.t("Die Größe liegt zwischen 100 und 250 cm.", "The height is between 100 and 250 cm.");

    /** Unmöglich: unter 30 oder über 300 kg (wird nicht gespeichert). Gilt auch für das Zielgewicht (P6: eine Stelle für Dienst und Stammdaten). */
    public static Optional<String> gewichtFehler(double kg) {
        return kg < KG_MIN || kg > KG_MAX ? Optional.of(GEWICHT_FEHLER) : Optional.empty();
    }

    /** P6: unmögliche Größe (unter 100 oder über 250 cm), eine Stelle für Dienst und Stammdaten. */
    public static Optional<String> groesseFehler(int cm) {
        return cm < 100 || cm > 250 ? Optional.of(GROESSE_FEHLER) : Optional.empty();
    }

    /** Ungewöhnlich: mehr als 3 kg Unterschied zum letzten Eintrag davor (Hinweis vor dem Speichern). */
    public static Optional<String> gewichtHinweis(List<Gewicht> liste, LocalDate datum, double kg) {
        return liste.stream().filter(g -> g.datum().isBefore(datum)).max(Comparator.comparing(Gewicht::datum))
                .filter(g -> Math.abs(g.kg() - kg) > KG_SPRUNG)
                .map(g -> Sprache.t("Das sind " + zahl(Math.abs(g.kg() - kg), 1) + " kg Unterschied zum letzten Eintrag. Stimmt der Wert?",
                        "That is " + zahl(Math.abs(g.kg() - kg), 1) + " kg difference from the last entry. Is the value correct?"));
    }

    /** Mittel der Einträge der 7 Tage bis einschließlich {@code tag}; leer ohne Einträge. */
    public static Optional<Double> mittel7(List<Gewicht> liste, LocalDate tag) {
        return liste.stream().filter(g -> !g.datum().isAfter(tag) && g.datum().isAfter(tag.minusDays(7))).mapToDouble(Gewicht::kg).average()
                .stream().boxed().findFirst().map(m -> runden(m, 1));
    }

    public record GewichtStatistik(Double start, Double aktuell, Double veraenderung7, Double veraenderung30) { }

    public static GewichtStatistik gewichtStatistik(List<Gewicht> liste) {
        List<Gewicht> s = liste.stream().sorted(Comparator.comparing(Gewicht::datum)).toList();
        if (s.isEmpty()) {
            return new GewichtStatistik(null, null, null, null);
        }
        Gewicht letzter = s.get(s.size() - 1);
        return new GewichtStatistik(s.get(0).kg(), letzter.kg(), veraenderung(s, letzter, 7), veraenderung(s, letzter, 30));
    }

    /** Aktuell minus den letzten Eintrag am oder vor (heute − n Tage); null, wenn es keinen gibt. */
    private static Double veraenderung(List<Gewicht> s, Gewicht letzter, int tage) {
        LocalDate grenze = letzter.datum().minusDays(tage);
        return s.stream().filter(g -> !g.datum().isAfter(grenze)).max(Comparator.comparing(Gewicht::datum))
                .map(g -> runden(letzter.kg() - g.kg(), 1)).orElse(null);
    }

    // ---------------------------------------------------------------- Schlaf

    public record Schlaf(LocalDate datum, LocalTime einschlafen, LocalTime aufwachen, Integer qualitaet) { }

    /** Dauer in Minuten; Aufwachen vor (oder gleich) Einschlafen heißt: am nächsten Tag. */
    public static int dauer(LocalTime einschlafen, LocalTime aufwachen) {
        long m = Duration.between(einschlafen, aufwachen).toMinutes();
        return (int) (m <= 0 ? m + 24 * 60 : m);
    }

    /** Schnitt der Dauer der Nächte der letzten {@code tage} Tage bis {@code heute} (Minuten); leer ohne Nacht. */
    public static Optional<Integer> schlafSchnitt(List<Schlaf> liste, LocalDate heute, int tage) {
        return liste.stream().filter(s -> !s.datum().isAfter(heute) && s.datum().isAfter(heute.minusDays(tage)))
                .mapToInt(s -> dauer(s.einschlafen(), s.aufwachen())).average().stream().boxed().findFirst().map(d -> (int) Math.round(d));
    }

    /**
     * Streuung der Einschlafzeit (Standardabweichung in Minuten). Gerechnet ab 12 Uhr mittags, damit 23:30 und 00:30 eine Stunde auseinander liegen
     * und nicht 23 Stunden. Leer bei weniger als zwei Nächten.
     */
    public static Optional<Integer> streuung(List<Schlaf> liste) {
        if (liste.size() < 2) {
            return Optional.empty();
        }
        double[] w = liste.stream().mapToDouble(s -> Math.floorMod(s.einschlafen().toSecondOfDay() / 60 - 12 * 60, 24 * 60)).toArray();
        double mittel = java.util.Arrays.stream(w).average().orElse(0);
        double var = java.util.Arrays.stream(w).map(x -> (x - mittel) * (x - mittel)).sum() / w.length;
        return Optional.of((int) Math.round(Math.sqrt(var)));
    }

    public static String regelmaessigkeit(int streuungMinuten) {
        return streuungMinuten <= 30 ? Sprache.t("Regelmäßig", "Regular") : streuungMinuten <= 60 ? Sprache.t("Etwas schwankend", "Somewhat varying")
                : Sprache.t("Unregelmäßig", "Irregular");
    }

    // ---------------------------------------------------------------- Fitness

    /** @param dauerMin Dauer der Einheit an diesem Tag in Minuten (Runde 6, freiwillig); null = nicht angegeben */
    public record Satz(LocalDate datum, String uebung, double kg, int wiederholungen, int saetze, Integer dauerMin) {
        public Satz(LocalDate datum, String uebung, double kg, int wiederholungen, int saetze) {
            this(datum, uebung, kg, wiederholungen, saetze, null);
        }
    }

    public record Punkt(LocalDate datum, double bestesKg, double e1rm) { }

    /** Geschätztes Einerwiederholungsmaximum nach Epley: kg × (1 + Wdh ÷ 30); bei einer Wiederholung das Gewicht selbst. */
    public static double epley(double kg, int wiederholungen) {
        if (wiederholungen <= 1) {
            return kg;
        }
        return runden(kg * (1 + wiederholungen / 30.0), 1);
    }

    /** Je Trainingstag einer Übung: bestes Gewicht und bestes geschätztes 1RM, nach Datum. */
    public static List<Punkt> verlauf(List<Satz> saetze, String uebung) {
        Map<LocalDate, double[]> jeTag = new TreeMap<>();
        for (Satz s : saetze) {
            if (!s.uebung().equalsIgnoreCase(uebung)) {
                continue;
            }
            double[] w = jeTag.computeIfAbsent(s.datum(), d -> new double[2]);
            w[0] = Math.max(w[0], s.kg());
            w[1] = Math.max(w[1], epley(s.kg(), s.wiederholungen()));
        }
        List<Punkt> liste = new ArrayList<>();
        jeTag.forEach((d, w) -> liste.add(new Punkt(d, w[0], w[1])));
        return liste;
    }

    /** Bestwert einer Übung: schwerster Satz (Gewicht, Wiederholungen, Tag) und bestes geschätztes Gewicht für eine Wiederholung. */
    public record Bestwert(String uebung, double kg, int wiederholungen, LocalDate datum, double e1rm, LocalDate e1rmDatum) { }

    /** Bestwerte je Übung; der jüngste Rekord zuerst (bei gleichem Wert zählt der erste Tag, an dem er geschafft wurde). */
    public static List<Bestwert> bestwerte(List<Satz> saetze) {
        Map<String, Bestwert> je = new LinkedHashMap<>();
        for (Satz s : saetze.stream().sorted(java.util.Comparator.comparing(Satz::datum)).toList()) {
            String key = s.uebung().toLowerCase(java.util.Locale.GERMAN);
            double e = epley(s.kg(), s.wiederholungen());
            Bestwert alt = je.get(key);
            if (alt == null) {
                je.put(key, new Bestwert(s.uebung(), s.kg(), s.wiederholungen(), s.datum(), e, s.datum()));
                continue;
            }
            boolean schwerer = s.kg() > alt.kg() || s.kg() == alt.kg() && s.wiederholungen() > alt.wiederholungen();
            boolean staerker = e > alt.e1rm();
            je.put(key, new Bestwert(alt.uebung(), schwerer ? s.kg() : alt.kg(), schwerer ? s.wiederholungen() : alt.wiederholungen(),
                    schwerer ? s.datum() : alt.datum(), staerker ? e : alt.e1rm(), staerker ? s.datum() : alt.e1rmDatum()));
        }
        return je.values().stream().sorted(java.util.Comparator.comparing((Bestwert b) -> b.datum().isAfter(b.e1rmDatum()) ? b.datum() : b.e1rmDatum())
                .reversed()).toList();
    }

    /** Bestwerte, die in den letzten {@code tage} Tagen bis {@code heute} neu dazukamen (schwerster Satz oder bestes geschätztes 1RM). */
    public static List<Bestwert> neueBestwerte(List<Satz> saetze, LocalDate heute, int tage) {
        LocalDate ab = heute.minusDays(tage);
        return bestwerte(saetze).stream().filter(b -> b.datum().isAfter(ab) || b.e1rmDatum().isAfter(ab)).toList();
    }

    /**
     * Schlafschuld der letzten {@code tage} Tage gegenüber {@code zielMinuten} je Nacht, in Minuten (negativ = mehr geschlafen als das Ziel).
     * Nur eingetragene Nächte zählen; leer ohne Nacht.
     */
    public static Optional<Integer> schlafschuld(List<Schlaf> liste, LocalDate heute, int tage, int zielMinuten) {
        List<Schlaf> naechte = liste.stream().filter(s -> !s.datum().isAfter(heute) && s.datum().isAfter(heute.minusDays(tage))).toList();
        if (naechte.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(naechte.stream().mapToInt(s -> zielMinuten - dauer(s.einschlafen(), s.aufwachen())).sum());
    }

    /** Die Übungen, häufigste zuerst. */
    /**
     * Der Satz über dem Diagramm einer Übung, verständlich statt Fachwort: schwerstes Gewicht zuletzt, daraus geschätzt das Gewicht für eine
     * einzige Wiederholung (Epley), und wie es sich seit dem ersten Training verändert hat.
     */
    public static String kraftSatz(String uebung, List<Punkt> verlauf) {
        if (verlauf.isEmpty()) {
            return "";
        }
        Punkt letzter = verlauf.get(verlauf.size() - 1);
        String text = Sprache.t(uebung + ": zuletzt bis " + zahl(letzter.bestesKg(), 1) + " kg. Daraus geschätzt schaffst du eine Wiederholung mit etwa "
                + zahl(letzter.e1rm(), 0) + " kg.", uebung + ": most recently up to " + zahl(letzter.bestesKg(), 1)
                + " kg. From that, you can estimate one repetition at about " + zahl(letzter.e1rm(), 0) + " kg.");
        if (verlauf.size() > 1) {
            double d = letzter.e1rm() - verlauf.get(0).e1rm();
            text += Sprache.t(" Seit dem ", " Since ") + verlauf.get(0).datum().format(java.time.format.DateTimeFormatter.ofPattern("dd.MM.")) + ": "
                    + (d >= 0 ? "+" : "−") + zahl(Math.abs(d), 1) + " kg " + (d > 0 ? "▲" : d < 0 ? "▼" : "");
        }
        return text.strip();
    }

    public static List<String> uebungen(List<Satz> saetze) {
        Map<String, Integer> zaehler = new LinkedHashMap<>();
        saetze.forEach(s -> zaehler.merge(s.uebung(), 1, Integer::sum));
        return zaehler.entrySet().stream().sorted(Map.Entry.<String, Integer>comparingByValue().reversed()).map(Map.Entry::getKey).toList();
    }

    /** Trainingstage je Woche (Montag der Woche), die letzten {@code wochen} Wochen bis {@code heute}, auch leere Wochen. */
    public static Map<LocalDate, Integer> tageJeWoche(List<Satz> saetze, LocalDate heute, int wochen) {
        Map<LocalDate, Integer> karte = new LinkedHashMap<>();
        LocalDate montag = KalenderNavigation.wochenStart(heute);
        for (int i = wochen - 1; i >= 0; i--) {
            LocalDate m = montag.minusWeeks(i);
            karte.put(m, (int) saetze.stream().map(Satz::datum).distinct().filter(d -> !d.isBefore(m) && d.isBefore(m.plusWeeks(1))).count());
        }
        return karte;
    }

    /** Wochenlast: Summe aus Gewicht × Wiederholungen × Sätze je Woche (Montag der Woche), auch leere Wochen; Körpergewicht (0 kg) zählt nicht. */
    public static Map<LocalDate, Double> volumenJeWoche(List<Satz> saetze, LocalDate heute, int wochen) {
        Map<LocalDate, Double> karte = new LinkedHashMap<>();
        LocalDate montag = KalenderNavigation.wochenStart(heute);
        for (int i = wochen - 1; i >= 0; i--) {
            LocalDate m = montag.minusWeeks(i);
            karte.put(m, runden(saetze.stream().filter(s -> !s.datum().isBefore(m) && s.datum().isBefore(m.plusWeeks(1)))
                    .mapToDouble(s -> s.kg() * s.wiederholungen() * s.saetze()).sum(), 0));
        }
        return karte;
    }

    /** Sätze je Woche (Montag der Woche), auch leere Wochen. */
    public static Map<LocalDate, Integer> saetzeJeWoche(List<Satz> saetze, LocalDate heute, int wochen) {
        Map<LocalDate, Integer> karte = new LinkedHashMap<>();
        LocalDate montag = KalenderNavigation.wochenStart(heute);
        for (int i = wochen - 1; i >= 0; i--) {
            LocalDate m = montag.minusWeeks(i);
            karte.put(m, saetze.stream().filter(s -> !s.datum().isBefore(m) && s.datum().isBefore(m.plusWeeks(1))).mapToInt(Satz::saetze).sum());
        }
        return karte;
    }

    /** Beschriftung einer Woche: „KW 1“ und darunter „28.12.–03.01.“ (Kalenderwoche nach ISO, Montag bis Sonntag). */
    public static String wochenText(LocalDate montag) {
        java.time.format.DateTimeFormatter tag = java.time.format.DateTimeFormatter.ofPattern("dd.MM.");
        return Sprache.t("KW ", "Wk ") + montag.get(java.time.temporal.IsoFields.WEEK_OF_WEEK_BASED_YEAR) + "\n" + tag.format(montag) + "–" + tag.format(montag.plusDays(6));
    }

    /** Nur „KW 46“ (für schmale Diagramme; die Tage stehen im Tooltip). */
    public static String kw(LocalDate montag) {
        return Sprache.t("KW ", "Wk ") + montag.get(java.time.temporal.IsoFields.WEEK_OF_WEEK_BASED_YEAR);
    }

    /** Ausgleichsgerade durch die Punkte (Tag → Wert): Werte der Geraden am ersten und letzten Tag; leer bei weniger als zwei Tagen. */
    public static Map<LocalDate, Double> trendLinie(Map<LocalDate, Double> punkte) {
        if (punkte.size() < 2) {
            return Map.of();
        }
        double n = punkte.size();
        double sx = 0;
        double sy = 0;
        double sxx = 0;
        double sxy = 0;
        for (Map.Entry<LocalDate, Double> p : punkte.entrySet()) {
            double x = p.getKey().toEpochDay();
            sx += x;
            sy += p.getValue();
            sxx += x * x;
            sxy += x * p.getValue();
        }
        double teiler = n * sxx - sx * sx;
        double steigung = teiler == 0 ? 0 : (n * sxy - sx * sy) / teiler;
        double achse = (sy - steigung * sx) / n;
        LocalDate erster = java.util.Collections.min(punkte.keySet());
        LocalDate letzter = java.util.Collections.max(punkte.keySet());
        Map<LocalDate, Double> linie = new LinkedHashMap<>();
        linie.put(erster, runden(achse + steigung * erster.toEpochDay(), 1));
        linie.put(letzter, runden(achse + steigung * letzter.toEpochDay(), 1));
        return linie;
    }

    // ---------------------------------------------------------------- Finanzen

    /**
     * @param fix      Runde 7: gehört zu den Fixkosten (Haken „Fix“)
     * @param buendel  Runde 7: Name des Bündels (z. B. „Katzenfutter“); null = keins
     * @param rhythmus Runde 7: Rhythmus des Bündels ({@link FinanzMuster.Rhythmus}-Name); null = keins
     * @param monatlichBis P7: „Läuft bis“ einer monatlichen Buchung (letzter Monat inklusive); null = ohne Ende
     */
    public record Buchung(Long id, LocalDate datum, BigDecimal betrag, boolean einnahme, String rubrik, String notiz, boolean monatlich, boolean fix,
                          String buendel, String rhythmus, LocalDate monatlichBis) {
        public Buchung(Long id, LocalDate datum, BigDecimal betrag, boolean einnahme, String rubrik, String notiz, boolean monatlich, boolean fix,
                       String buendel, String rhythmus) {
            this(id, datum, betrag, einnahme, rubrik, notiz, monatlich, fix, buendel, rhythmus, null);
        }

        public Buchung(Long id, LocalDate datum, BigDecimal betrag, boolean einnahme, String rubrik, String notiz, boolean monatlich) {
            this(id, datum, betrag, einnahme, rubrik, notiz, monatlich, false, null, null);
        }
    }

    /** P7: Fehler, wenn „Läuft bis“ vor dem ersten Monat liegt. */
    public static final String ABO_ENDE_ZU_FRUEH = Sprache.t("„Läuft bis“ liegt vor dem ersten Monat.", "“Runs until” is before the first month.");

    /**
     * P7: Die EINE Regel der Ausrollung (Monatsansicht, Steuer, Prognose, Muster): Eine Buchung zählt in ihrem eigenen Monat; eine monatliche
     * danach jeden Monat bis einschließlich „Läuft bis“ (leer = ohne Ende).
     */
    public static boolean imMonat(Buchung b, java.time.YearMonth monat) {
        java.time.YearMonth erster = java.time.YearMonth.from(b.datum());
        return erster.equals(monat) || b.monatlich() && erster.isBefore(monat) && !beendetVor(b, monat);
    }

    /** P7: Ist die monatliche Buchung vor diesem Monat schon ausgelaufen (Monat nach „Läuft bis“)? Ohne „Läuft bis“ nie. */
    public static boolean beendetVor(Buchung b, java.time.YearMonth monat) {
        return b.monatlichBis() != null && monat.isAfter(java.time.YearMonth.from(b.monatlichBis()));
    }

    public record Monat(BigDecimal einnahmen, BigDecimal ausgaben, BigDecimal saldo, Map<String, BigDecimal> ausgabenJeRubrik, List<Buchung> buchungen) { }

    /**
     * Ein Monat: die Buchungen des Monats und die wiederkehrenden aus früheren Monaten (ab ihrem ersten Monat jeden Monat am selben Tag, höchstens
     * am letzten Tag des Monats; P7: bis „Läuft bis“, {@link #imMonat}). Beträge mit zwei Nachkommastellen.
     */
    public static Monat monat(List<Buchung> alle, java.time.YearMonth monat) {
        List<Buchung> drin = new ArrayList<>();
        for (Buchung b : alle) {
            if (java.time.YearMonth.from(b.datum()).equals(monat)) {
                drin.add(b);
            } else if (imMonat(b, monat)) {
                drin.add(new Buchung(b.id(), monat.atDay(Math.min(b.datum().getDayOfMonth(), monat.lengthOfMonth())), b.betrag(), b.einnahme(),
                        b.rubrik(), b.notiz(), true, b.fix(), b.buendel(), b.rhythmus(), b.monatlichBis()));
            }
        }
        drin.sort(Comparator.comparing(Buchung::datum));
        // Runde 9: Umbuchungen und Sparen stehen in der Liste, zählen aber nicht (FinanzKategorien.zaehlt)
        List<Buchung> zaehlen = drin.stream().filter(FinanzKategorien::zaehlt).toList();
        BigDecimal ein = summe(zaehlen.stream().filter(Buchung::einnahme).toList());
        BigDecimal aus = summe(zaehlen.stream().filter(b -> !b.einnahme()).toList());
        Map<String, BigDecimal> jeKat = new TreeMap<>();
        zaehlen.stream().filter(b -> !b.einnahme()).forEach(b -> jeKat.merge(b.rubrik(), b.betrag(), BigDecimal::add));
        return new Monat(ein, aus, ein.subtract(aus).setScale(2, RoundingMode.HALF_UP), jeKat, drin);
    }

    /** P6: Sparquote = Anteil des Saldos an den Einnahmen in Prozent, die eine Rechnung für Finanzen, Kennzahlen und Schnitt; null ohne Einnahmen. */
    public static Double sparquote(BigDecimal einnahmen, BigDecimal saldo) {
        return einnahmen.signum() <= 0 ? null : saldo.multiply(BigDecimal.valueOf(100)).divide(einnahmen, 10, RoundingMode.HALF_UP).doubleValue();
    }

    /** P6: Abweichung eines Werts von der Basis in Prozent (+ = mehr); null ohne Basis. */
    public static Double abweichungProzent(BigDecimal wert, BigDecimal basis) {
        return basis.signum() <= 0 ? null : (wert.doubleValue() - basis.doubleValue()) * 100 / basis.doubleValue();
    }

    private static BigDecimal summe(List<Buchung> liste) {
        return liste.stream().map(Buchung::betrag).reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2, RoundingMode.HALF_UP);
    }

    /** "1.234,50 €" mit Vorzeichen auf Wunsch. */
    public static String euro(BigDecimal betrag, boolean vorzeichen) {
        java.text.DecimalFormat f = new java.text.DecimalFormat("#,##0.00", java.text.DecimalFormatSymbols.getInstance(java.util.Locale.GERMAN));
        String text = f.format(betrag.abs()) + " €";
        if (!vorzeichen || betrag.signum() == 0) {
            return text;
        }
        return (betrag.signum() > 0 ? "+" : "−") + text;
    }

    // ---------------------------------------------------------------- Zahlen

    public static double runden(double wert, int stellen) {
        return BigDecimal.valueOf(wert).setScale(stellen, RoundingMode.HALF_UP).doubleValue();
    }

    /** "72,5" (deutsch, feste Stellen). */
    public static String zahl(double wert, int stellen) {
        return String.format(java.util.Locale.GERMAN, "%." + stellen + "f", wert);
    }

    /** "7 h 30 min" */
    public static String stunden(int minuten) {
        return minuten / 60 + " h " + String.format("%02d", minuten % 60) + " min";
    }
}
