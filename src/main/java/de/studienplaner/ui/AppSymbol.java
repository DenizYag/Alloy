package de.studienplaner.ui;

import javafx.scene.image.Image;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;

/**
 * Das Symbol der App (Fenster, Taskleiste, Tray, Widget): ein blaues, abgerundetes Quadrat mit einem weißen Doktorhut. Gezeichnet statt als Datei,
 * damit es in jeder Größe scharf ist; AWT für das Tray, als PNG im Speicher für JavaFX (ohne javafx.swing).
 */
final class AppSymbol {

    private AppSymbol() {
    }

    /** Das Symbol in {@code groesse} × {@code groesse} Pixeln (AWT, z. B. für das Tray). */
    static BufferedImage awt(int groesse) {
        BufferedImage b = new BufferedImage(groesse, groesse, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = b.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        float s = groesse;
        g.setPaint(new GradientPaint(0, 0, new Color(0x1E, 0x88, 0xE5), 0, s, new Color(0x15, 0x65, 0xC0)));
        g.fill(new RoundRectangle2D.Float(0, 0, s, s, s * 0.45f, s * 0.45f));
        g.setColor(Color.WHITE);
        // Hutdeckel: eine Raute
        Path2D.Float deckel = new Path2D.Float();
        deckel.moveTo(s * 0.50f, s * 0.20f);
        deckel.lineTo(s * 0.90f, s * 0.38f);
        deckel.lineTo(s * 0.50f, s * 0.56f);
        deckel.lineTo(s * 0.10f, s * 0.38f);
        deckel.closePath();
        g.fill(deckel);
        // Kopfteil unter dem Deckel
        Path2D.Float kopf = new Path2D.Float();
        kopf.moveTo(s * 0.26f, s * 0.47f);
        kopf.lineTo(s * 0.26f, s * 0.66f);
        kopf.quadTo(s * 0.50f, s * 0.80f, s * 0.74f, s * 0.66f);
        kopf.lineTo(s * 0.74f, s * 0.47f);
        kopf.lineTo(s * 0.50f, s * 0.58f);
        kopf.closePath();
        g.fill(kopf);
        // Quaste
        g.setStroke(new BasicStroke(Math.max(1f, s * 0.05f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.drawLine(Math.round(s * 0.84f), Math.round(s * 0.41f), Math.round(s * 0.84f), Math.round(s * 0.68f));
        g.dispose();
        return b;
    }

    /** Das Symbol als JavaFX-Bild. */
    static Image fx(int groesse) {
        try {
            ByteArrayOutputStream png = new ByteArrayOutputStream();
            ImageIO.write(awt(groesse), "png", png);
            return new Image(new ByteArrayInputStream(png.toByteArray()));
        } catch (IOException kannNichtSein) {
            throw new IllegalStateException(kannNichtSein);
        }
    }

    /** Die Größen für Fenster und Taskleiste. */
    static List<Image> fenster() {
        return List.of(fx(16), fx(32), fx(48), fx(256));
    }
}
