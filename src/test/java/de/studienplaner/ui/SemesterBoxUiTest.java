package de.studienplaner.ui;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Studiengang;
import de.studienplaner.model.Wertung;
import de.studienplaner.service.DiesesSemester;
import de.studienplaner.service.LernHeuteText;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.ModulbereichService;
import de.studienplaner.service.NachholenService;
import de.studienplaner.service.SemesterBoxText;
import de.studienplaner.service.StudiengangService;
import javafx.application.Platform;
import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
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
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

/** Runde 13 (P4): die Menü-Box „Dieses Semester“ bei 1280 x 820 (heute 26.11.2026, WiSe), nur erfundene Daten. */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({NachholenService.class, de.studienplaner.service.LernplanService.class, de.studienplaner.service.KalenderService.class,
        de.studienplaner.service.KlausurService.class, ModulService.class, de.studienplaner.service.FehlversuchService.class, StudiengangService.class,
        de.studienplaner.service.EinstellungService.class, ModulbereichService.class, de.studienplaner.service.PlanerService.class,
        de.studienplaner.service.StatistikService.class, de.studienplaner.service.JobService.class, de.studienplaner.service.MaterialplanService.class,
        SemesterBoxUiTest.Uhr.class})
@Tag("ui")
class SemesterBoxUiTest {

    static {
        try {
            Platform.startup(() -> { });
            Platform.setImplicitExit(false);
        } catch (IllegalStateException schonGestartet) {
            // Toolkit läuft schon (anderer UI-Test)
        }
    }

    @TestConfiguration
    static class Uhr {
        @Bean
        @Primary
        Clock feste() {
            return Clock.fixed(Instant.parse("2026-11-26T12:00:00Z"), ZoneId.of("UTC"));
        }
    }

