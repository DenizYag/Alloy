package de.studienplaner.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Muster in den Buchungen (rein, ohne JavaFX und Spring): statt fester Kategorien zählen Empfänger und Verwendungszweck.
 * <ul>
 *   <li>Wiederkehrend: gleicher Empfänger (aus dem Text, ohne Nummern, Daten und Buchungsart), mindestens drei Mal, gleicher Abstand (Woche,
 *   Monat, Vierteljahr, Jahr) und fast gleicher Betrag. Von Hand als „monatlich“ markierte Buchungen zählen immer.</li>
 *   <li>Größte Empfänger: wohin in den letzten Tagen am meisten Geld ging.</li>
 *   <li>Bilanz: Saldo je Monat und die Summe darüber; Prognose = Schnitt der letzten vollen Monate fortgeschrieben.</li>
 *   <li>Schnitt: Einnahmen, Ausgaben und Saldo je Monat (für Tipps im Vermögensaufbau).</li>
 * </ul>
 */
public final class FinanzMuster {

    public enum Rhythmus {
        WOECHENTLICH(Sprache.t("wöchentlich", "weekly"), 7, 5, 9),
        MONATLICH(Sprache.t("monatlich", "monthly"), 30.44, 25, 36),
        VIERTELJAEHRLICH(Sprache.t("vierteljährlich", "quarterly"), 91.31, 80, 100),
        HALBJAEHRLICH(Sprache.t("halbjährlich", "every six months"), 182.62, 165, 200),
        JAEHRLICH(Sprache.t("jährlich", "yearly"), 365.25, 350, 380);

        private final String text;
        private final double tage;
        private final int von;
        private final int bis;

        Rhythmus(String text, double tage, int von, int bis) {
            this.text = text;
            this.tage = tage;
            this.von = von;
            this.bis = bis;
        }

        public String text() {
            return text;
        }

        /** Vierteljährlich und seltener: schon zwei Zahlungen reichen zum Erkennen. */
        boolean selten() {
            return tage > 60;
        }

        /** Der nächste Termin nach {@code d} (Monate als Kalendermonate, damit sich nichts verschiebt). */
        public LocalDate weiter(LocalDate d) {
            return switch (this) {
                case WOECHENTLICH -> d.plusWeeks(1);
                case MONATLICH -> d.plusMonths(1);
                case VIERTELJAEHRLICH -> d.plusMonths(3);
                case HALBJAEHRLICH -> d.plusMonths(6);
                case JAEHRLICH -> d.plusYears(1);
            };
        }

        static Rhythmus zu(long abstandTage) {
            for (Rhythmus r : values()) {
                if (abstandTage >= r.von && abstandTage <= r.bis) {
                    return r;
                }
            }
            return null;
        }
    }

    /** Eine wiederkehrende Zahlung; {@code jeMonat} rechnet den Betrag auf einen Monat um (wöchentlich × 4,35, jährlich ÷ 12). */
    public record Wiederkehrend(String name, BigDecimal betrag, boolean einnahme, Rhythmus rhythmus, LocalDate letzte, LocalDate naechste,
                                BigDecimal jeMonat) { }

    public record Empfaenger(String name, BigDecimal summe, int anzahl) { }

    /** Ein Monat der Bilanz: Saldo des Monats und die Summe seit dem ersten gezeigten Monat. */
    public record Bilanzpunkt(YearMonth monat, BigDecimal saldo, BigDecimal summe) { }

    /**
     * @param schnittSaldo Schnitt der letzten vollen Monate; null ohne vollen Monat
     * @param rechenweg    je Prognosemonat die Teile der Rechnung (fest rein, fest raus, veränderlich)
     */
    public record Bilanz(List<Bilanzpunkt> verlauf, List<Bilanzpunkt> prognose, BigDecimal schnittSaldo, int schnittMonate,
                         List<Prognosemonat> rechenweg) { }

    /** Ein Monat der Prognose mit Rechenweg: feste Einnahmen und Ausgaben (wiederkehrend), veränderlicher Schnitt, Saldo und Summe. */
    public record Prognosemonat(YearMonth monat, BigDecimal festEin, BigDecimal festAus, BigDecimal variabel, BigDecimal saldo, BigDecimal summe) { }

    /** Schnitt je Monat über die letzten vollen Monate mit Buchungen. */
    public record Schnitt(BigDecimal einnahmen, BigDecimal ausgaben, BigDecimal saldo, int monate) {
        /** Anteil des Saldos an den Einnahmen in Prozent (Sparquote); null ohne Einnahmen. */
        public Double sparquote() {
            return LebenRechnung.sparquote(einnahmen, saldo);
        }
    }

