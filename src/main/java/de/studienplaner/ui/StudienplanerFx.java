package de.studienplaner.ui;

import de.studienplaner.StudienplanerApplication;
import de.studienplaner.model.Studiengang;
import de.studienplaner.service.EinstellungService;
import de.studienplaner.service.JobService;
import de.studienplaner.service.KalenderService;
import de.studienplaner.service.KlausurService;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.ModulbereichService;
import de.studienplaner.service.PlanerService;
import de.studienplaner.service.PrognoseService;
import de.studienplaner.service.StatistikService;
import de.studienplaner.service.StudiengangService;
import de.studienplaner.service.Zitat;
import de.studienplaner.service.ZitatDesTages;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

import java.util.List;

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
    private KlausurService klausurService;
    private KalenderService kalenderService;
    private JobService jobService;
    private StatistikService statistikService;
    private PlanerService planerService;
    private PrognoseService prognoseService;
    private EinstellungService einstellungService;
    // Zitate aus der mitgelieferten Datei zitate.txt (einmal beim Start gelesen).
    private List<Zitat> zitate = List.of();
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
        klausurService = spring.getBean(KlausurService.class);
        kalenderService = spring.getBean(KalenderService.class);
        jobService = spring.getBean(JobService.class);
        statistikService = spring.getBean(StatistikService.class);
        planerService = spring.getBean(PlanerService.class);
        prognoseService = spring.getBean(PrognoseService.class);
        einstellungService = spring.getBean(EinstellungService.class);
        zitate = ZitatDesTages.ausDatei();

        // Unten: Statusleiste (bleibt auf allen Seiten)
        Label status = new Label();
        status.setPadding(new Insets(6, 10, 6, 10));
        // Kleine Hilfsfunktion (Lambda), damit wir den Text nach dem Speichern neu setzen können.
        statusAktualisieren = () -> status.setText(
                "Gespeicherte Profile: " + studiengangService.alleProfile().size());
        statusAktualisieren.run();
        // Unten bleibt der feste Platz für den Profilzähler; die Meldungen liegen als Overlay darüber (Statusband).
        HBox statusleiste = new HBox(10, status);
        statusleiste.setAlignment(javafx.geometry.Pos.CENTER_RIGHT);
        layout.setBottom(statusleiste);
        StackPane wurzel = new StackPane(layout, Statusband.installieren());

        // Methodenverweise wie this::zeigeProfilmenue: Die Seiten rufen sie auf,
        // ohne das Hauptfenster selbst zu kennen.
        profilAuswahl = new ProfilAuswahl(studiengangService, statistikService, statusAktualisieren,
                this::zeigeProfilmenue);
        navigationsleiste = new Navigationsleiste(this::zeigeMenue, this::zeigeProfilBearbeiten,
                this::zeigeOptionen, this::zeigeProfilauswahl);

        zeigeProfilauswahl();

        stage.setTitle("Studienplaner");
        // Feste Größe 1280 x 820: Das Fenster lässt sich weder ziehen noch maximieren,
        // alle Layouts sind für diese Größe gerechnet (820 statt 760, damit das Zeitraster im Kalender
        // mindestens 19 px pro Stunde bekommt).
        Scene szene = new Scene(wurzel, 1280, 820);
        szene.getStylesheets().add(getClass().getResource("/studienplaner.css").toExternalForm());
        // Eine zentrale Leerklick-Regel für alle Seiten (Leerklick).
        Leerklick.installieren(szene);
        stage.setScene(szene);
        stage.setResizable(false);
        // Das Kreuz des Fensters fragt wie jeder Seitenwechsel; bei "Abbrechen" bleibt das Fenster offen.
        stage.setOnCloseRequest(event -> {
            if (!darfVerlassen()) {
                event.consume();
            }
        });
        stage.show();
    }

    // ---------- Navigation ----------

    /**
     * Fragt die aktuelle Seite, ob sie verlassen werden darf (Verlassbar): Bei ungespeicherten Änderungen kommt "Änderungen
     * speichern?" (Speichern, Verwerfen, Abbrechen). Gilt für jeden Seitenwechsel (Menü, Unterseiten, Profil bearbeiten oder
     * wechseln, die Knöpfe auf den Seiten) und für das Schließen des Fensters.
     */
    private boolean darfVerlassen() {
        return !(layout.getCenter() instanceof Verlassbar seite) || seite.verlassenErlaubt();
    }

    /** Ebene 1: Startseite mit allen Profilen, ohne Navigationsleiste. */
    private void zeigeProfilauswahl() {
        if (!darfVerlassen()) {
            return;
        }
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
        if (!darfVerlassen()) {
            return;
        }
        navigationsleiste.anzeigen(aktuellesProfil, true);
        layout.setTop(navigationsleiste);
        // Jede Kachel bekommt ein Lambda, das die passende Unterseite erst beim Klick erzeugt.
        // Das Lambda liest aktuellesProfil in diesem Moment, also immer den neuesten Stand.
        // Erreichte CP rechnet der StatistikService (Startwert + alle bestandenen Module).
        int erreichteCp = statistikService.statistikVon(aktuellesProfil.getId()).erreichteCp();
        // Zitat des Tages: aus zitate.txt, deterministisch nach dem heutigen Datum (kein Internet).
        Zitat zitat = ZitatDesTages.fuer(zitate, kalenderService.heute()).orElse(null);
        layout.setCenter(new ProfilMenue(aktuellesProfil, erreichteCp,
                () -> zeigeUnterseite(new ModulbereichAnsicht(modulbereichService, statistikService,
                        aktuellesProfil)),
                () -> zeigeUnterseite(new ModulAnsicht(modulService, klausurService, modulbereichService, statistikService,
                        aktuellesProfil)),
                this::zeigeKlausurAnsicht,
                () -> zeigeUnterseite(new KalenderAnsicht(kalenderService, jobService, modulService, klausurService,
                        einstellungService, aktuellesProfil, this::zeigeTaetigkeiten)),
                () -> zeigeUnterseite(new PlanerSeite(modulService, klausurService, statistikService, studiengangService,
                        planerService, aktuellesProfil, this::profilAktualisieren)),
                () -> zeigeUnterseite(new JobTrackerAnsicht(jobService, aktuellesProfil)),
                () -> zeigeUnterseite(new PrognoseAnsicht(prognoseService, modulService, modulbereichService, aktuellesProfil.getId())),
                zitat,
                // Info-Box "Heute": zeigt heute; "Im Kalender öffnen" geht in die Tagesansicht auf diesem Tag.
                new TagesBox(kalenderService, aktuellesProfil.getId(),
                        tag -> zeigeUnterseite(new KalenderAnsicht(kalenderService, jobService, modulService,
                                klausurService, einstellungService, aktuellesProfil, this::zeigeTaetigkeiten, tag)),
                        termin -> zeigeUnterseite(new KalenderAnsicht(kalenderService, jobService, modulService,
                                klausurService, einstellungService, aktuellesProfil, this::zeigeTaetigkeiten, termin)),
                        new KachelSymbole(kalenderService, jobService))));
    }

    /** Unterseite: der Arbeit im Tab "Job-Profile" (Link im Einsatz-Formular des Kalenders). */
    private void zeigeTaetigkeiten() {
        if (!darfVerlassen()) {
            return;
        }
        JobTrackerAnsicht tracker = new JobTrackerAnsicht(jobService, aktuellesProfil);
        zeigeUnterseite(tracker);
        tracker.taetigkeitenOeffnen();
    }

    /** Unterseite: die Klausurübersicht (Kachel im Menü und Knopf im Kalender). */
    private void zeigeKlausurAnsicht() {
        zeigeUnterseite(new KlausurAnsicht(klausurService, modulService, aktuellesProfil));
    }

    /** Unterseite: die Allgemeinen Optionen des aktuellen Profils (Eintrag im Dropdown des Profilnamens). */
    private void zeigeOptionen() {
        zeigeUnterseite(new OptionenAnsicht(einstellungService, aktuellesProfil.getId()));
    }

    /** Unterseite: das Profilformular im Modus "Bearbeiten", gefüllt mit dem aktuellen Profil. */
    private void zeigeProfilBearbeiten() {
        // Nach dem Speichern: geändertes Profil übernehmen. Abbrechen: einfach zurück zum Menü.
        // Löschen: dieselbe Methode wie das ✕ in der Profilauswahl, danach zur Profilauswahl.
        ProfilFormular formular = new ProfilFormular(studiengangService, statistikService,
                this::profilGeaendert, this::zeigeMenue,
                profilAuswahl::profilLoeschenMitRueckfrage, this::zeigeProfilauswahl);
        formular.bearbeiten(aktuellesProfil);
        formular.setPadding(new Insets(15));
        zeigeUnterseite(formular);
    }

    /**
     * Ersetzt das alte Profil-Objekt durch das gespeicherte. Danach werden Menü,
     * Navigationsleiste und alle Unterseiten mit dem neuen Objekt gebaut.
     */
    /**
     * Übernimmt ein geändertes Profil, ohne die Seite zu wechseln (z. B. aktuelles Semester im
     * Planer). Menü und Unterseiten, die danach gebaut werden, sehen den neuen Stand.
     */
    private void profilAktualisieren(Studiengang geaendert) {
        aktuellesProfil = geaendert;
        navigationsleiste.anzeigen(aktuellesProfil, false);
    }

    private void profilGeaendert(Studiengang geaendert) {
        aktuellesProfil = geaendert;
        statusAktualisieren.run();
        zeigeMenue();
    }

    /** Ebene 3: eine Unterseite; "Zurück zum Menü" ist hier aktiv. */
    private void zeigeUnterseite(Node seite) {
        if (!darfVerlassen()) {
            return;
        }
        navigationsleiste.anzeigen(aktuellesProfil, false);
        layout.setCenter(seite);
    }

    /** Läuft beim Schließen des Fensters: Spring und Datenbank sauber beenden. */
    @Override
    public void stop() {
        spring.close();
    }
}
