package de.studienplaner.ui;

import de.studienplaner.model.Studiengang;
import de.studienplaner.service.BeispielProfil;
import de.studienplaner.service.EinstellungService;
import de.studienplaner.service.EntwurfService;
import de.studienplaner.service.FehlversuchService;
import de.studienplaner.service.JobService;
import de.studienplaner.service.KalenderService;
import de.studienplaner.service.KlausurService;
import de.studienplaner.service.LebenService;
import de.studienplaner.service.LernplanService;
import de.studienplaner.service.MaterialplanService;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.ModulbereichService;
import de.studienplaner.service.NachholenService;
import de.studienplaner.service.StatistikService;
import de.studienplaner.service.StudiengangService;
import de.studienplaner.service.WunschService;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import static de.studienplaner.ui.ImportAblaufTest.imFx;

/** Runde 10 (Teil 9): drei Musterseiten im dunklen Entwurf (target/bilder/design/), zur Freigabe durch den Besitzer. */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({BeispielProfil.class, MaterialplanService.class, NachholenService.class, LernplanService.class, EntwurfService.class, KalenderService.class,
        JobService.class, ModulService.class, FehlversuchService.class, StudiengangService.class, KlausurService.class, EinstellungService.class,
        ModulbereichService.class, StatistikService.class, LebenService.class, WunschService.class,
        de.studienplaner.service.LifestyleService.class, de.studienplaner.service.LernTimerService.class, Runde10UiTest.Uhr.class})
@Tag("ui")
class DesignMusterTest {

    static {
        try {
            Platform.startup(() -> { });
            Platform.setImplicitExit(false);
        } catch (IllegalStateException schonGestartet) {
            // läuft schon
        }
    }

    @Autowired
    private BeispielProfil beispiel;
    @Autowired
    private StudiengangService studiengaenge;
    @Autowired
    private KalenderService kalender;
    @Autowired
    private JobService jobs;
    @Autowired
    private ModulService module;
    @Autowired
    private KlausurService klausuren;
    @Autowired
    private ModulbereichService bereiche;
    @Autowired
    private StatistikService statistik;
    @Autowired
    private LebenService leben;
    @Autowired
    private de.studienplaner.service.LifestyleService lifestyle;
    @Autowired
    private de.studienplaner.service.LernTimerService timer;
    @Autowired
    private de.studienplaner.service.EinstellungService einstellungen;

    /** Rahmen wie die App: Weltraum hinten, Leiste oben, Seite in der Mitte. */
    private static void bild(Node seite, String name, int aktiv) {
        HBox leiste = new HBox(4);
        leiste.getStyleClass().add("nav-leiste");
        leiste.setPrefHeight(40);
        leiste.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        String[] gruppen = {"Menü", "Studium", "Planung", "Arbeit", "Lifestyle"};
        for (int i = 0; i < gruppen.length; i++) {
            Button b = new Button(gruppen[i]);
            b.getStyleClass().add("nav-knopf");
            if (i == aktiv) {
                b.getStyleClass().add("nav-gruppe-aktiv");
            }
            leiste.getChildren().add(b);
        }
        BorderPane layout = new BorderPane();
        layout.setTop(leiste);
        layout.setCenter(SeitenRahmen.umhuellen(seite));
        Label status = new Label("Gespeicherte Profile: 1");
        status.setPadding(new javafx.geometry.Insets(6, 10, 6, 10));
        layout.setBottom(status);
        StackPane wurzel = new StackPane(new SternenHimmel(1280, 820), layout);
        Scene szene = new Scene(wurzel, 1280, 820);
        szene.getStylesheets().add(DesignMusterTest.class.getResource("/studienplaner.css").toExternalForm());
        for (int i = 0; i < 3; i++) {
            wurzel.applyCss();
            wurzel.layout();
        }
        TabellenBild.speichern(wurzel, "design/" + name);
    }

    @Test
    void dreiMusterseiten() throws Exception {
        Long id = beispiel.anlegenMitFinanzen().profilId();
        Studiengang p = studiengaenge.alleProfile().stream().filter(s -> s.getId().equals(id)).findFirst().orElseThrow();
        imFx(() -> {
            bild(new ProfilMenue(p, 96, ziel -> () -> { },
                    new de.studienplaner.service.WeisheitText.Zitat("Wer immer tut, was er schon kann, bleibt immer das, was er schon ist.", "Henry Ford"),
                    new TagesBox(kalender, id, tag -> { }, termin -> { }, new KachelSymbole(kalender, jobs))), "1-menue", 0);
            bild(new ModulAnsicht(module, klausuren, bereiche, statistik, p), "2-module", 1);
            StammdatenAnsicht s = new StammdatenAnsicht(leben, studiengaenge, id);
            s.zeigen(de.studienplaner.service.StammdatenFelder.Abschnitt.STUDIUM);
            bild(s, "3-stammdaten", -1);
        });
    }

    /** Runde 10 (Rückmeldung): Diagramme, Kalender-Kacheln und Lern-Timer im dunklen Design zum Ansehen. */
    @Test
    void diagrammeKalenderTimer() throws Exception {
        Long id = beispiel.anlegenMitFinanzen().profilId();
        Studiengang p = studiengaenge.alleProfile().stream().filter(s -> s.getId().equals(id)).findFirst().orElseThrow();
        imFx(() -> {
            bild(new FitnessAnsicht(leben, id, () -> null), "4-fitness", 4);
            bild(new LaufAnsicht(leben, id), "5-lauf", 4);
            bild(new SchritteAnsicht(lifestyle, id, () -> null), "6-schritte", 4);
            KalenderAnsicht ka = new KalenderAnsicht(kalender, jobs, module, klausuren, einstellungen, p, () -> { });
            bild(ka, "7-kalender", 2);
            bild(new LernTimerSeite(new TimerSteuerung(timer), () -> id), "8-lern-timer", 2);
        });
    }
}
