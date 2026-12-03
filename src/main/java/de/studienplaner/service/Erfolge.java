package de.studienplaner.service;

import de.studienplaner.model.Versuchsergebnis;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.Duration;
import java.time.YearMonth;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * Phase 2 (A2), Runde 15: die Erfolge als Sammelalbum (rein, ohne JavaFX und Spring). Jeder Erfolg hat eine Stufe (Bronze bis Diamant)
 * und misst eine {@link Groesse} eines Bereichs; nur Erfolge sichtbarer Bereiche stehen in der Liste. Ein einmal erreichter Erfolg
 * (gemerkt mit Datum) bleibt erreicht; wiederholbare zählen mit, wie oft (Semester, Wochen, Monate).
 */
public final class Erfolge {

    public enum Bereich { STUDIUM, LERNEN, ARBEIT, FINANZEN, LIFESTYLE, PERSOENLICH }

    /** Die Stufe und ihre Punkte (XP) für das Account-Level. */
    public enum Stufe {
        BRONZE(50), SILBER(120), GOLD(300), DIAMANT(800);

        public final int xp;

        Stufe(int xp) {
            this.xp = xp;
        }
    }

    /** Was gemessen wird (Minuten bei Zeiten, sonst Anzahl); wiederholbare Erfolge messen, wie oft etwas geschah. */
    public enum Groesse {
        KLAUSUREN(Bereich.STUDIUM), LP(Bereich.STUDIUM), EINSER(Bereich.STUDIUM), SEMESTER_OHNE_FEHLVERSUCH(Bereich.STUDIUM),
        LERNEINHEITEN(Bereich.LERNEN), LERN_MINUTEN(Bereich.LERNEN), SERIE(Bereich.LERNEN), SERIE_REKORD(Bereich.LERNEN),
        LERN_WOCHEN(Bereich.LERNEN), ABGEHAKT(Bereich.LERNEN),
        EINSAETZE(Bereich.ARBEIT), ARBEIT_MINUTEN(Bereich.ARBEIT), ARBEIT_MONATE(Bereich.ARBEIT),
        BUCHUNGEN(Bereich.FINANZEN), BUDGET_MONATE(Bereich.FINANZEN), PLUS_MONATE(Bereich.FINANZEN),
        TRAININGSTAGE(Bereich.LIFESTYLE), LAUF_KM(Bereich.LIFESTYLE), GUTE_NAECHTE(Bereich.LIFESTYLE), WIEGEN(Bereich.LIFESTYLE),
        // Runde 15: Gewohnheiten, Ziele, Reflexion, Erste Schritte
        HAKEN_TAGE(Bereich.PERSOENLICH), GEWOHNHEIT_SERIE(Bereich.PERSOENLICH), ZIELE_ERREICHT(Bereich.PERSOENLICH),
        REFLEXION_TAGE(Bereich.PERSOENLICH), ERSTE_SCHRITTE(Bereich.PERSOENLICH);

        public final Bereich bereich;

        Groesse(Bereich bereich) {
            this.bereich = bereich;
        }
    }

    /** So viele Minuten Lernzeit machen eine Lernwoche, so viele Arbeitsminuten einen Arbeitsmonat, so viele Minuten Schlaf eine gute Nacht. */
    public static final int LERN_WOCHE_MINUTEN = 10 * 60;
    public static final int ARBEIT_MONAT_MINUTEN = 40 * 60;
    public static final int GUTE_NACHT_MINUTEN = 7 * 60;
    /** Bis zu dieser Note zählt eine bestandene Prüfung als Glanzleistung. */
    public static final double EINSER_NOTE = 1.3;

