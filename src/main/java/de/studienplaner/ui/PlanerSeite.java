package de.studienplaner.ui;

import javafx.scene.control.Label;
import javafx.scene.control.TreeItem;
import javafx.scene.control.TreeView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.StackPane;

/**
 * Planer-Seite (noch Platzhalter): Baum mit den Semestern links,
 * aktuelles Semester in der Mitte, Statistik rechts.
 */
public class PlanerSeite extends BorderPane {

    public PlanerSeite() {
        // Links: Baum mit den Semestern (später gefüllt)
        TreeItem<String> wurzel = new TreeItem<>("Semester");
        wurzel.setExpanded(true);
        wurzel.getChildren().add(new TreeItem<>("(noch leer)"));
        TreeView<String> baum = new TreeView<>(wurzel);
        baum.setPrefWidth(200);

        // Rechts: Statistik (später gefüllt)
        StackPane statistik = new StackPane(new Label("Statistik"));
        statistik.setPrefWidth(200);

        setLeft(baum);
        setCenter(new Label("Hier kommt später das aktuelle Semester hin."));
        setRight(statistik);
    }
}
