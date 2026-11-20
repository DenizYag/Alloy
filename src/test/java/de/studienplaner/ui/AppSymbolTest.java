package de.studienplaner.ui;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;

import static org.assertj.core.api.Assertions.assertThat;

/** Das App-Symbol: blaue Fläche, weißer Hut in der Mitte, durchsichtige Ecken (Bild in target/bilder). */
class AppSymbolTest {

    @Test
    void blaueFlaecheWeisserHutDurchsichtigeEcken() throws Exception {
        BufferedImage b = AppSymbol.awt(256);
        assertThat(b.getRGB(128, 100) & 0xFFFFFF).as("Hut weiß").isEqualTo(0xFFFFFF);
        assertThat((b.getRGB(128, 236) >> 16) & 0xFF).as("unten blau, wenig Rot").isLessThan(0x40);
        assertThat(b.getRGB(1, 1) >>> 24).as("Ecke durchsichtig").isLessThan(0x40);
        new File("target/bilder").mkdirs();
        ImageIO.write(b, "png", new File("target/bilder/app-symbol.png"));
    }
}
