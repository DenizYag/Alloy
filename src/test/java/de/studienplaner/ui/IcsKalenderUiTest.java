package de.studienplaner.ui;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.KalenderArt;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Studiengang;
import de.studienplaner.service.EinstellungService;
import de.studienplaner.service.EntwurfService;
import de.studienplaner.service.FehlversuchService;
import de.studienplaner.service.IcsImportService;
import de.studienplaner.service.IcsParser;
import de.studienplaner.service.IcsText;
import de.studienplaner.service.IcsVorschau;
import de.studienplaner.service.JobService;
import de.studienplaner.service.KalenderService;
import de.studienplaner.service.KalenderText;
import de.studienplaner.service.KlausurService;
import de.studienplaner.service.KlausurTerminImportService;
import de.studienplaner.service.LernplanService;
import de.studienplaner.service.MaterialplanService;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.ModulbereichService;
import de.studienplaner.service.NachholenService;
import de.studienplaner.service.PlanerService;
import de.studienplaner.service.StatistikService;
import de.studienplaner.service.StudiengangService;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.control.Button;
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
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/** Der Kalender mit dem Knopf "Kalender-Import (ICS)" und dem Panel eines importierten Termins bei 1280 x 820 (erfundene Daten, feste Uhr Fr 13.11.2026). */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({IcsImportService.class, KlausurTerminImportService.class, MaterialplanService.class, NachholenService.class, KalenderService.class, JobService.class,
        ModulService.class, FehlversuchService.class, StudiengangService.class, KlausurService.class, PlanerService.class, StatistikService.class,
        ModulbereichService.class, EinstellungService.class, LernplanService.class, EntwurfService.class, IcsKalenderUiTest.FesteUhr.class})
@Tag("ui")
class IcsKalenderUiTest {

