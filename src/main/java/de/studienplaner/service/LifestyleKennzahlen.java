package de.studienplaner.service;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * Die Lifestyle-Übersicht (rein, ohne JavaFX und Spring; „heute“ als Parameter): je Thema eine Karte mit dem wichtigsten Wert, darunter
 * „Auf einen Blick“ mit Prognosen und Hinweisen aus allen Daten zusammen. Ohne genug Daten sagt eine Karte, was fehlt. Die Werte kommen
 * nie in Logs.
 */
public final class LifestyleKennzahlen {

    private static final DateTimeFormatter TAG = DateTimeFormatter.ofPattern("dd.MM.");
    private static final DateTimeFormatter MONAT = DateTimeFormatter.ofPattern("MMMM yyyy", Sprache.locale());

    /** Alles, was die Übersicht braucht; Listen dürfen leer sein. */
    public record Eingabe(LocalDate heute, List<LebenRechnung.Gewicht> gewichte, Double zielKg, List<LebenRechnung.Schlaf> schlaf,
                          List<LebenRechnung.Satz> saetze, List<LaufRechnung.Lauf> laeufe, List<LebenRechnung.Buchung> buchungen,
                          List<Ernaehrung.Tag> essen, Integer kcalZiel, List<Schritte.Tag> schritte, KoerperRechner.Ergebnis koerper,
                          List<FinanzPrognose.Kredit> kredite, List<FinanzPrognose.Sparplan> sparplaene, Grenzen grenzen) {
        public Eingabe(LocalDate heute, List<LebenRechnung.Gewicht> gewichte, Double zielKg, List<LebenRechnung.Schlaf> schlaf,
                       List<LebenRechnung.Satz> saetze, List<LaufRechnung.Lauf> laeufe, List<LebenRechnung.Buchung> buchungen,
                       List<Ernaehrung.Tag> essen, Integer kcalZiel, List<Schritte.Tag> schritte) {
            this(heute, gewichte, zielKg, schlaf, saetze, laeufe, buchungen, essen, kcalZiel, schritte, null, List.of(), List.of());
        }

        public Eingabe(LocalDate heute, List<LebenRechnung.Gewicht> gewichte, Double zielKg, List<LebenRechnung.Schlaf> schlaf,
                       List<LebenRechnung.Satz> saetze, List<LaufRechnung.Lauf> laeufe, List<LebenRechnung.Buchung> buchungen,
                       List<Ernaehrung.Tag> essen, Integer kcalZiel, List<Schritte.Tag> schritte, KoerperRechner.Ergebnis koerper,
                       List<FinanzPrognose.Kredit> kredite, List<FinanzPrognose.Sparplan> sparplaene) {
            this(heute, gewichte, zielKg, schlaf, saetze, laeufe, buchungen, essen, kcalZiel, schritte, koerper, kredite, sparplaene, Grenzen.STANDARD);
        }

        public Eingabe {
            grenzen = grenzen == null ? Grenzen.STANDARD : grenzen;
            kredite = List.copyOf(kredite);
            sparplaene = List.copyOf(sparplaene);
            gewichte = List.copyOf(gewichte);
            schlaf = List.copyOf(schlaf);
            saetze = List.copyOf(saetze);
            laeufe = List.copyOf(laeufe);
            buchungen = List.copyOf(buchungen);
            essen = List.copyOf(essen);
            schritte = List.copyOf(schritte);
        }
    }

    /** Runde 8: Wohin soll das Gewicht gehen, wenn kein Zielgewicht eingetragen ist? */
    public enum Richtung {
        ABNEHMEN(Sprache.t("Abnehmen", "Lose weight")), HALTEN(Sprache.t("Halten", "Maintain")), ZUNEHMEN(Sprache.t("Zunehmen", "Gain weight"));

        private final String text;

        Richtung(String text) {
            this.text = text;
        }

        @Override
        public String toString() {
            return text;
        }
    }

    /**
     * Runde 8: Was für den Nutzer gut ist (Zahnrad „Auf einen Blick“): Schlaf von bis (Stunden), Schritte am Tag, Richtung des Gewichts,
     * Trainingstage je Woche, Sparquote in Prozent. Gespeichert als Text unter DATEN_ (bleibt beim Zurücksetzen).
     */
    public record Grenzen(double schlafAb, double schlafBis, int schritteZiel, Richtung gewicht, int trainingstage, int sparquote) {

        public static final Grenzen STANDARD = new Grenzen(7, 9, 7000, Richtung.HALTEN, 2, 10);

        public Grenzen {
            gewicht = gewicht == null ? Richtung.HALTEN : gewicht;
        }

        public String alsText() {
            return String.join(";", String.valueOf(schlafAb), String.valueOf(schlafBis), String.valueOf(schritteZiel), gewicht.name(),
                    String.valueOf(trainingstage), String.valueOf(sparquote));
        }

        /** Aus {@link #alsText()}; leer oder unlesbar = {@link #STANDARD}. */
        public static Grenzen ausText(String text) {
            if (text == null || text.isBlank()) {
                return STANDARD;
            }
            try {
                String[] t = text.split(";");
                Grenzen g = new Grenzen(Double.parseDouble(t[0]), Double.parseDouble(t[1]), Integer.parseInt(t[2]), Richtung.valueOf(t[3]),
                        Integer.parseInt(t[4]), Integer.parseInt(t[5]));
                return g.fehler().isPresent() ? STANDARD : g;
            } catch (RuntimeException unlesbar) {
                return STANDARD;
            }
        }

