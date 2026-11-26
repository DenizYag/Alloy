package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

/** Runde 10 (4.2): Ausschnitt des Profilbilds, ohne JavaFX. */
class BildZuschnittTest {

    private static final double KREIS = 200;

    @Test
    void querformatStartetMittigUndFuelltDenKreis() {
        double[] r = BildZuschnitt.start(400, 200).ausschnitt(KREIS);
        assertThat(r[2]).isCloseTo(200, within(1e-9));
        assertThat(r[0]).isCloseTo(100, within(1e-9));
        assertThat(r[1]).isCloseTo(0, within(1e-9));
    }

    @Test
    void derVersatzLaesstNieEinenRandImKreis() {
        BildZuschnitt b = BildZuschnitt.start(400, 200).verschoben(10_000, 10_000, KREIS);
        double[] r = b.ausschnitt(KREIS);
        assertThat(r[0]).as("ganz links, nicht darüber hinaus").isCloseTo(0, within(1e-9));
        assertThat(r[1]).as("oben und unten kein Spielraum").isCloseTo(0, within(1e-9));
        assertThat(b.dy()).isZero();
    }

    @Test
    void zoomVerkleinertDenAusschnittUndBleibtImRahmen() {
        BildZuschnitt b = BildZuschnitt.start(300, 300).gezoomt(2, KREIS);
        double[] r = b.ausschnitt(KREIS);
        assertThat(r[2]).isCloseTo(150, within(1e-9));
        assertThat(r[0]).isCloseTo(75, within(1e-9));
        assertThat(BildZuschnitt.start(300, 300).gezoomt(0.2, KREIS).zoom()).as("Mindestzoom").isEqualTo(BildZuschnitt.ZOOM_MIN);
        assertThat(BildZuschnitt.start(300, 300).gezoomt(99, KREIS).zoom()).isEqualTo(BildZuschnitt.ZOOM_MAX);
    }

    @Test
    void hochformatGedrehtWirdQuerUndMittig() {
        BildZuschnitt b = BildZuschnitt.start(200, 400).gedreht(KREIS);
        assertThat(b.drehung()).isEqualTo(90);
        assertThat(b.gedrehtBreite()).isEqualTo(400);
        double[] r = b.ausschnitt(KREIS);
        assertThat(r[0]).isCloseTo(100, within(1e-9));
        assertThat(b.gedreht(KREIS).gedreht(KREIS).gedreht(KREIS).drehung()).isZero();
    }

    /** Ein Bild links rot, rechts blau: ganz nach links geschoben ist der Ausschnitt rot; um 180° gedreht blau. */
    @Test
    void zuschneidenNimmtDenGewaehltenTeilUndDieDrehung() throws Exception {
        java.awt.image.BufferedImage b = new java.awt.image.BufferedImage(400, 200, java.awt.image.BufferedImage.TYPE_INT_RGB);
        java.awt.Graphics2D g = b.createGraphics();
        g.setColor(java.awt.Color.RED);
        g.fillRect(0, 0, 200, 200);
        g.setColor(java.awt.Color.BLUE);
        g.fillRect(200, 0, 200, 200);
        g.dispose();
        byte[] datei = ProfilBild.png(b);
        BildZuschnitt links = BildZuschnitt.start(400, 200).verschoben(10_000, 0, KREIS);
        java.awt.image.BufferedImage aus = ProfilBild.lesen(ProfilBild.zuschneiden(datei, links, KREIS));
        assertThat(aus.getWidth()).isEqualTo(200);
        assertThat(new java.awt.Color(aus.getRGB(100, 100))).isEqualTo(java.awt.Color.RED);
        BildZuschnitt gedreht = BildZuschnitt.start(400, 200).gedreht(KREIS).gedreht(KREIS).verschoben(10_000, 0, KREIS);
        java.awt.image.BufferedImage blau = ProfilBild.lesen(ProfilBild.zuschneiden(datei, gedreht, KREIS));
        assertThat(new java.awt.Color(blau.getRGB(100, 100))).isEqualTo(java.awt.Color.BLUE);
    }

    @Test
    void leeresBildGehtNicht() {
        assertThatThrownBy(() -> BildZuschnitt.start(0, 10)).isInstanceOf(IllegalArgumentException.class);
    }
}
