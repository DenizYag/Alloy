package de.studienplaner.ui;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Welcher Ordner geöffnet wird (bei einer Datei ihr Ordner), auch mit Leerzeichen und Umlauten; ein fehlender Ordner ist ein Fehler. */
class OrdnerOeffnenTest {

    @Test
    void beiEinerDateiDerElternordnerSonstDerOrdnerSelbst(@TempDir Path temp) throws Exception {
        Path ordner = Files.createDirectories(temp.resolve("Meine Dateien äöü ß"));
        Path datei = Files.writeString(ordner.resolve("Arbeitsstunden Größe.pdf"), "x");
        assertThat(OrdnerOeffnen.ordnerVon(datei)).isEqualTo(ordner);
        assertThat(OrdnerOeffnen.ordnerVon(ordner)).isEqualTo(ordner);
        assertThat(OrdnerOeffnen.ordnerVon(ordner).toString()).contains("Meine Dateien äöü ß");
    }

    @Test
    void einFehlenderOrdnerWirdNichtGeoeffnetSondernGemeldet(@TempDir Path temp) {
        assertThatThrownBy(() -> OrdnerOeffnen.imDateimanager(temp.resolve("gibt es nicht")))
                .isInstanceOf(NoSuchFileException.class);
    }
}