    /** Jeder Erfolg mit Größe, Ziel (bei LP in Prozent), Stufe und ob er mehrfach zählt. Die Namen sind gespeichert: nie umbenennen. */
    public enum Erfolg {
        // Studium
        ERSTE_KLAUSUR(Groesse.KLAUSUREN, 1, Stufe.BRONZE), KLAUSUREN_10(Groesse.KLAUSUREN, 10, Stufe.SILBER),
        KLAUSUREN_25(Groesse.KLAUSUREN, 25, Stufe.GOLD),
        LP_25(Groesse.LP, 25, Stufe.BRONZE), LP_50(Groesse.LP, 50, Stufe.SILBER), LP_75(Groesse.LP, 75, Stufe.GOLD), LP_100(Groesse.LP, 100, Stufe.DIAMANT),
        EINSER(Groesse.EINSER, 1, Stufe.SILBER, true), SEMESTER_OHNE_FEHLVERSUCH(Groesse.SEMESTER_OHNE_FEHLVERSUCH, 1, Stufe.GOLD, true),
        // Lernen
        ERSTE_LERNEINHEIT(Groesse.LERNEINHEITEN, 1, Stufe.BRONZE),
        LERNEN_10(Groesse.LERN_MINUTEN, 10 * 60, Stufe.BRONZE), LERNEN_50(Groesse.LERN_MINUTEN, 50 * 60, Stufe.SILBER),
        LERNEN_100(Groesse.LERN_MINUTEN, 100 * 60, Stufe.GOLD), LERNEN_500(Groesse.LERN_MINUTEN, 500 * 60, Stufe.DIAMANT),
        SERIE_7(Groesse.SERIE_REKORD, 7, Stufe.SILBER), SERIE_30(Groesse.SERIE_REKORD, 30, Stufe.GOLD), SERIE_100(Groesse.SERIE_REKORD, 100, Stufe.DIAMANT),
        LERNWOCHE(Groesse.LERN_WOCHEN, 1, Stufe.SILBER, true),
        ABGEHAKT_10(Groesse.ABGEHAKT, 10, Stufe.BRONZE), ABGEHAKT_100(Groesse.ABGEHAKT, 100, Stufe.GOLD),
        // Arbeit
        ERSTER_EINSATZ(Groesse.EINSAETZE, 1, Stufe.BRONZE), EINSAETZE_50(Groesse.EINSAETZE, 50, Stufe.SILBER),
        ARBEIT_100(Groesse.ARBEIT_MINUTEN, 100 * 60, Stufe.SILBER), ARBEIT_500(Groesse.ARBEIT_MINUTEN, 500 * 60, Stufe.GOLD),
        ARBEIT_1000(Groesse.ARBEIT_MINUTEN, 1000 * 60, Stufe.DIAMANT), ARBEITSMONAT(Groesse.ARBEIT_MONATE, 1, Stufe.SILBER, true),
        // Finanzen
        ERSTE_BUCHUNG(Groesse.BUCHUNGEN, 1, Stufe.BRONZE), BUCHUNGEN_500(Groesse.BUCHUNGEN, 500, Stufe.SILBER),
        BUDGET_MONAT(Groesse.BUDGET_MONATE, 1, Stufe.SILBER, true), BUDGET_6(Groesse.BUDGET_MONATE, 6, Stufe.GOLD),
        PLUS_MONAT(Groesse.PLUS_MONATE, 1, Stufe.BRONZE, true), PLUS_12(Groesse.PLUS_MONATE, 12, Stufe.DIAMANT),
        // Lifestyle
        ERSTES_TRAINING(Groesse.TRAININGSTAGE, 1, Stufe.BRONZE), TRAINING_50(Groesse.TRAININGSTAGE, 50, Stufe.SILBER),
        TRAINING_200(Groesse.TRAININGSTAGE, 200, Stufe.GOLD), LAUF_100(Groesse.LAUF_KM, 100, Stufe.SILBER),
        LAUF_1000(Groesse.LAUF_KM, 1000, Stufe.DIAMANT), SCHLAF_30(Groesse.GUTE_NAECHTE, 30, Stufe.SILBER), WIEGEN_10(Groesse.WIEGEN, 10, Stufe.BRONZE),
        // Persönlich (Gewohnheiten, Ziele, Reflexion, Erste Schritte)
        HAKEN_10(Groesse.HAKEN_TAGE, 10, Stufe.BRONZE), HAKEN_50(Groesse.HAKEN_TAGE, 50, Stufe.SILBER), HAKEN_200(Groesse.HAKEN_TAGE, 200, Stufe.GOLD),
        GEWOHNHEIT_7(Groesse.GEWOHNHEIT_SERIE, 7, Stufe.SILBER), GEWOHNHEIT_30(Groesse.GEWOHNHEIT_SERIE, 30, Stufe.GOLD),
        ERSTES_ZIEL(Groesse.ZIELE_ERREICHT, 1, Stufe.BRONZE), ZIELE_5(Groesse.ZIELE_ERREICHT, 5, Stufe.SILBER),
        REFLEXION_7(Groesse.REFLEXION_TAGE, 7, Stufe.BRONZE), REFLEXION_30(Groesse.REFLEXION_TAGE, 30, Stufe.SILBER),
        ERSTE_SCHRITTE(Groesse.ERSTE_SCHRITTE, 1, Stufe.SILBER);