        /** Der erste Fehler (unmögliche Werte werden nicht gespeichert); leer = in Ordnung. */
        public Optional<String> fehler() {
            if (schlafAb < 3 || schlafBis > 14 || schlafAb >= schlafBis) {
                return Optional.of(Sprache.t("Schlaf: „gut ab“ zwischen 3 und 14 Stunden und kleiner als „bis“.",
                        "Sleep: “good from” between 3 and 14 hours and less than “to”."));
            }
            if (schritteZiel < 1000 || schritteZiel > 50_000) {
                return Optional.of(Sprache.t("Schritte: zwischen 1.000 und 50.000 am Tag.", "Steps: between 1,000 and 50,000 per day."));
            }
            if (trainingstage < 1 || trainingstage > 7) {
                return Optional.of(Sprache.t("Training: 1 bis 7 Tage je Woche.", "Training: 1 to 7 days per week."));
            }
            if (sparquote < 0 || sparquote > 90) {
                return Optional.of(Sprache.t("Sparquote: 0 bis 90 %.", "Savings rate: 0 to 90 %."));
            }
            return Optional.empty();
        }

        /** „7 h“ oder „6,5 h“ */
        public static String stunden(double h) {
            return (h == Math.rint(h) ? String.valueOf((int) h) : LebenRechnung.zahl(h, 1)) + " h";
        }
    }

    /** Ob eine Veränderung gut, schlecht oder weder noch ist (grün, rot, grau; der Pfeil steht immer dabei, nie nur Farbe). */
    public enum Tendenz { GUT, SCHLECHT, NEUTRAL }

    /**
     * Eine Kachel „Deine Werte“: großer Wert, darunter die Veränderung zum letzten Eintrag mit ▲/▼ (null = keine) und ihre Bewertung; die
     * Erklärung steht nur im Tooltip. Klick führt zum Thema.
     */
    public record Karte(Navigationsziel ziel, String titel, String wert, String aenderung, Tendenz tendenz, String erklaerung) { }

    /** So lang darf ein Satz „Auf einen Blick“ höchstens sein (passt in zwei Zeilen einer Karte). */
    public static final int BLICK_MAX = 64;

    private LifestyleKennzahlen() {
    }

    public static List<Karte> karten(Eingabe e) {
        return List.of(sport(e), gewicht(e), ernaehrung(e), koerper(e), schlaf(e), finanzen(e), kredite(e), vermoegen(e));
    }

    /** „▲ 1,0 kg“, „▼ 2“, „± 0“: Pfeil nach der Richtung, Betrag ohne Vorzeichen. */
    static String pfeil(double diff, String betrag) {
        return (diff > 0 ? "▲ " : diff < 0 ? "▼ " : "± ") + betrag;
    }

    /** Gut, wenn die Veränderung in die gewünschte Richtung geht ({@code hochIstGut}); ohne Veränderung neutral. */
    static Tendenz tendenz(double diff, boolean hochIstGut) {
        return diff == 0 ? Tendenz.NEUTRAL : (diff > 0) == hochIstGut ? Tendenz.GUT : Tendenz.SCHLECHT;
    }

    /** Gut, wenn der neue Wert näher am Ziel liegt (Abstände ab 0); gleich weit: neutral. */
    static Tendenz naeher(double abstandNeu, double abstandAlt) {
        return Math.abs(abstandNeu - abstandAlt) < 1e-9 ? Tendenz.NEUTRAL : abstandNeu < abstandAlt ? Tendenz.GUT : Tendenz.SCHLECHT;
    }

    private static double abstand(double wert, double von, double bis) {
        return wert < von ? von - wert : wert > bis ? wert - bis : 0;
    }

    private static final String T_SPORT = Sprache.t("Sport", "Sports");
    private static final String T_GEWICHT = Sprache.t("Gewicht", "Weight");
    private static final String T_ERNAEHRUNG = Sprache.t("Ernährung", "Nutrition");
    private static final String T_KOERPER = Sprache.t("Körper", "Body");
    private static final String T_SCHLAF = Sprache.t("Schlaf", "Sleep");
    private static final String T_FINANZEN = Sprache.t("Finanzen", "Finances");

    private static Karte leer(Navigationsziel ziel, String titel, String erklaerung) {
        return new Karte(ziel, titel, "–", null, Tendenz.NEUTRAL, erklaerung);
    }

