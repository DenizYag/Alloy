package de.studienplaner.ui;

import de.studienplaner.StudienplanerApplication;
import de.studienplaner.service.StudiengangService;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.TreeItem;
import javafx.scene.control.TreeView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

/**
 * Hauptfenster. JavaFX ruft die Methoden in dieser Reihenfolge auf: init() -> start() -> stop().
 * <p>
 * Aktuell ist das nur ein Grundgerüst mit drei Bereichen (Baum links, Mitte, Statistik rechts),
 * das zeigt, dass Fenster, Spring und Datenbank zusammenarbeiten.
 */
public class StudienplanerFx extends Application {

    private ConfigurableApplicationContext spring;

    /** Läuft vor dem Fenster: startet Spring (und damit die Datenbank). */
    @Override
    public void init() {
        spring = new SpringApplicationBuilder(StudienplanerApplication.class)
                .web(WebApplicationType.NONE)
                .run();
    }

    /** Baut das Fenster auf und zeigt es an. */
    @Override
    public void start(Stage stage) {
        // Ein Bean ist ein Objekt, das Spring für uns verwaltet. Wir lassen uns den Service geben.
        // Die Oberfläche spricht nur mit dem Service, nicht direkt mit dem Repository.
        StudiengangService service = spring.getBean(StudiengangService.class);

        // Unten: Statusleiste
        Label status = new Label();
        status.setPadding(new Insets(6, 10, 6, 10));
        // Kleine Hilfsfunktion (Lambda), damit wir den Text nach dem Speichern neu setzen können.
        Runnable statusAktualisieren = () -> status.setText(
                "Datenbank verbunden – Studiengänge gespeichert: " + service.alleProfile().size());
        statusAktualisieren.run();

        // Links: Baum mit den Semestern (später gefüllt)
        TreeItem<String> wurzel = new TreeItem<>("Semester");
        wurzel.setExpanded(true);
        wurzel.getChildren().add(new TreeItem<>("(noch leer)"));
        TreeView<String> baum = new TreeView<>(wurzel);
        baum.setPrefWidth(200);

        // Mitte: Formular zum Anlegen eines Profils. Nach dem Speichern wird die Statusleiste aktualisiert.
        ProfilFormular mitte = new ProfilFormular(service, statusAktualisieren);

        // Rechts: Statistik (später gefüllt)
        StackPane rechts = new StackPane(new Label("Statistik"));
        rechts.setPrefWidth(200);

        // BorderPane teilt das Fenster in Oben/Links/Mitte/Rechts/Unten auf.
        BorderPane layout = new BorderPane();
        layout.setLeft(baum);
        layout.setCenter(mitte);
        layout.setRight(rechts);
        layout.setBottom(status);

        stage.setTitle("Studienplaner");
        stage.setScene(new Scene(layout, 1000, 600));
        stage.show();
    }

    /** Läuft beim Schließen des Fensters: Spring und Datenbank sauber beenden. */
    @Override
    public void stop() {
        spring.close();
    }
}
