package de.studienplaner.ui;

import de.studienplaner.StudienplanerApplication;
import de.studienplaner.model.Studiengang;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.ModulbereichService;
import de.studienplaner.service.StatistikService;
import de.studienplaner.service.StudiengangService;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.stage.Stage;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

/**
 * Hauptfenster. JavaFX ruft die Methoden in dieser Reihenfolge auf: init() -> start() -> stop().
 * <p>
 * Navigation in 3 Ebenen, alles im selben Fenster:
 * <ol>
 *   <li>Profilauswahl (Startseite)</li>
 *   <li>Profilmenü mit Kacheln</li>
 *   <li>Unterseiten (Modulbereiche, Module, Planer)</li>
 * </ol>
 * Ein BorderPane bleibt die ganze Zeit bestehen. Die zeige...()-Methoden tauschen nur
 * den Inhalt in der Mitte (setCenter) und die Leiste oben (setTop) aus.
 */
public class StudienplanerFx extends Application {

    private ConfigurableApplicationContext spring;

    // Als Felder gespeichert, weil die zeige...()-Methoden sie brauchen.
    private final BorderPane layout = new BorderPane();
    private StudiengangService studiengangService;
    private ModulbereichService modulbereichService;
    private ModulService modulService;
    private StatistikService statistikService;
    private Runnable statusAktualisieren;
    private ProfilAuswahl profilAuswahl;
    private Navigationsleiste navigationsleiste;
    // Das gerade geöffnete Profil (null auf der Startseite).
    private Studiengang aktuellesProfil;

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
        studiengangService = spring.getBean(StudiengangService.class);
        modulbereichService = spring.getBean(ModulbereichService.class);
        modulService = spring.getBean(ModulService.class);
        statistikService = spring.getBean(StatistikService.class);

        // Unten: Statusleiste (bleibt auf allen Seiten)
        Label status = new Label();
        status.setPadding(new Insets(6, 10, 6, 10));
        // Kleine Hilfsfunktion (Lambda), damit wir den Text nach dem Speichern neu setzen können.
        statusAktualisieren = () -> status.setText(
                "Datenbank verbunden – Studiengänge gespeichert: " + studiengangService.alleProfile().size());
        statusAktualisieren.run();
        layout.setBottom(status);

        // Methodenverweise wie this::zeigeProfilmenue: Die Seiten rufen sie auf,
        // ohne das Hauptfenster selbst zu kennen.
        profilAuswahl = new ProfilAuswahl(studiengangService, statusAktualisieren, this::zeigeProfilmenue);
        navigationsleiste = new Navigationsleiste(this::zeigeMenue, this::zeigeProfilauswahl);

        zeigeProfilauswahl();

        stage.setTitle("Studienplaner");
        stage.setScene(new Scene(layout, 1000, 650));
        stage.show();
    }

    // ---------- Navigation ----------

    /** Ebene 1: Startseite mit allen Profilen, ohne Navigationsleiste. */
    private void zeigeProfilauswahl() {
        aktuellesProfil = null;
        layout.setTop(null);
        profilAuswahl.tabelleAktualisieren();
        layout.setCenter(profilAuswahl);
    }

    /** Merkt sich das gewählte Profil und zeigt dessen Menü. */
    private void zeigeProfilmenue(Studiengang profil) {
        aktuellesProfil = profil;
        zeigeMenue();
    }

    /** Ebene 2: Menü des aktuellen Profils. */
    private void zeigeMenue() {
        navigationsleiste.anzeigen(aktuellesProfil, true);
        layout.setTop(navigationsleiste);
        // Jede Kachel bekommt ein Lambda, das die passende Unterseite erst beim Klick erzeugt.
        // Das Lambda liest aktuellesProfil in diesem Moment, also immer den neuesten Stand.
        layout.setCenter(new ProfilMenue(aktuellesProfil,
                () -> zeigeUnterseite(new ModulbereichAnsicht(modulbereichService, aktuellesProfil)),
                () -> zeigeUnterseite(new ModulAnsicht(modulService, modulbereichService, aktuellesProfil)),
                () -> zeigeUnterseite(new PlanerSeite(modulService, statistikService, aktuellesProfil)),
                this::zeigeProfilBearbeiten));
    }

    /** Unterseite: das Profilformular im Modus "Bearbeiten", gefüllt mit dem aktuellen Profil. */
    private void zeigeProfilBearbeiten() {
        // Nach dem Speichern: geändertes Profil übernehmen. Abbrechen: einfach zurück zum Menü.
        // Löschen: dieselbe Methode wie das ✕ in der Profilauswahl, danach zur Profilauswahl.
        ProfilFormular formular = new ProfilFormular(studiengangService, this::profilGeaendert, this::zeigeMenue,
                profilAuswahl::profilLoeschenMitRueckfrage, this::zeigeProfilauswahl);
        formular.bearbeiten(aktuellesProfil);
        formular.setPadding(new Insets(15));
        zeigeUnterseite(formular);
    }

    /**
     * Ersetzt das alte Profil-Objekt durch das gespeicherte. Danach werden Menü,
     * Navigationsleiste und alle Unterseiten mit dem neuen Objekt gebaut.
     */
    private void profilGeaendert(Studiengang geaendert) {
        aktuellesProfil = geaendert;
        statusAktualisieren.run();
        zeigeMenue();
    }

    /** Ebene 3: eine Unterseite; "Zurück zum Menü" ist hier aktiv. */
    private void zeigeUnterseite(Node seite) {
        navigationsleiste.anzeigen(aktuellesProfil, false);
        layout.setCenter(seite);
    }

    /** Läuft beim Schließen des Fensters: Spring und Datenbank sauber beenden. */
    @Override
    public void stop() {
        spring.close();
    }
}