    private static Karte sport(Eingabe e) {
        if (e.saetze().isEmpty() && e.laeufe().isEmpty()) {
            return leer(Navigationsziel.FITNESS, T_SPORT, Sprache.t("Noch kein Training eingetragen.", "No workout entered yet."));
        }
        LocalDate montag = KalenderNavigation.wochenStart(e.heute());
        int tage = trainingstage(e, montag, e.heute());
        int diff = tage - trainingstage(e, montag.minusWeeks(1), montag.minusDays(1));
        String erklaerung = Sprache.t("Trainingstage diese Woche (Gym und Laufen); der Pfeil vergleicht mit der Vorwoche.",
                "Training days this week (gym and running); the arrow compares with last week.");
        Optional<LaufRechnung.Lauf> letzter = e.laeufe().stream().max(java.util.Comparator.comparing(LaufRechnung.Lauf::datum));
        if (letzter.isPresent()) {
            erklaerung += " " + Satz.ende(Sprache.t("Letzter Lauf " + LebenRechnung.zahl(letzter.get().km(), 1) + " km am " + TAG.format(letzter.get().datum()),
                    "Last run " + LebenRechnung.zahl(letzter.get().km(), 1) + " km on " + TAG.format(letzter.get().datum())));
        }
        return new Karte(Navigationsziel.FITNESS, T_SPORT, tage + (Sprache.englisch() ? (tage == 1 ? " day" : " days") : (tage == 1 ? " Tag" : " Tage")),
                pfeil(diff, String.valueOf(Math.abs(diff))), tendenz(diff, true), erklaerung);
    }

    private static Karte gewicht(Eingabe e) {
        if (e.gewichte().isEmpty()) {
            return leer(Navigationsziel.GEWICHT, T_GEWICHT, Sprache.t("Noch kein Gewicht eingetragen.", "No weight entered yet."));
        }
        List<LebenRechnung.Gewicht> g = e.gewichte().stream().sorted(java.util.Comparator.comparing(LebenRechnung.Gewicht::datum)).toList();
        double jetzt = g.get(g.size() - 1).kg();
        String wert = LebenRechnung.zahl(jetzt, 1) + " kg";
        String erklaerung = Sprache.t("Neuester Eintrag vom " + TAG.format(g.get(g.size() - 1).datum()) + "; der Pfeil zeigt die Veränderung zum Eintrag davor.",
                "Latest entry from " + TAG.format(g.get(g.size() - 1).datum()) + "; the arrow shows the change from the entry before.");
        if (e.zielKg() != null) {
            double rest = jetzt - e.zielKg();
            erklaerung += Math.abs(rest) < 0.05 ? Sprache.t(" Ziel erreicht.", " Target reached.")
                    : Sprache.t(" Noch " + LebenRechnung.zahl(Math.abs(rest), 1) + " kg bis zum Ziel.", " " + LebenRechnung.zahl(Math.abs(rest), 1) + " kg to go.");
        }
        if (g.size() < 2) {
            return new Karte(Navigationsziel.GEWICHT, T_GEWICHT, wert, null, Tendenz.NEUTRAL, erklaerung);
        }
        double vorher = g.get(g.size() - 2).kg();
        double diff = LebenRechnung.runden(jetzt - vorher, 1);
        // ohne Zielgewicht entscheidet die Richtung aus dem Zahnrad (Runde 8)
        Tendenz t = e.zielKg() != null ? naeher(Math.abs(jetzt - e.zielKg()), Math.abs(vorher - e.zielKg()))
                : switch (e.grenzen().gewicht()) {
                    case ABNEHMEN -> tendenz(diff, false);
                    case ZUNEHMEN -> tendenz(diff, true);
                    case HALTEN -> Tendenz.NEUTRAL;
                };
        return new Karte(Navigationsziel.GEWICHT, T_GEWICHT, wert, pfeil(diff, LebenRechnung.zahl(Math.abs(diff), 1) + " kg"), t, erklaerung);
    }

    private static Karte ernaehrung(Eingabe e) {
        List<Ernaehrung.Tag> tage = e.essen().stream().filter(t -> !t.datum().isAfter(e.heute()))
                .sorted(java.util.Comparator.comparing(Ernaehrung.Tag::datum)).toList();
        if (tage.isEmpty()) {
            return leer(Navigationsziel.ERNAEHRUNG, T_ERNAEHRUNG, Sprache.t("Noch nichts eingetragen.", "Nothing entered yet."));
        }
        Ernaehrung.Tag letzter = tage.get(tage.size() - 1);
        String erklaerung = Sprache.t("Gegessen am " + TAG.format(letzter.datum()) + (e.kcalZiel() == null ? "" : ", Tagesziel " + e.kcalZiel() + " kcal")
                + "; der Pfeil vergleicht mit dem Tag davor.",
                "Eaten on " + TAG.format(letzter.datum()) + (e.kcalZiel() == null ? "" : ", daily target " + e.kcalZiel() + " kcal")
                + "; the arrow compares with the day before.");
        if (tage.size() < 2) {
            return new Karte(Navigationsziel.ERNAEHRUNG, T_ERNAEHRUNG, letzter.kcal() + " kcal", null, Tendenz.NEUTRAL, erklaerung);
        }
        int vorher = tage.get(tage.size() - 2).kcal();
        int diff = letzter.kcal() - vorher;
        Tendenz t = e.kcalZiel() == null ? Tendenz.NEUTRAL : naeher(Math.abs(letzter.kcal() - e.kcalZiel()), Math.abs(vorher - e.kcalZiel()));
        return new Karte(Navigationsziel.ERNAEHRUNG, T_ERNAEHRUNG, letzter.kcal() + " kcal", pfeil(diff, Math.abs(diff) + " kcal"), t, erklaerung);
    }

