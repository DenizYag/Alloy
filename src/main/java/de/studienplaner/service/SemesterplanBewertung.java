package de.studienplaner.service;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Wie gut ein Semesterplan die Wünsche erfüllt (rein): je Wunsch ein Wert von 0 bis 1, gewichtet nach dem Prio-Regler (Egal 0, Nett 1, Wichtig 3),
 * zusammen eine Gesamtbewertung in Prozent. Dazu die Warnungen (nie blockierend): zu wenige oder zu viele Punkte, viele Tage, lange Lücken,
 * Überschneidung mit der Arbeit, verfehlte wichtige Wünsche und Module, die nicht in den Plan passten.
 */
public final class SemesterplanBewertung {

    /** Die Wünsche aus Schritt 1, in der Reihenfolge der Anzeige. */
    public enum Wunsch {
        WENIG_TAGE(Sprache.t("Wenig Tage", "Few days")), TAGE_NAH(Sprache.t("Tage nah beieinander", "Days close together")),
        WUNSCHTAGE(Sprache.t("Wunschtage", "Preferred days")), AUSGESCHLOSSEN(Sprache.t("Ausgeschlossene Tage", "Excluded days")),
        FRUEHESTE(Sprache.t("Früheste Uhrzeit", "Earliest time")), SPAETESTE(Sprache.t("Späteste Uhrzeit", "Latest time")),
        PAUSE(Sprache.t("Mindestpause", "Minimum break"));

        private final String titel;

        Wunsch(String titel) {
            this.titel = titel;
        }

        public String titel() {
            return titel;
        }
    }

    /** Wohin der Link einer Warnung führt. */
    public enum Stelle { EINSTELLUNGEN, MODULE, PLAN }

    public record Warnung(String text, Stelle stelle) { }

    /** Ein Termin im Plan: Modul, Gruppe (null = Vorlesung), Zeit und ob der Nutzer anwesend ist. */
    public record Teil(long modulId, Integer gruppe, Lehrzeit zeit, boolean anwesend) { }

    /** Ein Wunsch mit seinem Gewicht (0 = egal) und dem erreichten Wert (0 bis 1). */
    public record Wert(Wunsch wunsch, int gewicht, double erreicht) {
        public int prozent() {
            return (int) Math.round(erreicht * 100);
        }
    }

    public record Ergebnis(int gesamtProzent, List<Wert> werte, List<Warnung> warnungen, int lp, int tage) { }

    /** Lücke zwischen zwei Terminen eines Tages, ab der gewarnt wird (Minuten). */
    public static final int LANGE_LUECKE = 180;
    /** Ab so vielen Tagen in der Woche wird gewarnt. */
    public static final int VIELE_TAGE = 5;

    private SemesterplanBewertung() {
    }

    public static int gewicht(int prio) {
        return prio <= SemesterplanDaten.EGAL ? 0 : prio == SemesterplanDaten.NETT ? 1 : 3;
    }

    /** Nur die Werte je Wunsch (schnell, für den Verteiler). */
    public static Map<Wunsch, Double> werte(List<Teil> teile, SemesterplanDaten.Wuensche w) {
        Map<Wunsch, Double> werte = new EnumMap<>(Wunsch.class);
        Set<DayOfWeek> tage = tage(teile);
        int n = tage.size();
        werte.put(Wunsch.WENIG_TAGE, n <= 1 ? 1.0 : Math.max(0, 1 - (n - 1) / 4.0));
        if (n <= 1) {
            werte.put(Wunsch.TAGE_NAH, 1.0);
        } else {
            int spanne = ((TreeSet<DayOfWeek>) tage).last().getValue() - ((TreeSet<DayOfWeek>) tage).first().getValue() + 1;
            werte.put(Wunsch.TAGE_NAH, Math.max(0, 1 - (spanne - n) / 3.0));
        }
        Set<String> wunsch = Set.copyOf(w.wunschtage);
        Set<String> aus = Set.copyOf(w.ausgeschlossen);
        werte.put(Wunsch.WUNSCHTAGE, wunsch.isEmpty() ? 1.0 : anteil(teile, t -> wunsch.contains(t.zeit().wochentag().name())));
        werte.put(Wunsch.AUSGESCHLOSSEN, aus.isEmpty() ? 1.0 : anteil(teile, t -> !aus.contains(t.zeit().wochentag().name())));
        LocalTime frueh = zeit(w.frueheste, LocalTime.of(8, 0));
        LocalTime spaet = zeit(w.spaeteste, LocalTime.of(18, 0));
        werte.put(Wunsch.FRUEHESTE, anteil(teile, t -> !t.zeit().von().isBefore(frueh)));
        werte.put(Wunsch.SPAETESTE, anteil(teile, t -> !t.zeit().bis().isAfter(spaet)));
        int paare = 0;
        int gut = 0;
        for (List<Teil> tag : jeTag(teile).values()) {
            for (int i = 1; i < tag.size(); i++) {
                paare++;
                if (luecke(tag.get(i - 1), tag.get(i)) >= w.pauseMinuten) {
                    gut++;
                }
            }
        }
        werte.put(Wunsch.PAUSE, paare == 0 ? 1.0 : gut / (double) paare);
        return werte;
    }

