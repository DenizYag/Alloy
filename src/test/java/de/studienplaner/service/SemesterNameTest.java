package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

/** Der Name eines Fachsemesters kommt nur aus dem Semester-Datum: "S1 WiSe 26/27", "S2 SoSe 27". */
class SemesterNameTest {

    private static final LocalDate HEUTE = LocalDate.of(2026, 11, 4); // WiSe 26/27

    @Test
    void nameBestehtAusFachsemesterUndHalbjahr() {
        assertThat(SemesterName.name(1, 1, HEUTE)).isEqualTo("S1 WiSe 26/27");
        assertThat(SemesterName.name(2, 1, HEUTE)).isEqualTo("S2 SoSe 27");
        assertThat(SemesterName.name(3, 1, HEUTE)).isEqualTo("S3 WiSe 27/28");
        assertThat(SemesterName.name(1, 3, HEUTE)).isEqualTo("S1 WiSe 25/26");
        assertThat(SemesterName.name(2, 2, LocalDate.of(2027, 5, 1))).isEqualTo("S2 SoSe 27");
        assertThat(SemesterName.name(1, 1, LocalDate.of(2027, 2, 10))).as("Januar bis März gehört zum Winter davor").isEqualTo("S1 WiSe 26/27");
    }

    @Test
    void dasAktuelleSemesterTraegtDieMarkeInListenUndImBaum() {
        assertThat(SemesterName.mitAktuell("S1 WiSe 26/27", true)).isEqualTo("S1 WiSe 26/27 (aktuell)");
        assertThat(SemesterName.mitAktuell("S2 SoSe 27", false)).isEqualTo("S2 SoSe 27");
        assertThat(SemesterName.imBaum("S1 WiSe 26/27", true)).isEqualTo("S1 WiSe 26/27 · aktuell");
        assertThat(SemesterName.imBaum("S2 SoSe 27", false)).isEqualTo("S2 SoSe 27");
    }
}