    @Autowired
    private NachholenService nachholen;
    @Autowired
    private ModulService modulService;
    @Autowired
    private ModulbereichService modulbereichService;
    @Autowired
    private StudiengangService studiengangService;
    @Autowired
    private de.studienplaner.service.KlausurService klausurService;
    @Autowired
    private de.studienplaner.service.StatistikService statistikService;
    @Autowired
    private de.studienplaner.service.KalenderService kalender;
    @Autowired
    private de.studienplaner.service.JobService jobs;
    @Autowired
    private de.studienplaner.service.PlanerService planerService;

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
        return ergebnis.get(60, TimeUnit.SECONDS);
    }

    /** Aktuelles Semester 3, gespeichert „1. Fachsemester im Sommer“: der Hinweis „Ein neues Semester …“ erscheint. */
    private Studiengang volles() {
        Studiengang p = studiengangService.profilAnlegen("Beispielstudium", Abschluss.BACHELOR, 3, 180, 6, 0, 4, Semesterlage.SOMMER);
        Long bereich = modulbereichService.modulbereichAnlegen(p.getId(), "Wahlpflichtbereich Informatik und Gesellschaft", 12, false, null, null, 0,
                Wertung.NORMAL, null).getId();
        for (int i = 1; i <= 8; i++) {
            String name = i == 1 ? "Einführung in die theoretischen Grundlagen der Beispielwissenschaften" : "Beispielfach " + i;
            Long id = modulService.modulAnlegen(p.getId(), name, 6, 3, i <= 3 ? bereich : null, Semesterlage.BEIDE, false, null).id();
            if (i <= 4) {
                modulService.einplanen(id, 3, 1, LocalDate.of(2027, 2, 10 + i), LocalTime.of(9, 0), null);
            } else {
                modulService.einplanen(id, 3);
            }
        }
        return p;
    }

    /** Die rechte Spalte wie im Menü: oben ein Platzhalter für „Heute“ (füllt den Rest), darunter die Box. */
    private static VBox spalte(SemesterBox box, Region heute) {
        VBox.setVgrow(heute, Priority.ALWAYS);
        VBox leiste = new VBox(12, heute, box);
        leiste.setMinWidth(TagesBox.BREITE);
        leiste.setPrefWidth(TagesBox.BREITE);
        leiste.setPrefHeight(820 - 260); // so hoch ist die rechte Spalte im Menü etwa (Kopf, Ränder, Statusleiste)
        Scene szene = new Scene(leiste, 1280, 820);
        szene.getStylesheets().add(SemesterBoxUiTest.class.getResource("/studienplaner.css").toExternalForm());
        for (int i = 0; i < 3; i++) {
            leiste.applyCss();
            leiste.layout();
        }
        return leiste;
    }

    @Test
    void dieVolleBoxPasstInsMenueUndKuerztNieOhneTooltip() throws Exception {
        Studiengang p = volles();
        AtomicInteger planer = new AtomicInteger();
        fx(() -> {
            Region heute = new Region();
            SemesterBox box = new SemesterBox(studiengangService, nachholen, p.getId(), planer::incrementAndGet, () -> { }, x -> { });
            VBox leiste = spalte(box, heute);

            Bounds b = box.localToScene(box.getBoundsInLocal());
            assertThat(b.getMaxY()).as("Box im Fenster").isLessThanOrEqualTo(820);
            assertThat(heute.getHeight()).as("die Box Heute behält Platz für einige Zeilen").isGreaterThanOrEqualTo(180);
            List<String> texte = box.texteFuerTest();
            assertThat(texte).contains(SemesterBoxText.TITEL, "S3 WiSe 26/27", LernHeuteText.BOX_TITEL)
                    .contains(SemesterBoxText.neuesSemester(4)) // Runde 13c: kurz, der ganze Satz im Tooltip
                    .noneMatch(t -> t.startsWith("⚠"));
            // Runde 13c: Kürzel statt Namen (wie überall), sortiert nach Termin, nur drei; der volle Name im Tooltip
            java.util.Map<Long, String> kuerzel = modulService.anzeigeNamen(p.getId());
            List<de.studienplaner.service.ModulBestand> module = modulService.bestandVon(p.getId());
            java.util.function.Function<String, String> kurz = n -> kuerzel.get(module.stream().filter(m -> m.name().equals(n)).findFirst().orElseThrow().id());
            assertThat(texte).contains(kurz.apply("Beispielfach 2"), kurz.apply("Beispielfach 3")).doesNotContain(kurz.apply("Beispielfach 4"))
                    .doesNotContain("Beispielfach 2");
            assertThat(texte).as("Badge: Tag fett, Rest grau").contains("11.02.", "in 77 Tagen");
            assertThat(box.erhoehenFuerTest()).isNotNull();
            assertThat(box.linkFuerTest(SemesterBoxText.weitere(8 - DiesesSemester.HOECHSTENS))).as("+5 weitere").isNotNull().satisfies(l -> l.fire());
            assertThat(planer.get()).as("der Link führt zum Klausur-Planer").isEqualTo(1);

            // Gekürzt wird nur mit Tooltip, der den vollen Text zeigt
            for (Node n : box.lookupAll(".label")) {
                if (n instanceof Label l && !SeitenPruefung.gekuerzt(l).isEmpty()) {
                    assertThat(l.getTooltip()).as("Tooltip für " + l.getText()).isNotNull();
                    assertThat(l.getTooltip().getText()).isEqualTo(l.getText());
                }
            }
            assertThat(box.lookupAll(".label").stream().filter(n -> n instanceof Label l && l.getTooltip() != null
                    && l.getTooltip().getText().startsWith("Einführung")).findFirst()).as("der lange Name steht im Tooltip des Kürzels").isPresent();
            leiste.getChildren().clear(); // abmelden: die Box liest ihr Profil bei jeder Meldung (Fortschrittsmelder)
            return null;
        });
    }

    /**
     * Runde 13c: das ganze Menü bei 1280 x 820 wie in StudienplanerFx (Leiste oben, Kopf mit Zitat, rechts „Heute“ über „Dieses Semester“) mit
     * sechs Terminen heute und der vollen Semester-Box: „Heute“ zeigt mindestens vier Einträge ganz, die Seite scrollt nicht.
     */
    @Test
    void imMenueZeigtHeuteMindestensVierEintraegeUndDieSemesterBoxBleibtKompakt() throws Exception {
        Studiengang p = volles();
        LocalDate heute = LocalDate.of(2026, 11, 26);
        for (int i = 0; i < 6; i++) {
            kalender.eintragAnlegen(p.getId(), new de.studienplaner.service.KalenderEingabe(de.studienplaner.model.KalenderArt.SONSTIGES_TERMIN,
                    "Beispieltermin " + i, null, null, null, java.util.Set.of(heute.getDayOfWeek()), LocalTime.of(8 + i, 0), LocalTime.of(9 + i, 0),
                    heute, heute, null, null, null, null, null, null));
        }
        fx(() -> {
            TagesBox tages = new TagesBox(kalender, p.getId(), t -> { }, t -> { }, new KachelSymbole(kalender, jobs));
            SemesterBox box = new SemesterBox(studiengangService, nachholen, p.getId(), () -> { }, () -> { }, x -> { });
            VBox.setVgrow(tages, Priority.ALWAYS);
            VBox leiste = new VBox(StudienplanerFx.MENUE_SPALTE_ABSTAND, tages, box);
            leiste.setMinWidth(TagesBox.BREITE);
            leiste.setPrefWidth(TagesBox.BREITE);
            leiste.setMaxWidth(TagesBox.BREITE);
            ProfilMenue menue = new ProfilMenue(p, 0, z -> () -> { }, new de.studienplaner.service.WeisheitText.Zitat("Ein Beispielsatz.", "Beispiel"),
                    leiste);
            javafx.scene.layout.HBox nav = new javafx.scene.layout.HBox(new javafx.scene.control.Button("Menü"));
            nav.getStyleClass().add("nav-leiste");
            Label status = new Label("Gespeicherte Profile: 1");
            status.setPadding(new javafx.geometry.Insets(6, 10, 6, 10));
            javafx.scene.control.ScrollPane rahmen = SeitenRahmen.umhuellen(menue);
            javafx.scene.layout.BorderPane layout = new javafx.scene.layout.BorderPane(rahmen, nav, null, status, null);
            Scene szene = new Scene(layout, 1280, 820);
            szene.getStylesheets().add(SemesterBoxUiTest.class.getResource("/studienplaner.css").toExternalForm());
            for (int i = 0; i < 3; i++) {
                layout.applyCss();
                layout.layout();
            }
            Node bildlauf = tages.lookup(".tagesbox-bildlauf");
            Bounds sicht = bildlauf.localToScene(bildlauf.getLayoutBounds());
            long ganz = tages.eintraegeFuerTest().getChildren().stream().filter(n -> n instanceof VBox).filter(n -> {
                Bounds z = n.localToScene(n.getBoundsInLocal());
                return z.getMinY() >= sicht.getMinY() - 0.5 && z.getMaxY() <= sicht.getMaxY() + 0.5;
            }).count();
            assertThat(ganz).as("„Heute“ zeigt mindestens vier Einträge ganz").isGreaterThanOrEqualTo(4);
            Bounds unten = box.localToScene(box.getBoundsInLocal());
            assertThat(unten.getMaxY()).as("die Semester-Box endet über der Statusleiste").isLessThanOrEqualTo(status.localToScene(status.getBoundsInLocal()).getMinY());
            assertThat(menue.getHeight()).as("das Menü scrollt nicht").isLessThanOrEqualTo(rahmen.getViewportBounds().getHeight() + 0.5);
            assertThat(box.texteFuerTest()).as("Lernplan-Teil und Module stehen da").contains(LernHeuteText.BOX_TITEL, "S3 WiSe 26/27");
            leiste.getChildren().clear();
            return null;
        });
    }

    /** Phase 2 (A1, A4): mit „Nächster Schritt“ und Lern-Serie im Kopf zeigt „Heute“ weiter mindestens vier Einträge, das Menü scrollt nicht. */
    @Test
    void mitNaechstemSchrittUndSerieBleibtHeuteBeiVierEintraegen() throws Exception {
        Studiengang p = volles();
        LocalDate heute = LocalDate.of(2026, 11, 26);
        for (int i = 0; i < 6; i++) {
            kalender.eintragAnlegen(p.getId(), new de.studienplaner.service.KalenderEingabe(de.studienplaner.model.KalenderArt.SONSTIGES_TERMIN,
                    "Beispieltermin " + i, null, null, null, java.util.Set.of(heute.getDayOfWeek()), LocalTime.of(8 + i, 0), LocalTime.of(9 + i, 0),
                    heute, heute, null, null, null, null, null, null));
        }
        fx(() -> {
            TagesBox tages = new TagesBox(kalender, p.getId(), t -> { }, t -> { }, new KachelSymbole(kalender, jobs));
            SemesterBox box = new SemesterBox(studiengangService, nachholen, p.getId(), () -> { }, () -> { }, x -> { });
            VBox.setVgrow(tages, Priority.ALWAYS);
            VBox leiste = new VBox(StudienplanerFx.MENUE_SPALTE_ABSTAND, tages, box);
            leiste.setMinWidth(TagesBox.BREITE);
            leiste.setPrefWidth(TagesBox.BREITE);
            leiste.setMaxWidth(TagesBox.BREITE);
            ProfilMenue menue = new ProfilMenue(p, 0, z -> () -> { }, new de.studienplaner.service.WeisheitText.Zitat("Ein Beispielsatz.", "Beispiel"),
                    leiste, new ProfilMenue.Motivation(de.studienplaner.service.MotivationText.klausurOhnePlan("Beispielmodul Analysis", 3), () -> { },
                    de.studienplaner.service.MotivationText.serie(12), de.studienplaner.service.MotivationText.serieTooltip(12, true)));
            javafx.scene.control.ScrollPane rahmen = SeitenRahmen.umhuellen(menue);
            javafx.scene.layout.BorderPane layout = new javafx.scene.layout.BorderPane(rahmen, new javafx.scene.layout.HBox(new javafx.scene.control.Button("Menü")),
                    null, new Label("Gespeicherte Profile: 1"), null);
            Scene szene = new Scene(layout, 1280, 820);
            szene.getStylesheets().add(SemesterBoxUiTest.class.getResource("/studienplaner.css").toExternalForm());
            for (int i = 0; i < 3; i++) {
                layout.applyCss();
                layout.layout();
            }
            Node bildlauf = tages.lookup(".tagesbox-bildlauf");
            Bounds sicht = bildlauf.localToScene(bildlauf.getLayoutBounds());
            long ganz = tages.eintraegeFuerTest().getChildren().stream().filter(n -> n instanceof VBox).filter(n -> {
                Bounds z = n.localToScene(n.getBoundsInLocal());
                return z.getMinY() >= sicht.getMinY() - 0.5 && z.getMaxY() <= sicht.getMaxY() + 0.5;
            }).count();
            assertThat(ganz).as("„Heute“ zeigt mindestens vier Einträge ganz").isGreaterThanOrEqualTo(4);
            assertThat(menue.getHeight()).as("das Menü scrollt nicht").isLessThanOrEqualTo(rahmen.getViewportBounds().getHeight() + 0.5);
            assertThat(menue.lookup(".menue-serie")).as("Serie neben dem Balken").isNotNull();
            assertThat(menue.lookup(".menue-schritt")).as("nächster Schritt unter Hallo").isNotNull();
            assertThat(menue.lookup(".weisheit-titel").getParent().isVisible()).as("das Zitat bleibt sichtbar").isTrue();
            leiste.getChildren().clear();
            return null;
        });
    }

    /** Runde 13c: Ohne Prüfungstermin steht „Termin eintragen“; der Klick öffnet den Klausur-Planer mit dem Modul (und seinem Versuch). */
    @Test
    void ohneTerminFuehrtTerminEintragenZumPlanerMitDemModul() throws Exception {
        Studiengang p = studiengangService.profilAnlegen("Beispielstudium", Abschluss.BACHELOR, 3, 180, 6, 0, 4, Semesterlage.WINTER);
        Long modul = modulService.modulAnlegen(p.getId(), "Beispielfach Ohne", 6, 3, null, Semesterlage.BEIDE, false, null).id();
        modulService.einplanen(modul, 3);
        AtomicReference<Long> geklickt = new AtomicReference<>();
        fx(() -> {
            SemesterBox box = new SemesterBox(studiengangService, null, p.getId(), () -> { }, () -> { }, x -> { }, geklickt::set);
            VBox leiste = spalte(box, new Region());
            assertThat(box.linkFuerTest(SemesterBoxText.TERMIN_EINTRAGEN)).isNotNull().satisfies(l -> l.fire());
            leiste.getChildren().clear();
            return null;
        });
        assertThat(geklickt.get()).isEqualTo(modul);
        PlanerEinstieg kontext = PlanerEinstieg.fuerModul(klausurService.geplanterVersuchOhneTermin(p.getId(), modul), 3, () -> { }, modul);
        assertThat(kontext.modulId()).as("der Kontext trägt das Modul").isEqualTo(modul);
        assertThat(kontext.versuchId()).as("der geplante Versuch ohne Termin öffnet zum Bearbeiten").isNotNull();
        assertThat(kontext.semester()).isEqualTo(3);
        assertThat(kontext.zurueckKnopf()).isFalse();
    }

    /** Runde 15: an einem abgeschlossenen Semester steht im Klausur-Planer rechts „Rückblick ›“; am aktuellen nicht. */
    @Test
    void abgeschlosseneSemesterHabenDenLinkZumRueckblick() throws Exception {
        Studiengang p = studiengangService.profilAnlegen("Beispielstudium", Abschluss.BACHELOR, 3, 180, 6, 0, 4, Semesterlage.WINTER);
        Long modul = modulService.modulAnlegen(p.getId(), "Beispielfach Alt", 6, 2, null, Semesterlage.BEIDE, false, null).id();
        durchfallen(modul, 2, 1);
        modulService.einplanen(modul, 3);
        AtomicReference<Integer> rueckblick = new AtomicReference<>();
        fx(() -> {
            PlanerSeite alt = new PlanerSeite(modulService, klausurService, statistikService, studiengangService, planerService, p, x -> { }, 2);
            alt.semesterErhoehtSetzen(rueckblick::set);
            javafx.scene.control.Hyperlink link = rueckblickLink(alt);
            assertThat(link).as("Link am abgeschlossenen Semester").isNotNull();
            link.fire();
            PlanerSeite jetzt = new PlanerSeite(modulService, klausurService, statistikService, studiengangService, planerService, p, x -> { }, 3);
            jetzt.semesterErhoehtSetzen(x -> { });
            assertThat(rueckblickLink(jetzt)).as("am aktuellen Semester kein Rückblick").isNull();
            return null;
        });
        assertThat(rueckblick.get()).isEqualTo(2);
    }

    private static javafx.scene.control.Hyperlink rueckblickLink(PlanerSeite seite) {
        if (seite.getScene() == null) {
            new Scene(seite, 1280, 820); // erst mit Szene hängt der Inhalt der Statistik (ScrollPane) im Baum
        }
        seite.applyCss();
        seite.layout();
        return seite.lookupAll(".hyperlink").stream().filter(n -> n instanceof javafx.scene.control.Hyperlink h && h.isVisible() && h.isManaged()
                && de.studienplaner.service.SemesterRueckblickText.LINK.equals(h.getText())).map(n -> (javafx.scene.control.Hyperlink) n).findFirst()
                .orElse(null);
    }

    private void durchfallen(Long modul, int semester, int termin) {
        modulService.einplanen(modul, semester, termin);
        long versuch = modulService.versuche(modul).stream().mapToLong(de.studienplaner.service.VersuchZeile::id).max().orElseThrow();
        modulService.ergebnisAendern(versuch, de.studienplaner.model.Versuchsergebnis.NICHT_BESTANDEN, null);
    }

    /** Runde 15: der echte Weg Link „Termin eintragen“ → Klausur-Planer: im Formular ist das Modul gewählt, Semester und Termin stehen. */
    @Test
    void terminEintragenOeffnetDasFormularMitDemModul() throws Exception {
        Studiengang p = studiengangService.profilAnlegen("Beispielstudium", Abschluss.BACHELOR, 3, 180, 6, 0, 4, Semesterlage.WINTER);
        Long geplant = modulService.modulAnlegen(p.getId(), "Beispielfach Ohne", 6, 3, null, Semesterlage.BEIDE, false, null).id();
        modulService.einplanen(geplant, 3);
        // im Semester einmal durchgefallen: der 2. Termin ist noch frei
        Long einmal = modulService.modulAnlegen(p.getId(), "Beispielfach Einmal", 6, 3, null, Semesterlage.BEIDE, false, null).id();
        durchfallen(einmal, 3, 1);
        // wie „Beispielnetze“ im Beispielprofil: alle vier Versuche verbraucht, zuletzt in diesem Semester (der Fall aus der Handprüfung)
        Long verbraucht = modulService.modulAnlegen(p.getId(), "Beispielfach Verbraucht", 6, 3, null, Semesterlage.BEIDE, false, null).id();
        durchfallen(verbraucht, 1, 1);
        durchfallen(verbraucht, 2, 1);
        durchfallen(verbraucht, 3, 1);
        durchfallen(verbraucht, 3, 2);
        fx(() -> {
            AtomicReference<PlanerSeite> planer = new AtomicReference<>();
            SemesterBox box = new SemesterBox(studiengangService, null, p.getId(), () -> { }, () -> { }, x -> { }, modulId -> {
                PlanerEinstieg e = PlanerEinstieg.fuerModul(klausurService.geplanterVersuchOhneTermin(p.getId(), modulId), 3, null, modulId);
                PlanerSeite seite = new PlanerSeite(modulService, klausurService, statistikService, studiengangService, planerService, p, x -> { },
                        e.semester());
                seite.einstiegAnwenden(e);
                planer.set(seite);
            });
            VBox leiste = spalte(box, new Region());
            List<javafx.scene.control.Hyperlink> links = box.lookupAll(".hyperlink").stream()
                    .filter(n -> n instanceof javafx.scene.control.Hyperlink h && SemesterBoxText.TERMIN_EINTRAGEN.equals(h.getText()))
                    .map(n -> (javafx.scene.control.Hyperlink) n).toList();
            assertThat(links).hasSize(3);
            java.util.Set<Long> gezeigt = new java.util.HashSet<>();
            for (javafx.scene.control.Hyperlink link : links) {
                link.fire();
                VersuchFormular formular = planer.get().formularFuerTest();
                assertThat(formular.angezeigtesModulFuerTest()).as("das Modul ist gewählt").isNotNull();
                gezeigt.add(formular.angezeigtesModulFuerTest().id());
                assertThat(formular.semesterFuerTest()).isEqualTo(3);
                assertThat(formular.terminFuerTest()).as("Termin vorbelegt").isNotNull();
            }
            assertThat(gezeigt).containsExactlyInAnyOrder(geplant, einmal, verbraucht);
            leiste.getChildren().clear();
            return null;
        });
    }

    /** Runde 15: EIN Chip in der Bereichsfarbe mit dem Kürzel (Name und Bereich im Tooltip), kein eigenes Kürzel-Label; Trennlinie vor dem Lernplan. */
    @Test
    void derChipZeigtDasKuerzelInDerBereichsfarbe() throws Exception {
        Studiengang p = volles();
        Long id = modulService.bestandVon(p.getId()).stream().filter(m -> m.name().equals("Beispielfach 2")).findFirst().orElseThrow().id();
        String kurz = modulService.anzeigeNamen(p.getId()).get(id);
        fx(() -> {
            SemesterBox box = new SemesterBox(studiengangService, nachholen, p.getId(), () -> { }, () -> { }, x -> { });
            VBox leiste = spalte(box, new Region());
            List<Label> chips = box.lookupAll(".bereich-chip").stream().map(n -> (Label) n).toList();
            assertThat(chips).extracting(Label::getText).contains(kurz).noneMatch(t -> t.startsWith("Wahlpflicht"));
            Label chip = chips.stream().filter(l -> l.getText().equals(kurz)).findFirst().orElseThrow();
            assertThat(chip.getStyleClass()).anyMatch(k -> k.startsWith("bereich-chip-"));
            assertThat(chip.getTooltip().getText()).contains("Beispielfach 2", "Wahlpflichtbereich Informatik und Gesellschaft");
            assertThat(SeitenPruefung.gekuerzt(chip)).as("das Kürzel steht ganz").isEmpty();
            assertThat(box.lookup(".semester-box-kuerzel")).as("kein eigenes Kürzel-Label mehr").isNull();
            assertThat(box.lookup(".semester-box-trenner")).as("Trennlinie vor dem Lernplan").isNotNull();
            leiste.getChildren().clear();
            return null;
        });
    }

    @Test
    void erhoehenSetztDasSemesterUndGibtDasProfilWeiter() throws Exception {
        Studiengang p = volles();
        AtomicReference<Studiengang> neu = new AtomicReference<>();
        fx(() -> {
            SemesterBox box = new SemesterBox(studiengangService, null, p.getId(), () -> { }, () -> { }, neu::set);
            VBox leiste = spalte(box, new Region());
            box.erhoehenFuerTest().fire();
            leiste.getChildren().clear();
            return null;
        });
        assertThat(neu.get().getAktuellesSemester()).isEqualTo(4);
        DiesesSemester danach = studiengangService.diesesSemester(p.getId());
        assertThat(danach.hinweis()).isEmpty();
        assertThat(danach.module()).as("im neuen Semester ist noch nichts eingeplant").isEmpty();
    }

    @Test
    void derFilterDerModulseiteZeigtNurDiesesSemesterUndPasstBei1280x820() throws Exception {
        Studiengang p = volles();
        modulService.modulAnlegen(p.getId(), "Beispielfach Nie", 6, 3, null, Semesterlage.BEIDE, false, null);
        fx(() -> {
            ModulAnsicht ansicht = new ModulAnsicht(modulService, klausurService, modulbereichService, statistikService, p);
            assertThat(ansicht.tabelleFuerTest().getItems()).hasSize(9);
            ansicht.diesesSemesterFuerTest().setSelected(true);
            assertThat(ansicht.tabelleFuerTest().getItems()).hasSize(8).noneMatch(z -> z.name().equals("Beispielfach Nie"));
            SeitenPruefung.pruefe("Module, Filter dieses Semester", ansicht);
            assertThat(SeitenPruefung.gekuerzt(ansicht.diesesSemesterFuerTest())).isEmpty();
            ansicht.diesesSemesterFuerTest().setSelected(false);
            assertThat(ansicht.tabelleFuerTest().getItems()).hasSize(9);
            return null;
        });
    }

    @Test
    void ohneModuleEinSatzMitLinkUndOhnePlanerKeinModulteil() throws Exception {
        Studiengang p = studiengangService.profilAnlegen("Beispielstudium", Abschluss.BACHELOR, 3, 180, 6, 0, 4, Semesterlage.WINTER);
        AtomicInteger planer = new AtomicInteger();
        fx(() -> {
            SemesterBox mit = new SemesterBox(studiengangService, null, p.getId(), planer::incrementAndGet, () -> { }, x -> { });
            VBox leisteMit = spalte(mit, new Region());
            assertThat(mit.texteFuerTest()).contains(SemesterBoxText.KEINE_MODULE).doesNotContain(LernHeuteText.BOX_TITEL);
            mit.linkFuerTest(SemesterBoxText.ZUM_PLANER).fire();
            assertThat(planer.get()).isEqualTo(1);
            assertThat(SeitenPruefung.gekuerzt(mit)).isEmpty();

            SemesterBox ohne = new SemesterBox(studiengangService, null, p.getId(), null, null, x -> { });
            VBox leisteOhne = spalte(ohne, new Region());
            assertThat(ohne.texteFuerTest()).doesNotContain(SemesterBoxText.KEINE_MODULE);
            assertThat(ohne.linkFuerTest(SemesterBoxText.ZUM_PLANER)).isNull();
            leisteMit.getChildren().clear();
            leisteOhne.getChildren().clear();
            return null;
        });
    }

    /** Runde 14 (B5): die Klausur-Bereitschaft steht im Tooltip der Badge (ohne Lernzeit 0 %, ohne Warnzeichen in der Box); keine eigene Zeile. */
    @Test
    void dieBadgeZeigtDieKlausurBereitschaftImTooltip() throws Exception {
        Studiengang p = volles();
        fx(() -> {
            SemesterBox box = new SemesterBox(studiengangService, nachholen, p.getId(), () -> { }, () -> { }, x -> { });
            VBox leiste = spalte(box, new Region());
            assertThat(box.lookupAll(".termin-badge")).isNotEmpty().allSatisfy(n -> assertThat(n.getProperties().values())
                    .anyMatch(v -> v instanceof javafx.scene.control.Tooltip t && t.getText().startsWith("Bereit: 0 %"))); // Runde 15: kürzerer Tooltip
            assertThat(box.texteFuerTest()).noneMatch(t -> t.startsWith("⚠"));
            leiste.getChildren().clear();
            return null;
        });
    }
}
