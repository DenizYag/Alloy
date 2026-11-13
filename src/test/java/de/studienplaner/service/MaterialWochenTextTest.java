package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Lauf Material-Wochen, angepasst im Lauf Regeln-Anzeigen: „Anzahl leer = alle“ und „Nur die ersten x von y“ sind ersetzt durch die Anzahl je Termin-Runde mit
 * der Zeile „Insgesamt n Übungsblätter.“; die Spalte „Semester“ zeigt wieder den vollen Text (erster Wert und „+n“). Reine Logik.
 */
class MaterialWochenTextTest {

    private static Materialtermine.Eingabe eingabe(int blaetter, boolean jeRunde) {
        LocalTime zehn = LocalTime.of(10, 0);
        return new Materialtermine.Eingabe(LocalDate.of(2026, 11, 12), LocalDate.of(2027, 2, 18), 1, 1,
                List.of(Materialtermine.Zeile.fest(Materialtermine.Art.FOLIEN, 0, DayOfWeek.MONDAY, zehn),
                        Materialtermine.Zeile.fest(Materialtermine.Art.SKRIPT, 0, DayOfWeek.MONDAY, zehn),
                        Materialtermine.Zeile.fest(Materialtermine.Art.BLAETTER, blaetter, DayOfWeek.MONDAY, zehn)), List.of(), jeRunde);
    }

    @Test
    void anzahlEinsJeRundeGibtAlleTermine() {
        assertThat(Materialtermine.berechne(eingabe(1, true))).hasSize(14);
        assertThat(Materialtermine.fehler(eingabe(1, true))).isEmpty();
    }

    @Test
    void gesamtzahlAltBleibtGueltig() {
        assertThat(Materialtermine.berechne(eingabe(3, false))).as("ältere Pläne: Anzahl ist die Gesamtzahl").hasSize(3);
    }

    @Test
    void hinweiszeilenSindKurzOhnePunkte() {
        assertThat(MaterialplanText.insgesamtBlaetter(14)).isEqualTo("Insgesamt 14 Übungsblätter.");
        assertThat(MaterialplanText.insgesamtBlaetter(1)).isEqualTo("Insgesamt 1 Übungsblatt.");
        assertThat(MaterialplanText.insgesamtBlaetter(0)).isEmpty();
        assertThat(MaterialplanText.BLATT_FRIST_NUR_DIESES).isEqualTo("Gilt nur für dieses Blatt.").doesNotContain("…");
    }

    @Test
    void semesterSpalteErsterWertPlusRest() {
        assertThat(SemesterListeText.zelle(List.of("S4 WiSe 26/27", "S5 SoSe 27"), false)).isEqualTo("S4 WiSe 26/27 +1");
        assertThat(SemesterListeText.zelle(List.of("S3 WiSe 26/27"), false)).isEqualTo("S3 WiSe 26/27");
        assertThat(SemesterListeText.zelle(List.of("S1", "S2"), true)).isEqualTo("Alle Semester");
        assertThat(SemesterListeText.zelle(List.of(), false)).isEqualTo("–");
        assertThat(SemesterListeText.tooltip(List.of("S4 WiSe 26/27", "S5 SoSe 27"))).isEqualTo("S4 WiSe 26/27, S5 SoSe 27");
        assertThat(SemesterListeText.zelle(List.of("S4 WiSe 26/27", "S5 SoSe 27", "S6 WiSe 27/28"), false)).isEqualTo("S4 WiSe 26/27 +2").doesNotContain("…");
    }
}
