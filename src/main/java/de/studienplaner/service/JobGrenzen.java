package de.studienplaner.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Runde 8: Hinweise im Job-Formular aus den Stammdaten (Art der Beschäftigung) und den Werten des Jahres ({@link SteuerWerte}): Minijob-Grenze,
 * Mindestlohn, 20 Stunden je Woche als Werkstudent (rein). Warnungen blockieren nie.
 */
public final class JobGrenzen {

    /** In der Vorlesungszeit höchstens so viele Stunden je Woche (Werkstudentenprivileg, Quelle: Runde-8-Recherche, z. B. finanzklug.de). */
    public static final int WERKSTUDENT_STUNDEN = 20;

    private JobGrenzen() {
    }

    /**
     * @param monat       Verdienst im Monat (null = unbekannt)
     * @param stundenlohn Lohn je Stunde (null = unbekannt)
     * @param stunden     vereinbarte Stunden je Woche (null = unbekannt)
     */
    public static List<String> hinweise(Stammdaten.Beschaeftigung art, int jahr, BigDecimal monat, BigDecimal stundenlohn, BigDecimal stunden) {
        SteuerWerte.Werte w = SteuerWerte.fuer(jahr);
        List<String> h = new ArrayList<>();
        SteuerWerte.mindestlohnFehltText(jahr).ifPresent(h::add); // Runde 9: die App hat kein Internet, also sichtbar sagen
        if (stundenlohn != null && stundenlohn.signum() > 0 && stundenlohn.doubleValue() < w.mindestlohn()) {
            h.add(Sprache.t("Unter dem Mindestlohn (" + FinanzPrognose.euro(w.mindestlohn()) + " je Stunde, " + jahr + ").",
                    "Below the minimum wage (" + FinanzPrognose.euro(w.mindestlohn()) + " per hour, " + jahr + ")."));
        }
        if (art == Stammdaten.Beschaeftigung.MINIJOB && monat != null && monat.doubleValue() > w.minijobGrenze()) {
            h.add(Sprache.t("Über der Minijob-Grenze (" + FinanzPrognose.euro(w.minijobGrenze()) + " im Monat, " + jahr + ").",
                    "Above the minijob limit (" + FinanzPrognose.euro(w.minijobGrenze()) + " per month, " + jahr + ")."));
        }
        if (art == Stammdaten.Beschaeftigung.WERKSTUDENT && stunden != null && stunden.doubleValue() > WERKSTUDENT_STUNDEN) {
            h.add(Sprache.t("Werkstudent: in der Vorlesungszeit höchstens " + WERKSTUDENT_STUNDEN + " Stunden je Woche.",
                    "Working student: during lecture time at most " + WERKSTUDENT_STUNDEN + " hours per week."));
        }
        return h;
    }

    /** Runde 9 (F2): so viele Wochen über 20 Stunden sind im Zeitjahr (365 Tage) höchstens erlaubt (26-Wochen-Regel, Quelle in {@link SteuerWerte}). */
    public static final int WOCHEN_MAX = 26;

    /** Ein Einsatz mit seinen Minuten (aus der Seite Arbeit). */
    public record Einsatz(LocalDate datum, int minuten) { }

    /**
     * Runde 9 (F2): Vorlesungszeit = das Semester ohne Prüfungsphase (dieselbe Regel wie {@link SemesterDatum#pruefungsphase}: WiSe Oktober bis
     * 14. Januar, SoSe April bis 14. Juli) und ohne Weihnachtspause. Eine Annahme, solange die App keine Vorlesungszeiten der Hochschule kennt.
     */
    public static boolean vorlesungszeit(LocalDate tag) {
        return !SemesterDatum.pruefungsphase(1, 1, tag).enthaelt(tag) && !Vorlesungsfrei.inWeihnachtspause(tag);
    }

    /**
     * Runde 9 (F2): Hinweise nach den tatsächlichen Stunden als Werkstudent (Warnungen, nie blockierend): Wochen in der Vorlesungszeit mit mehr
     * als 20 Stunden und die 26-Wochen-Regel (Wochen über 20 Stunden in den letzten 365 Tagen). Leer = alles in Ordnung.
     */
    public static List<String> werkstudentIst(List<Einsatz> einsaetze, LocalDate heute) {
        java.util.Map<LocalDate, Integer> jeWoche = new java.util.TreeMap<>();
        for (Einsatz e : einsaetze) {
            if (!e.datum().isAfter(heute) && e.datum().isAfter(heute.minusDays(365))) {
                jeWoche.merge(KalenderNavigation.wochenStart(e.datum()), e.minuten(), Integer::sum);
            }
        }
        List<String> h = new ArrayList<>();
        java.util.List<LocalDate> ueber = jeWoche.entrySet().stream().filter(x -> x.getValue() > WERKSTUDENT_STUNDEN * 60).map(java.util.Map.Entry::getKey)
                .toList();
        java.util.List<LocalDate> imSemester = ueber.stream().filter(JobGrenzen::vorlesungszeit).toList();
        if (!imSemester.isEmpty()) {
            LocalDate letzte = imSemester.get(imSemester.size() - 1);
            String ab = letzte.format(java.time.format.DateTimeFormatter.ofPattern("dd.MM."));
            h.add(Sprache.t("Werkstudent: " + (imSemester.size() == 1 ? "1 Woche" : imSemester.size() + " Wochen") + " in der Vorlesungszeit über "
                    + WERKSTUDENT_STUNDEN + " Stunden (zuletzt ab " + ab + ": " + stunden(jeWoche.get(letzte)) + ").",
                    "Working student: " + (imSemester.size() == 1 ? "1 week" : imSemester.size() + " weeks") + " during lecture time over "
                    + WERKSTUDENT_STUNDEN + " hours (most recently from " + ab + ": " + stunden(jeWoche.get(letzte)) + ")."));
        }
        if (ueber.size() > WOCHEN_MAX) {
            h.add(Sprache.t("Werkstudent: " + ueber.size() + " Wochen über " + WERKSTUDENT_STUNDEN + " Stunden in 12 Monaten, mehr als " + WOCHEN_MAX
                    + ". Dann zahlst du Kranken-, Pflege- und Arbeitslosenversicherung.",
                    "Working student: " + ueber.size() + " weeks over " + WERKSTUDENT_STUNDEN + " hours in 12 months, more than " + WOCHEN_MAX
                    + ". Then you pay health, long-term care and unemployment insurance."));
        } else if (ueber.size() >= WOCHEN_MAX - 4) {
            h.add(Sprache.t("Werkstudent: schon " + ueber.size() + " von " + WOCHEN_MAX + " Wochen über " + WERKSTUDENT_STUNDEN + " Stunden in 12 Monaten.",
                    "Working student: already " + ueber.size() + " of " + WOCHEN_MAX + " weeks over " + WERKSTUDENT_STUNDEN + " hours in 12 months."));
        }
        return h;
    }

    private static String stunden(int minuten) {
        return minuten % 60 == 0 ? minuten / 60 + " h" : minuten / 60 + " h " + minuten % 60 + " min";
    }
}
