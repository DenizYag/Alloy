package de.studienplaner.ui;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.KalenderArt;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Studiengang;
import de.studienplaner.service.FehlversuchService;
import de.studienplaner.service.JobService;
import de.studienplaner.service.KalenderService;
import de.studienplaner.service.KlausurService;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.ModulbereichService;
import de.studienplaner.service.StatistikService;
import de.studienplaner.service.StudiengangService;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.StackPane;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Teil B: Nach jedem erfolgreichen Speichern steht die grüne Meldung im Statusband (Art ERFOLG, Text nicht leer) und bleibt dort stehen: Es
 * folgt weder eine rote Meldung noch ein Hinweis, der sie ersetzt, und die Fehlerkonzept-Blasen sind weg. Geprüft werden die Formulare
 * Modul, Modulbereich, Kalender, Job-Profil und Einsatz (die Buchung braucht ein Stundenkonto und hat ihren Fall im Fehlerkonzept-Test); sie werden mit dem Ausfüllen der Felder mit rotem Rand gefüllt und über
 * den Speichern-Knopf gespeichert. Erfundene Daten, Speicher-Datenbank.
 */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({KalenderService.class, JobService.class, ModulService.class, FehlversuchService.class, StudiengangService.class,
        KlausurService.class, StatistikService.class, ModulbereichService.class})
@Tag("ui")
class SpeichermeldungFormulareTest {

    static {
        try {
            Platform.startup(() -> { });
            Platform.setImplicitExit(false);
        } catch (IllegalStateException schonGestartet) {
            // Toolkit läuft schon (anderer UI-Test)
        }
    }

    private static final Set<String> SPEICHERN = Set.of("Speichern", "Aktualisieren", "Einplanen");

    @Autowired
    private StudiengangService studiengangService;
    @Autowired
    private ModulbereichService modulbereichService;
    @Autowired
    private ModulService modulService;
    @Autowired
    private KlausurService klausurService;
    @Autowired
    private KalenderService kalender;
    @Autowired
    private JobService jobService;
    @Autowired
    private StatistikService statistikService;

