package de.studienplaner.ui;

import javafx.scene.image.Image;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.List;

/**
 * Das Symbol der App (Fenster, Taskleiste, Tray, Widget): der Alloy-Barren ohne Hintergrund. Runde 9: aus den PNGs unter
 * {@code /icons/alloy-<Größe>.png} (16, 24, 32, 48, 64, 128, 256; aus {@code Alloy_Icon.jfif} freigestellt, kleine Größen nachgeschärft).
 * {@code /icons/alloy.ico} enthält alle Größen für das spätere jpackage.
 */
final class AppSymbol {

    /** Die Größen, die als Datei vorliegen. */
    static final List<Integer> GROESSEN = List.of(16, 24, 32, 48, 64, 128, 256);

    private AppSymbol() {
    }

    /** Die nächstgrößere vorhandene Datei (oder die größte). */
    private static int datei(int groesse) {
        return GROESSEN.stream().filter(g -> g >= groesse).findFirst().orElse(256);
    }

    private static InputStream lesen(int g) {
        InputStream in = AppSymbol.class.getResourceAsStream("/icons/alloy-" + g + ".png");
        if (in == null) {
            throw new IllegalStateException("App-Symbol fehlt: /icons/alloy-" + g + ".png");
        }
        return in;
    }

    /** Das Symbol in {@code groesse} × {@code groesse} Pixeln (AWT, z. B. für das Tray). */
    static BufferedImage awt(int groesse) {
        int g = datei(groesse);
        try (InputStream in = lesen(g)) {
            BufferedImage b = ImageIO.read(in);
            if (g == groesse) {
                return b;
            }
            BufferedImage k = new BufferedImage(groesse, groesse, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g2 = k.createGraphics();
            g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g2.drawImage(b, 0, 0, groesse, groesse, null);
            g2.dispose();
            return k;
        } catch (IOException fehler) {
            throw new UncheckedIOException(fehler);
        }
    }

    /** Das Symbol als JavaFX-Bild. */
    static Image fx(int groesse) {
        try (InputStream in = lesen(datei(groesse))) {
            return new Image(in, groesse, groesse, true, true);
        } catch (IOException fehler) {
            throw new UncheckedIOException(fehler);
        }
    }

    /** Die Größen für Fenster und Taskleiste. */
    static List<Image> fenster() {
        return List.of(fx(16), fx(24), fx(32), fx(48), fx(64), fx(128), fx(256));
    }
}
