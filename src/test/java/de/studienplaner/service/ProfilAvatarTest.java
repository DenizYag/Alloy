package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Initialen, Farbklasse und Begrüßung (rein, erfundene Namen). */
class ProfilAvatarTest {

    @Test
    void einWortGibtEinenBuchstaben() {
        assertThat(ProfilAvatar.initialen("Anna")).isEqualTo("A");
        assertThat(ProfilAvatar.initialen("  özlem ")).isEqualTo("Ö");
    }

    @Test
    void zweiWoerterGebenZweiBuchstabenUndMehrWerdenAbgeschnitten() {
        assertThat(ProfilAvatar.initialen("Anna Berg")).isEqualTo("AB");
        assertThat(ProfilAvatar.initialen("anna   maria berg")).isEqualTo("AM");
        assertThat(ProfilAvatar.initialen("Max-Moritz Muster")).isEqualTo("MM");
    }

    @Test
    void ohneNamenStehtEinFragezeichen() {
        assertThat(ProfilAvatar.initialen(null)).isEqualTo("?");
        assertThat(ProfilAvatar.initialen("")).isEqualTo("?");
        assertThat(ProfilAvatar.initialen("   ")).isEqualTo("?");
        assertThat(ProfilAvatar.initialen("- . -")).isEqualTo("?");
    }

    @Test
    void wortOhneBuchstabenWirdUebersprungen() {
        assertThat(ProfilAvatar.initialen("& Anna")).isEqualTo("A");
    }

    @Test
    void farbKlasseGibtDieNummerOderDasStandardgrau() {
        assertThat(ProfilAvatar.farbKlasse(null)).isEqualTo("avatar-standard");
        assertThat(ProfilAvatar.farbKlasse(0)).isEqualTo("avatar-0");
        assertThat(ProfilAvatar.farbKlasse(5)).isEqualTo("avatar-5");
        assertThat(ProfilAvatar.farbKlasse(6)).isEqualTo("avatar-standard");
        assertThat(ProfilAvatar.farbKlasse(-1)).isEqualTo("avatar-standard");
    }

    @Test
    void jedeFarbeHatEinenNamenFuerDenTooltip() {
        assertThat(ProfilText.avatarFarbName(null)).isEqualTo("Standardgrau");
        for (int farbe = 0; farbe < ProfilAvatar.anzahlFarben(); farbe++) {
            assertThat(ProfilText.avatarFarbName(farbe)).isNotBlank().isNotEqualTo("Standardgrau");
        }
    }

    @Test
    void begruessungMitUndOhneNamen() {
        assertThat(ProfilText.hallo("Anna")).isEqualTo("Hallo, Anna");
        assertThat(ProfilText.hallo("  Anna Berg ")).isEqualTo("Hallo, Anna Berg");
        assertThat(ProfilText.hallo(null)).isEqualTo("Hallo");
        assertThat(ProfilText.hallo(" ")).isEqualTo("Hallo");
    }

    @Test
    void studiumSeitNurMitLesbaremBeginn() {
        assertThat(ProfilText.studiumSeit("2024W")).isEqualTo("Studium seit WiSe 24/25");
        assertThat(ProfilText.studiumSeit("2025S")).isEqualTo("Studium seit SoSe 25");
        assertThat(ProfilText.studiumSeit(null)).isEmpty();
        assertThat(ProfilText.studiumSeit("kaputt")).isEmpty();
    }
}