    private static <T> T fx(Callable<T> aufgabe) throws Exception {
        CompletableFuture<T> ergebnis = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                ergebnis.complete(aufgabe.call());
            } catch (Throwable fehler) {
                ergebnis.completeExceptionally(fehler);
            }
        });
        return ergebnis.get(60, TimeUnit.SECONDS);
    }

    @AfterEach
    void aufraeumen() throws Exception {
        fx(() -> {
            Sprechblase.schliessen();
            FormularAuswahl.waechterZuruecksetzen();
            return null;
        });
    }

    private static boolean sichtbar(Node knoten) {
        for (Node n = knoten; n != null; n = n.getParent()) {
            if (!n.isVisible()) {
                return false;
            }
        }
        return true;
    }

    private static List<Node> randen(Parent formular) {
        return formular.lookupAll("." + FehlerZelle.KLASSE).stream().filter(SpeichermeldungFormulareTest::sichtbar).toList();
    }

    private static Button speichern(Parent formular) {
        return formular.lookupAll(".button").stream().filter(n -> sichtbar(n) && n instanceof Button b && SPEICHERN.contains(b.getText()))
                .map(n -> (Button) n).findFirst().orElseThrow(() -> new AssertionError("kein Speichern-Knopf"));
    }

    private static void fuellen(Parent formular) {
        int[] zaehler = {6}; // 6, 7, 8 ...: Beginn und Ende bekommen verschiedene Uhrzeiten, das Ende liegt nach dem Beginn
        // Unberührt ist ein neues Formular neutral: Erst der Klick zeigt Rand und Blase an jedem Feld mit Fehler.
        speichern(formular).fire();
        for (int runde = 0; runde < 6 && !randen(formular).isEmpty(); runde++) {
            for (Node feld : randen(formular)) {
                if (feld instanceof TextField text && (text.getText() == null || text.getText().isBlank())) {
                    text.setText(String.valueOf(zaehler[0]++));
                } else if (feld instanceof ComboBox<?> box && box.getValue() == null && !box.getItems().isEmpty()) {
                    box.getSelectionModel().select(0);
                } else if (feld instanceof DatePicker datum) {
                    KalenderFormular.datumSetzen(datum, LocalDate.of(2026, 10, 15));
                } else if (feld instanceof javafx.scene.layout.Pane zeile) {
                    zeile.getChildren().stream().filter(k -> k instanceof ToggleButton).findFirst()
                            .ifPresent(k -> ((ToggleButton) k).setSelected(true));
                }
            }
        }
        assertThat(randen(formular)).as("alles gefüllt").isEmpty();
    }

    /** Füllt, speichert über den Knopf und prüft: genau eine neue Meldung, grün, mit Text, keine Blase. */
    private static void speichernUndPruefen(String name, Parent formular) {
        // wie StudienplanerFx: mit Blasenebene und echtem Statusband (dort landen die grünen Meldungen der Seiten)
        StackPane huelle = new StackPane(formular, Sprechblase.installieren(), Statusband.installieren());
        Scene szene = new Scene(huelle, 1280, 820);
        szene.getStylesheets().add(Sprechblase.class.getResource("/studienplaner.css").toExternalForm());
        huelle.applyCss();
        huelle.layout();
        fuellen(formular);
        long vorher = Statusband.gezaehlt();
        speichern(formular).fire();
        assertThat(Statusband.gezaehlt()).as(name + ": es kam eine Meldung (Blasen: " + FehlerkonzeptHilfe.blasen(huelle) + ")").isGreaterThan(vorher);
        assertThat(Statusband.letzterTyp()).as(name + ": die letzte Meldung ist die grüne").isEqualTo(MeldungBox.Typ.ERFOLG);
        assertThat(Statusband.letzterText()).as(name + ": Text").isNotBlank();
        assertThat(FehlerkonzeptHilfe.blasen(huelle)).as(name + ": keine Blase").isEmpty();
    }

    private Studiengang profil(String name) {
        return studiengangService.profilAnlegen(name, Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER);
    }

    @Test
    void modulSpeichernZeigtDieGrueneMeldung() throws Exception {
        Studiengang p = profil("Meldung Modul");
        modulbereichService.modulbereichAnlegen(p.getId(), "Pflicht", 12, true, null, null, 0);
        fx(() -> {
            ModulAnsicht ansicht = new ModulAnsicht(modulService, klausurService, modulbereichService, statistikService, p);
            ansicht.neuesModul();
            speichernUndPruefen("Modul", ansicht);
            return null;
        });
    }

    @Test
    void modulbereichSpeichernZeigtDieGrueneMeldung() throws Exception {
        Studiengang p = profil("Meldung Bereich");
        fx(() -> {
            ModulbereichAnsicht ansicht = new ModulbereichAnsicht(modulbereichService, statistikService, p);
            ansicht.neuerBereichFuerTest();
            speichernUndPruefen("Modulbereich", ansicht);
            return null;
        });
    }

    @Test
    void kalenderSpeichernZeigtDieGrueneMeldung() throws Exception {
        Studiengang p = profil("Meldung Kalender");
        fx(() -> {
            KalenderFormular formular = new KalenderFormular(kalender, jobService, p.getId(), List.of(), kalender.semesterOptionen(p.getId()),
                    () -> { }, () -> { }, () -> 90);
            formular.artWaehlenFuerTest(KalenderArt.VORLESUNG);
            speichernUndPruefen("Kalender", formular);
            return null;
        });
    }

    @Test
    void jobUndEinsatzSpeichernZeigenDieGrueneMeldung() throws Exception {
        Studiengang p = profil("Meldung Arbeit");
        fx(() -> {
            speichernUndPruefen("Job-Profil", new JobFormular(jobService, p.getId(), text -> Statusband.zeigen(MeldungBox.Typ.ERFOLG, text),
                    () -> { }, id -> { }));
            return null;
        });
        List<JobService.JobZeile> jobs = jobService.jobsListe(p.getId());
        assertThat(jobs).as("das Job-Profil wurde gespeichert").hasSize(1);
        fx(() -> {
            EinsatzFormular einsatz = new EinsatzFormular(jobService, p.getId(), jobs, false,
                    text -> Statusband.zeigen(MeldungBox.Typ.ERFOLG, text), () -> { }, () -> { });
            einsatz.neu(jobs.get(0).id(), LocalDate.of(2026, 10, 15));
            speichernUndPruefen("Einsatz", einsatz);
            return null;
        });
    }
}