    private static final Set<String> FUELLWOERTER = Set.of("lastschrift", "folgelastschrift", "basislastschrift", "erstlastschrift", "sepa",
            "gutschrift", "überweisung", "ueberweisung", "dauerauftrag", "kartenzahlung", "karte", "girocard", "debitkarte", "visa", "mastercard",
            "zahlung", "online", "echtzeitüberweisung", "einzug", "abbuchung", "entgelt", "gmbh", "ag", "se", "co", "kg", "ohg", "ev", "e.v",
            "mandat", "mandatsref", "ref", "end", "to", "eref", "kref", "mref", "cred", "svwz", "abwa", "iban", "bic", "inkl", "und", "the", "of",
            "sagt", "danke", "fuer", "für", "ihr", "ihre", "kd", "nr", "kundennr", "rechnung", "vom", "am", "pp", "paypal", "europe", "s.a.r.l",
            "sarl", "bv", "ltd", "inc", "de", "com", "www", "ug", "haftungsbeschränkt",
            // Runde 6: Rechtsform-Reste („S.à r.l. et Cie, S.C.A.“), Karten- und Referenzwörter
            "et", "cie", "sca", "rl", "sa", "nv", "llc", "plc", "limited", "kartennr", "kartennummer", "referenz", "mandatsreferenz", "glaeubiger",
            "gläubiger", "terminal", "folgenr", "verfalld", "verfalldatum", "originalbetrag", "kurs", "umsatz", "buchung", "datum", "uhr", "einkauf",
            "bei", "zahlungsreferenz", "kundenreferenz", "verwendungszweck", "beguenstigter", "auftraggeber");
    private static final BigDecimal WOCHEN_JE_MONAT = new BigDecimal("4.35");
    private static final int MINDESTENS = 3;

    private FinanzMuster() {
    }

    /** Der Empfänger aus dem Buchungstext: die ersten zwei Wörter ohne Ziffern, Buchungsart und Rechtsform („netflix international“). */
    public static String schluessel(String text) {
        if (text == null) {
            return "";
        }
        List<String> woerter = new ArrayList<>();
        for (String w : text.toLowerCase(Locale.GERMAN).split("[^\\p{L}0-9]+")) {
            if (w.length() < 2 || w.chars().anyMatch(Character::isDigit) || FUELLWOERTER.contains(w)) {
                continue;
            }
            woerter.add(w);
            if (woerter.size() == 2) {
                break;
            }
        }
        return String.join(" ", woerter);
    }

    // bleibt deutsch: Buchungsarten (Bank-Stichwörter und ihre Namen) werden mit den Kontoauszügen verglichen
    private static final Map<String, String> BUCHUNGSARTEN = new java.util.LinkedHashMap<>();

    static {
        BUCHUNGSARTEN.put("dauerauftrag", "Dauerauftrag");
        BUCHUNGSARTEN.put("lastschrift", "Lastschrift");
        BUCHUNGSARTEN.put("kartenzahlung", "Kartenzahlung");
        BUCHUNGSARTEN.put("girocard", "Kartenzahlung");
        BUCHUNGSARTEN.put("debitkarte", "Kartenzahlung");
        BUCHUNGSARTEN.put("gutschrift", "Gutschrift");
        BUCHUNGSARTEN.put("überweisung", "Überweisung");
        BUCHUNGSARTEN.put("ueberweisung", "Überweisung");
        BUCHUNGSARTEN.put("bargeld", "Bargeld");
        BUCHUNGSARTEN.put("geldautomat", "Bargeld");
    }

    /**
     * Wer: der Empfänger oder Absender als Name („Rewe Markt“); bei einer PayPal-Zahlung ohne erkennbaren Händler „PayPal“; „Ohne Namen“, wenn
     * der Text nichts hergibt. Dieselbe Regel gilt für „Wer“ in der Liste und für die größten Ausgaben.
     */
    public static String wer(String text) {
        String s = schluessel(text);
        if (s.isEmpty() && text != null && text.toLowerCase(Locale.GERMAN).contains("paypal")) {
            return "PayPal";
        }
        return anzeigename(s);
    }

    /**
     * Wofür, kurz: bis zu vier sprechende Wörter des Verwendungszwecks (ohne Empfänger, Buchungsart, Nummern, Daten, IBAN, Kartennummern,
     * Referenzen und Kürzel wie EREF); leer, wenn nichts übrig bleibt. Beispiel: „Monatsbeitrag Fitness“. Seit Runde 6 ohne Buchungsart.
     */
    public static String zweck(String text) {
        if (text == null || text.isBlank()) {
            return "";
        }
        Set<String> name = new java.util.HashSet<>(List.of(schluessel(text).split(" "))); // Set.of wirft bei doppelten Wörtern
        List<String> woerter = new ArrayList<>();
        for (String w : text.split("[^\\p{L}0-9]+")) {
            String k = w.toLowerCase(Locale.GERMAN);
            if (k.length() < 3 || k.chars().anyMatch(Character::isDigit) || FUELLWOERTER.contains(k) || name.contains(k) || BUCHUNGSARTEN.containsKey(k)
                    || woerter.stream().anyMatch(x -> x.equalsIgnoreCase(k)) || w.equals(w.toUpperCase(Locale.GERMAN)) && w.length() <= 4) {
                continue; // kurze Großbuchstaben-Kürzel (EREF, SVWZ, ABWA) sagen nichts
            }
            woerter.add(Character.toUpperCase(w.charAt(0)) + w.substring(1).toLowerCase(Locale.GERMAN));
            if (woerter.size() == 4) {
                break;
            }
        }
        return String.join(" ", woerter);
    }

