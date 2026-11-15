package de.studienplaner.ui;

import java.awt.Desktop;
import java.awt.GraphicsEnvironment;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.Locale;

/**
 * Öffnet einen Ordner im Dateimanager des Systems. Spring Boot setzt {@code java.awt.headless=true}; dann gibt es
 * {@link Desktop} nicht, und früher scheiterte "Ordner öffnen" still. Deshalb: Desktop nur ohne Headless, sonst unter Windows
 * "explorer.exe" mit dem Ordner als eigenem Argument (auch in der gepackten App). Geht beides nicht, kommt eine {@link IOException}.
 */
final class OrdnerOeffnen {

    /** Der Weg zum Öffnen; in Tests ausgetauscht, damit kein echtes Fenster aufgeht. */
    @FunctionalInterface
    interface Weg {
        void oeffnen(Path ordner) throws IOException;
    }

    private OrdnerOeffnen() {
    }

    /** Der Ordner zu einem Pfad: ein Ordner selbst, sonst (Datei oder noch nicht da) sein Elternordner. */
    static Path ordnerVon(Path pfad) {
        Path absolut = pfad.toAbsolutePath();
        return Files.isDirectory(absolut) || absolut.getParent() == null ? absolut : absolut.getParent();
    }

    /** Der echte Weg des Systems (läuft im Hintergrund, nie im FX-Thread). */
    static void imDateimanager(Path ordner) throws IOException {
        if (!Files.isDirectory(ordner)) {
            throw new NoSuchFileException("Ordner"); // ohne Pfad: HintergrundArbeit loggt die Meldung
        }
        if (!GraphicsEnvironment.isHeadless() && Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
            Desktop.getDesktop().open(ordner.toFile());
            return;
        }
        if (System.getProperty("os.name", "").toLowerCase(Locale.ROOT).startsWith("windows")) {
            // Kein Warten auf den Rückgabewert: explorer.exe meldet auch bei Erfolg oft 1.
            new ProcessBuilder("explorer.exe", ordner.toString()).start();
            return;
        }
        throw new IOException("Kein Dateimanager verfügbar");
    }
}
