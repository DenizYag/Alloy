package de.studienplaner.service;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

/**
 * Runde 9 (6c): das Profilbild (rein, ohne JavaFX und Spring): mittig quadratisch zugeschnitten, auf höchstens {@link #GROESSE} Pixel
 * verkleinert, als PNG. Rund zeigt es erst die Oberfläche (Clip). Das Bild bleibt lokal und wird nie geloggt.
 */
public final class ProfilBild {

    /** Kantenlänge in Pixeln, höchstens. */
    public static final int GROESSE = 256;

    private ProfilBild() {
    }

    /** Aus einer Bilddatei (PNG, JPEG, GIF, BMP) das gespeicherte PNG. @throws IllegalArgumentException wenn es kein lesbares Bild ist */
    public static byte[] aufbereiten(byte[] datei) {
        BufferedImage bild;
        try {
            bild = datei == null ? null : ImageIO.read(new ByteArrayInputStream(datei));
        } catch (IOException unlesbar) {
            bild = null;
        }
        if (bild == null) {
            throw new IllegalArgumentException(Sprache.t("Das ist kein Bild, das die App lesen kann (PNG oder JPEG).",
                    "This is not an image the app can read (PNG or JPEG)."));
        }
        int seite = Math.min(bild.getWidth(), bild.getHeight());
        BufferedImage quadrat = bild.getSubimage((bild.getWidth() - seite) / 2, (bild.getHeight() - seite) / 2, seite, seite);
        int ziel = Math.min(GROESSE, seite);
        BufferedImage klein = new BufferedImage(ziel, ziel, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = klein.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.drawImage(quadrat, 0, 0, ziel, ziel, null);
        g.dispose();
        return png(klein);
    }

    /** Liest eine Bilddatei; null, wenn sie keine ist. */
    public static BufferedImage lesen(byte[] datei) {
        try {
            return datei == null ? null : ImageIO.read(new ByteArrayInputStream(datei));
        } catch (IOException unlesbar) {
            return null;
        }
    }

    /**
     * Runde 10 (4.2): der Ausschnitt aus dem Fenster „Bild anpassen“ als gespeichertes PNG (gedreht, zugeschnitten, höchstens {@link #GROESSE}).
     * @throws IllegalArgumentException wenn es kein lesbares Bild ist
     */
    public static byte[] zuschneiden(byte[] datei, BildZuschnitt wahl, double kreis) {
        BufferedImage bild = lesen(datei);
        if (bild == null) {
            throw new IllegalArgumentException(Sprache.t("Das ist kein Bild, das die App lesen kann (PNG oder JPEG).",
                    "This is not an image the app can read (PNG or JPEG)."));
        }
        double[] r = wahl.ausschnitt(kreis);
        int ziel = (int) Math.max(1, Math.min(GROESSE, Math.round(r[2])));
        BufferedImage aus = new BufferedImage(ziel, ziel, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = aus.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        double s = ziel / r[2];
        g.scale(s, s);
        g.translate(-r[0], -r[1]);
        // gedreht um die Mitte des gedrehten Bildes: Ursprung so verschieben, dass das gedrehte Bild bei (0,0) beginnt
        g.translate(wahl.gedrehtBreite() / 2, wahl.gedrehtHoehe() / 2);
        g.rotate(Math.toRadians(wahl.drehung()));
        g.drawImage(bild, (int) -Math.round(bild.getWidth() / 2.0), (int) -Math.round(bild.getHeight() / 2.0), null);
        g.dispose();
        return png(aus);
    }

    static byte[] png(BufferedImage bild) {
        try {
            ByteArrayOutputStream aus = new ByteArrayOutputStream();
            ImageIO.write(bild, "png", aus);
            return aus.toByteArray();
        } catch (IOException fehler) {
            throw new IllegalStateException(fehler);
        }
    }

    /**
     * Runde 9 (6e): ein gezeichnetes Bild für das Beispielprofil (abstrakte Formen, kein Foto).
     */
    public static byte[] beispiel() {
        BufferedImage b = new BufferedImage(GROESSE, GROESSE, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = b.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setPaint(new java.awt.GradientPaint(0, 0, new java.awt.Color(0x5B, 0x3F, 0xA8), GROESSE, GROESSE, new java.awt.Color(0x1F, 0x8F, 0xB8)));
        g.fillRect(0, 0, GROESSE, GROESSE);
        g.setColor(new java.awt.Color(255, 255, 255, 200));
        g.fillOval(78, 48, 100, 100);
        g.fillRoundRect(48, 160, 160, 120, 80, 80);
        g.dispose();
        return png(b);
    }
}
