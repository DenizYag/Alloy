package de.studienplaner.ui;

import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.SnapshotParameters;

import javax.imageio.ImageIO;
import java.io.File;

/** Rendert eine Szene mit dem echten CSS und schreibt ein PNG nach target/bilder (zum Ansehen bei Layoutarbeit). */
final class TabellenBild {

    private TabellenBild() {
    }

    static Scene szene(javafx.scene.Parent wurzel, double breite, double hoehe) {
        Scene szene = new Scene(wurzel, breite, hoehe);
        szene.getStylesheets().add(TabellenBild.class.getResource("/studienplaner.css").toExternalForm());
        for (int i = 0; i < 3; i++) {
            wurzel.applyCss();
            wurzel.layout();
        }
        return szene;
    }

    static void speichern(Node knoten, String name) {
        try {
            File datei = new File("target/bilder/" + name + ".png");
            datei.getParentFile().mkdirs();
            javafx.scene.image.WritableImage bild = knoten.snapshot(new SnapshotParameters(), null);
            java.awt.image.BufferedImage ziel = new java.awt.image.BufferedImage((int) bild.getWidth(), (int) bild.getHeight(),
                    java.awt.image.BufferedImage.TYPE_INT_ARGB);
            for (int y = 0; y < ziel.getHeight(); y++) {
                for (int x = 0; x < ziel.getWidth(); x++) {
                    ziel.setRGB(x, y, bild.getPixelReader().getArgb(x, y));
                }
            }
            ImageIO.write(ziel, "png", datei);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
