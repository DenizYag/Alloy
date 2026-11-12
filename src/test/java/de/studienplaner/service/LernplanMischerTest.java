package de.studienplaner.service;

import de.studienplaner.service.LernplanAnalyse.Belegt;
import de.studienplaner.service.LernplanAnalyse.Einheit;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** "Neu mischen" ohne Datenbank: erfundene Einheiten, Regeln der Verteiler, feste Einheiten, unmögliche Fälle. */
class LernplanMischerTest {

    private static final LocalDate AB = LocalDate.of(2027, 1, 4); // Montag
    private static final LernOptionen OPTIONEN = new LernOptionen(4, 6, 2, 9, 20, 0, Lernstufe.BOSS, 120);

    private static List<Einheit> standard() {
        return List.of(new Einheit(1, AB, 9 * 60, 120), new Einheit(1, AB.plusDays(1), 9 * 60, 120), new Einheit(1, AB.plusDays(2), 9 * 60, 120),
                new Einheit(2, AB, 13 * 60, 120));
    }

    @Test
    void dieEinheitenKommenAufAndereTageDieAnzahlJeModulBleibtUndAlleRegelnGelten() {
        List<Einheit> vorher = standard();
        Map<Long, LocalDate> pruefung = Map.of(1L, AB.plusDays(14), 2L, AB.plusDays(14));

        Optional<List<Einheit>> gemischt = LernplanMischer.mische(OPTIONEN, List.of(), vorher, Set.of(), pruefung, AB, 7L);

        assertThat(gemischt).isPresent();
        List<Einheit> nachher = gemischt.get();
        assertThat(nachher).hasSameSizeAs(vorher);
        assertThat(nachher.stream().filter(e -> e.modulId() == 1)).hasSize(3);
        assertThat(nachher.stream().filter(e -> e.modulId() == 2)).hasSize(1);
        assertThat(LernplanMischer.andereTage(vorher, nachher)).as("mindestens ein Teil wechselt den Tag").isTrue();
        for (Einheit e : nachher) {
            assertThat(e.datum()).isBetween(AB, AB.plusDays(13));
            List<Einheit> andere = new ArrayList<>(nachher);
            andere.remove(e);
            assertThat(Verteilerregeln.verstoesse(OPTIONEN, List.of(), andere, e)).as(e.toString()).isEmpty();
        }
    }

    @Test
    void gleicherStartwertGibtDieselbeVerteilungEinAndererStartwertEineAndere() {
        Map<Long, LocalDate> pruefung = Map.of(1L, AB.plusDays(28), 2L, AB.plusDays(28));

        var eins = LernplanMischer.mische(OPTIONEN, List.of(), standard(), Set.of(), pruefung, AB, 1L).orElseThrow();
        var nochmal = LernplanMischer.mische(OPTIONEN, List.of(), standard(), Set.of(), pruefung, AB, 1L).orElseThrow();
        var anders = LernplanMischer.mische(OPTIONEN, List.of(), standard(), Set.of(), pruefung, AB, 2L).orElseThrow();

        assertThat(nochmal).isEqualTo(eins);
        assertThat(anders).isNotEqualTo(eins);
    }

    @Test
    void festeEinheitenBleibenLiegenUndLernfreieTageBleibenFrei() {
        List<Einheit> vorher = standard();
        Set<Einheit> fest = Set.of(vorher.get(3));
        List<Belegt> lernfrei = new ArrayList<>();
        for (int i = 1; i < 10; i++) { // nur der Montag, Dienstag und Mittwoch der ersten Woche und der Montag danach sind frei
            if (i != 1 && i != 2 && i != 3 && i != 7) {
                lernfrei.add(Belegt.ganzerTag(AB.plusDays(i)));
            }
        }

        var gemischt = LernplanMischer.mische(OPTIONEN, lernfrei, vorher, fest, Map.of(1L, AB.plusDays(10), 2L, AB.plusDays(10)), AB, 5L).orElseThrow();

        assertThat(gemischt).contains(vorher.get(3));
        assertThat(gemischt.stream().filter(e -> !fest.contains(e)).map(Einheit::datum)).allSatisfy(d -> assertThat(lernfrei).noneMatch(b -> b.datum().equals(d)));
    }

    @Test
    void gibtEsNurEineMoeglichkeitMeldetDerMischerKeineAndereVerteilung() {
        // Prüfung übermorgen: nur der Tag AB steht zur Wahl, und dort liegt die Einheit schon
        List<Einheit> eine = List.of(new Einheit(1, AB, 9 * 60, 120));
        assertThat(LernplanMischer.mische(OPTIONEN, List.of(), eine, Set.of(), Map.of(1L, AB.plusDays(1)), AB, 3L)).isEmpty();
        // alles fest: nichts zu mischen
        assertThat(LernplanMischer.mische(OPTIONEN, List.of(), eine, Set.copyOf(eine), Map.of(1L, AB.plusDays(30)), AB, 3L)).isEmpty();
        // keine Einheiten
        assertThat(LernplanMischer.mische(OPTIONEN, List.of(), List.of(), Set.of(), Map.of(), AB, 3L)).isEmpty();
    }
}
