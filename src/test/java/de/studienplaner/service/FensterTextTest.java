package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/** Runde 10: Die Version in der Fußzeile ist dieselbe wie in der pom.xml. */
class FensterTextTest {

    @Test
    void dieVersionStimmtMitDerPomUeberein() throws Exception {
        String pom = Files.readString(Path.of("pom.xml"));
        String projekt = pom.substring(pom.indexOf("<artifactId>studienplaner</artifactId>"));
        assertThat(projekt).contains("<version>" + FensterText.VERSION + "</version>");
        assertThat(FensterText.version()).isEqualTo("Version " + FensterText.VERSION);
        assertThat(FensterText.profile(2)).isEqualTo("Gespeicherte Profile: 2");
    }
}