    private static Karte koerper(Eingabe e) {
        KoerperRechner.Ergebnis k = e.koerper();
        if (k == null) {
            return leer(Navigationsziel.KOERPER, T_KOERPER, Sprache.t("Größe, Alter, Geschlecht und Gewicht fehlen.", "Height, age, sex and weight are missing."));
        }
        String erklaerung = Sprache.t("Body-Mass-Index aus Größe und neuestem Gewicht; Bedarf " + k.gesamt() + " kcal am Tag"
                + (k.koerperfett() == null ? "" : ", Körperfett " + LebenRechnung.zahl(k.koerperfett(), 1) + " %") + ". Der Pfeil folgt dem Gewicht.",
                "Body mass index from height and latest weight; needs " + k.gesamt() + " kcal per day"
                + (k.koerperfett() == null ? "" : ", body fat " + LebenRechnung.zahl(k.koerperfett(), 1) + " %") + ". The arrow follows the weight.");
        String wert = "BMI " + LebenRechnung.zahl(k.bmi(), 1);
        List<LebenRechnung.Gewicht> g = e.gewichte().stream().sorted(java.util.Comparator.comparing(LebenRechnung.Gewicht::datum)).toList();
        if (g.size() < 2) {
            return new Karte(Navigationsziel.KOERPER, T_KOERPER, wert, null, Tendenz.NEUTRAL, erklaerung);
        }
        double vorher = k.bmi() * g.get(g.size() - 2).kg() / g.get(g.size() - 1).kg(); // gleiche Größe: der BMI wächst mit dem Gewicht
        double diff = LebenRechnung.runden(k.bmi() - vorher, 1);
        // gut ist die Richtung in den Bereich 18,5 bis 25 (WHO)
        return new Karte(Navigationsziel.KOERPER, T_KOERPER, wert, pfeil(diff, LebenRechnung.zahl(Math.abs(diff), 1)),
                naeher(abstand(k.bmi(), 18.5, 25), abstand(vorher, 18.5, 25)), erklaerung);
    }

    private static Karte kredite(Eingabe e) {
        if (e.kredite().isEmpty()) {
            return leer(Navigationsziel.FINANZEN, Sprache.t("Kredite", "Loans"), Sprache.t("Keine Kredite eingetragen.", "No loans entered."));
        }
        FinanzPrognose.Gesamt g = FinanzPrognose.tilgen(e.kredite(), 0);
        double rest = e.kredite().stream().mapToDouble(FinanzPrognose.Kredit::restschuld).sum();
        double tilgung = e.kredite().stream().mapToDouble(FinanzPrognose.Kredit::tilgungImMonat).sum();
        boolean nie = g.monate() >= FinanzPrognose.MAX_MONATE;
        return new Karte(Navigationsziel.FINANZEN, Sprache.t("Kredite", "Loans"), FinanzPrognose.euro(rest),
                pfeil(-tilgung, FinanzPrognose.euro(Math.abs(tilgung)) + Sprache.t(" im Monat", " per month")),
                tendenz(-tilgung, false), Sprache.englisch()
                ? "Remaining debt of all loans; the arrow shows the repayment per month. Debt-free "
                        + (nie ? "never (the installments do not cover the interest)." : FinanzPrognose.monatText(e.heute(), g.monate()) + ".")
                : "Restschuld aller Kredite; der Pfeil zeigt die Tilgung im Monat. Schuldenfrei "
                        + (nie ? "nie (die Raten decken die Zinsen nicht)." : FinanzPrognose.monatText(e.heute(), g.monate()) + "."));
    }

    private static Karte vermoegen(Eingabe e) {
        if (e.sparplaene().isEmpty()) {
            return leer(Navigationsziel.FINANZEN, Sprache.t("Vermögen", "Assets"), Sprache.t("Kein Sparplan eingetragen.", "No savings plan entered."));
        }
        double zehn = e.sparplaene().stream().mapToDouble(p -> FinanzPrognose.kapitalNach(p, 10)).sum();
        double eingezahlt = e.sparplaene().stream().mapToDouble(p -> FinanzPrognose.eingezahltNach(p, 10)).sum();
        double ertrag = zehn - eingezahlt;
        return new Karte(Navigationsziel.FINANZEN, Sprache.t("Vermögen", "Assets"), FinanzPrognose.euro(zehn),
                pfeil(ertrag, FinanzPrognose.euro(Math.abs(ertrag)) + Sprache.t(" Ertrag", " return")),
                tendenz(ertrag, true), Sprache.englisch()
                ? "All savings plans in 10 years; paid in " + FinanzPrognose.euro(eingezahlt) + ", the arrow shows the return."
                : "Alle Sparpläne in 10 Jahren; eingezahlt " + FinanzPrognose.euro(eingezahlt) + ", der Pfeil zeigt den Ertrag.");
    }

