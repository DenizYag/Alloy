package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class KartenKachelnTest {

    @Test
    void kennungNenntNameUndVersion() {
        assertThat(KartenKacheln.kennung()).startsWith(FensterText.NAME + "/" + FensterText.VERSION + " ");
    }
}