    private static final java.time.format.DateTimeFormatter MONAT_JAHR = java.time.format.DateTimeFormatter.ofPattern("MMMM yyyy", Sprache.locale());
    private static final java.time.format.DateTimeFormatter MONAT_KURZ = java.time.format.DateTimeFormatter.ofPattern("MMM", Sprache.locale());
    private static final java.time.format.DateTimeFormatter MONAT_KURZ_JAHR = java.time.format.DateTimeFormatter.ofPattern("MMM yyyy", Sprache.locale());

    /** Monat eines Kontoauszugs: „Oktober 2026“, über zwei Monate „Okt.–Nov. 2026“, über den Jahreswechsel „Dez. 2025–Jan. 2026“. */
    public static String zeitraumText(LocalDate von, LocalDate bis) {
        YearMonth a = YearMonth.from(von);
        YearMonth b = YearMonth.from(bis == null ? von : bis);
        if (a.equals(b)) {
            return MONAT_JAHR.format(a);
        }
        return (a.getYear() == b.getYear() ? MONAT_KURZ.format(a) : MONAT_KURZ_JAHR.format(a)) + "–" + MONAT_KURZ_JAHR.format(b);
    }

    /** Wie weit die Liste der Buchungen reicht: ein Monat, ein Vierteljahr, ein Jahr oder alles. */
    public enum Spanne {
        MONAT(Sprache.t("Monat", "Month")), QUARTAL(Sprache.t("Quartal", "Quarter")), JAHR(Sprache.t("Jahr", "Year")), ALLES(Sprache.t("Alles", "All"));

        private final String text;

        Spanne(String text) {
            this.text = text;
        }

        public String text() {
            return text;
        }
    }

    /** Erster und letzter Monat einer Spanne um den Monat {@code anker}; bei ALLES vom ersten bis zum letzten Monat mit Buchung. */
    public static YearMonth[] bereich(Spanne spanne, YearMonth anker, List<LebenRechnung.Buchung> alle) {
        return switch (spanne) {
            case MONAT -> new YearMonth[] {anker, anker};
            case QUARTAL -> {
                YearMonth von = YearMonth.of(anker.getYear(), (anker.getMonthValue() - 1) / 3 * 3 + 1);
                yield new YearMonth[] {von, von.plusMonths(2)};
            }
            case JAHR -> new YearMonth[] {YearMonth.of(anker.getYear(), 1), YearMonth.of(anker.getYear(), 12)};
            case ALLES -> new YearMonth[] {
                    alle.stream().map(b -> YearMonth.from(b.datum())).min(YearMonth::compareTo).orElse(anker),
                    alle.stream().map(b -> YearMonth.from(b.datum())).max(YearMonth::compareTo).orElse(anker)};
        };
    }

    /** Der Anker einen Schritt weiter (richtung +1) oder zurück (−1): ein Monat, drei Monate oder ein Jahr; ALLES bleibt. */
    public static YearMonth schritt(Spanne spanne, YearMonth anker, int richtung) {
        return switch (spanne) {
            case MONAT -> anker.plusMonths(richtung);
            case QUARTAL -> anker.plusMonths(3L * richtung);
            case JAHR -> anker.plusYears(richtung);
            case ALLES -> anker;
        };
    }

    /**
     * Runde 7: Der nächste Zeitraum mit Buchungen in Richtung {@code richtung} (−1 zurück, +1 vor); leer, wenn es dort keinen mehr gibt (der
     * Pfeil ist dann gesperrt). Leere Monate dazwischen werden übersprungen.
     */
    public static java.util.Optional<YearMonth> naechsterMitBuchungen(Spanne spanne, YearMonth anker, int richtung, List<LebenRechnung.Buchung> alle) {
        if (spanne == Spanne.ALLES || alle.isEmpty()) {
            return java.util.Optional.empty();
        }
        YearMonth erster = alle.stream().map(b -> YearMonth.from(b.datum())).min(YearMonth::compareTo).orElseThrow();
        YearMonth letzter = alle.stream().map(b -> YearMonth.from(b.datum())).max(YearMonth::compareTo).orElseThrow();
        YearMonth m = schritt(spanne, anker, richtung);
        while (richtung < 0 ? !bereich(spanne, m, alle)[1].isBefore(erster) : !bereich(spanne, m, alle)[0].isAfter(letzter)) {
            YearMonth[] b = bereich(spanne, m, alle);
            if (alle.stream().map(x -> YearMonth.from(x.datum())).anyMatch(x -> !x.isBefore(b[0]) && !x.isAfter(b[1]))) {
                return java.util.Optional.of(m);
            }
            m = schritt(spanne, m, richtung);
        }
        return java.util.Optional.empty();
    }

    /** Überschrift einer Spanne: „Oktober 2026“, „4. Quartal 2026“, „2026“, „Alle Buchungen“. */
    public static String spanneText(Spanne spanne, YearMonth anker) {
        return switch (spanne) {
            case MONAT -> MONAT_JAHR.format(anker);
            case QUARTAL -> Sprache.englisch() ? "Q" + ((anker.getMonthValue() - 1) / 3 + 1) + " " + anker.getYear()
                    : ((anker.getMonthValue() - 1) / 3 + 1) + ". Quartal " + anker.getYear();
            case JAHR -> String.valueOf(anker.getYear());
            case ALLES -> Sprache.t("Alle Buchungen", "All entries");
        };
    }

