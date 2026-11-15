package de.studienplaner.ui;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/** Die Testruhe ist zuschaltbar und steht ohne Schalter auf AUS (dann tut sie nichts); sie ist für alle Tests angemeldet. */
class TestRuheTest {

    @Test
    void ohneSchalterIstDieTestruheAusUndSieIstAngemeldet() throws Exception {
        String vorher = System.getProperty(TestRuhe.SCHALTER);
        try {
            System.clearProperty(TestRuhe.SCHALTER);
            assertThat(TestRuhe.an()).isFalse();
            System.setProperty(TestRuhe.SCHALTER, "an");
            assertThat(TestRuhe.an()).isTrue();
        } finally {
            if (vorher == null) {
                System.clearProperty(TestRuhe.SCHALTER);
            } else {
                System.setProperty(TestRuhe.SCHALTER, vorher);
            }
        }
        assertThat(Files.readString(Path.of("src/test/resources/META-INF/services/org.junit.jupiter.api.extension.Extension")).strip())
                .isEqualTo(TestRuhe.class.getName());
        assertThat(Files.readString(Path.of("src/test/resources/junit-platform.properties"))).contains("junit.jupiter.extensions.autodetection.enabled=true");
    }
}