    private static Karte schlaf(Eingabe e) {
        List<LebenRechnung.Schlaf> naechte = e.schlaf().stream().filter(s -> !s.datum().isAfter(e.heute()))
                .sorted(java.util.Comparator.comparing(LebenRechnung.Schlaf::datum)).toList();
        if (naechte.isEmpty()) {
            return leer(Navigationsziel.SCHLAF, T_SCHLAF, Sprache.t("Noch keine Nacht eingetragen.", "No night entered yet."));
        }
        LebenRechnung.Schlaf letzte = naechte.get(naechte.size() - 1);
        int jetzt = LebenRechnung.dauer(letzte.einschlafen(), letzte.aufwachen());
        Grenzen g = e.grenzen();
        String erklaerung = Sprache.t("Nacht zum " + TAG.format(letzte.datum()) + "; der Pfeil vergleicht mit der Nacht davor. Gut sind "
                + Grenzen.stunden(g.schlafAb()) + " bis " + Grenzen.stunden(g.schlafBis()) + ".",
                "Night of " + TAG.format(letzte.datum()) + "; the arrow compares with the night before. Good is "
                + Grenzen.stunden(g.schlafAb()) + " to " + Grenzen.stunden(g.schlafBis()) + ".");
        Optional<Double> sterne = qualitaet(e.schlaf(), e.heute(), 7);
        if (sterne.isPresent()) {
            erklaerung += Sprache.t(" Qualität " + LebenRechnung.zahl(sterne.get(), 1) + " ★ (letzte 7 Tage).",
                    " Quality " + LebenRechnung.zahl(sterne.get(), 1) + " ★ (last 7 days).");
        }
        if (naechte.size() < 2) {
            return new Karte(Navigationsziel.SCHLAF, T_SCHLAF, LebenRechnung.stunden(jetzt), null, Tendenz.NEUTRAL, erklaerung);
        }
        LebenRechnung.Schlaf davor = naechte.get(naechte.size() - 2);
        int vorher = LebenRechnung.dauer(davor.einschlafen(), davor.aufwachen());
        return new Karte(Navigationsziel.SCHLAF, T_SCHLAF, LebenRechnung.stunden(jetzt), pfeil(jetzt - vorher, LebenRechnung.stunden(Math.abs(jetzt - vorher))),
                naeher(abstand(jetzt, g.schlafAb() * 60, g.schlafBis() * 60), abstand(vorher, g.schlafAb() * 60, g.schlafBis() * 60)), erklaerung);
    }

    private static Karte finanzen(Eingabe e) {
        YearMonth monat = YearMonth.from(e.heute());
        LebenRechnung.Monat m = LebenRechnung.monat(e.buchungen(), monat);
        if (m.buchungen().isEmpty()) {
            return leer(Navigationsziel.FINANZEN, T_FINANZEN, Sprache.t("Noch nichts für " + MONAT.format(monat) + " eingetragen.",
                    "Nothing entered for " + MONAT.format(monat) + " yet."));
        }
        LebenRechnung.Monat vor = LebenRechnung.monat(e.buchungen(), monat.minusMonths(1));
        String erklaerung = Sprache.t("Saldo " + MONAT.format(monat) + " (Einnahmen minus Ausgaben); Ausgaben " + LebenRechnung.euro(m.ausgaben(), false) + ".",
                "Balance " + MONAT.format(monat) + " (income minus expenses); expenses " + LebenRechnung.euro(m.ausgaben(), false) + ".");
        if (vor.buchungen().isEmpty()) {
            return new Karte(Navigationsziel.FINANZEN, T_FINANZEN, LebenRechnung.euro(m.saldo(), true), null, Tendenz.NEUTRAL, erklaerung);
        }
        java.math.BigDecimal diff = m.saldo().subtract(vor.saldo());
        return new Karte(Navigationsziel.FINANZEN, T_FINANZEN, LebenRechnung.euro(m.saldo(), true), pfeil(diff.signum(), LebenRechnung.euro(diff.abs(), false)),
                tendenz(diff.signum(), true), erklaerung + Sprache.t(" Der Pfeil vergleicht mit dem Vormonat (" + LebenRechnung.euro(vor.saldo(), true) + ").",
                " The arrow compares with the previous month (" + LebenRechnung.euro(vor.saldo(), true) + ")."));
    }

    /** Durchschnittliche Qualität (Sterne 1 bis 5) der Nächte in den letzten {@code tage} Tagen; leer ohne Angabe. */
    public static Optional<Double> qualitaet(List<LebenRechnung.Schlaf> schlaf, LocalDate heute, int tage) {
        LocalDate ab = heute.minusDays(tage);
        return schlaf.stream().filter(s -> s.qualitaet() != null && s.datum().isAfter(ab) && !s.datum().isAfter(heute))
                .mapToInt(LebenRechnung.Schlaf::qualitaet).average().stream().boxed().findFirst();
    }

    // ---------------------------------------------------------------- Auf einen Blick

    /** Wie ein Hinweis wirkt: gut (grün, ✓), Achtung (orange, !) oder nur zur Info (blau, i). Nie nur Farbe: das Symbol steht dabei. */
    public enum Art { ACHTUNG, GUT, INFO }

    /** Ein Hinweis „Auf einen Blick“: kurzer Titel (Thema), ein Satz, Klick führt zum Thema. */
    public record Hinweis(Art art, String titel, String text, Navigationsziel ziel) { }

    /** Die Sätze aller Hinweise (für Tests und Stellen ohne Karten). */
    public static List<String> hinweise(Eingabe e) {
        return blick(e).stream().map(Hinweis::text).toList();
    }