    /** Alle Monate von {@code von} bis {@code bis} zusammen (wiederkehrende Buchungen je Monat wie in {@link LebenRechnung#monat}). */
    public static LebenRechnung.Monat zeitraum(List<LebenRechnung.Buchung> alle, YearMonth von, YearMonth bis) {
        BigDecimal ein = BigDecimal.ZERO;
        BigDecimal aus = BigDecimal.ZERO;
        Map<String, BigDecimal> jeKat = new java.util.TreeMap<>();
        List<LebenRechnung.Buchung> drin = new ArrayList<>();
        for (YearMonth m = von; !m.isAfter(bis); m = m.plusMonths(1)) {
            LebenRechnung.Monat x = LebenRechnung.monat(alle, m);
            ein = ein.add(x.einnahmen());
            aus = aus.add(x.ausgaben());
            x.ausgabenJeRubrik().forEach((k, v) -> jeKat.merge(k, v, BigDecimal::add));
            drin.addAll(x.buchungen());
        }
        drin.sort(Comparator.comparing(LebenRechnung.Buchung::datum).reversed());
        return new LebenRechnung.Monat(ein, aus, ein.subtract(aus).setScale(2, RoundingMode.HALF_UP), jeKat, drin);
    }

    /** „netflix international“ → „Netflix International“. */
    public static String anzeigename(String schluessel) {
        if (schluessel.isEmpty()) {
            return "Ohne Namen"; // bleibt deutsch: wird unten mit equals verglichen
        }
        StringBuilder b = new StringBuilder();
        for (String w : schluessel.split(" ")) {
            b.append(b.isEmpty() ? "" : " ").append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
        }
        return b.toString();
    }

    /**
     * Wiederkehrende Zahlungen, die noch laufen (letzte höchstens zwei Abstände her), größter Betrag je Monat zuerst. Runde 6: gleicher Empfänger
     * ({@link #wer}), Betrag darf um 15 % (mindestens 2 €) schwanken, das Datum um einige Tage (Fenster des Rhythmus); wöchentlich und monatlich
     * ab drei Zahlungen, vierteljährlich, halbjährlich und jährlich schon ab zwei. Der Betrag ist der Durchschnitt.
     */
    public static List<Wiederkehrend> wiederkehrend(List<LebenRechnung.Buchung> alle, LocalDate heute) {
        // Runde 7: was ganz in einem Fixkosten-Bündel steckt, zeigt die Tabelle als Bündel, nicht noch einmal einzeln
        return erkannt(alle, heute).stream().filter(e -> e.getValue().stream().anyMatch(b -> b.buendel() == null)).map(Map.Entry::getKey).toList();
    }

    /** Die erkannten Zahlungen mit den Buchungen, aus denen sie erkannt wurden (die Prognose rechnet diese getrennt). */
    private static List<Map.Entry<Wiederkehrend, List<LebenRechnung.Buchung>>> erkannt(List<LebenRechnung.Buchung> alle, LocalDate heute) {
        Map<String, List<LebenRechnung.Buchung>> gruppen = new LinkedHashMap<>();
        for (LebenRechnung.Buchung b : alle) {
            String w = wer(b.notiz() != null && !b.notiz().isBlank() ? b.notiz() : b.rubrik());
            if (!"Ohne Namen".equals(w) && FinanzKategorien.zaehlt(b)) { // Runde 9: Umbuchung und Sparen sind keine festen Zahlungen
                gruppen.computeIfAbsent((b.einnahme() ? "+" : "-") + w, k -> new ArrayList<>()).add(b);
            }
        }
        List<Map.Entry<Wiederkehrend, List<LebenRechnung.Buchung>>> liste = new ArrayList<>();
        for (Map.Entry<String, List<LebenRechnung.Buchung>> g : gruppen.entrySet()) {
            List<LebenRechnung.Buchung> b = new ArrayList<>(g.getValue());
            b.sort(Comparator.comparing(LebenRechnung.Buchung::datum));
            boolean einnahme = g.getKey().startsWith("+");
            String name = g.getKey().substring(1);
            LebenRechnung.Buchung letzte = b.get(b.size() - 1);
            if (b.stream().anyMatch(LebenRechnung.Buchung::monatlich)) {
                LebenRechnung.Buchung m = b.stream().filter(LebenRechnung.Buchung::monatlich).reduce((x, y) -> y).orElseThrow();
                LocalDate naechste = naechsteMonatlich(m.datum(), heute);
                if (!LebenRechnung.beendetVor(m, YearMonth.from(naechste))) { // P7: ein beendetes Abo kommt nicht wieder
                    liste.add(Map.entry(neu(name, m.betrag(), einnahme, Rhythmus.MONATLICH, naechste), b));
                }
                continue;
            }
            if (b.size() < 2) {
                continue;
            }
            List<Long> abstaende = new ArrayList<>();
            for (int i = 1; i < b.size(); i++) {
                abstaende.add(ChronoUnit.DAYS.between(b.get(i - 1).datum(), b.get(i).datum()));
            }
            Rhythmus r = Rhythmus.zu(median(abstaende));
            List<BigDecimal> betraege = b.stream().map(LebenRechnung.Buchung::betrag).sorted().toList();
            BigDecimal mitte = betraege.get(betraege.size() / 2);
            boolean gleich = betraege.stream().allMatch(x -> x.subtract(mitte).abs().compareTo(mitte.multiply(SCHWANKUNG).max(new BigDecimal("2"))) <= 0);
            // ein ausgelassener Monat stört nicht; seltene Rhythmen reichen schon mit einem passenden Abstand
            long passend = r == null ? 0 : abstaende.stream().filter(a -> Rhythmus.zu(a) == r).count();
            if (r == null || !gleich || passend < (r.selten() ? 1 : MINDESTENS - 1)) {
                continue;
            }
            if (ChronoUnit.DAYS.between(letzte.datum(), heute) > 2 * r.tage + 5) {
                continue; // läuft nicht mehr (gekündigt)
            }
            LocalDate naechste = r.weiter(letzte.datum());
            while (naechste.isBefore(heute)) {
                naechste = r.weiter(naechste);
            }
            BigDecimal schnitt = betraege.stream().reduce(BigDecimal.ZERO, BigDecimal::add).divide(BigDecimal.valueOf(betraege.size()), 2, RoundingMode.HALF_UP);
            liste.add(Map.entry(neu(name, schnitt, einnahme, r, naechste), b));
        }
        liste.sort(Comparator.comparing((Map.Entry<Wiederkehrend, List<LebenRechnung.Buchung>> e) -> e.getKey().einnahme())
                .thenComparing(e -> e.getKey().jeMonat(), Comparator.reverseOrder()));
        return liste;
    }

