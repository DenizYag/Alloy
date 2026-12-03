package de.studienplaner.ui;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Studiengang;
import de.studienplaner.service.EinstellungService;
import de.studienplaner.service.EntwurfService;
import de.studienplaner.service.FehlversuchService;
import de.studienplaner.service.JobService;
import de.studienplaner.service.KalenderService;
import de.studienplaner.service.KlausurService;
import de.studienplaner.service.LernplanService;
import de.studienplaner.service.MaterialplanService;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.ModulbereichService;
import de.studienplaner.service.NachholenService;
import de.studienplaner.service.PlanerService;
import de.studienplaner.service.SemesterDatum;
import de.studienplaner.service.StatistikService;
import de.studienplaner.service.StudiengangService;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.DateCell;
import javafx.scene.control.DatePicker;
import javafx.scene.control.skin.DatePickerSkin;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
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
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Nachbesserung 7, Fehler A: Ein Klick auf einen wählbaren Tag im Auswahlkalender wird übernommen (Feldtext und Wert gleich); gesperrte Tage bleiben nicht
 * wählbar. Geprüft für jede Art Datumsfeld der App: Termin-Fenster (Phasenwahl), Zellen-Editor, Formularfelder (KalenderFormular.datumFeldEinrichten).
 * Feste Uhr (Fr 13.11.2026), nur erfundene Daten.
 */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({MaterialplanService.class, NachholenService.class, LernplanService.class, EntwurfService.class, KalenderService.class, JobService.class,
        ModulService.class, FehlversuchService.class, StudiengangService.class, KlausurService.class, PlanerService.class, StatistikService.class,
        ModulbereichService.class, EinstellungService.class, Nachbesserung7DatumTest.FesteUhr.class})
@Tag("ui")
class Nachbesserung7DatumTest {

    static {
        try {
            Platform.startup(() -> { });
            Platform.setImplicitExit(false);
        } catch (IllegalStateException schonGestartet) {
            // Toolkit läuft schon
        }
    }

    @TestConfiguration
    static class FesteUhr {
        @Bean
        @Primary
        Clock festeUhr() {
            return Clock.fixed(Instant.parse("2026-11-13T12:00:00Z"), ZoneId.of("UTC"));
        }
    }

    @Autowired
    private StudiengangService studiengangService;
    @Autowired
    private ModulService modulService;
    @Autowired
    private KlausurService klausurService;

    @AfterEach
    void aufraeumen() {
        studiengangService.alleProfile().forEach(p -> studiengangService.profilLoeschen(p.getId()));
    }

    private static <T> T fx(Callable<T> aufgabe) throws Exception {
        CompletableFuture<T> ergebnis = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                ergebnis.complete(aufgabe.call());
            } catch (Throwable fehler) {
                ergebnis.completeExceptionally(fehler);
            }
        });
        return ergebnis.get(120, TimeUnit.SECONDS);
    }

    private static void sammeln(Node knoten, List<DateCell> zellen) {
        if (knoten instanceof DateCell z && z.getItem() != null && !z.getStyleClass().contains("previous-month") && !z.getStyleClass().contains("next-month")) {
            zellen.add(z);
        }
        if (knoten instanceof Parent p) {
            p.getChildrenUnmodifiable().forEach(k -> sammeln(k, zellen));
        }
    }

    /** Öffnet den Kalender, liefert die Tageszellen des angezeigten Monats. */
    private static List<DateCell> zellen(DatePicker feld) {
        feld.getScene().getRoot().applyCss();
        feld.show();
        List<DateCell> liste = new ArrayList<>();
        sammeln(((DatePickerSkin) feld.getSkin()).getPopupContent(), liste);
        return liste;
    }

    /** Ein echter Klick auf die Zelle (Drücken, Loslassen, Klick), dann schließt der kluge Nutzer den Kalender. */
    private static void klicken(DateCell zelle) {
        for (var typ : List.of(MouseEvent.MOUSE_PRESSED, MouseEvent.MOUSE_RELEASED, MouseEvent.MOUSE_CLICKED)) {
            javafx.event.Event.fireEvent(zelle, new MouseEvent(typ, 1, 1, 1, 1, MouseButton.PRIMARY, 1, false, false, false, false, true, false, false,
                    false, false, true, null));
        }
    }

    private static void uebernimmtKlick(DatePicker feld, LocalDate tag) {
        DateCell zelle = zellen(feld).stream().filter(z -> tag.equals(z.getItem())).findFirst().orElseThrow();
        assertThat(zelle.isDisabled()).as("der Tag " + tag + " ist wählbar").isFalse();
        klicken(zelle);
        feld.hide();
        assertThat(feld.getValue()).as("Modellwert").isEqualTo(tag);
        assertThat(feld.getEditor().getText()).as("Feldtext").isEqualTo(Datumsformat.datum(tag));
    }

    private static Stage fenster(DatePicker feld) {
        Stage stage = new Stage();
        stage.setScene(new Scene(new StackPane(feld), 300, 300));
        stage.show();
        return stage;
    }

    @Test
    void a_terminFensterUebernimmtDenKlickUndSperrtTageAusserhalbDerPhase() throws Exception {
        Studiengang p = studiengangService.profilAnlegen("Beispielfach Eta", Abschluss.BACHELOR, 3, 180, 6, 0, 4, Semesterlage.WINTER);
        int semester = p.getAktuellesSemester();
        Long modul = modulService.modulAnlegen(p.getId(), "Beispielmodul Eta", 6, semester, null, Semesterlage.BEIDE, false, null).id();
        modulService.einplanen(modul, semester, 1, null, null, null);
        Long versuch = modulService.versuche(modul).get(0).id();
        SemesterDatum.Pruefungsphase phase = SemesterDatum.pruefungsphase(semester, semester, klausurService.heute());
        LocalDate tag = phase.von().plusDays(2);

        fx(() -> {
            TerminDialog d = TerminDialog.zeigen(null, modulService, klausurService, p, modul, "Beispielmodul Eta", versuch, semester, null);
            try {
                DatePicker feld = d.datumFuerTest();
                List<DateCell> zellen = zellen(feld);
                assertThat(zellen).as("Tage im Kalender").isNotEmpty();
                assertThat(zellen).filteredOn(z -> !phase.enthaelt(z.getItem())).as("Tage außerhalb der Phase sind gesperrt").isNotEmpty()
                        .allMatch(Node::isDisabled);
                feld.hide();
                uebernimmtKlick(feld, tag);
                assertThat(d.speichern()).as("der gewählte Tag lässt sich speichern").isTrue();
            } finally {
                d.fensterFuerTest().hide();
            }
            return null;
        });
    }

    @Test
    void a_zellenEditorUndFormularFelderUebernehmenDenKlick() throws Exception {
        fx(() -> {
            LocalDate heute = LocalDate.now().withDayOfMonth(13); // das leere Feld öffnet im aktuellen Monat
            DatePicker zelle = ZellBearbeitung.datumFeld(null);
            DatePicker formular = new DatePicker();
            KalenderFormular.datumFeldEinrichten(formular);
            formular.setValue(heute);
            for (DatePicker feld : List.of(zelle, formular)) {
                Stage stage = fenster(feld);
                try {
                    uebernimmtKlick(feld, heute.plusDays(1));
                } finally {
                    stage.hide();
                }
            }
            return null;
        });
    }
}
