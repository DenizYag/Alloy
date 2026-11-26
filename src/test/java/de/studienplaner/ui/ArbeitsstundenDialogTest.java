package de.studienplaner.ui;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Studiengang;
import de.studienplaner.model.Verguetung;
import de.studienplaner.repository.StudiengangRepository;
import de.studienplaner.service.ArbeitsstundenText;
import de.studienplaner.service.FehlversuchService;
import de.studienplaner.service.JobService;
import de.studienplaner.service.JobService.JobEingabe;
import de.studienplaner.service.JobService.TerminEingabe;
import de.studienplaner.service.KalenderService;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.StudiengangService;
import javafx.application.Platform;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Der Dialog "Arbeitsstunden als PDF": Vorbelegung, Fehlerkonzept (Zeitraum ohne Einsätze, Ende vor Beginn), Erzeugen mit Name und
 * Schreibfehler. Feste Uhr (So 15.11.2026), nur erfundene Daten; die PDFs liegen im Temp-Ordner des Tests.
 */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({KalenderService.class, JobService.class, ModulService.class, FehlversuchService.class, StudiengangService.class,
        ArbeitsstundenDialogTest.FesteUhr.class})
@Tag("ui")
class ArbeitsstundenDialogTest {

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
            return Clock.fixed(Instant.parse("2026-11-15T12:00:00Z"), ZoneId.of("UTC"));
        }
    }

    @Autowired
    private StudiengangService studiengangService;
    @Autowired
    private StudiengangRepository studiengangRepository;
    @Autowired
    private JobService jobService;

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

    /** Ein Profil mit Job "Kellner" und zwei Einsätzen im Oktober 2026 (je 2,5 Stunden, Weg 20 Minuten). */
    private Studiengang profilMitEinsaetzen() {
        Studiengang p = studiengangService.profilAnlegen("Beispielfach Tau", Abschluss.BACHELOR, 3, 180, 6, 0, 4, Semesterlage.WINTER);
        p.setNutzerName("Erika Beispiel");
        studiengangRepository.save(p);
        Long job = jobService.jobAnlegen(p.getId(), new JobEingabe("Kellner", "Firma", Verguetung.LOHN, new BigDecimal("12.50"), null,
                LocalDate.of(2026, 3, 1), null, Set.of(), null, null, null, null, null, null, null, null, null, 20)).id();
        for (String tag : new String[] {"2026-10-05", "2026-10-06"}) {
            jobService.terminAnlegen(p.getId(), new TerminEingabe(job, null, LocalDate.parse(tag), LocalTime.of(14, 0), LocalTime.of(16, 30),
                    null, false, null, null, null, null));
        }
        return p;
    }

    private static String pdfText(Path datei) throws Exception {
        try (PDDocument d = Loader.loadPDF(datei.toFile())) {
            return new PDFTextStripper().getText(d);
        }
    }

    /** Runde 10 (Prüfung 26.11.): Ein Profil ohne Studium hat keine Semester; der Dialog bietet „Semester“ nicht an (kein Platzhalter-Semester). */
    @Test
    void ohneStudiumGibtEsKeinenZeitraumSemester() throws Exception {
        Studiengang p = studiengangService.profilOhneStudium("Max Muster", null);
        fx(() -> {
            ArbeitsstundenDialog d = ArbeitsstundenDialog.zeigen(null, jobService, p.getId());
            assertThat(d.artFuerTest().getItems()).containsExactly(ArbeitsstundenDialog.Art.MONAT, ArbeitsstundenDialog.Art.EIGENER);
            d.fensterFuerTest().close();
            return null;
        });
    }

    @Test
    void vorbelegungUndErzeugenOhneNameMitWegzeit(@TempDir Path ordner) throws Exception {
        Studiengang p = profilMitEinsaetzen();
        Path ziel = ordner.resolve("Arbeitsstunden_2026-10.pdf");
        ArbeitsstundenDialog[] dialog = new ArbeitsstundenDialog[1];
        fx(() -> {
            ArbeitsstundenDialog d = ArbeitsstundenDialog.zeigen(null, jobService, p.getId());
            dialog[0] = d;
            d.executor = Runnable::run;
            assertThat(d.artFuerTest().getValue()).isEqualTo(ArbeitsstundenDialog.Art.MONAT);
            assertThat(d.monatFuerTest().getValue()).as("Standard: letzter Monat").isEqualTo(YearMonth.of(2026, 10));
            assertThat(d.jobTexteFuerTest()).containsExactly("Alle Jobs", "Kellner");
            assertThat(d.wegFuerTest().isSelected()).as("Wegzeit einrechnen: Standard an").isTrue();
            assertThat(d.nameFuerTest().isSelected()).as("Name anzeigen: Standard aus").isFalse();
            assertThat(d.unterschriftFuerTest().isSelected()).as("Unterschriftsfeld: Standard aus").isFalse();
            assertThat(d.knopfFuerTest().knopf().getText()).isEqualTo(ArbeitsstundenText.KNOPF);
            assertThat(FehlerkonzeptHilfe.grau(d.knopfFuerTest().knopf())).as("mit Einsätzen: Hauptaktion").isFalse();

            d.speichernNach(ziel);
            return null;
        });
        fx(() -> { // der Abschluss der Hintergrundarbeit kommt über runLater: erst im nächsten Durchlauf
            assertThat(dialog[0].gespeichertFuerTest()).isTrue();
            assertThat(Statusband.letzterTyp()).isEqualTo(MeldungBox.Typ.ERFOLG);
            assertThat(Statusband.letzterText()).contains("Arbeitsstunden_2026-10.pdf");
            return null;
        });
        String t = pdfText(ziel);
        assertThat(t).contains("Zeitraum: 01.10.2026 bis 31.10.2026").contains("Job: Alle Jobs").contains("Job: Kellner")
                .contains("Gesamt aller Jobs").contains("5,00 h").contains("Wegzeit gesamt").doesNotContain("Name:")
                .doesNotContain("Erika").doesNotContain("Unterschrift");
    }

    /**
     * Nach dem Speichern bleibt die Meldung 15 s; "Ordner öffnen" übergibt den Ordner der Datei (Leerzeichen, Umlaute) an den
     * austauschbaren Weg. Scheitert er, steht eine Blase mit dem Pfad am Knopf der Seite (nicht still).
     */
    @Test
    void ordnerOeffnenUebergibtDenOrdnerUndMeldetFehlerMitPfad(@TempDir Path temp) throws Exception {
        Studiengang p = profilMitEinsaetzen();
        Path ordner = Files.createDirectories(temp.resolve("Meine Dateien äöü ß"));
        Path ziel = ordner.resolve("Arbeitsstunden Größe.pdf");
        List<Path> uebergeben = new CopyOnWriteArrayList<>();
        ArbeitsstundenDialog[] dialog = new ArbeitsstundenDialog[1];
        javafx.scene.layout.StackPane[] huelle = new javafx.scene.layout.StackPane[1];
        fx(() -> {
            javafx.scene.control.Button knopf = new javafx.scene.control.Button(ArbeitsstundenText.KNOPF);
            huelle[0] = FehlerkonzeptHilfe.huelle(new javafx.scene.layout.VBox(knopf));
            dialog[0] = ArbeitsstundenDialog.zeigen(knopf, jobService, p.getId());
            dialog[0].executor = Runnable::run;
            dialog[0].ordnerWeg = uebergeben::add;
            dialog[0].speichernNach(ziel);
            return null;
        });
        fx(() -> {
            assertThat(Statusband.letzterText()).contains("Arbeitsstunden Größe.pdf");
            assertThat(Statusband.letzteDauerMs()).as("Meldung mit Ordner öffnen: 15 s").isEqualTo(15_000);
            dialog[0].ordnerOeffnen(ziel);
            return null;
        });
        fx(() -> {
            assertThat(uebergeben).as("der Ordner, nicht die Datei").containsExactly(ordner);
            assertThat(FehlerkonzeptHilfe.blasen(huelle[0])).isEmpty();
            dialog[0].ordnerWeg = o -> {
                throw new java.io.IOException("kein Dateimanager");
            };
            dialog[0].ordnerOeffnen(ziel);
            return null;
        });
        fx(() -> {
            assertThat(FehlerkonzeptHilfe.blasen(huelle[0])).as("Fehler mit Pfad zum Kopieren")
                    .anyMatch(t -> t.contains(ArbeitsstundenText.ordnerNichtGeoeffnet(ordner.toString())));
            return null;
        });
    }

    @Test
    void nameUndUnterschriftNurMitSchalterUndOhneWegzeitOhneSpalte(@TempDir Path ordner) throws Exception {
        Studiengang p = profilMitEinsaetzen();
        Path ziel = ordner.resolve("b.pdf");
        fx(() -> {
            ArbeitsstundenDialog d = ArbeitsstundenDialog.zeigen(null, jobService, p.getId());
            d.executor = Runnable::run;
            d.jobWaehlenFuerTest(1);
            d.nameFuerTest().setSelected(true);
            d.unterschriftFuerTest().setSelected(true);
            d.wegFuerTest().setSelected(false);
            d.speichernNach(ziel);
            return null;
        });
        String t = pdfText(ziel);
        assertThat(t).contains("Name: Erika Beispiel").contains("Job: Kellner").contains("Unterschrift").contains("Arbeitszeit gesamt")
                .doesNotContain("Wegzeit").doesNotContain("Gesamt aller Jobs");
    }

    @Test
    void zeitraumOhneEinsaetzeUndEndeVorBeginnFolgenDemFehlerkonzept() throws Exception {
        Studiengang p = profilMitEinsaetzen();
        fx(() -> {
            ArbeitsstundenDialog d = ArbeitsstundenDialog.zeigen(null, jobService, p.getId());
            d.monatFuerTest().setValue(YearMonth.of(2026, 8));
            assertThat(FehlerkonzeptHilfe.grau(d.knopfFuerTest().knopf())).as("keine Einsätze: grau und klickbar").isTrue();
            assertThat(d.knopfFuerTest().knopf().isDisabled()).isFalse();
            assertThat(d.exportieren()).as("kein PDF, kein Dateidialog").isFalse();
            assertThat(FehlerkonzeptHilfe.blasen(d.fensterFuerTest().getScene().getRoot())).contains(ArbeitsstundenText.KEINE_EINSAETZE);

            d.artFuerTest().setValue(ArbeitsstundenDialog.Art.EIGENER);
            assertThat(d.exportieren()).isFalse();
            assertThat(FehlerkonzeptHilfe.blasen(d.fensterFuerTest().getScene().getRoot())).as("Von und Bis fehlen").contains(ArbeitsstundenText.DATUM_FEHLT);
            d.vonFuerTest().getEditor().setText("08.10.2026");
            d.bisFuerTest().getEditor().setText("02.10.2026");
            assertThat(FehlerkonzeptHilfe.grau(d.knopfFuerTest().knopf())).isTrue();
            assertThat(d.exportieren()).isFalse();
            assertThat(FehlerkonzeptHilfe.blasen(d.fensterFuerTest().getScene().getRoot())).contains(ArbeitsstundenText.ENDE_VOR_BEGINN);
            d.vonFuerTest().getEditor().setText("01.10.2026");
            d.bisFuerTest().getEditor().setText("31.10.2026");
            assertThat(FehlerkonzeptHilfe.grau(d.knopfFuerTest().knopf())).as("gültig und mit Einsätzen").isFalse();

            d.artFuerTest().setValue(ArbeitsstundenDialog.Art.SEMESTER);
            assertThat(d.semesterFuerTest().getValue()).isEqualTo(3);
            assertThat(FehlerkonzeptHilfe.grau(d.knopfFuerTest().knopf())).as("Semester 3 (WiSe 26/27) enthält den Oktober").isFalse();
            return null;
        });
    }

    @Test
    void schreibfehlerGibtKlareMeldungAmKnopfUndDerKnopfBleibtBenutzbar(@TempDir Path ordner) throws Exception {
        Studiengang p = profilMitEinsaetzen();
        Path ziel = ordner.resolve("ziel.pdf");
        Files.createDirectory(ziel);
        Files.writeString(ziel.resolve("alt.txt"), "alt");
        ArbeitsstundenDialog[] dialog = new ArbeitsstundenDialog[1];
        fx(() -> {
            dialog[0] = ArbeitsstundenDialog.zeigen(null, jobService, p.getId());
            dialog[0].executor = Runnable::run;
            dialog[0].speichernNach(ziel);
            return null;
        });
        fx(() -> {
            ArbeitsstundenDialog d = dialog[0];
            assertThat(d.gespeichertFuerTest()).isFalse();
            assertThat(d.knopfFuerTest().knopf().isDisabled()).isFalse();
            assertThat(FehlerkonzeptHilfe.blasen(d.fensterFuerTest().getScene().getRoot())).contains(ArbeitsstundenText.NICHT_GESPEICHERT);
            return null;
        });
        assertThat(Files.readString(ziel.resolve("alt.txt"))).isEqualTo("alt");
    }

    /** Render bei 1280 x 820: Seite Einsätze mit dem neuen Knopf und das Dialogfenster; nirgends abgeschnittener Text ("..."). */
    @Test
    void renderSeiteUndDialogOhneAbgeschnittenenText() throws Exception {
        Studiengang p = profilMitEinsaetzen();
        java.nio.file.Files.createDirectories(Path.of("target", "bilder"));
        fx(() -> {
            TermineAnsicht seite = new TermineAnsicht(jobService, p.getId(), () -> { });
            javafx.scene.layout.StackPane huelle = FehlerkonzeptHilfe.huelle(seite);
            javafx.scene.Scene szene = huelle.getScene();
            seite.aktualisieren();
            huelle.applyCss();
            huelle.layout();
            javafx.scene.control.Button pdf = seite.lookupAll(".button").stream().filter(n -> n instanceof javafx.scene.control.Button b
                    && ArbeitsstundenText.KNOPF.equals(b.getText())).map(n -> (javafx.scene.control.Button) n).findFirst().orElse(null);
            assertThat(pdf).as("Knopf auf der Seite Einsätze").isNotNull();
            assertThat(pdf.localToScene(pdf.getBoundsInLocal()).getMaxX()).as("Knopf liegt im Fenster").isLessThan(szene.getWidth());
            assertThat(abgeschnitten(huelle)).as("Seite: abgeschnittene Texte").isEmpty();
            bild(huelle, "arbeitsstunden-seite-1280.png");

            ArbeitsstundenDialog d = ArbeitsstundenDialog.zeigen(null, jobService, p.getId());
            javafx.scene.Parent wurzel = d.fensterFuerTest().getScene().getRoot();
            wurzel.applyCss();
            wurzel.layout();
            d.fensterFuerTest().getScene().getWindow().sizeToScene();
            wurzel.layout();
            assertThat(abgeschnitten(wurzel)).as("Dialog: abgeschnittene Texte").isEmpty();
            d.artFuerTest().setValue(ArbeitsstundenDialog.Art.EIGENER);
            wurzel.layout();
            assertThat(abgeschnitten(wurzel)).isEmpty();
            bild(wurzel, "arbeitsstunden-dialog-eigener-zeitraum.png");
            d.exportieren(); // ohne Datum: Blasen
            wurzel.layout();
            bild(wurzel, "arbeitsstunden-dialog-fehler.png");
            d.fensterFuerTest().close();
            return null;
        });
    }

    private static java.util.List<String> abgeschnitten(javafx.scene.Node wurzel) {
        return wurzel.lookupAll(".text").stream().filter(n -> n instanceof javafx.scene.text.Text t && t.getText() != null && t.getText().endsWith("..."))
                .map(n -> ((javafx.scene.text.Text) n).getText()).toList();
    }

    private static void bild(javafx.scene.Node knoten, String name) {
        TabellenBild.speichern(knoten, name.replace(".png", ""));
    }
}
