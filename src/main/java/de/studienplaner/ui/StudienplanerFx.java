package de.studienplaner.ui;

import de.studienplaner.StudienplanerApplication;
import de.studienplaner.model.Studiengang;
import de.studienplaner.service.StudiengangService;
import de.studienplaner.service.ThemenbereichService;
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
 * Aufbau: Baum links, wechselnde Ansicht in der Mitte, Statistik rechts, Statusleiste unten.
 */
public class StudienplanerFx extends Application {

    private ConfigurableApplicationContext spring;

    // Als Felder gespeichert, weil die Methoden zum Ansichtswechsel sie brauchen.
    private final BorderPane layout = new BorderPane();
    private ThemenbereichService themenbereichService;
    private ProfilFormular profilFormular;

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
        // Ein Bean ist ein Objekt, das Spring für uns verwaltet. Wir lassen uns die Services geben.
        // Die Oberfläche spricht nur mit Services, nicht direkt mit Repositories.
        StudiengangService studiengangService = spring.getBean(StudiengangService.class);
        themenbereichService = spring.getBean(ThemenbereichService.class);

        // Unten: Statusleiste
        Label status = new Label();
        status.setPadding(new Insets(6, 10, 6, 10));
        // Kleine Hilfsfunktion (Lambda), damit wir den Text nach dem Speichern neu setzen können.
        Runnable statusAktualisieren = () -> status.setText(
                "Datenbank verbunden – Studiengänge gespeichert: " + studiengangService.alleProfile().size());
        statusAktualisieren.run();

        // Links: Baum mit den Semestern (später gefüllt)
        TreeItem<String> wurzel = new TreeItem<>("Semester");
        wurzel.setExpanded(true);
        wurzel.getChildren().add(new TreeItem<>("(noch leer)"));
        TreeView<String> baum = new TreeView<>(wurzel);
        baum.setPrefWidth(200);

        // Mitte: zuerst das Profilformular. "this::zeigeThemenbereiche" ist ein Methodenverweis:
        // Das Formular ruft ihn mit dem gewählten Studiengang auf (Consumer<Studiengang>).
        profilFormular = new ProfilFormular(studiengangService, statusAktualisieren, this::zeigeThemenbereiche);

        // Rechts: Statistik (später gefüllt)
        StackPane rechts = new StackPane(new Label("Statistik"));
        rechts.setPrefWidth(200);

        // BorderPane teilt das Fenster in Oben/Links/Mitte/Rechts/Unten auf.
        layout.setLeft(baum);
        layout.setRight(rechts);
        layout.setBottom(status);
        zeigeProfile();

        stage.setTitle("Studienplaner");
        stage.setScene(new Scene(layout, 1000, 600));
        stage.show();
    }

    /** Zeigt in der Mitte das Profilformular mit frisch geladener Tabelle. */
    private void zeigeProfile() {
        profilFormular.tabelleAktualisieren();
        layout.setCenter(profilFormular);
    }

    /** Zeigt in der Mitte die Themenbereiche des gewählten Profils. */
    private void zeigeThemenbereiche(Studiengang studiengang) {
        // Bei jedem Öffnen eine neue Ansicht: So startet sie mit leeren Feldern.
        layout.setCenter(new ThemenbereichAnsicht(themenbereichService, studiengang, this::zeigeProfile));
    }

    /** Läuft beim Schließen des Fensters: Spring und Datenbank sauber beenden. */
    @Override
    public void stop() {
        spring.close();
    }
}
