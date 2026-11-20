package de.studienplaner.ui;

import javafx.css.PseudoClass;
import javafx.scene.Node;
import javafx.scene.input.TransferMode;

import java.io.File;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * Ziehen und Ablegen von Dateien auf eine Seite (für jeden Import gleich): Passt mindestens eine Datei zu den Endungen, zeigt die Seite einen
 * blauen Rahmen (CSS {@code :datei-ziel}); beim Loslassen bekommt der Import alle passenden Dateien. Andere Dateien werden nicht angenommen.
 */
final class DateiZiehen {

    private static final PseudoClass ZIEL = PseudoClass.getPseudoClass("datei-ziel");

    private DateiZiehen() {
    }

    /** @param endungen z. B. ".csv", ".pdf" (klein); leer = alle Dateien */
    static void einrichten(Node seite, List<String> endungen, Consumer<List<File>> importieren) {
        seite.getStyleClass().add("datei-ablage");
        seite.setOnDragOver(e -> {
            if (e.getDragboard().hasFiles() && !passende(e.getDragboard().getFiles(), endungen).isEmpty()) {
                e.acceptTransferModes(TransferMode.COPY);
                seite.pseudoClassStateChanged(ZIEL, true);
            }
            e.consume();
        });
        seite.setOnDragExited(e -> seite.pseudoClassStateChanged(ZIEL, false));
        seite.setOnDragDropped(e -> {
            List<File> dateien = e.getDragboard().hasFiles() ? passende(e.getDragboard().getFiles(), endungen) : List.of();
            seite.pseudoClassStateChanged(ZIEL, false);
            e.setDropCompleted(!dateien.isEmpty());
            e.consume();
            if (!dateien.isEmpty()) {
                importieren.accept(dateien);
            }
        });
    }

    static List<File> passende(List<File> dateien, List<String> endungen) {
        return dateien.stream().filter(File::isFile).filter(f -> endungen.isEmpty()
                || endungen.stream().anyMatch(en -> f.getName().toLowerCase(Locale.ROOT).endsWith(en))).toList();
    }
}
