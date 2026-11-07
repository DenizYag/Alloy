package de.studienplaner.ui;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;

/** stop() nach einem gescheiterten Start (spring ist noch null): keine Ausnahme, nichts angefasst. Startet weder JavaFX noch Spring. */
class StopOhneSpringTest {

    @Test
    void stopOhneSpringWirftNicht() {
        assertThatCode(() -> new StudienplanerFx().stop()).doesNotThrowAnyException();
    }
}
