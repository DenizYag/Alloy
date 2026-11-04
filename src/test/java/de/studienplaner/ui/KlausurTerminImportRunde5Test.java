package de.studienplaner.ui;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Studiengang;
import de.studienplaner.service.EinstellungService;
import de.studienplaner.service.FehlversuchService;
import de.studienplaner.service.KlausurService;
import de.studienplaner.service.KlausurTerminImportService;
import de.studienplaner.service.KlausurTerminText;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.ModulbereichService;
import de.studienplaner.service.PlanerService;
import de.studienplaner.service.StatistikService;
import de.studienplaner.service.StudiengangService;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollBar;
import javafx.stage.Stage;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Fixes Runde 5 (Oberfläche): Semester-Auswahl im Klausur-Termin-Import, Datumswähler öffnet im ersten erlaubten Monat ohne Wert, Knopf und
 * Beschriftung im Klausur-Planer. Feste Uhr: 10.02.2027 (WiSe 26/27, Prüfungsphase 15.01. bis 31.03.2027).
 */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({KlausurTerminImportService.class, KlausurService.class, ModulService.class, FehlversuchService.class, StudiengangService.class,
        ModulbereichService.class, StatistikService.class, PlanerService.class, EinstellungService.class,
        KlausurTerminImportRunde5Test.FesteUhr.class})
@org.junit.jupiter.api.Tag("ui")
class KlausurTerminImportRunde5Test {

    private static final boolean TOOLKIT = toolkitStarten();

    private static boolean toolkitStarten() {
        try {
            Platform.startup(() -> { });
            Platform.setImplicitExit(false);
            return true;
        } catch (IllegalStateException schonGestartet) {
            return true;
        } catch (Throwable keinToolkit) {
            return false;
        }
    }

    @TestConfiguration
    static class FesteUhr {
        @Bean
        @Primary
        Clock festeUhr() {
            return Clock.fixed(Instant.parse("2027-02-10T12:00:00Z"), ZoneId.of("UTC"));
        }
    }

    private static final String BLOCK = String.join("\n", "99-1\t", "Statistik", "(Stat Statistik)", "Klausur\tMo, 15. Feb. 2027 09:00-10:30\t");

    @Autowired
    private KlausurTerminImportService dienst;
    @Autowired
    private StudiengangService studiengangService;
    @Autowired
    private KlausurService klausurService;
    @Autowired
    private ModulService modulService;
    @Autowired
    private StatistikService statistikService;
    @Autowired
    private PlanerService planerService;

    private Studiengang profil(String name) {
        return studiengangService.profilAnlegen(name, Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER);
    }

    private static void imFx(Runnable aktion) throws InterruptedException {
        assumeTrue(TOOLKIT, "Kein JavaFX-Toolkit");
        Throwable[] fehler = {null};
        CountDownLatch fertig = new CountDownLatch(1);
        Platform.runLater(() -> {
            try {
                aktion.run();
            } catch (Throwable t) {
                fehler[0] = t;
            } finally {
                fertig.countDown();
            }
        });
        assertThat(fertig.await(120, TimeUnit.SECONDS)).isTrue();
        if (fehler[0] != null) {
            throw new AssertionError(fehler[0]);
        }
    }

    @Test
    void dasSemesterIstVorgewaehltMitAktuellMarkeUndEinWechselRechnetDieVorschauNeu() throws Exception {
        Studiengang p = profil("Semester");
        dienst.modulAnlegen(p.getId(), "Statistik", "Stat", 6);
        imFx(() -> {
            KlausurTerminImportAnsicht ansicht = new KlausurTerminImportAnsicht(dienst, p.getId(), () -> { });
            var feld = ansicht.semesterFeldFuerTest();
            assertThat(feld.getValue().nr()).as("vorgewählt: das aktuelle Semester").isEqualTo(1);
            assertThat(feld.getConverter().toString(feld.getValue())).isEqualTo("S1 WiSe 26/27 (aktuell)");
            assertThat(feld.getConverter().toString(feld.getItems().get(1))).isEqualTo("S2 SoSe 27");
            ansicht.textSetzen(BLOCK);
            ansicht.weiter();
            assertThat(ansicht.ergebnisse().get(0).datumFehler()).isNull();
            assertThat(ansicht.semesterFeldFuerTest().getValue().nr()).as("gleicher Zustand in der Vorschau").isEqualTo(1);
            ansicht.semesterSetzenFuerTest(2);
            assertThat(ansicht.semesterFuerTest()).isEqualTo(2);
            assertThat(ansicht.semesterFeldFuerTest().getValue().nr()).isEqualTo(2);
            assertThat(ansicht.ergebnisse().get(0).datumFehler()).as("15.02. liegt nicht in der Prüfungsphase des 2. Semesters").isNotNull();
            assertThat(ansicht.lookupAll(".optionen-erklaerung").stream().map(n -> ((Label) n).getText()))
                    .anyMatch(t -> t.startsWith("Alles kommt ins Semester " + dienst.semester(p.getId()).get(1).text()));
            // der Entwurf merkt das Semester
            assertThat(ansicht.entwurfAlsText()).contains("\"zielSemester\":2");
        });
    }

