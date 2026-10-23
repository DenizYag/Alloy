package de.studienplaner.service;

import de.studienplaner.service.VersuchVorschlag.Vorschlag;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class VersuchVorschlagTest {

    @Test
    void nachDemErstenTerminKommtDerZweiteImSelbenSemester() {
        assertThat(VersuchVorschlag.fuer(7L, 3, 1)).isEqualTo(new Vorschlag(7L, 3, 2));
    }

    @Test
    void nachDemZweitenTerminKommtDerErsteImNaechstenSemester() {
        assertThat(VersuchVorschlag.fuer(7L, 3, 2)).isEqualTo(new Vorschlag(7L, 4, 1));
    }

    @Test
    void einVersuchOhneTerminZaehltAlsErsterTermin() {
        assertThat(VersuchVorschlag.fuer(7L, 5, null)).isEqualTo(new Vorschlag(7L, 5, 2));
    }

    @Test
    void keinModulOderKeineZeileBedeutetLeer() {
        assertThat(VersuchVorschlag.fuer(null, 3, 1).leer()).isTrue();
        assertThat(VersuchVorschlag.fuer((KlausurZeile) null).leer()).isTrue();
        assertThat(VersuchVorschlag.LEER.leer()).isTrue();
    }

    @Test
    void ohneSemesterWirdNurDasModulVorbelegt() {
        Vorschlag v = VersuchVorschlag.fuer(7L, null, 1);

        assertThat(v.leer()).isFalse();
        assertThat(v.modulId()).isEqualTo(7L);
        assertThat(v.semester()).isNull();
        assertThat(v.terminNr()).isNull();
    }

    @Test
    void derSemesterwechselZaehltDurchAuchUeberDieJahresgrenze() {
        // Semester 2 (SoSe) 2. Termin → Semester 3 (WiSe) 1. Termin; die Lage prüft das Formular über die Listen des Service.
        assertThat(VersuchVorschlag.fuer(1L, 2, 2)).isEqualTo(new Vorschlag(1L, 3, 1));
        assertThat(VersuchVorschlag.fuer(1L, 9, 2).semester()).isEqualTo(10);
    }

    @Test
    void dieKnopfbeschriftungFolgtDerAuswahl() {
        assertThat(VersuchVorschlag.knopfText(false)).isEqualTo("Versuch eintragen");
        assertThat(VersuchVorschlag.knopfText(true)).isEqualTo("Weiteren Versuch eintragen");
        assertThat(VersuchVorschlag.KNOPF_NEU).doesNotContain("…");
        assertThat(VersuchVorschlag.KNOPF_WEITERER).doesNotContain("…");
    }
}
