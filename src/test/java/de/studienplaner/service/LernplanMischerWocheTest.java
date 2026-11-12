package de.studienplaner.service;

import de.studienplaner.service.LernplanAnalyse.Einheit;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * "Neu mischen" tauscht die Tage nur INNERHALB derselben Woche (Montag bis Sonntag, ab Planstart): Gemessen war, dass Einheiten in andere Wochen wanderten (je Woche
 * 6/6/6/6 vorher, 4/6/5/3 nachher). Erfundene Einheiten.
 */
class LernplanMischerWocheTest {

    private static final LocalDate MONTAG = LocalDate.of(2027, 1, 4);
    private static final LernOptionen OPTIONEN = new LernOptionen(4, 6, 2, 9, 20, 0, Lernstufe.BOSS, 120);

    private static Map<LocalDate, Integer> minutenProWoche(List<Einheit> einheiten) {
        Map<LocalDate, Integer> karte = new TreeMap<>();
        einheiten.forEach(e -> karte.merge(e.datum().minusDays(e.datum().getDayOfWeek().getValue() - 1L), e.dauerMinuten(), Integer::sum));
        return karte;
    }

    private static List<Einheit> sechsWochen() {
        List<Einheit> liste = new ArrayList<>();
        for (int woche = 0; woche < 6; woche++) {
            liste.add(new Einheit(1, MONTAG.plusWeeks(woche), 9 * 60, 120));
            liste.add(new Einheit(1, MONTAG.plusWeeks(woche).plusDays(1), 9 * 60, 120));
            liste.add(new Einheit(2, MONTAG.plusWeeks(woche).plusDays(2), 13 * 60, 120));
        }
        return liste;
    }

    @Test
    void keineEinheitWandertInEineAndereWocheUndDieStundenJeWocheBleibenGleich() {
        List<Einheit> vorher = sechsWochen();
        Map<Long, LocalDate> pruefung = Map.of(1L, MONTAG.plusWeeks(8), 2L, MONTAG.plusWeeks(8));

        for (long startwert = 1; startwert <= 20; startwert++) {
            Optional<List<Einheit>> gemischt = LernplanMischer.mische(OPTIONEN, List.of(), vorher, Set.of(), pruefung, MONTAG, startwert);
            if (gemischt.isEmpty()) {
                continue;
            }
            assertThat(minutenProWoche(gemischt.get())).as("Stunden je Woche, Startwert " + startwert).isEqualTo(minutenProWoche(vorher));
            assertThat(gemischt.get()).hasSameSizeAs(vorher);
        }
        assertThat(LernplanMischer.mische(OPTIONEN, List.of(), vorher, Set.of(), pruefung, MONTAG, 3L)).as("mindestens eine Verteilung ist möglich").isPresent();
    }

    @Test
    void mindestensEinTeilWechseltDenTagSonstGibtEsKeineAndereVerteilung() {
        Map<Long, LocalDate> pruefung = Map.of(1L, MONTAG.plusWeeks(8), 2L, MONTAG.plusWeeks(8));
        List<Einheit> vorher = sechsWochen();

        LernplanMischer.mische(OPTIONEN, List.of(), vorher, Set.of(), pruefung, MONTAG, 5L)
                .ifPresent(nachher -> assertThat(LernplanMischer.andereTage(vorher, nachher)).isTrue());
        // eine einzige Einheit an einem Tag mit nur diesem einen möglichen Tag (Planstart am Sonntag): nichts zu mischen
        LocalDate sonntag = MONTAG.plusDays(6);
        List<Einheit> eine = List.of(new Einheit(1, sonntag, 9 * 60, 120));
        assertThat(LernplanMischer.mische(OPTIONEN, List.of(), eine, Set.of(), Map.of(1L, MONTAG.plusWeeks(8)), sonntag, 1L)).isEmpty();
    }

    @Test
    void dieErsteWocheKenntNurDieTageAbPlanstartUndDieLetzteNurBisZurPruefung() {
        LocalDate donnerstag = MONTAG.plusDays(3);
        assertThat(LernplanMischer.wochentage(donnerstag.plusDays(1), donnerstag, MONTAG.plusWeeks(5)))
                .containsExactly(donnerstag, donnerstag.plusDays(1), donnerstag.plusDays(2), donnerstag.plusDays(3));
        assertThat(LernplanMischer.wochentage(MONTAG.plusWeeks(2).plusDays(2), MONTAG, MONTAG.plusWeeks(2).plusDays(3)))
                .containsExactly(MONTAG.plusWeeks(2), MONTAG.plusWeeks(2).plusDays(1), MONTAG.plusWeeks(2).plusDays(2), MONTAG.plusWeeks(2).plusDays(3));
    }

    @Test
    void materialStueckeAlsFesteEinheitenBleibenLiegen() {
        Einheit fest = new Einheit(1, MONTAG.plusDays(1), 9 * 60, 120);
        List<Einheit> alle = new ArrayList<>(sechsWochen());
        alle.add(fest);

        Optional<List<Einheit>> gemischt = LernplanMischer.mische(OPTIONEN, List.of(), alle, Set.of(fest), Map.of(1L, MONTAG.plusWeeks(8), 2L, MONTAG.plusWeeks(8)), MONTAG, 9L);

        assertThat(gemischt).isPresent();
        assertThat(gemischt.get()).contains(fest);
    }
}
