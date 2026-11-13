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
import de.studienplaner.service.KlausurZeile;
import de.studienplaner.service.LernplanService;
import de.studienplaner.service.LernplanText;
import de.studienplaner.service.MaterialplanService;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.ModulbereichService;
import de.studienplaner.service.NachholenService;
import de.studienplaner.service.PlanerService;
import de.studienplaner.service.PlanerZeile;
import de.studienplaner.service.SemesterDatum;
import de.studienplaner.service.StatistikService;
import de.studienplaner.service.StudiengangService;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.DatePicker;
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
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Nachbesserung 6, Fehler A: Im Modul-Panel des Lern-Planers trägt "Termin eintragen" Datum, Uhrzeit und Ort im kleinen Fenster ein (derselbe Dienst wie der
 * Klausur-Planer); danach zeigen Klausur-Planer, Klausurübersicht und Lern-Planer den Termin, das Modul ist wählbar. Fehlerfall: Datum fehlt. Der Link zum
 * Klausur-Planer markiert dort das leere Datum. Feste Uhr (Fr 13.11.2026), nur erfundene Daten.
 */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({MaterialplanService.class, NachholenService.class, LernplanService.class, EntwurfService.class, KalenderService.class, JobService.class,
        ModulService.class, FehlversuchService.class, StudiengangService.class, KlausurService.class, PlanerService.class, StatistikService.class,
        ModulbereichService.class, EinstellungService.class, Nachbesserung6TerminTest.FesteUhr.class})
@Tag("ui")
class Nachbesserung6TerminTest {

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

    private static final String MODUL = "Beispielmodul Termin";

    @Autowired
    private StudiengangService studiengangService;
    @Autowired
    private ModulService modulService;
    @Autowired
    private KlausurService klausurService;
    @Autowired
    private LernplanService lernplanService;
    @Autowired
    private PlanerService planerService;
    @Autowired
    private StatistikService statistikService;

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

    private static List<Node> alle(Node wurzel) {
        List<Node> liste = new ArrayList<>();
        sammeln(wurzel, liste);
        return liste;
    }

    private static void sammeln(Node knoten, List<Node> liste) {
        liste.add(knoten);
        if (knoten instanceof Parent p) {
            p.getChildrenUnmodifiable().forEach(k -> sammeln(k, liste));
        }
    }

    private static Button knopf(Node wurzel, String text) {
        return alle(wurzel).stream().filter(n -> n instanceof Button b && text.equals(b.getText())).map(n -> (Button) n).findFirst().orElse(null);
    }

    private String datumInPhase(Studiengang p) {
        return SemesterDatum.pruefungsphase(p.getAktuellesSemester(), p.getAktuellesSemester(), klausurService.heute()).von().plusDays(2)
                .format(DateTimeFormatter.ofPattern("dd.MM.yyyy"));
    }

    @Test
    void a_terminEintragenImPanelSpeichertUndAlleSeitenZeigenIhn() throws Exception {
        Studiengang p = studiengangService.profilAnlegen("Beispielfach Tau", Abschluss.BACHELOR, 3, 180, 6, 0, 4, Semesterlage.WINTER);
        int semester = p.getAktuellesSemester();
        Long modul = modulService.modulAnlegen(p.getId(), MODUL, 6, semester, null, Semesterlage.BEIDE, false, null).id();
        modulService.einplanen(modul, semester, 1, null, null, null); // geplant, ohne Prüfungsdatum
        TerminDialog[] dialog = new TerminDialog[1];
        int[] danach = {0};

        fx(() -> {
            LernplanAssistent assistent = new LernplanAssistent(lernplanService, p.getId(), () -> { }, z -> { });
            assistent.terminOeffnerSetzen((id, name, versuchId, sem, rueck) -> dialog[0] = TerminDialog.zeigen(null, modulService, klausurService, p, id, name,
                    versuchId, sem, () -> {
                        danach[0]++;
                        rueck.run();
                    }));
            Scene szene = new Scene(assistent, SeitenPruefung.BREITE, SeitenPruefung.HOEHE);
            szene.getStylesheets().add(getClass().getResource("/studienplaner.css").toExternalForm());
            assistent.applyCss();
            assistent.layout();
            assertThat(assistent.tabelleFuerTest().getItems()).as("vorher: ohne Termin, nicht wählbar")
                    .anyMatch(z -> z.id() == modul && z.ohneTermin());
            Button termin = knopf(assistent.panelFuerTest(), LernplanText.TERMIN_EINTRAGEN);
            assertThat(termin).as("Knopf 'Termin eintragen' im Modul-Panel").isNotNull();
            termin.fire();
            assertThat(dialog[0]).as("das kleine Fenster ist offen").isNotNull();
            assertThat(dialog[0].semesterFuerTest().isVisible() && dialog[0].semesterFuerTest().getScene() != null)
                    .as("mit geplantem Versuch fragt es kein Semester").isFalse();

            // Fehlerfall: Datum fehlt. Knopf grau und klickbar, Klick speichert nichts und markiert das Datum rot
            assertThat(dialog[0].speichernFuerTest().knopf().isDisabled()).isFalse();
            assertThat(dialog[0].speichernFuerTest().knopf().getStyleClass()).contains("knopf-unvollstaendig");
            assertThat(FehlerZelle.hat(dialog[0].datumFuerTest())).as("unberührt: noch kein roter Rand").isFalse();
            assertThat(dialog[0].speichern()).as("ohne Datum nichts gespeichert").isFalse();
            assertThat(FehlerZelle.hat(dialog[0].datumFuerTest())).as("nach dem Klick: roter Rand").isTrue();
            assertThat(danach[0]).isZero();

            dialog[0].datumFuerTest().getEditor().setText(datumInPhase(p));
            dialog[0].uhrzeitFuerTest().setText("10:00");
            dialog[0].ortFuerTest().setText("Beispielraum 1");
            assertThat(dialog[0].speichernFuerTest().knopf().getStyleClass()).contains("hauptknopf");
            assertThat(dialog[0].speichern()).as("gespeichert").isTrue();
            assertThat(danach[0]).isEqualTo(1);
            assertThat(assistent.tabelleFuerTest().getItems()).as("Lern-Planer: Termin da, Modul wählbar")
                    .anyMatch(z -> z.id() == modul && !z.ohneTermin() && z.pruefung() != null);
            szene.setRoot(new javafx.scene.layout.Pane());
            return null;
        });

        LocalDate erwartet = LocalDate.parse(datumInPhase(p), DateTimeFormatter.ofPattern("dd.MM.yyyy"));
        KlausurZeile klausur = klausurService.klausurUebersicht(p.getId(), false).stream().filter(z -> z.modulId().equals(modul)).findFirst().orElseThrow();
        assertThat(klausur.datum()).as("Klausurübersicht").isEqualTo(erwartet);
        assertThat(klausur.uhrzeit()).isEqualTo(LocalTime.of(10, 0));
        PlanerZeile planer = modulService.versucheImSemester(p.getId(), semester).stream().filter(z -> z.modulId().equals(modul)).findFirst().orElseThrow();
        assertThat(planer.datum()).as("Klausur-Planer").isEqualTo(erwartet);
    }