    @Test
    void derDatumswaehlerOeffnetImMonatDesErstenErlaubtenTagesOhneWertZuSetzen() throws Exception {
        Studiengang p = profil("Kalender");
        imFx(() -> {
            DatePicker feld = ZellBearbeitung.datumFeld(null);
            var phase = dienst.pruefungsphase(p.getId(), 1);
            PhasenWahl kalender = PhasenWahl.einrichten(feld, () -> phase);
            Stage fenster = new Stage();
            fenster.setScene(new javafx.scene.Scene(new javafx.scene.layout.StackPane(feld), 300, 200));
            fenster.show();
            try {
                feld.show();
                assertThat(feld.getValue()).as("während des Öffnens zeigt der Kalender den Monat des ersten erlaubten Tages").isEqualTo(phase.von());
                assertThat(kalender.vorlaeufig()).isTrue();
                feld.hide();
                assertThat(feld.getValue()).as("schließt man ohne Klick, bleibt kein Wert gesetzt").isNull();
                assertThat(feld.getEditor().getText()).isEmpty();
            } finally {
                fenster.hide();
            }
        });
    }

    @Test
    void imKlausurPlanerStehtDerImportKnopfBuendigRechtsUndArtIstVollLesbar() throws Exception {
        Studiengang p = profil("Planer Knopf");
        for (int i = 0; i < 14; i++) {
            modulService.einplanen(dienst.modulAnlegen(p.getId(), "Modul " + i, "M" + i, 6), 1);
        }
        imFx(() -> {
            PlanerSeite planer = new PlanerSeite(modulService, klausurService, statistikService, studiengangService, planerService, p, x -> { }, 1);
            planer.importOeffnerSetzen(() -> { });
            SeitenPruefung.pruefe("Klausur-Planer", planer);
            Button knopf = planer.lookupAll(".button").stream().filter(n -> n instanceof Button b && KlausurTerminText.KNOPF.equals(b.getText()))
                    .map(n -> (Button) n).findFirst().orElseThrow();
            @SuppressWarnings("unchecked")
            ComboBox<de.studienplaner.model.Pruefungsform> art = (ComboBox<de.studienplaner.model.Pruefungsform>) planer.lookupAll(".combo-box")
                    .stream().filter(n -> n instanceof ComboBox<?> c && !c.getItems().isEmpty()
                            && c.getItems().get(0) == de.studienplaner.model.Pruefungsform.KLAUSUR).findFirst().orElseThrow();
            double knopfRechts = knopf.localToScene(knopf.getBoundsInLocal()).getMaxX();
            double artRechts = art.localToScene(art.getBoundsInLocal()).getMaxX();
            System.out.println("MASS5 Knopf rechts " + knopfRechts + " Art-Feld rechts " + artRechts);
            assertThat(knopfRechts).as("der Knopf endet bündig mit dem rechten Rand der Felder Ort und Art").isBetween(artRechts - 1.5, artRechts + 1.5);

            // jede Beschriftung im Formular ist so breit wie ihr Text (nie "…")
            int gepruft = 0;
            for (Node n : planer.lookupAll(".form-beschriftung")) {
                Label l = (Label) n;
                if (!l.isVisible() || l.getScene() == null || l.getText() == null || l.getText().isBlank()) {
                    continue;
                }
                double text = new javafx.scene.text.Text(l.getText()) {{ setFont(l.getFont()); }}.getLayoutBounds().getWidth();
                assertThat(l.getWidth()).as("Beschriftung \"" + l.getText() + "\" ist nicht gekürzt").isGreaterThanOrEqualTo(text - 0.5);
                gepruft++;
            }
            assertThat(gepruft).isGreaterThan(5);
            Label artLabel = planer.lookupAll(".form-beschriftung").stream().map(n -> (Label) n)
                    .filter(l -> KlausurTerminText.ART.equals(l.getText())).findFirst().orElseThrow();
            assertThat(artLabel.getWidth()).isGreaterThanOrEqualTo(new javafx.scene.text.Text("Art").getLayoutBounds().getWidth() - 0.5);

            var scroll = (javafx.scene.control.ScrollPane) planer.getScene().getRoot().lookupAll(".seiten-scroll").stream().findFirst().orElseThrow();
            boolean seitenBalken = scroll.lookupAll(".scroll-bar").stream().anyMatch(n -> n instanceof ScrollBar b
                    && b.getOrientation() == javafx.geometry.Orientation.VERTICAL && b.isVisible() && b.getParent() == scroll);
            assertThat(seitenBalken).as("die Seite scrollt nicht als Ganzes").isFalse();
        });
    }
}
