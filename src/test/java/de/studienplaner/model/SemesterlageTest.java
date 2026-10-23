package de.studienplaner.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Reiner Unit-Test ohne Spring: Namen, Auswahl und "Unbekannt" der Semesterlage. */
class SemesterlageTest {

    @Test
    void kuerzel() {
        assertThat(Semesterlage.WINTER.getKuerzel()).isEqualTo("WiSe");
        assertThat(Semesterlage.SOMMER.getKuerzel()).isEqualTo("SoSe");
        assertThat(Semesterlage.BEIDE.getKuerzel()).isEqualTo("WiSe/SoSe");
    }

    @Test
    void dasDropdownHatVierEintraegeInDieserReihenfolge() {
        assertThat(java.util.Arrays.stream(Semesterlage.values()).map(Semesterlage::getAuswahlname))
                .containsExactly("Wintersemester", "Sommersemester", "Jedes Semester", "Unbekannt");
    }

    @Test
    void beideUndUnbekanntSchraenkenNichtEin() {
        assertThat(Semesterlage.BEIDE.istUneingeschraenkt()).isTrue();
        assertThat(Semesterlage.UNBEKANNT.istUneingeschraenkt()).isTrue();
        assertThat(Semesterlage.WINTER.istUneingeschraenkt()).isFalse();
        assertThat(Semesterlage.SOMMER.istUneingeschraenkt()).isFalse();
    }

    @Test
    void andereTauschtNurWinterUndSommer() {
        assertThat(Semesterlage.WINTER.andere()).isEqualTo(Semesterlage.SOMMER);
        assertThat(Semesterlage.SOMMER.andere()).isEqualTo(Semesterlage.WINTER);
        assertThat(Semesterlage.BEIDE.andere()).isEqualTo(Semesterlage.BEIDE);
        assertThat(Semesterlage.UNBEKANNT.andere()).isEqualTo(Semesterlage.UNBEKANNT);
    }
}