    static {
        try {
            Platform.startup(() -> { });
            Platform.setImplicitExit(false);
        } catch (IllegalStateException schonGestartet) {
            // Toolkit läuft schon (anderer UI-Test)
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
    private KalenderService kalender;
    @Autowired
    private JobService jobService;
    @Autowired
    private ModulService modulService;
    @Autowired
    private KlausurService klausurService;
    @Autowired
    private EinstellungService einstellungService;
    @Autowired
    private IcsImportService dienst;

    @AfterEach
    void aufraeumen() {
        studiengangService.alleProfile().forEach(p -> studiengangService.profilLoeschen(p.getId()));
    }

    private static <T> T fx(Callable<T> aufgabe) throws Exception {
        CompletableFuture<T> ergebnis = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                ergebnis.complete(aufgabe.call());
            } catch (Throwable t) {
                ergebnis.completeExceptionally(t);
            }
        });
        return ergebnis.get(120, TimeUnit.SECONDS);
    }

    private static String ereignis(String... zeilen) {
        return "BEGIN:VEVENT\r\n" + String.join("\r\n", zeilen) + "\r\nEND:VEVENT\r\n";
    }

    private Studiengang profilMitImport() {
        Studiengang profil = studiengangService.profilAnlegen("Ics Kalender", Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER);
        dienst.modulAnlegen(profil.getId(), "Programmieren", "PRG", 6);
        var gelesen = IcsParser.lesen("BEGIN:VCALENDAR\r\n" + ereignis("UID:k1", "SUMMARY:Programmieren Vorlesung", "DTSTART;TZID=Europe/Berlin:20261116T100000",
                "DTEND;TZID=Europe/Berlin:20261116T113000", "LOCATION:Raum 5") + "END:VCALENDAR\r\n", LocalDate.of(2026, 11, 13));
        dienst.uebernehmen(profil.getId(), dienst.vorschau(profil.getId(), IcsVorschau.Quelle.STINE, gelesen, false), Set.of());
        return profil;
    }

    @Test
    void derKnopfSteht1280InDerAnsichtsleisteUndDasPanelAenderntNurModulUndBlockiert() throws Exception {
        Studiengang profil = profilMitImport();
        boolean[] geoeffnet = {false};
        KalenderAnsicht[] ansicht = new KalenderAnsicht[1];
        fx(() -> {
            ansicht[0] = new KalenderAnsicht(kalender, jobService, modulService, klausurService, einstellungService, profil, () -> { });
            ansicht[0].importOeffnerSetzen(() -> geoeffnet[0] = true);
            SeitenPruefung.pruefeOhneGesamtScroll("Kalender mit Import-Knopf", ansicht[0]);
            Button knopf = ansicht[0].lookupAll(".button").stream().filter(n -> n instanceof Button b && IcsText.KNOPF.equals(b.getText())).map(n -> (Button) n)
                    .findFirst().orElseThrow(() -> new AssertionError("Knopf fehlt"));
            var grenzen = knopf.localToScene(knopf.getBoundsInLocal());
            assertThat(grenzen.getMaxX()).as("Knopf liegt im Fenster").isLessThanOrEqualTo(SeitenPruefung.BREITE);
            double textBreite = new javafx.scene.text.Text(knopf.getText()).getLayoutBounds().getWidth();
            assertThat(knopf.getWidth()).as("Text nicht abgeschnitten").isGreaterThan(textBreite);
            assertThat(knopf.getTooltip()).isNotNull();
            // die Suche rechts daneben ist nicht verdrängt: das Feld ist sichtbar und breit genug
            var suche = ansicht[0].sucheFeldFuerTest();
            assertThat(suche.getWidth()).isGreaterThanOrEqualTo(150);
            assertThat(suche.localToScene(suche.getBoundsInLocal()).getMaxX()).isLessThanOrEqualTo(SeitenPruefung.BREITE);
            TabellenBild.speichern(ansicht[0].getScene().getRoot(), "ics-kalender-knopf-1280");
            knopf.fire();
            assertThat(geoeffnet[0]).isTrue();
            return null;
        });
        // Doppelklick auf den importierten Termin: links das Panel (nicht das Formular)
        Long id = kalender.importBestand(profil.getId()).get(0).id();
        fx(() -> {
            var m = KalenderAnsicht.class.getDeclaredMethod("eintragBearbeiten", Long.class, LocalDate.class);
            m.setAccessible(true);
            m.invoke(ansicht[0], id, LocalDate.of(2026, 11, 16));
            ImportTerminPanel panel = ansicht[0].lookupAll("*").stream().filter(n -> n instanceof ImportTerminPanel).map(n -> (ImportTerminPanel) n).findFirst()
                    .orElseThrow(() -> new AssertionError("Panel fehlt"));
            var texte = panel.lookupAll(".label").stream().map(n -> ((javafx.scene.control.Label) n).getText()).toList();
            assertThat(texte).contains("Programmieren Vorlesung", "Raum 5", IcsText.quelleImTooltip("Stine"));
            // Block C4: "Anwesenheitspflicht" mit demselben "?" wie die Vorschau, Tooltip je Zustand
            assertThat(texte).contains(IcsText.ANWESENHEIT, "?");
            var frage = panel.lookupAll(".hilfe-symbol").stream().map(n -> (javafx.scene.control.Label) n).findFirst().orElseThrow();
            assertThat(frage.getTooltip().getText()).isEqualTo(IcsText.ANWESENHEIT_ERKLAERUNG);
            assertThat(panel.blockiertFeld().isSelected()).isFalse();
            assertThat(((javafx.scene.control.Tooltip) panel.blockiertFeld().getProperties().get("javafx.scene.control.Tooltip")).getText()).isEqualTo(IcsText.anwesenheitTipp(false));
            assertThat(panel.hatAenderungen()).isFalse();
            panel.blockiertFeld().setSelected(true);
            assertThat(((javafx.scene.control.Tooltip) panel.blockiertFeld().getProperties().get("javafx.scene.control.Tooltip")).getText()).isEqualTo(IcsText.anwesenheitTipp(true));
            assertThat(panel.hatAenderungen()).isTrue();
            TabellenBild.speichern(ansicht[0].getScene().getRoot(), "ics-kalender-panel-1280");
            assertThat(panel.speichern()).isTrue();
            return null;
        });
        assertThat(kalender.importBestand(profil.getId()).get(0).blockiert()).isTrue();
        assertThat(kalender.nichtBlockierendeIds(profil.getId())).doesNotContain(id);
    }

    @Test
    void dieOptionenZeigenDieDreiImporteAlsKartenNebeneinander() throws Exception {
        Studiengang profil = profilMitImport();
        boolean[] geoeffnet = {false};
        fx(() -> {
            OptionenAnsicht optionen = new OptionenAnsicht(einstellungService, profil.getId(), () -> { });
            optionen.klausurImportOeffnerSetzen(() -> { });
            optionen.icsImportOeffnerSetzen(() -> geoeffnet[0] = true);
            SeitenPruefung.pruefe("Optionen mit Kalender-Import", optionen);
            // F1 (Block C2): drei gleich gebaute Karten nebeneinander (Titel, eine Zeile, Knopf "Öffnen"), Kalender-Import rechts
            Button ics = optionen.importKnopf(IcsText.TITEL);
            Button klausur = optionen.importKnopf(de.studienplaner.service.KlausurTerminText.TITEL);
            Button stine = optionen.importKnopf(de.studienplaner.service.OptionenText.STINE_TITEL);
            double x1 = stine.localToScene(stine.getBoundsInLocal()).getMinX();
            double x2 = klausur.localToScene(klausur.getBoundsInLocal()).getMinX();
            double x3 = ics.localToScene(ics.getBoundsInLocal()).getMinX();
            assertThat(x1).isLessThan(x2);
            assertThat(x2).as("Kalender-Import steht rechts neben den zwei Stine-Importen").isLessThan(x3);
            double y1 = stine.localToScene(stine.getBoundsInLocal()).getMinY();
            assertThat(ics.localToScene(ics.getBoundsInLocal()).getMinY()).as("Knöpfe auf einer Höhe").isEqualTo(y1);
            assertThat(java.util.List.of(stine.getText(), klausur.getText(), ics.getText())).containsOnly(de.studienplaner.service.OptionenText.KARTE_KNOPF);
            assertThat(ics.getWidth()).isGreaterThan(new javafx.scene.text.Text(ics.getText()).getLayoutBounds().getWidth());
            assertThat(optionen.lookupAll(".label").stream().map(n -> ((javafx.scene.control.Label) n).getText()))
                    .contains(IcsText.TITEL, IcsText.OPTIONEN_ERKLAERUNG);
            TabellenBild.speichern(optionen.getScene().getRoot(), "ics-optionen-1280");
            ics.fire();
            assertThat(geoeffnet[0]).isTrue();
            return null;
        });
    }

    @Test
    void derTooltipNenntDieQuelleUndDieArtIstImmerVollstaendig() {
        Studiengang profil = profilMitImport();
        var termine = kalender.termineImZeitraum(profil.getId(), LocalDate.of(2026, 11, 16), LocalDate.of(2026, 11, 16));
        assertThat(termine).hasSize(1);
        assertThat(termine.get(0).art()).isEqualTo(KalenderArt.LEHRVERANSTALTUNG);
        assertThat(KalenderText.tooltip(termine.get(0), null)).contains("Importiert aus Stine").contains("Lehrveranstaltung").contains("Raum 5");
        assertThat(KalenderFarben.flaeche(KalenderArt.LEHRVERANSTALTUNG)).isNotEqualTo(KalenderFarben.flaeche(KalenderArt.MOODLE_FRIST));
        assertThat(de.studienplaner.service.BlockTitel.kurz("Programmieren Vorlesung", "PRG")).as("Kurztitel der Wochenansicht bleibt der Titel").isEqualTo("Programmieren Vorlesung");
        // Suche und "Anstehend" (Heute-Box) zeigen die neue Art
        var suche = de.studienplaner.service.KalenderSuche.suche(kalender.termineImZeitraum(profil.getId(), LocalDate.of(2026, 11, 1), LocalDate.of(2026, 12, 31)),
                "Lehrveranstaltung", java.util.Map.of());
        assertThat(suche.treffer()).isEqualTo(1);
        var anstehend = kalender.anstehend(profil.getId(), java.time.LocalDateTime.of(2026, 11, 13, 12, 0), 30, 20);
        assertThat(anstehend).extracting(z -> z.termin().art()).contains(KalenderArt.LEHRVERANSTALTUNG);
    }
}