    private static final BigDecimal SCHWANKUNG = new BigDecimal("0.15");

    private static Wiederkehrend neu(String name, BigDecimal betrag, boolean einnahme, Rhythmus r, LocalDate naechste) {
        BigDecimal jeMonat = switch (r) {
            case WOECHENTLICH -> betrag.multiply(WOCHEN_JE_MONAT);
            case MONATLICH -> betrag;
            case VIERTELJAEHRLICH -> betrag.divide(BigDecimal.valueOf(3), 2, RoundingMode.HALF_UP);
            case HALBJAEHRLICH -> betrag.divide(BigDecimal.valueOf(6), 2, RoundingMode.HALF_UP);
            case JAEHRLICH -> betrag.divide(BigDecimal.valueOf(12), 2, RoundingMode.HALF_UP);
        };
        return new Wiederkehrend(name, betrag.setScale(2, RoundingMode.HALF_UP), einnahme, r, naechste.minusDays(Math.round(r.tage)), naechste,
                jeMonat.setScale(2, RoundingMode.HALF_UP));
    }

    private static LocalDate naechsteMonatlich(LocalDate erste, LocalDate heute) {
        YearMonth m = YearMonth.from(heute);
        LocalDate d = m.atDay(Math.min(erste.getDayOfMonth(), m.lengthOfMonth()));
        if (d.isBefore(heute)) {
            m = m.plusMonths(1);
            d = m.atDay(Math.min(erste.getDayOfMonth(), m.lengthOfMonth()));
        }
        return d;
    }

    private static long median(List<Long> werte) {
        List<Long> s = werte.stream().sorted().toList();
        return s.get(s.size() / 2);
    }

