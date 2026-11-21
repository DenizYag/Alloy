package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Runde 9 (6c): Profilbild mittig quadratisch, höchstens 256 Pixel, PNG; kein Bild = verständlicher Fehler. */
class ProfilBildTest {

    @Test
    void zuschneidenVerkleinernPng() throws Exception {
        BufferedImage breit = new BufferedImage(1000, 500, BufferedImage.TYPE_INT_RGB);
        byte[] png = ProfilBild.aufbereiten(ProfilBild.png(breit));
        BufferedImage ergebnis = ImageIO.read(new ByteArrayInputStream(png));
        assertThat(ergebnis.getWidth()).isEqualTo(256);
        assertThat(ergebnis.getHeight()).isEqualTo(256);
        assertThat(png[1]).as("PNG-Kennung").isEqualTo((byte) 'P');
        BufferedImage klein = ImageIO.read(new ByteArrayInputStream(ProfilBild.aufbereiten(ProfilBild.png(new BufferedImage(80, 120,
                BufferedImage.TYPE_INT_RGB)))));
        assertThat(klein.getWidth()).as("kleine Bilder werden nicht vergrößert").isEqualTo(80).isEqualTo(klein.getHeight());
        assertThatThrownBy(() -> ProfilBild.aufbereiten(new byte[] {1, 2, 3})).hasMessageContaining("kein Bild");
        assertThat(ImageIO.read(new ByteArrayInputStream(ProfilBild.beispiel())).getWidth()).isEqualTo(256);
    }
}
