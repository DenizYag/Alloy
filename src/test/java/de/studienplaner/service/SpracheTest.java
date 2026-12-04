package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

/** Runde 17: Wahl der Sprache (Systemeigenschaft vor gespeicherter Wahl, sonst Deutsch); Preferences werden hier nie verändert. */
class SpracheTest {

    @Test
    void dieSystemeigenschaftHatVorrangVorDerGespeichertenWahl() {
        assertThat(Sprache.istEnglisch("en", "de")).isTrue();
        assertThat(Sprache.istEnglisch("de", "en")).isFalse();
    }

    @Test
    void ohneSystemeigenschaftGiltDieGespeicherteWahl() {
        assertThat(Sprache.istEnglisch(null, "en")).isTrue();
        assertThat(Sprache.istEnglisch(null, "de")).isFalse();
    }

    @Test
    void standardIstDeutschAuchBeiUnbekanntemWert() {
        assertThat(Sprache.istEnglisch(null, null)).isFalse();
        assertThat(Sprache.istEnglisch("fr", null)).isFalse();
    }

    /** Die Tests laufen ohne -Dsprache und ohne Launcher: Die App spricht Deutsch, gleich welche Wahl auf dem Rechner gespeichert ist. */
    @Test
    void ohneLauncherUndSystemeigenschaftSprichtDieAppDeutsch() {
        assertThat(System.getProperty(Sprache.SCHLUESSEL)).isNull();
        assertThat(Sprache.englisch()).isFalse();
        assertThat(Sprache.t("Speichern", "Save")).isEqualTo("Speichern");
        assertThat(Sprache.locale()).isEqualTo(Locale.GERMAN);
        assertThat(FensterText.SPEICHERN).isEqualTo("Speichern");
        assertThat(OptionenText.tagKurz(0)).isEqualTo("Mo");
        assertThat(OptionenText.tagVoll(6)).isEqualTo("Sonntag");
    }
}