    /** Prognosen und Hinweise aus allen Daten, Wichtiges (Achtung) zuerst, dann Gutes, dann Info; leer, wenn es nichts zu sagen gibt. */
    public static List<Hinweis> blick(Eingabe e) {
        List<Hinweis> h = new ArrayList<>();
        if (e.zielKg() != null && !e.gewichte().isEmpty()) {
            // Die Art folgt aus dem Satz; beide Sprachen werden erkannt (Texte siehe zielPrognose)
            zielPrognose(e).ifPresent(t -> h.add(new Hinweis(t.contains("erreicht.") || t.contains(" etwa im ") || t.contains("reached.") || t.contains(" around ")
                    ? Art.GUT : t.contains("nicht") || t.contains("not lead") ? Art.ACHTUNG
                    : Art.INFO, T_GEWICHT, t, Navigationsziel.GEWICHT)));
        }
        energiebilanz(e).ifPresent(t -> h.add(new Hinweis(t.contains("im Ziel") || t.contains("on target") ? Art.GUT : Art.INFO, T_ERNAEHRUNG, t, Navigationsziel.ERNAEHRUNG)));
        Grenzen g = e.grenzen();
        // Runde 8: ein Muster für alle Sätze: „Ø Wert Einheit Zeitraum, im Ziel.“ oder „…, Ziel …“ (Grenzen aus dem Zahnrad)
        LebenRechnung.schlafSchnitt(e.schlaf(), e.heute(), 7).ifPresent(m -> {
            String wert = Sprache.t("Ø " + LebenRechnung.stunden(m) + " je Nacht", "Ø " + LebenRechnung.stunden(m) + " per night");
            if (m < g.schlafAb() * 60) {
                h.add(new Hinweis(Art.ACHTUNG, T_SCHLAF, ziel(wert, Sprache.t("ab ", "from ") + Grenzen.stunden(g.schlafAb())), Navigationsziel.SCHLAF));
            } else if (m > g.schlafBis() * 60) {
                h.add(new Hinweis(Art.INFO, T_SCHLAF, ziel(wert, Sprache.t("bis ", "up to ") + Grenzen.stunden(g.schlafBis())), Navigationsziel.SCHLAF));
            } else {
                h.add(new Hinweis(Art.GUT, T_SCHLAF, imZiel(wert), Navigationsziel.SCHLAF));
            }
        });
        boolean irgendwasTrainiert = !e.saetze().isEmpty() || !e.laeufe().isEmpty();
        if (irgendwasTrainiert && trainingstage(e, e.heute().minusDays(13), e.heute()) == 0) {
            h.add(new Hinweis(Art.ACHTUNG, T_SPORT, Sprache.t("Seit 14 Tagen kein Training.", "No workout for 14 days."), Navigationsziel.FITNESS));
        }
        LocalDate montag = KalenderNavigation.wochenStart(e.heute());
        int dieseWoche = trainingstage(e, montag, e.heute());
        int letzteWoche = trainingstage(e, montag.minusWeeks(1), montag.minusDays(1));
        if (irgendwasTrainiert && (dieseWoche > 0 || letzteWoche > 0)) {
            String wert = dieseWoche + (Sprache.englisch() ? (dieseWoche == 1 ? " training day" : " training days") + " this week"
                    : (dieseWoche == 1 ? " Trainingstag" : " Trainingstage") + " diese Woche");
            String einheit = Sprache.englisch() ? (g.trainingstage() == 1 ? " day" : " days") : (g.trainingstage() == 1 ? " Tag" : " Tage");
            h.add(dieseWoche >= g.trainingstage() ? new Hinweis(Art.GUT, T_SPORT, imZiel(wert), Navigationsziel.FITNESS)
                    : new Hinweis(Art.INFO, T_SPORT, ziel(wert, g.trainingstage() + einheit), Navigationsziel.FITNESS));
        }
        List<LebenRechnung.Bestwert> neu = LebenRechnung.neueBestwerte(e.saetze(), e.heute(), 14);
        if (!neu.isEmpty()) {
            h.add(new Hinweis(Art.GUT, "Gym", neu.size() == 1 ? Sprache.t("Neuer PR: ", "New PR: ") + neu.get(0).uebung() + "."
                    : Sprache.t(neu.size() + " neue PRs in 14 Tagen.", neu.size() + " new PRs in 14 days."), Navigationsziel.FITNESS));
        }
        int schritte = (int) schnittSchritte(e, 7);
        if (schritte > 0) {
            String wert = Sprache.t("Ø " + String.format(Locale.GERMAN, "%,d", schritte) + " Schritte am Tag",
                    "Ø " + String.format(Locale.ENGLISH, "%,d", schritte) + " steps per day");
            h.add(schritte >= g.schritteZiel() ? new Hinweis(Art.GUT, Sprache.t("Schritte", "Steps"), imZiel(wert), Navigationsziel.FITNESS)
                    : new Hinweis(Art.ACHTUNG, Sprache.t("Schritte", "Steps"), ziel(wert, Sprache.englisch()
                    ? String.format(Locale.ENGLISH, "%,d", g.schritteZiel()) + " steps" : String.format(Locale.GERMAN, "%,d", g.schritteZiel()) + " Schritte"),
                    Navigationsziel.FITNESS));
        }
        LaufRechnung.Entwicklung lauf = LaufRechnung.entwicklung(e.laeufe(), e.heute());
        if (lauf.sekJeWoche() != null) {
            h.add(new Hinweis(lauf.sekJeWoche() < 0 ? Art.GUT : lauf.sekJeWoche() > 0 ? Art.ACHTUNG : Art.INFO, Sprache.t("Laufen", "Running"), LaufRechnung.entwicklungKurz(lauf),
                    Navigationsziel.FITNESS));
        } else {
            // Runde 8: auch ohne Vergleich steht Laufen in der Übersicht (keine leeren Plätze)
            e.laeufe().stream().max(java.util.Comparator.comparing(LaufRechnung.Lauf::datum)).ifPresent(l -> h.add(new Hinweis(Art.INFO, Sprache.t("Laufen", "Running"),
                    Satz.ende(Sprache.t("Letzter Lauf " + LebenRechnung.zahl(l.km(), 1) + " km am " + TAG.format(l.datum()),
                            "Last run " + LebenRechnung.zahl(l.km(), 1) + " km on " + TAG.format(l.datum()))), Navigationsziel.FITNESS)));
        }
        if (!e.kredite().isEmpty()) {
            FinanzPrognose.Gesamt gesamt = FinanzPrognose.tilgen(e.kredite(), 0);
            if (gesamt.monate() < FinanzPrognose.MAX_MONATE) {
                h.add(new Hinweis(Art.INFO, Sprache.t("Kredite", "Loans"), Sprache.t("Schuldenfrei " + FinanzPrognose.dauerIn(gesamt.monate()) + ", noch "
                        + FinanzPrognose.euro(gesamt.zinsen()) + " Zinsen.", "Debt-free " + FinanzPrognose.dauerIn(gesamt.monate()) + ", "
                        + FinanzPrognose.euro(gesamt.zinsen()) + " interest still to pay."), Navigationsziel.FINANZEN));
            }
        }
        if (!e.sparplaene().isEmpty()) {
            double zehn = e.sparplaene().stream().mapToDouble(p -> FinanzPrognose.kapitalNach(p, 10)).sum();
            h.add(new Hinweis(Art.INFO, Sprache.t("Vermögen", "Assets"), Sprache.t("In 10 Jahren etwa " + FinanzPrognose.euro(zehn) + ".",
                    "In 10 years about " + FinanzPrognose.euro(zehn) + "."), Navigationsziel.FINANZEN));
        }
        YearMonth jetzt = YearMonth.from(e.heute());
        LebenRechnung.Monat dieser = LebenRechnung.monat(e.buchungen(), jetzt);
        Double sparquote = LebenRechnung.sparquote(dieser.einnahmen(), dieser.saldo());
        if (sparquote != null) {
            int quote = (int) LebenRechnung.runden(sparquote, 0);
            String wert = quote + Sprache.t(" % gespart diesen Monat", " % saved this month");
            h.add(quote >= g.sparquote() ? new Hinweis(Art.GUT, T_FINANZEN, imZiel(wert), Navigationsziel.FINANZEN)
                    : new Hinweis(quote < 0 ? Art.ACHTUNG : Art.INFO, T_FINANZEN, ziel(wert, g.sparquote() + " %"), Navigationsziel.FINANZEN));
        }
        LebenRechnung.Monat vorher = LebenRechnung.monat(e.buchungen(), jetzt.minusMonths(1));
        LebenRechnung.Monat davor = LebenRechnung.monat(e.buchungen(), jetzt.minusMonths(2));
        if (!vorher.buchungen().isEmpty() && !davor.buchungen().isEmpty() && vorher.saldo().signum() < 0 && davor.saldo().signum() < 0) {
            h.add(new Hinweis(Art.ACHTUNG, T_FINANZEN, Sprache.t("Zwei Monate im Minus (" + LebenRechnung.euro(vorher.saldo().add(davor.saldo()), true) + ").",
                    "Two months in the red (" + LebenRechnung.euro(vorher.saldo().add(davor.saldo()), true) + ")."), Navigationsziel.FINANZEN));
        }
        List<Hinweis> sortiert = new ArrayList<>(h);
        sortiert.sort(java.util.Comparator.comparing(Hinweis::art)); // Achtung vor Gut vor Info: Reihenfolge der Aufzählung
        return sortiert;
    }