        public final Groesse groesse;
        public final int ziel;
        public final Stufe stufe;
        public final boolean wiederholbar;

        Erfolg(Groesse groesse, int ziel, Stufe stufe) {
            this(groesse, ziel, stufe, false);
        }

        Erfolg(Groesse groesse, int ziel, Stufe stufe, boolean wiederholbar) {
            this.groesse = groesse;
            this.ziel = ziel;
            this.stufe = stufe;
            this.wiederholbar = wiederholbar;
        }
    }

    /**
     * @param sichtbar die Bereiche, deren Erfolge zählen (Studium nur mit angelegtem Studium)
     * @param werte    gemessene Größen (fehlt eine, gilt 0)
     * @param gesamtLp die Punkte des ganzen Studiums (für die Prozent-Erfolge)
     */
    public record Kennzahlen(Set<Bereich> sichtbar, Map<Groesse, Integer> werte, int gesamtLp) {
        public int wert(Groesse g) {
            return werte.getOrDefault(g, 0);
        }
    }

    /** Was gemerkt ist: der Tag des ersten Erreichens und wie oft (bei einmaligen immer 1). */
    public record Gemerkt(LocalDate datum, int anzahl) {

        /** „2026-11-01“ oder „2026-11-01;3“; null bei unlesbarem Wert. */
        public static Gemerkt lesen(String text) {
            try {
                String[] teile = text.split(";");
                return new Gemerkt(LocalDate.parse(teile[0]), teile.length > 1 ? Math.max(1, Integer.parseInt(teile[1])) : 1);
            } catch (RuntimeException unbrauchbar) {
                return null;
            }
        }

        public String text() {
            return datum + (anzahl > 1 ? ";" + anzahl : "");
        }
    }

    /**
     * @param anzahl wie oft erreicht (0 = offen, einmalige 1)
     * @param neu    erreicht oder öfter erreicht, aber noch nicht gemerkt (die Meldung kommt beim nächsten Menü-Aufbau)
     */
    public record Abzeichen(Erfolg erfolg, String titel, boolean erreicht, LocalDate datum, String rest, boolean neu, int anzahl) { }

    private Erfolge() {
    }

    public static List<Abzeichen> auswerten(Kennzahlen k, Map<Erfolg, Gemerkt> gemerkt, LocalDate heute) {
        List<Abzeichen> liste = new ArrayList<>();
        for (Erfolg e : Erfolg.values()) {
            if (!k.sichtbar().contains(e.groesse.bereich)) {
                continue;
            }
            Gemerkt alt = gemerkt.get(e);
            int jetzt = erreicht(e, k) ? (e.wiederholbar ? Math.max(1, k.wert(e.groesse)) : 1) : 0;
            int anzahl = Math.max(alt == null ? 0 : alt.anzahl(), jetzt);
            boolean erreicht = anzahl > 0;
            boolean neu = alt == null ? jetzt > 0 : jetzt > alt.anzahl();
            liste.add(new Abzeichen(e, MotivationText.erfolgTitel(e), erreicht, alt != null ? alt.datum() : erreicht ? heute : null,
                    erreicht ? null : rest(e, k), neu, anzahl));
        }
        return liste;
    }

    static boolean erreicht(Erfolg e, Kennzahlen k) {
        if (e.groesse == Groesse.LP) {
            return k.gesamtLp() > 0 && (long) k.wert(Groesse.LP) * 100 >= (long) e.ziel * k.gesamtLp();
        }
        return k.wert(e.groesse) >= e.ziel;
    }

    private static String rest(Erfolg e, Kennzahlen k) {
        return switch (e.groesse) {
            case LP -> MotivationText.nochLp((int) Math.ceil(e.ziel * k.gesamtLp() / 100.0) - k.wert(Groesse.LP));
            case SERIE_REKORD -> MotivationText.nochTage(e.ziel - k.wert(Groesse.SERIE));
            default -> MotivationText.noch(e.groesse, e.ziel - k.wert(e.groesse));
        };
    }

    // ---------- Zählen (aus den Daten der Bereiche)

    /** Prüfungen mit Note bis {@link #EINSER_NOTE}. */
    public static int einser(Collection<KlausurZeile> zeilen) {
        return (int) zeilen.stream().filter(z -> z.ergebnis() == Versuchsergebnis.BESTANDEN && z.note() != null && z.note() <= EINSER_NOTE).count();
    }