    /** Summe aller Monate: wiederkehrende Ausgaben bzw. Einnahmen je Monat. */
    public static BigDecimal jeMonat(List<Wiederkehrend> liste, boolean einnahmen) {
        return liste.stream().filter(w -> w.einnahme() == einnahmen).map(Wiederkehrend::jeMonat).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /**
     * Wohin in den letzten {@code tage} Tagen am meisten Geld ging: nur einzelne Ausgaben (Runde 7: ohne wiederkehrende Zahlungen und ohne
     * Fixkosten, die stehen schon in der Tabelle darüber).
     */
    public static List<Empfaenger> groessteAusgaben(List<LebenRechnung.Buchung> alle, LocalDate heute, int tage, int anzahl) {
        return groessteAusgaben(alle, heute, tage, anzahl, java.util.Set.of());
    }

    /** Runde 8: wie oben ohne die Namen in {@code ohne} (vom Nutzer entfernt); der nächstgrößte rückt nach. */
    public static List<Empfaenger> groessteAusgaben(List<LebenRechnung.Buchung> alle, LocalDate heute, int tage, int anzahl, java.util.Set<String> ohne) {
        java.util.Set<LebenRechnung.Buchung> regelmaessig = new java.util.HashSet<>();
        erkannt(alle, heute).forEach(e -> regelmaessig.addAll(e.getValue()));
        Map<String, BigDecimal> summe = new LinkedHashMap<>();
        Map<String, Integer> zahl = new LinkedHashMap<>();
        for (LebenRechnung.Buchung b : alle) {
            if (b.einnahme() || b.fix() || !FinanzKategorien.zaehlt(b) || regelmaessig.contains(b) || b.datum().isAfter(heute)
                    || !b.datum().isAfter(heute.minusDays(tage))) {
                continue;
            }
            String s = wer(b.notiz() != null && !b.notiz().isBlank() ? b.notiz() : b.rubrik()); // Runde 6: wie „Wer“ in der Liste
            summe.merge(s, b.betrag(), BigDecimal::add);
            zahl.merge(s, 1, Integer::sum);
        }
        return summe.entrySet().stream().filter(e -> !ohne.contains(e.getKey()))
                .sorted(Map.Entry.<String, BigDecimal>comparingByValue().reversed()).limit(anzahl)
                .map(e -> new Empfaenger(e.getKey(), e.getValue().setScale(2, RoundingMode.HALF_UP), zahl.get(e.getKey()))).toList();
    }

    /**
     * Bilanz über die letzten {@code monate} Monate bis {@code bis} (ab dem ersten Monat mit Buchungen) und eine Prognose über {@code prognose}
     * Monate. Rechenweg der Prognose (Runde 6) je Monat:
     * <ol>
     *   <li>fest: alle erkannten wiederkehrenden Zahlungen und Einnahmen, die in diesem Monat fällig sind (auch vierteljährliche, halbjährliche und
     *   jährliche genau in ihrem Monat);</li>
     *   <li>veränderlich: der Schnitt der übrigen Buchungen (ohne die wiederkehrenden) der letzten bis zu drei vollen Monate vor {@code bis};</li>
     *   <li>der erste Prognosemonat bekommt dazu, was im laufenden Monat nach dem Stand noch fest fällig ist.</li>
     * </ol>
     */
    public static Bilanz bilanz(List<LebenRechnung.Buchung> alle, YearMonth bis, int monate, int prognose) {
        List<Bilanzpunkt> verlauf = new ArrayList<>();
        if (alle.isEmpty()) {
            return new Bilanz(verlauf, List.of(), null, 0, List.of());
        }
        YearMonth erster = alle.stream().map(b -> YearMonth.from(b.datum())).min(Comparator.naturalOrder()).orElseThrow();
        YearMonth start = bis.minusMonths(monate - 1L).isBefore(erster) ? erster : bis.minusMonths(monate - 1L);
        BigDecimal summe = BigDecimal.ZERO;
        for (YearMonth m = start; !m.isAfter(bis); m = m.plusMonths(1)) {
            BigDecimal saldo = LebenRechnung.monat(alle, m).saldo();
            summe = summe.add(saldo);
            verlauf.add(new Bilanzpunkt(m, saldo, summe));
        }
        Schnitt s = schnitt(alle, bis, 3);
        if (s.monate() == 0 || prognose <= 0) {
            return new Bilanz(verlauf, List.of(), s.monate() > 0 ? s.saldo() : null, s.monate(), List.of());
        }
        // Stand: Ende des Monats bis (oder heute, wenn das früher ist): fällig ist, was danach kommt
        LocalDate stand = alle.stream().map(LebenRechnung.Buchung::datum).filter(d -> !YearMonth.from(d).isAfter(bis)).max(Comparator.naturalOrder())
                .orElse(bis.atEndOfMonth());
        List<Map.Entry<Wiederkehrend, List<LebenRechnung.Buchung>>> fest = erkannt(alle, stand);
        java.util.Set<LebenRechnung.Buchung> festeBuchungen = new java.util.HashSet<>();
        fest.forEach(e -> festeBuchungen.addAll(e.getValue()));
        List<LebenRechnung.Buchung> uebrige = alle.stream().filter(b -> !festeBuchungen.contains(b)).toList();
        BigDecimal variabel = schnittSaldoUeber(alle, uebrige, bis);
        List<Bilanzpunkt> vorschau = new ArrayList<>();
        List<Prognosemonat> rechenweg = new ArrayList<>();
        BigDecimal weiter = summe;
        for (int i = 1; i <= prognose; i++) {
            YearMonth m = bis.plusMonths(i);
            BigDecimal ein = BigDecimal.ZERO;
            BigDecimal aus = BigDecimal.ZERO;
            for (Map.Entry<Wiederkehrend, List<LebenRechnung.Buchung>> e : fest) {
                Wiederkehrend w = e.getKey();
                YearMonth monat = m;
                if (e.getValue().stream().filter(LebenRechnung.Buchung::monatlich).reduce((x, y) -> y)
                        .filter(abo -> LebenRechnung.beendetVor(abo, monat)).isPresent()) {
                    continue; // P7: das Abo ist ausgelaufen
                }
                int anzahl = faelligIn(w, i == 1 ? stand.plusDays(1) : m.atDay(1), m.atEndOfMonth());
                BigDecimal betrag = w.betrag().multiply(BigDecimal.valueOf(anzahl));
                if (w.einnahme()) {
                    ein = ein.add(betrag);
                } else {
                    aus = aus.add(betrag);
                }
            }
            BigDecimal saldo = ein.subtract(aus).add(variabel).setScale(2, RoundingMode.HALF_UP);
            weiter = weiter.add(saldo);
            vorschau.add(new Bilanzpunkt(m, saldo, weiter));
            rechenweg.add(new Prognosemonat(m, ein.setScale(2, RoundingMode.HALF_UP), aus.setScale(2, RoundingMode.HALF_UP), variabel, saldo, weiter));
        }
        return new Bilanz(verlauf, vorschau, s.saldo(), s.monate(), rechenweg);
    }

    /** Wie weit die Prognose in den letzten Monaten im Schnitt danebenlag (Betrag je Monat) und über wie viele Monate nachgerechnet. */
    public record Genauigkeit(BigDecimal abweichung, int monate) { }

    /**
     * Runde 7: Wie genau ist die Prognose? Nachgerechnet für die letzten bis zu {@code hoechstens} vollen Monate vor {@code stand}: Für jeden
     * Monat rechnet {@link #bilanz} nur mit den Buchungen davor eine Prognose für genau diesen Monat; verglichen wird mit dem echten Saldo.
     * Ergebnis ist der Schnitt der Abweichungen. Leer, wenn sich weniger als zwei Monate nachrechnen lassen.
     */
    public static java.util.Optional<Genauigkeit> genauigkeit(List<LebenRechnung.Buchung> alle, YearMonth stand, int hoechstens) {
        List<BigDecimal> daneben = new ArrayList<>();
        for (int i = 1; i <= hoechstens; i++) {
            YearMonth m = stand.minusMonths(i);
            LocalDate grenze = m.atDay(1);
            List<LebenRechnung.Buchung> vorher = alle.stream().filter(b -> b.datum().isBefore(grenze)).toList();
            if (vorher.isEmpty() || LebenRechnung.monat(alle, m).buchungen().isEmpty()) {
                continue;
            }
            Bilanz b = bilanz(vorher, m.minusMonths(1), 12, 1);
            if (!b.prognose().isEmpty()) {
                daneben.add(b.prognose().get(0).saldo().subtract(LebenRechnung.monat(alle, m).saldo()).abs());
            }
        }
        if (daneben.size() < 2) {
            return java.util.Optional.empty();
        }
        BigDecimal schnitt = daneben.stream().reduce(BigDecimal.ZERO, BigDecimal::add).divide(BigDecimal.valueOf(daneben.size()), 0, RoundingMode.HALF_UP);
        return java.util.Optional.of(new Genauigkeit(schnitt, daneben.size()));
    }

    /** Schnitt des Saldos der übrigen Buchungen über dieselben vollen Monate wie {@link #schnitt} (nur Monate mit Buchungen überhaupt). */
    private static BigDecimal schnittSaldoUeber(List<LebenRechnung.Buchung> alle, List<LebenRechnung.Buchung> uebrige, YearMonth bis) {
        BigDecimal summe = BigDecimal.ZERO;
        int n = 0;
        for (int i = 1; i <= 3; i++) {
            YearMonth m = bis.minusMonths(i);
            if (LebenRechnung.monat(alle, m).buchungen().isEmpty()) {
                continue;
            }
            summe = summe.add(LebenRechnung.monat(uebrige, m).saldo());
            n++;
        }
        return n == 0 ? BigDecimal.ZERO : summe.divide(BigDecimal.valueOf(n), 2, RoundingMode.HALF_UP);
    }

    /** Wie oft eine wiederkehrende Zahlung zwischen {@code von} und {@code bis} (einschließlich) fällig ist. */
    static int faelligIn(Wiederkehrend w, LocalDate von, LocalDate bis) {
        int n = 0;
        for (LocalDate d = w.naechste(); !d.isAfter(bis); d = w.rhythmus().weiter(d)) {
            if (!d.isBefore(von)) {
                n++;
            }
        }
        return n;
    }

    /**
     * Bis wann die Daten reichen: heute, außer die letzte Buchung ist älter (zum Beispiel nur Kontoauszüge von vor zwei Jahren). Dann zählt der Tag
     * der letzten Buchung, damit Bilanz, wiederkehrende Zahlungen und größte Ausgaben nicht leer sind.
     */
    public static LocalDate stand(List<LebenRechnung.Buchung> alle, LocalDate heute) {
        return alle.stream().map(LebenRechnung.Buchung::datum).filter(d -> !d.isAfter(heute)).max(Comparator.naturalOrder())
                .filter(letzte -> letzte.isBefore(heute.minusDays(31))).orElse(heute);
    }

    /** Die Daten sind alt (neueste Buchung mehr als einen Monat vor heute): die Seite sagt es dazu. */
    public static boolean veraltet(LocalDate stand, LocalDate heute) {
        return stand.isBefore(heute.minusDays(31));
    }

    /** Runde 8: die Zeiträume der Auswertung, die man wählen kann. */
    public static final List<Integer> LETZTE_MONATE = List.of(3, 6, 12);

    /**
     * Runde 8: Zeiträume der Auswertung, nur mit Buchungen: „Letzte 3/6/12 Monate“ (bis zum Stand, ab dem 1. des ersten Monats), jedes Jahr
     * und jeder Monat mit Buchungen (neueste zuerst). Leer ohne Buchungen.
     */
    public static List<Zeitraeume.Zeitraum> auswertungZeitraeume(List<LebenRechnung.Buchung> alle, LocalDate stand) {
        List<Zeitraeume.Zeitraum> wahl = new ArrayList<>();
        if (alle.isEmpty()) {
            return wahl;
        }
        for (int n : LETZTE_MONATE) {
            Zeitraeume.Zeitraum z = new Zeitraeume.Zeitraum(Sprache.t("Letzte " + n + " Monate", "Last " + n + " months"), YearMonth.from(stand).minusMonths(n - 1L).atDay(1), stand);
            if (alle.stream().anyMatch(b -> z.enthaelt(b.datum()))) {
                wahl.add(z);
            }
        }
        for (int jahr : jahre(alle)) {
            wahl.add(new Zeitraeume.Zeitraum(String.valueOf(jahr), LocalDate.of(jahr, 1, 1), LocalDate.of(jahr, 12, 31)));
        }
        java.time.format.DateTimeFormatter monat = java.time.format.DateTimeFormatter.ofPattern("MMMM yyyy", Sprache.locale());
        alle.stream().map(b -> YearMonth.from(b.datum())).distinct().sorted(Comparator.reverseOrder())
                .forEach(m -> wahl.add(new Zeitraeume.Zeitraum(monat.format(m), m.atDay(1), m.atEndOfMonth())));
        return wahl;
    }

    /**
     * P6: der gewählte Zeitraum der Auswertung bis zum Stand der Daten.
     *
     * @param ende    letzter Tag: Ende des Zeitraums, höchstens der Stand
     * @param aktuell der Zeitraum reicht bis in den Monat des Stands (dann mit Prognose)
     * @param drin    Buchungen im Zeitraum bis zum Ende
     * @param bisEnde alle Buchungen bis zum Ende
     * @param schnitt Schnitt über die vollen Monate des Zeitraums (ohne laufenden Monat)
     */
    public record Ausschnitt(LocalDate ende, YearMonth bis, int monate, int tage, boolean aktuell, List<LebenRechnung.Buchung> drin,
                             List<LebenRechnung.Buchung> bisEnde, Schnitt schnitt) { }

    public static Ausschnitt ausschnitt(List<LebenRechnung.Buchung> alle, Zeitraeume.Zeitraum z, LocalDate stand) {
        LocalDate ende = z.bis().isAfter(stand) ? stand : z.bis();
        YearMonth bis = YearMonth.from(ende);
        int monate = (int) ChronoUnit.MONTHS.between(YearMonth.from(z.von()), bis) + 1;
        boolean aktuell = !YearMonth.from(z.bis()).isBefore(YearMonth.from(stand));
        List<LebenRechnung.Buchung> drin = alle.stream().filter(b -> z.enthaelt(b.datum()) && !b.datum().isAfter(ende)).toList();
        List<LebenRechnung.Buchung> bisEnde = alle.stream().filter(b -> !b.datum().isAfter(ende)).toList();
        int tage = (int) ChronoUnit.DAYS.between(z.von(), ende) + 1;
        return new Ausschnitt(ende, bis, monate, tage, aktuell, drin, bisEnde,
                schnitt(alle, aktuell ? bis : bis.plusMonths(1), aktuell ? monate - 1 : monate));
    }

    /** Die Jahre mit Buchungen, neuestes zuerst (Auswahl des Zeitraums). */
    public static List<Integer> jahre(List<LebenRechnung.Buchung> alle) {
        return alle.stream().map(b -> b.datum().getYear()).distinct().sorted(Comparator.reverseOrder()).toList();
    }

    /** Runde 9: was laut Kontoauszug im Schnitt je Monat gespart wird (Kategorie Sparen, raus minus zurück), über dieselben Monate wie {@link #schnitt}. */
    public static BigDecimal gespart(List<LebenRechnung.Buchung> alle, YearMonth jetzt, int monate) {
        BigDecimal summe = BigDecimal.ZERO;
        int n = 0;
        for (int i = 1; i <= monate; i++) {
            LebenRechnung.Monat m = LebenRechnung.monat(alle, jetzt.minusMonths(i));
            if (m.buchungen().isEmpty()) {
                continue;
            }
            n++;
            for (LebenRechnung.Buchung b : m.buchungen()) {
                if (FinanzKategorien.SPAREN.equalsIgnoreCase(b.rubrik())) {
                    summe = b.einnahme() ? summe.subtract(b.betrag()) : summe.add(b.betrag());
                }
            }
        }
        return n == 0 ? BigDecimal.ZERO : summe.divide(BigDecimal.valueOf(n), 2, RoundingMode.HALF_UP);
    }

    /** Schnitt je Monat über bis zu {@code monate} volle Monate vor {@code jetzt} (der laufende Monat zählt nicht), nur Monate mit Buchungen. */
    public static Schnitt schnitt(List<LebenRechnung.Buchung> alle, YearMonth jetzt, int monate) {
        BigDecimal ein = BigDecimal.ZERO;
        BigDecimal aus = BigDecimal.ZERO;
        int n = 0;
        for (int i = 1; i <= monate; i++) {
            LebenRechnung.Monat m = LebenRechnung.monat(alle, jetzt.minusMonths(i));
            if (m.buchungen().isEmpty()) {
                continue;
            }
            ein = ein.add(m.einnahmen());
            aus = aus.add(m.ausgaben());
            n++;
        }
        if (n == 0) {
            return new Schnitt(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, 0);
        }
        BigDecimal teiler = BigDecimal.valueOf(n);
        BigDecimal e = ein.divide(teiler, 2, RoundingMode.HALF_UP);
        BigDecimal a = aus.divide(teiler, 2, RoundingMode.HALF_UP);
        return new Schnitt(e, a, e.subtract(a), n);
    }
}