    /** Gesamt in Prozent (0 bis 100); sind alle Wünsche egal, 100. */
    public static int gesamt(Map<Wunsch, Double> werte, SemesterplanDaten.Wuensche w) {
        double summe = 0;
        int gewichte = 0;
        for (Map.Entry<Wunsch, Double> e : werte.entrySet()) {
            int g = gewicht(prio(e.getKey(), w));
            summe += g * e.getValue();
            gewichte += g;
        }
        return gewichte == 0 ? 100 : (int) Math.round(summe * 100 / gewichte);
    }

    public static int prio(Wunsch wunsch, SemesterplanDaten.Wuensche w) {
        return switch (wunsch) {
            case WENIG_TAGE -> w.wenigTage;
            case TAGE_NAH -> w.tageNah;
            case WUNSCHTAGE -> w.wunschtagePrio;
            case AUSGESCHLOSSEN -> w.ausgeschlossenPrio;
            case FRUEHESTE -> w.fruehestePrio;
            case SPAETESTE -> w.spaetestePrio;
            case PAUSE -> w.pausePrio;
        };
    }

    /**
     * Die volle Bewertung für Schritt 3.
     *
     * @param job        Arbeitseinsätze im Semester (nur zum Warnen)
     * @param draussen   Module, die nicht passten, mit Namen (Warnung je Modul)
     */
    public static Ergebnis bewerten(List<Teil> teile, SemesterplanDaten d, int lp, List<Lehrzeit> job, List<String> draussen) {
        Map<Wunsch, Double> werte = werte(teile, d.wuensche);
        List<Wert> liste = new ArrayList<>();
        werte.forEach((wunsch, wert) -> liste.add(new Wert(wunsch, gewicht(prio(wunsch, d.wuensche)), wert)));
        List<Warnung> warnungen = new ArrayList<>();
        if (lp < d.mindestLp) {
            warnungen.add(new Warnung(SemesterplanText.zuWenigLp(lp, d.mindestLp), Stelle.MODULE));
        } else if (lp > d.mindestLp * 1.2) {
            warnungen.add(new Warnung(SemesterplanText.vielLp(lp, d.mindestLp), Stelle.PLAN));
        }
        int tage = tage(teile).size();
        if (tage >= VIELE_TAGE) {
            warnungen.add(new Warnung(SemesterplanText.vieleTage(tage), Stelle.EINSTELLUNGEN));
        }
        jeTag(teile).forEach((tag, liste2) -> {
            int groesste = 0;
            for (int i = 1; i < liste2.size(); i++) {
                groesste = Math.max(groesste, luecke(liste2.get(i - 1), liste2.get(i)));
            }
            if (groesste >= LANGE_LUECKE) {
                warnungen.add(new Warnung(SemesterplanText.langeLuecke(tag, groesste), Stelle.PLAN));
            }
        });
        Set<DayOfWeek> jobTage = new TreeSet<>();
        for (Teil t : teile) {
            for (Lehrzeit j : job) {
                if (t.zeit().ueberschneidet(j)) {
                    jobTage.add(t.zeit().wochentag());
                }
            }
        }
        jobTage.forEach(tag -> warnungen.add(new Warnung(SemesterplanText.jobUeberschneidung(tag), Stelle.PLAN)));
        for (Wert wert : liste) {
            if (wert.gewicht() == gewicht(SemesterplanDaten.WICHTIG) && wert.erreicht() < 1) {
                warnungen.add(new Warnung(SemesterplanText.wunschVerfehlt(wert.wunsch().titel(), wert.prozent()), Stelle.EINSTELLUNGEN));
            }
        }
        draussen.forEach(grund -> warnungen.add(new Warnung(grund, Stelle.MODULE)));
        return new Ergebnis(gesamt(werte, d.wuensche), liste, warnungen, lp, tage);
    }

    private static Set<DayOfWeek> tage(List<Teil> teile) {
        Set<DayOfWeek> tage = new TreeSet<>();
        teile.forEach(t -> tage.add(t.zeit().wochentag()));
        return tage;
    }

    private static Map<DayOfWeek, List<Teil>> jeTag(List<Teil> teile) {
        Map<DayOfWeek, List<Teil>> karte = new EnumMap<>(DayOfWeek.class);
        teile.forEach(t -> karte.computeIfAbsent(t.zeit().wochentag(), k -> new ArrayList<>()).add(t));
        karte.values().forEach(l -> l.sort(Comparator.comparing((Teil t) -> t.zeit().von())));
        return karte;
    }

    /** Minuten zwischen dem Ende des einen und dem Beginn des nächsten Termins (negativ bei Überschneidung). */
    private static int luecke(Teil vorher, Teil nachher) {
        return (int) java.time.Duration.between(vorher.zeit().bis(), nachher.zeit().von()).toMinutes();
    }

    private static double anteil(List<Teil> teile, java.util.function.Predicate<Teil> gut) {
        return teile.isEmpty() ? 1.0 : teile.stream().filter(gut).count() / (double) teile.size();
    }

    private static LocalTime zeit(String text, LocalTime ersatz) {
        try {
            return LocalTime.parse(text);
        } catch (RuntimeException unlesbar) {
            return ersatz;
        }
    }
}