    /** Der Trend des Gewichts in kg je Woche (Ausgleichsgerade der letzten 28 Tage); leer bei weniger als 4 Werten über 7 Tagen. */
    public static Optional<Double> trendJeWoche(List<LebenRechnung.Gewicht> gewichte, LocalDate heute) {
        // Das Fenster endet beim neuesten Wert (auch wenn er nach heute liegt), damit wenige frische Werte schon zählen.
        LocalDate ende = gewichte.stream().map(LebenRechnung.Gewicht::datum).max(LocalDate::compareTo).orElse(heute);
        List<LebenRechnung.Gewicht> fenster = gewichte.stream().filter(g -> !g.datum().isBefore(ende.minusDays(28))).toList();
        if (fenster.size() < 3) {
            return Optional.empty();
        }
        LocalDate erster = fenster.stream().map(LebenRechnung.Gewicht::datum).min(LocalDate::compareTo).orElseThrow();
        LocalDate letzter = fenster.stream().map(LebenRechnung.Gewicht::datum).max(LocalDate::compareTo).orElseThrow();
        if (ChronoUnit.DAYS.between(erster, letzter) < 5) {
            return Optional.empty();
        }
        double n = fenster.size();
        double sx = 0;
        double sy = 0;
        double sxx = 0;
        double sxy = 0;
        for (LebenRechnung.Gewicht g : fenster) {
            double x = ChronoUnit.DAYS.between(erster, g.datum());
            sx += x;
            sy += g.kg();
            sxx += x * x;
            sxy += x * g.kg();
        }
        double nenner = n * sxx - sx * sx;
        return nenner == 0 ? Optional.empty() : Optional.of((n * sxy - sx * sy) / nenner * 7);
    }

