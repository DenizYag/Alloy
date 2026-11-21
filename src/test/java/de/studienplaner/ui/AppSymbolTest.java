package de.studienplaner.ui;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.InputStream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Das App-Symbol. Runde 9 (Anforderung geändert): der Alloy-Barren ohne Hintergrund statt des gezeichneten Doktorhuts. Alle Größen liegen als
 * PNG vor, die Ecken sind durchsichtig, die Mitte ist der Barren; dazu die ICO-Datei mit allen Größen (Bild in target/bilder).
 */
class AppSymbolTest {

    @Test
    void barrenOhneHintergrundInAllenGroessen() throws Exception {
        for (int g : AppSymbol.GROESSEN) {
            BufferedImage b = AppSymbol.awt(g);
            assertThat(b.getWidth()).as(g + " px").isEqualTo(g);
            assertThat(b.getRGB(0, 0) >>> 24).as("Ecke durchsichtig, " + g + " px").isLessThan(0x10);
            assertThat(b.getRGB(g / 2, g / 2) >>> 24).as("Mitte ist der Barren, " + g + " px").isGreaterThan(0xF0);
        }
        assertThat(AppSymbol.awt(20).getWidth()).as("Zwischengrößen werden skaliert").isEqualTo(20);
        try (InputStream ico = AppSymbol.class.getResourceAsStream("/icons/alloy.ico")) {
            byte[] kopf = ico.readNBytes(6);
            assertThat(kopf[2]).as("ICO-Typ").isEqualTo((byte) 1);
            assertThat(kopf[4]).as("sieben Größen").isEqualTo((byte) AppSymbol.GROESSEN.size());
        }
        new File("target/bilder").mkdirs();
        ImageIO.write(AppSymbol.awt(256), "png", new File("target/bilder/app-symbol.png"));
    }
}
