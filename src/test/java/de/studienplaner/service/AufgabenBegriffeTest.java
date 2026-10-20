package de.studienplaner.service;

import de.studienplaner.model.KalenderArt;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Die Wörter der Aufgaben-Arten: Abgabe beim Übungsblatt, Frist beim Online-Test. */
class AufgabenBegriffeTest {

    @Test
    void uebungsblattHatAbgabefrist() {
        assertThat(AufgabenBegriffe.fristName(KalenderArt.UEBUNGSBLATT)).isEqualTo("Abgabe bis");
        assertThat(AufgabenBegriffe.mitFristName(KalenderArt.UEBUNGSBLATT)).isEqualTo("Mit Abgabefrist");
    }

    @Test
    void onlineTestHatEineFrist() {
        assertThat(AufgabenBegriffe.fristName(KalenderArt.ONLINE_TEST)).isEqualTo("Frist bis");
        assertThat(AufgabenBegriffe.mitFristName(KalenderArt.ONLINE_TEST)).isEqualTo("Mit Frist");
        assertThat(AufgabenBegriffe.hilfe(KalenderArt.ONLINE_TEST)).contains("Test").contains("Frist");
    }

    @Test
    void klausurHatKeinenHilfetext() {
        assertThat(AufgabenBegriffe.hilfe(KalenderArt.KLAUSUR)).isEmpty();
    }
}