    private static Optional<String> zielPrognose(Eingabe e) {
        LebenRechnung.GewichtStatistik s = LebenRechnung.gewichtStatistik(e.gewichte());
        double rest = e.zielKg() - s.aktuell();
        if (Math.abs(rest) < 0.05) {
            return Optional.of(Sprache.t("Zielgewicht erreicht.", "Target weight reached."));
        }
        Optional<Double> trend = trendJeWoche(e.gewichte(), e.heute());
        if (trend.isEmpty()) {
            return Optional.of(Sprache.t("Trag ein paar Tage dein Gewicht ein.", "Enter your weight for a few days."));
        }
        double woche = trend.get();
        String richtung = (woche < 0 ? "−" : "+") + LebenRechnung.zahl(Math.abs(woche), 2) + Sprache.t(" kg/Woche", " kg/week");
        if (Math.abs(woche) < 0.05 || Math.signum(woche) != Math.signum(rest)) {
            return Optional.of(Sprache.t("Trend " + richtung + " führt nicht zum Ziel " + LebenRechnung.zahl(e.zielKg(), 1) + " kg.",
                    "Trend " + richtung + " does not lead to the target of " + LebenRechnung.zahl(e.zielKg(), 1) + " kg."));
        }
        long tage = Math.round(rest / woche * 7);
        if (tage > 3 * 365) {
            return Optional.of(Sprache.t("Ziel in über 3 Jahren (" + richtung + ").", "Target in over 3 years (" + richtung + ")."));
        }
        return Optional.of(Sprache.t("Ziel " + LebenRechnung.zahl(e.zielKg(), 1) + " kg etwa im " + MONAT.format(neuestes(e).plusDays(tage)) + " (" + richtung + ").",
                "Target " + LebenRechnung.zahl(e.zielKg(), 1) + " kg around " + MONAT.format(neuestes(e).plusDays(tage)) + " (" + richtung + ")."));
    }

    /** Der Tag des neuesten Gewichts (Startpunkt der Prognose). */
    private static LocalDate neuestes(Eingabe e) {
        return e.gewichte().stream().map(LebenRechnung.Gewicht::datum).max(LocalDate::compareTo).orElse(e.heute());
    }

    /** Essen gegen Ziel der letzten 7 Tage (nur Tage mit Einträgen). */
    private static Optional<String> energiebilanz(Eingabe e) {
        if (e.kcalZiel() == null) {
            return Optional.empty();
        }
        List<Ernaehrung.Tag> woche = e.essen().stream().filter(t -> t.datum().isAfter(e.heute().minusDays(7)) && !t.datum().isAfter(e.heute()))
                .toList();
        if (woche.size() < 3) {
            return Optional.empty();
        }
        int schnitt = (int) Math.round(woche.stream().mapToInt(Ernaehrung.Tag::kcal).average().orElse(0));
        int abstand = schnitt - e.kcalZiel();
        String wert = Sprache.t("Ø " + schnitt + " kcal am Tag", "Ø " + schnitt + " kcal per day");
        return Optional.of(Math.abs(abstand) < 150 ? imZiel(wert) : ziel(wert, e.kcalZiel() + " kcal"));
    }

    /** Das eine Muster der Sätze (Runde 8): „Wert, im Ziel.“ */
    static String imZiel(String wert) {
        return wert + Sprache.t(", im Ziel.", ", on target.");
    }

    /** „Wert, Ziel ….“ */
    static String ziel(String wert, String ziel) {
        return wert + Sprache.t(", Ziel ", ", target ") + ziel + ".";
    }

    private static int trainingstage(Eingabe e, LocalDate von, LocalDate bis) {
        Set<LocalDate> tage = new HashSet<>();
        e.saetze().stream().map(LebenRechnung.Satz::datum).filter(d -> !d.isBefore(von) && !d.isAfter(bis)).forEach(tage::add);
        e.laeufe().stream().map(LaufRechnung.Lauf::datum).filter(d -> !d.isBefore(von) && !d.isAfter(bis)).forEach(tage::add);
        return tage.size();
    }

    private static long schnittSchritte(Eingabe e, int tage) {
        return Math.round(e.schritte().stream().filter(t -> t.datum().isAfter(e.heute().minusDays(tage)) && !t.datum().isAfter(e.heute()))
                .mapToInt(Schritte.Tag::schritte).average().orElse(0));
    }


}
