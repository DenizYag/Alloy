package de.studienplaner.service;

import de.studienplaner.model.ArbeitStatus;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Phase 2 (11): die Checkliste zum Monatsende, rein (ohne Spring und JavaFX). Vom letzten Tag eines Monats bis zum
 * {@value #BIS_TAG}. des Folgemonats gilt sie für diesen Monat. Punkte gibt es nur, wenn sie das Profil betreffen (Bereich sichtbar,
 * Daten vorhanden); jeder ist erledigt, wenn die Daten es sagen oder wenn der Nutzer ihn abgehakt hat. Gemerkt wird je Monat unter
 * {@code DATEN_MONATSABSCHLUSS_<JJJJ-MM>} als Liste der abgehakten Punkte, dazu {@link #ZU}, wenn die Liste geschlossen wurde.
 */
public final class Monatsabschluss {

    /** Bis zu diesem Tag des Folgemonats erscheint die Liste. */
    public static final int BIS_TAG = 5;
    /** Merker: die Liste dieses Monats ist geschlossen. */
    public static final String ZU = "ZU";
    /** Ein Auszug „deckt das Monatsende ab“, wenn er höchstens so viele Tage vor dem letzten Tag endet (letzter Bankarbeitstag). */
    static final int AUSZUG_SPIELRAUM_TAGE = 4;

    private Monatsabschluss() {
    }

    public enum Art { EINSAETZE, LOHN, KONTOAUSZUG, BUDGET }

    /** Ein Punkt der Liste; {@code vonHand}: abgehakt, obwohl die Daten noch Offenes zeigen. */
    public record Punkt(Art art, String text, boolean erledigt, boolean vonHand, Navigationsziel ziel) {
    }

    public record Stand(YearMonth monat, List<Punkt> punkte, boolean geschlossen) {
        /** Zeigen, solange sie nicht geschlossen ist und noch ein Punkt offen ist. */
        public boolean zeigen() {
            return !geschlossen && punkte.stream().anyMatch(p -> !p.erledigt());
        }

        public long erledigt() {
            return punkte.stream().filter(Punkt::erledigt).count();
        }
    }

    /** Der Monat, für den heute die Liste gilt; leer außerhalb der Zeit (2. bis Vorletzter, ab dem 6.). */
    public static Optional<YearMonth> monat(LocalDate heute) {
        if (heute.getDayOfMonth() == heute.lengthOfMonth()) {
            return Optional.of(YearMonth.from(heute));
        }
        return heute.getDayOfMonth() <= BIS_TAG ? Optional.of(YearMonth.from(heute).minusMonths(1)) : Optional.empty();
    }

    /** Der Schlüssel des Merkers (ohne DATEN_). */
    public static String schluessel(YearMonth monat) {
        return "MONATSABSCHLUSS_" + monat;
    }

    /**
     * @param zeilen   die Zeilen der Einsätze-Tabelle des Monats ({@code JobService.termineImMonat}); null = Arbeit nicht sichtbar
     * @param auszuege die importierten Kontoauszüge; null = Finanzen nicht sichtbar
     * @param budgets  der Stand der Budgets im Monat; null = Finanzen nicht sichtbar
     * @param merker   der gespeicherte Merker des Monats (null = keiner)
     */
    public static Stand stand(YearMonth monat, LocalDate heute, List<JobService.TerminZeile> zeilen, List<LebenService.Auszug> auszuege,
                              List<BudgetRechnung.Stand> budgets, String merker) {
        Set<String> gemerkt = lesen(merker);
        List<Punkt> punkte = new ArrayList<>();
        if (zeilen != null) {
            List<JobService.TerminZeile> einsaetze = zeilen.stream().filter(z -> !z.monatsZeile() && !z.trenner()).toList();
            if (!einsaetze.isEmpty()) {
                long ohne = einsaetze.stream().filter(z -> z.status() == ArbeitStatus.GEPLANT && z.datum() != null && !z.datum().isAfter(heute)).count();
                punkte.add(punkt(Art.EINSAETZE, EffizienzText.einsaetzeOhneStatus(ohne, monat), ohne == 0, gemerkt, Navigationsziel.ARBEIT_EINSAETZE));
            }
            List<JobService.TerminZeile> monate = zeilen.stream().filter(JobService.TerminZeile::monatsZeile).toList();
            if (!monate.isEmpty()) {
                long offen = monate.stream().filter(z -> z.status() != ArbeitStatus.ERHALTEN && z.status() != ArbeitStatus.AUSGEFALLEN).count();
                punkte.add(punkt(Art.LOHN, EffizienzText.lohnOffen(offen, monat), offen == 0, gemerkt, Navigationsziel.ARBEIT_EINSAETZE));
            }
        }
        if (auszuege != null && !auszuege.isEmpty()) {
            LocalDate ende = monat.atEndOfMonth();
            boolean da = auszuege.stream().anyMatch(a -> a.von() != null && a.bis() != null && !a.von().isAfter(ende)
                    && !a.bis().isBefore(ende.minusDays(AUSZUG_SPIELRAUM_TAGE)));
            punkte.add(punkt(Art.KONTOAUSZUG, EffizienzText.kontoauszug(da, monat), da, gemerkt, Navigationsziel.FINANZEN));
        }
        if (budgets != null && budgets.stream().anyMatch(b -> b.budget() != null && b.budget().signum() > 0)) {
            long ueber = budgets.stream().filter(b -> b.stufe() == BudgetRechnung.Stufe.UEBER).count();
            punkte.add(punkt(Art.BUDGET, EffizienzText.budgetsUeber(ueber, monat), ueber == 0, gemerkt, Navigationsziel.FINANZEN));
        }
        return new Stand(monat, List.copyOf(punkte), gemerkt.contains(ZU));
    }

    private static Punkt punkt(Art art, String text, boolean ausDaten, Set<String> gemerkt, Navigationsziel ziel) {
        boolean vonHand = !ausDaten && gemerkt.contains(art.name());
        return new Punkt(art, text, ausDaten || vonHand, vonHand, ziel);
    }

    /** Die gemerkten Einträge (Komma-Liste; null und leer = keine). */
    public static Set<String> lesen(String merker) {
        Set<String> s = new LinkedHashSet<>();
        if (merker != null) {
            for (String teil : merker.split(",")) {
                if (!teil.isBlank()) {
                    s.add(teil.strip());
                }
            }
        }
        return s;
    }

    /** Der Merker mit {@code eintrag} an oder aus. */
    public static String setzen(String merker, String eintrag, boolean an) {
        Set<String> s = lesen(merker);
        if (an) {
            s.add(eintrag);
        } else {
            s.remove(eintrag);
        }
        return String.join(",", s);
    }
}