    @Test
    void a_ohneGeplantenVersuchFragtDasFensterDasSemesterUndLegtIhnAn() throws Exception {
        Studiengang p = studiengangService.profilAnlegen("Beispielfach Ypsilon", Abschluss.BACHELOR, 3, 180, 6, 0, 4, Semesterlage.WINTER);
        int semester = p.getAktuellesSemester();
        Long modul = modulService.modulAnlegen(p.getId(), MODUL, 6, semester, null, Semesterlage.BEIDE, false, null).id();

        fx(() -> {
            TerminDialog d = TerminDialog.zeigen(null, modulService, klausurService, p, modul, MODUL, null, semester, null);
            assertThat(d.semesterFuerTest().getValue()).as("Semester vorbelegt").isEqualTo(semester);
            assertThat(d.speichern()).as("Datum fehlt").isFalse();
            d.datumFuerTest().getEditor().setText(datumInPhase(p));
            assertThat(d.speichern()).isTrue();
            return null;
        });

        assertThat(modulService.versucheImSemester(p.getId(), semester)).anyMatch(z -> z.modulId().equals(modul) && z.datum() != null);
    }

    @Test
    void a_derLinkZumKlausurPlanerMarkiertDasLeereDatumMitBlase() throws Exception {
        Studiengang p = studiengangService.profilAnlegen("Beispielfach Phi", Abschluss.BACHELOR, 3, 180, 6, 0, 4, Semesterlage.WINTER);
        int semester = p.getAktuellesSemester();
        Long modul = modulService.modulAnlegen(p.getId(), MODUL, 6, semester, null, Semesterlage.BEIDE, false, null).id();
        modulService.einplanen(modul, semester, 1, null, null, null);
        Long versuchId = modulService.versuche(modul).get(0).id();
        PlanerSeite[] planer = new PlanerSeite[1];

        fx(() -> {
            planer[0] = new PlanerSeite(modulService, klausurService, statistikService, studiengangService, planerService, p, x -> { }, semester);
            planer[0].zurueckZumLernplanerSetzen(() -> { });
            planer[0].abbrechenRueckwegSetzen(() -> { });
            SeitenPruefung.pruefe("Klausur-Planer", planer[0]);
            // derselbe Einstieg wie StudienplanerFx beim PlanerEinstieg aus dem Lern-Planer mit Versuch
            planer[0].versuchBearbeiten(versuchId);
            planer[0].datumFehltZeigen(LernplanText.TERMIN_DATUM_FEHLT);
            return null;
        });
        fx(() -> { // die Blase kommt nach dem Anzeigen (ohne Blasenebene im Test als Meldung)
            DatePicker datum = alle(planer[0].formularFuerTest()).stream().filter(n -> n instanceof DatePicker).map(n -> (DatePicker) n).findFirst().orElseThrow();
            assertThat(FehlerZelle.hat(datum)).as("Feld Datum markiert").isTrue();
            assertThat(Statusband.letzterText()).isEqualTo(LernplanText.TERMIN_DATUM_FEHLT);
            planer[0].getScene().setRoot(new javafx.scene.layout.Pane());
            return null;
        });
    }
}
