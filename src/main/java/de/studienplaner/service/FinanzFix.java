package de.studienplaner.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Runde 7: Fixkosten (rein, ohne JavaFX und Spring). Eine Buchung mit Haken „Fix“ gehört zu den Fixkosten. Gleiche Zahlungen (gleicher
 * Empfänger, Betrag höchstens {@link #TOLERANZ} anders) sind ein {@link Posten}, z. B. „Amazon, etwa 25 €, 4 Buchungen“. Mehrere Posten lassen
 * sich zu einem {@link Buendel} mit Namen und Rhythmus zusammenführen („Katzenfutter (2)“); sein Betrag ist die Summe der Posten.
 */
public final class FinanzFix {

    /** Ein Betrag gehört zum Posten, wenn er höchstens 15 % vom Schnitt abweicht (wie bei den wiederkehrenden Zahlungen). */
    public static final double TOLERANZ = 0.15;
    /** Tage im Monat, die als „ähnlicher Tag“ gelten. */
    public static final int TAG_NAH = 3;
    public static final int NAME_MAX = 60;

    private FinanzFix() {
    }

    /**
     * @param name     Empfänger (wie „Wer“)
     * @param betrag   Schnitt der Buchungen
     * @param tag      typischer Tag im Monat (Median)
     * @param ids      die Buchungen
     */
    public record Posten(String name, BigDecimal betrag, boolean einnahme, int tag, List<Long> ids) {
        public int anzahl() {
            return ids.size();
        }
    }

    /** @param sachen Anzahl der Posten im Bündel; betrag = Summe ihrer Schnitte */
    public record Buendel(String name, FinanzMuster.Rhythmus rhythmus, int sachen, BigDecimal betrag, boolean einnahme, List<Long> ids,
                          java.time.LocalDate letzte) {
        /** Runde 9: nur der Name; wie viel drin steckt, sagt die Marke ({@link #marke()}). */
        public String anzeige() {
            return name;
        }

        /** Runde 9: die kleine graue Marke neben dem Namen, „Bündel · 2 Posten“. */
        public String marke() {
            return Sprache.t("Bündel · " + sachen + " Posten", "Bundle · " + sachen + " items");
        }

        /** Als Zeile der Tabelle „Wiederkehrende Zahlungen“ (Betrag je Rhythmus, umgerechnet auf einen Monat). */
        public FinanzMuster.Wiederkehrend zeile() {
            BigDecimal jeMonat = switch (rhythmus) {
                case WOECHENTLICH -> betrag.multiply(new BigDecimal("4.35"));
                case MONATLICH -> betrag;
                case VIERTELJAEHRLICH -> betrag.divide(BigDecimal.valueOf(3), 2, RoundingMode.HALF_UP);
                case HALBJAEHRLICH -> betrag.divide(BigDecimal.valueOf(6), 2, RoundingMode.HALF_UP);
                case JAEHRLICH -> betrag.divide(BigDecimal.valueOf(12), 2, RoundingMode.HALF_UP);
            };
            return new FinanzMuster.Wiederkehrend(anzeige(), betrag, einnahme, rhythmus, letzte, rhythmus.weiter(letzte),
                    jeMonat.setScale(2, RoundingMode.HALF_UP));
        }
    }

    /** Zwei oder mehr Posten, die zusammenpassen könnten; {@code grund}: „ähnlicher Tag“, „ähnlicher Betrag“ oder beides. */
    public record Vorschlag(List<Posten> posten, String grund) { }

    private static String wer(LebenRechnung.Buchung b) {
        return FinanzMuster.wer(b.notiz() != null && !b.notiz().isBlank() ? b.notiz() : b.rubrik());
    }

    private static boolean nah(BigDecimal a, BigDecimal schnitt) {
        return schnitt.signum() != 0 && a.subtract(schnitt).abs().doubleValue() <= schnitt.abs().doubleValue() * TOLERANZ;
    }

    /** Die Posten der Buchungen (gleicher Empfänger, gleiche Richtung, Betrag nah am Schnitt); größte zuerst. */
    public static List<Posten> posten(List<LebenRechnung.Buchung> buchungen) {
        Map<String, List<List<LebenRechnung.Buchung>>> gruppen = new LinkedHashMap<>();
        buchungen.stream().filter(FinanzKategorien::zaehlt).sorted(Comparator.comparing(LebenRechnung.Buchung::betrag)).forEach(b -> { // Runde 9
            List<List<LebenRechnung.Buchung>> liste = gruppen.computeIfAbsent(wer(b).toLowerCase(Locale.GERMAN) + "|" + b.einnahme(), k -> new ArrayList<>());
            Optional<List<LebenRechnung.Buchung>> passt = liste.stream().filter(g -> nah(b.betrag(), schnitt(g))).findFirst();
            if (passt.isPresent()) {
                passt.get().add(b);
            } else {
                liste.add(new ArrayList<>(List.of(b)));
            }
        });
        List<Posten> posten = new ArrayList<>();
        gruppen.values().forEach(liste -> liste.forEach(g -> {
            List<Integer> tage = g.stream().map(b -> b.datum().getDayOfMonth()).sorted().toList();
            posten.add(new Posten(wer(g.get(0)), schnitt(g), g.get(0).einnahme(), tage.get(tage.size() / 2),
                    g.stream().map(LebenRechnung.Buchung::id).toList()));
        }));
        posten.sort(Comparator.comparing(Posten::betrag).reversed());
        return posten;
    }

    private static BigDecimal schnitt(List<LebenRechnung.Buchung> g) {
        return g.stream().map(LebenRechnung.Buchung::betrag).reduce(BigDecimal.ZERO, BigDecimal::add)
                .divide(BigDecimal.valueOf(g.size()), 2, RoundingMode.HALF_UP);
    }

    /** Die Bündel aus allen Buchungen (nur die mit Bündelname); alphabetisch. */
    public static List<Buendel> buendel(List<LebenRechnung.Buchung> alle) {
        Map<String, List<LebenRechnung.Buchung>> je = new java.util.TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        alle.stream().filter(b -> b.buendel() != null && !b.buendel().isBlank()).forEach(b -> je.computeIfAbsent(b.buendel(), k -> new ArrayList<>()).add(b));
        List<Buendel> liste = new ArrayList<>();
        je.forEach((name, bs) -> {
            List<Posten> p = posten(bs);
            BigDecimal summe = p.stream().map(Posten::betrag).reduce(BigDecimal.ZERO, BigDecimal::add);
            FinanzMuster.Rhythmus r = rhythmus(bs.get(0).rhythmus());
            liste.add(new Buendel(bs.get(0).buendel(), r, p.size(), summe, bs.get(0).einnahme(), bs.stream().map(LebenRechnung.Buchung::id).toList(),
                    bs.stream().map(LebenRechnung.Buchung::datum).max(java.time.LocalDate::compareTo).orElseThrow()));
        });
        return liste;
    }

    /** Der gespeicherte Rhythmus (Name der Konstante); unbekannt oder leer = monatlich. */
    public static FinanzMuster.Rhythmus rhythmus(String gespeichert) {
        if (gespeichert != null) {
            for (FinanzMuster.Rhythmus r : FinanzMuster.Rhythmus.values()) {
                if (r.name().equals(gespeichert)) {
                    return r;
                }
            }
        }
        return FinanzMuster.Rhythmus.MONATLICH;
    }

    /**
     * Vorschläge für Bündel aus den freien Posten: gleiche Richtung und ähnlicher Tag im Monat (± {@link #TAG_NAH}) und/oder ähnlicher Betrag;
     * beides zuerst, höchstens {@code anzahl}. Jeder Posten steht in höchstens einem Vorschlag.
     */
    public static List<Vorschlag> vorschlaege(List<Posten> frei, int anzahl) {
        List<Vorschlag> beides = new ArrayList<>();
        List<Vorschlag> eins = new ArrayList<>();
        java.util.Set<Posten> vergeben = new java.util.HashSet<>();
        for (int i = 0; i < frei.size(); i++) {
            for (int j = i + 1; j < frei.size(); j++) {
                Posten a = frei.get(i);
                Posten b = frei.get(j);
                if (a.einnahme() != b.einnahme()) {
                    continue;
                }
                boolean tag = Math.abs(a.tag() - b.tag()) <= TAG_NAH;
                boolean betrag = nah(a.betrag(), b.betrag()) || nah(b.betrag(), a.betrag());
                if (tag && betrag) {
                    beides.add(new Vorschlag(List.of(a, b), Sprache.t("ähnlicher Tag und Betrag", "similar day and amount")));
                } else if (tag || betrag) {
                    eins.add(new Vorschlag(List.of(a, b), tag ? Sprache.t("ähnlicher Tag", "similar day") : Sprache.t("ähnlicher Betrag", "similar amount")));
                }
            }
        }
        List<Vorschlag> ergebnis = new ArrayList<>();
        for (Vorschlag v : java.util.stream.Stream.concat(beides.stream(), eins.stream()).toList()) {
            if (ergebnis.size() < anzahl && v.posten().stream().noneMatch(vergeben::contains)) {
                ergebnis.add(v);
                vergeben.addAll(v.posten());
            }
        }
        return ergebnis;
    }

    /** Runde 8: was in einem Bündel steckt, je Posten eine Zeile „Name −12,00 €“ (die Blase beim Hovern in der Auswertung). */
    public static List<String> inhalt(Buendel b, List<LebenRechnung.Buchung> alle) {
        java.util.Set<Long> ids = new java.util.HashSet<>(b.ids());
        return posten(alle.stream().filter(x -> ids.contains(x.id())).toList()).stream()
                .map(p -> p.name() + " " + LebenRechnung.euro(p.einnahme() ? p.betrag() : p.betrag().negate(), true)).toList();
    }

    /** Runde 9: die Liste beim Hovern über ein Bündel: je Posten Name und Betrag, unten die Summe. */
    public static String hover(Buendel b, List<LebenRechnung.Buchung> alle) {
        return String.join("\n", inhalt(b, alle)) + Sprache.t("\nSumme ", "\nTotal ") + LebenRechnung.euro(b.einnahme() ? b.betrag() : b.betrag().negate(), true);
    }

    /** Runde 8: Eine Kategorie mit „Fix“ im Namen („Fixkosten“, „fix“, „Wohnen fix“; Groß/klein egal) macht eine Ausgabe zur Fixkosten-Buchung. */
    public static boolean kategorieIstFix(String kategorie) {
        return kategorie != null && kategorie.toLowerCase(java.util.Locale.GERMAN).contains("fix");
    }

    /** Runde 8: Nur Ausgaben können Fixkosten sein, nie Einnahmen. */
    public static boolean darfFix(boolean einnahme) {
        return !einnahme;
    }

    /** Runde 9: der vorläufige Name eines neuen Bündels, „Bündel (1)“, „Bündel (2)“ …: die kleinste Nummer, die noch frei ist. */
    public static String freierName(List<String> vorhandene) {
        java.util.Set<String> klein = new java.util.HashSet<>();
        vorhandene.forEach(n -> klein.add(n.toLowerCase(Locale.GERMAN)));
        int i = 1;
        while (klein.contains(("Bündel (" + i + ")").toLowerCase(Locale.GERMAN))) {
            i++;
        }
        return "Bündel (" + i + ")"; // bleibt deutsch: gespeicherter Standardname, wird mit vorhandenen Namen verglichen
    }

    /** Fehler beim Namen eines Bündels; leer = in Ordnung. */
    public static Optional<String> nameFehler(String name) {
        if (name == null || name.isBlank()) {
            return Optional.of(Sprache.t("Gib dem Bündel einen Namen.", "Give the bundle a name."));
        }
        return name.strip().length() > NAME_MAX ? Optional.of(Sprache.t("Der Name ist zu lang (höchstens " + NAME_MAX + " Zeichen).",
                "The name is too long (at most " + NAME_MAX + " characters).")) : Optional.empty();
    }

    /**
     * Bei einem neuen Import: Gibt es schon eine Fix-Buchung mit gleichem Empfänger, gleicher Richtung und ähnlichem Betrag, übernimmt die neue
     * Buchung deren Haken und Bündel (dann landet die nächste Katzenfutter-Zahlung von selbst im Bündel). Die neueste passende gilt.
     */
    public static Optional<LebenRechnung.Buchung> vorbild(String text, BigDecimal betrag, boolean einnahme, List<LebenRechnung.Buchung> alle) {
        String name = FinanzMuster.wer(text).toLowerCase(Locale.GERMAN);
        return alle.stream().filter(b -> b.fix() && b.einnahme() == einnahme && wer(b).toLowerCase(Locale.GERMAN).equals(name) && nah(betrag, b.betrag()))
                .max(Comparator.comparing(LebenRechnung.Buchung::datum));
    }
}
