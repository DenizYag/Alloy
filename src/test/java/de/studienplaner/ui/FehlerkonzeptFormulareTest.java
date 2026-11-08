package de.studienplaner.ui;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Studiengang;
import de.studienplaner.service.FehlerText;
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
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Fehlerkonzept in allen Formularen (Modul, Modulbereich, Kalender, Job-Profil, Buchung, Einsatz, Versuch): Fehlt etwas, haben die Felder
 * SOFORT den roten Rand und der Speichern-Knopf ist grau, aber klickbar; vor dem Klick steht keine Blase. Der Klick zeigt an JEDEM Feld mit
 * Rand eine Blase und setzt den Fokus in eines davon; die Korrektur nimmt Rand und Blasen weg und macht den Knopf zur Hauptaktion. Bei den
 * Formularen des Trackers erscheinen die Blasen auch beim Zwischenspeichern, ohne zweite rote Meldung. Fenster 1280 x 820, erfundene Daten,
 * Speicher-Datenbank.
 */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({KalenderService.class, JobService.class, ModulService.class, FehlversuchService.class, StudiengangService.class,
        KlausurService.class, StatistikService.class, ModulbereichService.class})
@Tag("ui")
class FehlerkonzeptFormulareTest {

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
        AutoSpeichern.an = () -> false;
        fx(() -> {
            Sprechblase.schliessen();
            FormularAuswahl.waechterZuruecksetzen();
            return null;
        });
    }

    /** Ein Formular im Fenster 1280 x 820 mit Blasenebene. */
    private record Fenster(String name, Parent formular, StackPane huelle) {

        Button speichern() {
            return formular.lookupAll(".button").stream().filter(n -> sichtbar(n) && n instanceof Button b && SPEICHERN.contains(b.getText()))
                    .map(n -> (Button) n).findFirst().orElseThrow(() -> new AssertionError(name + ": kein Speichern-Knopf"));
        }

        List<Node> randen() {
            return formular.lookupAll("." + FehlerZelle.KLASSE).stream().filter(FehlerkonzeptFormulareTest::sichtbar).toList();
        }

        List<String> blasen() {
            return FehlerkonzeptHilfe.blasen(huelle);
        }
    }

    /** Sichtbar heißt: der Knoten und alle Eltern sind sichtbar (ausgeblendete Teile, zum Beispiel die Arbeit im Kalender-Formular, zählen nicht). */
    private static boolean sichtbar(Node knoten) {
        for (Node n = knoten; n != null; n = n.getParent()) {
            if (!n.isVisible()) {
                return false;
            }
        }
        return true;
    }

    private Fenster fenster(String name, Parent formular) {
        StackPane huelle = new StackPane(formular, Sprechblase.installieren());
        Scene szene = new Scene(huelle, 1280, 820);
        szene.getStylesheets().add(Sprechblase.class.getResource("/studienplaner.css").toExternalForm());
        huelle.applyCss();
        huelle.layout();
        return new Fenster(name, formular, huelle);
    }

    private Studiengang profil(String name) {
        return studiengangService.profilAnlegen(name, Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER);
    }

    /** Füllt jedes Feld mit rotem Rand mit einem gültigen Wert (Text "6", erste Auswahl, ein Datum, ein Wochentag). */
    private static void fuellen(Fenster f) {
        for (Node feld : f.randen()) {
            if (feld instanceof TextField text && (text.getText() == null || text.getText().isBlank())) {
                text.setText("6");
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

    private static boolean imFeld(Node fokus, Node feld) {
        for (Node n = fokus; n != null; n = n.getParent()) {
            if (n == feld) {
                return true;
            }
        }
        for (Node n = feld; n != null; n = n.getParent()) {
            if (n == fokus) {
                return true;
            }
        }
        return false;
    }

    /**
     * Der ganze Weg: neues Formular unberührt = neutral (kein Rand, keine Blase, Knopf grau), Klick, Rand und Blasen an allen Feldern mit
     * Fehler, Fokus, Korrektur räumt auf.
     */
    private static void durchspielen(Fenster f) {
        assertThat(f.randen()).as(f.name() + ": unberührt neutral, kein roter Rand beim Öffnen").isEmpty();
        assertThat(FehlerkonzeptHilfe.grau(f.speichern())).as(f.name() + ": Knopf grau und klickbar").isTrue();
        assertThat(f.blasen()).as(f.name() + ": vor dem Klick keine Blase").isEmpty();
        // Knopf-Basisform: Der graue Knopf ist so groß wie später die Hauptaktion und wie "Abbrechen" (gemessen, kein Sprung beim Wechsel)
        double hoehe = f.speichern().getHeight();
        double breite = f.speichern().getWidth();
        Button abbrechen = f.formular().lookupAll(".button").stream().filter(n -> sichtbar(n) && n instanceof Button b && "Abbrechen".equals(b.getText()))
                .map(n -> (Button) n).findFirst().orElse(null);
        if (abbrechen != null) {
            assertThat(abbrechen.getHeight()).as(f.name() + ": Speichern und Abbrechen gleich hoch").isEqualTo(hoehe);
        }

        f.speichern().fire();
        List<Node> randen = f.randen();
        assertThat(randen).as(f.name() + ": nach dem Klick roter Rand an den Feldern mit Fehler").isNotEmpty();
        assertThat(f.blasen()).as(f.name() + ": Blase an jedem Feld mit Rand").hasSize(randen.size()).allSatisfy(satz -> assertThat(satz).isNotBlank());
        Node fokus = f.formular().getScene().getFocusOwner();
        assertThat(randen).as(f.name() + ": Fokus im ersten fehlerhaften Feld").anySatisfy(r -> assertThat(imFeld(fokus, r)).isTrue());
        for (Node blase : f.huelle().lookupAll(".sprechblase")) {
            javafx.geometry.Bounds b = blase.localToScene(blase.getBoundsInLocal());
            assertThat(b.getMinX()).as(f.name() + ": Blase ganz im Fenster").isGreaterThanOrEqualTo(0);
            assertThat(b.getMinY()).isGreaterThanOrEqualTo(0);
            assertThat(b.getMaxX()).isLessThanOrEqualTo(1280);
            assertThat(b.getMaxY()).isLessThanOrEqualTo(820);
        }
        assertThat(f.randen()).as(f.name() + ": der Rand bleibt nach dem Klick").hasSize(randen.size());

        for (int runde = 0; runde < 6 && !f.randen().isEmpty(); runde++) {
            fuellen(f);
        }
        assertThat(f.randen()).as(f.name() + ": Korrektur nimmt alle Ränder weg").isEmpty();
        assertThat(f.blasen()).as(f.name() + ": Korrektur nimmt alle Blasen weg").isEmpty();
        assertThat(Sprechblase.anzahl()).isZero();
        assertThat(f.speichern().getStyleClass()).as(f.name() + ": Knopf wieder Hauptaktion").contains("hauptknopf")
                .doesNotContain("knopf-unvollstaendig");
        f.huelle().applyCss();
        f.huelle().layout();
        assertThat(f.speichern().getHeight()).as(f.name() + ": grau und normal gleich hoch").isEqualTo(hoehe);
        assertThat(f.speichern().getWidth()).as(f.name() + ": grau und normal gleich breit").isEqualTo(breite);
    }

    @Test
    void modulFormular() throws Exception {
        Studiengang p = profil("Fehler Modul");
        modulbereichService.modulbereichAnlegen(p.getId(), "Pflicht", 12, true, null, null, 0);
        fx(() -> {
            ModulAnsicht ansicht = new ModulAnsicht(modulService, klausurService, modulbereichService, statistikService, p);
            Fenster f = fenster("Modul", ansicht);
            ansicht.neuesModul();
            f.huelle().applyCss();
            f.huelle().layout();
            durchspielen(f);
            return null;
        });
    }

    @Test
    void modulFormularOhneBereichNenntDenGrund() throws Exception {
        Studiengang p = profil("Fehler Modul ohne Bereich");
        fx(() -> {
            ModulAnsicht ansicht = new ModulAnsicht(modulService, klausurService, modulbereichService, statistikService, p);
            Fenster f = fenster("Modul ohne Bereich", ansicht);
            ansicht.neuesModul();
            f.speichern().fire();
            assertThat(f.blasen()).contains(FehlerText.MODUL_KEIN_BEREICH);
            return null;
        });
    }

    @Test
    void modulbereichFormular() throws Exception {
        Studiengang p = profil("Fehler Bereich");
        fx(() -> {
            ModulbereichAnsicht ansicht = new ModulbereichAnsicht(modulbereichService, statistikService, p);
            Fenster f = fenster("Modulbereich", ansicht);
            ansicht.neuerBereichFuerTest();
            f.huelle().applyCss();
            f.huelle().layout();
            durchspielen(f);
            return null;
        });
    }

    @Test
    void kalenderFormular() throws Exception {
        Studiengang p = profil("Fehler Kalender");
        fx(() -> {
            KalenderFormular formular = new KalenderFormular(kalender, jobService, p.getId(), List.of(), kalender.semesterOptionen(p.getId()),
                    () -> { }, () -> { }, () -> 90);
            Fenster f = fenster("Kalender", formular);
            // Ohne Art gibt es noch keinen Speichern-Knopf; die Art selbst ist das erste Pflichtfeld: unberührt neutral, kein Rand
            assertThat(f.randen()).as("Kalender: unberührt ohne Art kein roter Rand").isEmpty();
            formular.artWaehlenFuerTest(de.studienplaner.model.KalenderArt.VORLESUNG);
            f.huelle().applyCss();
            f.huelle().layout();
            durchspielen(f);
            return null;
        });
    }

    @Test
    void jobFormular() throws Exception {
        Studiengang p = profil("Fehler Job");
        fx(() -> {
            JobFormular formular = new JobFormular(jobService, p.getId(), text -> { }, () -> { }, id -> { });
            Fenster f = fenster("Job-Profil", formular);
            durchspielen(f);
            return null;
        });
    }

    @Test
    void buchungFormular() throws Exception {
        fx(() -> {
            BuchungFormular formular = new BuchungFormular(jobService, 1L, "Beispieljob", null, LocalDate.of(2026, 10, 15), text -> { },
                    () -> { }, () -> { });
            Fenster f = fenster("Buchung", formular);
            durchspielen(f);
            return null;
        });
    }

    @Test
    void einsatzFormular() throws Exception {
        Studiengang p = profil("Fehler Einsatz");
        fx(() -> {
            EinsatzFormular formular = new EinsatzFormular(jobService, p.getId(), List.of(), false, text -> { }, () -> { }, () -> { });
            formular.neu(null, LocalDate.of(2026, 10, 15));
            Fenster f = fenster("Einsatz", formular);
            durchspielen(f);
            return null;
        });
    }

    @Test
    void versuchFormular() throws Exception {
        Studiengang p = profil("Fehler Versuch");
        Long bereich = modulbereichService.modulbereichAnlegen(p.getId(), "Pflicht", 12, true, null, null, 0).getId();
        modulService.modulAnlegen(p.getId(), "Beispielmodul", 6, 1, bereich, Semesterlage.BEIDE, false, null);
        fx(() -> {
            VersuchFormular formular = new VersuchFormular(modulService, klausurService, p, VersuchFormular.Layout.SEITENPANEL,
                    text -> { }, () -> { }, null);
            formular.neuMitKandidaten(modulService.einplanKandidaten(p.getId()), (Integer) null);
            Fenster f = fenster("Versuch", formular);
            assertThat(f.randen()).as("Versuch: unberührt kein roter Rand").isEmpty();
            f.speichern().fire();
            assertThat(f.randen()).as("Versuch: nach dem Klick fehlt das Modul (roter Rand)").isNotEmpty();
            assertThat(f.blasen()).contains(FehlerText.VERSUCH_MODUL);
            return null;
        });
    }

    /**
     * Der Klick auf den Knopf ruft speichern() (auch bei "Automatisch zwischenspeichern" an): Die Blasen erscheinen, es kommt keine zweite
     * rote Meldung dazu. Beim Seitenwechsel ist es anders (still, ohne Blasen): siehe {@link SeitenwechselFehlerTest}.
     */
    @Test
    void beimKlickAufDenKnopfErscheinenDieBlasenAuchBeiOptionAnOhneZweiteRoteMeldung() throws Exception {
        Studiengang p = profil("Fehler Auto");
        AutoSpeichern.an = () -> true;
        List<Supplier<Parent>> formulare = List.of(
                () -> new JobFormular(jobService, p.getId(), text -> { }, () -> { }, id -> { }),
                () -> new BuchungFormular(jobService, 1L, "Beispieljob", null, LocalDate.of(2026, 10, 15), text -> { }, () -> { }, () -> { }),
                () -> new KalenderFormular(kalender, jobService, p.getId(), List.of(), kalender.semesterOptionen(p.getId()), () -> { },
                        () -> { }, () -> 90));
        for (Supplier<Parent> bauer : formulare) {
            fx(() -> {
                Parent formular = bauer.get();
                Fenster f = fenster(formular.getClass().getSimpleName(), formular);
                long vorher = Statusband.gezaehlt();
                boolean gespeichert = formular instanceof TrackerFormular t ? t.speichern() : ((KalenderFormular) formular).speichern();
                AutoSpeichern.fehlschlag(vorher);
                assertThat(gespeichert).as(f.name() + ": nichts gespeichert").isFalse();
                assertThat(f.blasen()).as(f.name() + ": Blasen beim Zwischenspeichern").isNotEmpty();
                assertThat(Statusband.gezaehlt()).as(f.name() + ": keine zweite rote Meldung").isEqualTo(vorher);
                return null;
            });
        }
    }
}
