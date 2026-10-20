package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Zitat ohne Wiederholung: Abdeckung, Stabilität und Anschluss zwischen den Durchläufen (reine Logik). */
class ZitatReihenfolgeTest {

    private static final LocalDate START = LocalDate.of(2026, 1, 1);

    private static int index(int anzahl, long tageNachStart) {
        return ZitatReihenfolge.index(anzahl, START.plusDays(tageNachStart));
    }

    @Test
    void einDurchlaufZeigtJedesZitatGenauEinmal() {
        int n = 118;
        // Ein Durchlauf umfasst n aufeinanderfolgende Tage ab einer Durchlaufgrenze.
        long grenze = Math.floorDiv(START.toEpochDay(), (long) n) * n + n - START.toEpochDay();
        Set<Integer> gesehen = new HashSet<>();
        for (int tag = 0; tag < n; tag++) {
            assertThat(gesehen.add(index(n, grenze + tag))).as("Tag " + tag).isTrue();
        }
        assertThat(gesehen).hasSize(n).allMatch(i -> i >= 0 && i < n);
    }

    @Test
    void imDurchlaufGibtEsKeineWiederholungAuchBeiKleinenZahlen() {
        for (int n : new int[] {3, 4, 5, 7, 20}) {
            for (long nummer = -3; nummer < 40; nummer++) {
                assertThat(ZitatReihenfolge.durchlauf(n, nummer)).as("n=" + n + " Durchlauf " + nummer)
                        .containsExactlyInAnyOrderElementsOf(java.util.stream.IntStream.range(0, n).boxed().toList());
            }
        }
    }

    @Test
    void gleicherTagGibtImmerDasselbeZitat() {
        for (int tag = 0; tag < 400; tag += 7) {
            assertThat(index(118, tag)).isEqualTo(index(118, tag));
        }
        // Die Reihenfolge hängt nur vom Datum ab, nicht von einem Zustand: zwei Aufrufe in beliebiger Reihenfolge stimmen überein.
        int spaeter = index(118, 300);
        index(118, 5);
        assertThat(index(118, 300)).isEqualTo(spaeter);
    }

    @Test
    void amUebergangZwischenZweiDurchlaeufenWiederholtSichNichts() {
        for (int n : new int[] {3, 4, 5, 10, 118}) {
            for (long tag = 0; tag < 3000; tag++) {
                assertThat(index(n, tag + 1)).as("n=" + n + " Tag " + tag).isNotEqualTo(index(n, tag));
            }
        }
    }

    @Test
    void auchDerAnschlussAmDurchlaufendeWirdGeprueft() {
        // Über viele Durchläufe: letztes Zitat von k ist nie das erste von k + 1.
        for (int n : new int[] {3, 4, 6, 118}) {
            for (long k = -50; k < 500; k++) {
                List<Integer> aktuell = ZitatReihenfolge.durchlauf(n, k);
                List<Integer> naechster = ZitatReihenfolge.durchlauf(n, k + 1);
                assertThat(naechster.get(0)).as("n=" + n + " k=" + k).isNotEqualTo(aktuell.get(n - 1));
            }
        }
    }

    @Test
    void dieDurchlaeufeSindVerschiedenGemischt() {
        Set<List<Integer>> verschieden = new HashSet<>();
        for (long k = 0; k < 20; k++) {
            verschieden.add(ZitatReihenfolge.durchlauf(118, k));
        }
        assertThat(verschieden).hasSizeGreaterThan(15);
        assertThat(ZitatReihenfolge.durchlauf(118, 0)).isNotEqualTo(java.util.stream.IntStream.range(0, 118).boxed().toList());
    }

    @Test
    void zweiZitateWechselnSichAb() {
        for (long tag = 0; tag < 30; tag++) {
            assertThat(index(2, tag)).isNotEqualTo(index(2, tag + 1));
        }
    }

    @Test
    void einZitatIstImmerDasselbe() {
        assertThat(index(1, 0)).isZero();
        assertThat(index(1, 500)).isZero();
    }

    @Test
    void tageVor1970FunktionierenAuch() {
        LocalDate alt = LocalDate.of(1960, 5, 17);
        assertThat(ZitatReihenfolge.index(118, alt)).isBetween(0, 117);
        assertThat(ZitatReihenfolge.index(118, alt.plusDays(1))).isNotEqualTo(ZitatReihenfolge.index(118, alt));
    }

    @Test
    void ohneZitatGibtEsKeinenPlatz() {
        assertThatThrownBy(() -> ZitatReihenfolge.index(0, START)).isInstanceOf(IllegalArgumentException.class);
    }
}
