package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Lauf Material-Wochen: Anzahl leer = alle Termine, Hinweiszeilen und die Spalte "Semester" (reine Logik, ohne Spring und JavaFX). */
class MaterialWochenTextTest {

    private static Materialtermine.Eingabe eingabe(int blaetter) {
        LocalTime zehn = LocalTime.of(10, 0);
        return new Materialtermine.Eingabe(LocalDate.of(2026, 11, 12), LocalDate.of(2027, 2, 18), 1, 1,
                List.of(Materialtermine.Zeile.fest(Materialtermine.Art.FOLIEN, 0, DayOfWeek.MONDAY, zehn),
                        Materialtermine.Zeile.fest(Materialtermine.Art.SKRIPT, 0, DayOfWeek.MONDAY, zehn),
                        Materialtermine.Zeile.fest(Materialtermine.Art.BLAETTER, blaetter, DayOfWeek.MONDAY, zehn)), List.of());
    }

    @Test
    void anzahlLeerGibtAlleMoeglichenTermine() {
        assertThat(Materialtermine.berechne(eingabe(Materialtermine.ALLE))).hasSize(14);
        assertThat(Materialtermine.freigaben(eingabe(Materialtermine.ALLE), DayOfWeek.MONDAY)).hasSize(14);
        assertThat(Materialtermine.fehler(eingabe(Materialtermine.ALLE))).isEmpty();
    }

    @Test
    void anzahlDreiGibtDreiTermineUndDieHinweiszeileSagtEs() {
        assertThat(Materialtermine.berechne(eingabe(3))).hasSize(3);
        int moeglich = Materialtermine.freigaben(eingabe(3), DayOfWeek.MONDAY).size();
        assertThat(MaterialplanText.anzahlHinweis(3, moeglich)).isEqualTo("Nur die ersten 3 von 14.");
    }

    @Test
    void hinweiszeilenSindKurzOhnePunkte() {
        assertThat(MaterialplanText.anzahlHinweis(Materialtermine.ALLE, 14)).isEqualTo("14 Termine möglich.");
        assertThat(MaterialplanText.anzahlHinweis(14, 14)).isEqualTo("14 Termine möglich.");
        assertThat(MaterialplanText.anzahlHinweis(1, 1)).isEqualTo("1 Termin möglich.");
        assertThat(MaterialplanText.anzahlHinweis(20, 14)).isEqualTo("Nur 14 Termine möglich.");
        assertThat(MaterialplanText.anzahlHinweis(0, 14)).isEmpty();
        assertThat(MaterialplanText.BLATT_FRIST_NUR_DIESES).isEqualTo("Gilt nur für dieses Blatt.").doesNotContain("…");
    }

    @Test
    void semesterSpalteIstKurz() {
        assertThat(SemesterListeText.kurz(List.of(4, 5), 6)).isEqualTo("S4, S5");
        assertThat(SemesterListeText.kurz(List.of(3), 6)).isEqualTo("S3");
        assertThat(SemesterListeText.kurz(List.of(1, 2, 3, 4, 5, 6), 6)).isEqualTo("Alle Semester");
        assertThat(SemesterListeText.kurz(List.of(), 6)).isEqualTo("–");
        assertThat(SemesterListeText.kurz(List.of(4, 5), 6)).doesNotContain("WiSe").doesNotContain("SoSe").doesNotContain("…");
    }
}