    /** Abgeschlossene Semester (vor dem aktuellen) mit mindestens einer bestandenen Prüfung und keinem Fehlversuch. */
    public static int semesterOhneFehlversuch(Collection<KlausurZeile> zeilen, int aktuellesSemester) {
        Map<Integer, Boolean> sauber = new HashMap<>();
        for (KlausurZeile z : zeilen) {
            if (z.semester() == null || z.semester() >= aktuellesSemester || z.ergebnis() == null || z.ergebnis() == Versuchsergebnis.GEPLANT) {
                continue;
            }
            sauber.merge(z.semester(), z.ergebnis() == Versuchsergebnis.BESTANDEN, Boolean::logicalAnd);
        }
        return (int) sauber.values().stream().filter(b -> b).count();
    }

    /** Wie viele Kalenderwochen (Montag bis Sonntag) mindestens {@code min} Minuten haben. */
    public static int wochenAb(Collection<LernSerie.Einheit> einheiten, int min) {
        return zeitraeumeAb(einheiten, t -> t.with(TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY)), min);
    }

    /** Wie viele Monate mindestens {@code min} Minuten haben. */
    public static int monateAb(Collection<LernSerie.Einheit> einheiten, int min) {
        return zeitraeumeAb(einheiten, YearMonth::from, min);
    }

    private static int zeitraeumeAb(Collection<LernSerie.Einheit> einheiten, Function<LocalDate, Object> zeitraum, int min) {
        Map<Object, Integer> summe = new HashMap<>();
        einheiten.forEach(e -> summe.merge(zeitraum.apply(e.tag()), Math.max(0, e.minuten()), Integer::sum));
        return (int) summe.values().stream().filter(m -> m >= min).count();
    }

    /**
     * Monate von {@code von} bis {@code bis} mit mindestens einem Budget und Ausgaben, in denen keins überschritten ist (Budgets wie heute
     * eingestellt; ohne Umbuchung und Sparen, {@link LebenRechnung#monat}).
     */
    public static int budgetMonate(List<LebenRechnung.Buchung> buchungen, Map<String, BigDecimal> budgets, YearMonth von, YearMonth bis) {
        int anzahl = 0;
        for (YearMonth m = von; !m.isAfter(bis); m = m.plusMonths(1)) {
            List<BudgetRechnung.Stand> stand = BudgetRechnung.stand(budgets, LebenRechnung.monat(buchungen, m).ausgabenJeRubrik());
            if (!stand.isEmpty() && stand.stream().noneMatch(s -> s.stufe() == BudgetRechnung.Stufe.UEBER)
                    && stand.stream().anyMatch(s -> s.ausgegeben().signum() > 0)) {
                anzahl++;
            }
        }
        return anzahl;
    }

    /** Monate von {@code von} bis {@code bis} mit Einnahmen und mehr Einnahmen als Ausgaben. */
    public static int plusMonate(List<LebenRechnung.Buchung> buchungen, YearMonth von, YearMonth bis) {
        int anzahl = 0;
        for (YearMonth m = von; !m.isAfter(bis); m = m.plusMonths(1)) {
            LebenRechnung.Monat monat = LebenRechnung.monat(buchungen, m);
            if (monat.einnahmen().signum() > 0 && monat.saldo().signum() > 0) {
                anzahl++;
            }
        }
        return anzahl;
    }

    /** Nächte mit mindestens {@link #GUTE_NACHT_MINUTEN} Minuten Schlaf (über Mitternacht gerechnet). */
    public static int guteNaechte(Collection<LebenRechnung.Schlaf> naechte) {
        return (int) naechte.stream().filter(n -> n.einschlafen() != null && n.aufwachen() != null).filter(n -> {
            long m = Duration.between(n.einschlafen(), n.aufwachen()).toMinutes();
            return (m < 0 ? m + 24 * 60 : m) >= GUTE_NACHT_MINUTEN;
        }).count();
    }

    /** Für die Meldung: die Titel der neu (oder öfter) erreichten Erfolge, mehrfache mit Anzahl. */
    public static List<String> neueTitel(List<Abzeichen> abzeichen) {
        return abzeichen.stream().filter(Abzeichen::neu).map(a -> a.erfolg().wiederholbar && a.anzahl() > 1
                ? MotivationText.mitAnzahl(a.titel(), a.anzahl()) : a.titel()).toList();
    }
}
