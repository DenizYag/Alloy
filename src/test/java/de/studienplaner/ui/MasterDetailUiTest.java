package de.studienplaner.ui;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.KalenderArt;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Studiengang;
import de.studienplaner.service.EinstellungService;
import de.studienplaner.service.EntwurfService;
import de.studienplaner.service.FehlversuchService;
import de.studienplaner.service.JobService;
import de.studienplaner.service.KalenderEingabe;
import de.studienplaner.service.KalenderService;
import de.studienplaner.service.KalenderTermin;
import de.studienplaner.service.KlausurService;
import de.studienplaner.service.LernplanService;
import de.studienplaner.service.MaterialplanService;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.ModulZeile;
import de.studienplaner.service.ModulbereichService;
import de.studienplaner.service.NachholenService;
import de.studienplaner.service.PlanerService;
import de.studienplaner.service.StatistikService;
import de.studienplaner.service.StudiengangService;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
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
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Runde 13c: Master-Detail. Steht ein Eintrag im Bearbeiten-Formular, lädt ein einfacher Klick auf einen anderen Eintrag diesen ins
 * Formular (bei Änderungen erst die Rückfrage; Abbrechen behält den alten). Ohne offenes Formular wählt der Klick nur aus. Erfundene Daten.
 */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({MaterialplanService.class, NachholenService.class, KalenderService.class, JobService.class, ModulService.class, FehlversuchService.class,
        StudiengangService.class, KlausurService.class, PlanerService.class, StatistikService.class, ModulbereichService.class, EinstellungService.class,
        LernplanService.class, EntwurfService.class, MasterDetailUiTest.FesteUhr.class})
@Tag("ui")
class MasterDetailUiTest {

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
            return Clock.fixed(Instant.parse("2026-11-09T12:00:00Z"), ZoneId.of("UTC"));
        }
    }

    private static final LocalDate HEUTE = LocalDate.of(2026, 11, 9);

    @Autowired
    private StudiengangService studiengangService;
    @Autowired
    private ModulService modulService;
    @Autowired
    private KlausurService klausurService;
    @Autowired
    private ModulbereichService modulbereichService;
    @Autowired
    private StatistikService statistikService;
    @Autowired
    private KalenderService kalender;
    @Autowired
    private JobService jobService;
    @Autowired
    private EinstellungService einstellungService;

    @AfterEach
    void aufraeumen() throws Exception {
        FormularAuswahl.standardFrage = AenderungenDialog::fragen;
        FormularAuswahl.verwerfenFrage = AenderungenDialog::verwerfenFragen;
        fx(() -> {
            Sprechblase.schliessen();
            FormularAuswahl.waechterZuruecksetzen();
            return null;
        });
        studiengangService.alleProfile().forEach(p -> studiengangService.profilLoeschen(p.getId()));
    }

    @Test
    void moduleEinfacherKlickLaedtDasAndereModulInsOffeneFormular() throws Exception {
        Studiengang p = profil();
        Long a = modulService.modulAnlegen(p.getId(), "Beispielmodul Alpha", 6, 3, null, Semesterlage.BEIDE, false, null).id();
        Long b = modulService.modulAnlegen(p.getId(), "Beispielmodul Beta", 6, 3, null, Semesterlage.BEIDE, false, null).id();
        ModulAnsicht[] ansicht = new ModulAnsicht[1];
        fx(() -> {
            ansicht[0] = new ModulAnsicht(modulService, klausurService, modulbereichService, statistikService, p);
            szene(ansicht[0]);
            TableView<ModulZeile> tabelle = ansicht[0].tabelleFuerTest();
            waehle(tabelle, a);
            assertThat(ansicht[0].formularOffenFuerTest()).as("ohne Formular: der Klick wählt nur aus").isFalse();

            ansicht[0].modulBearbeiten(zeile(tabelle, a));
            assertThat(ansicht[0].bearbeitetFuerTest()).isEqualTo(a);
            waehle(tabelle, b);
            assertThat(ansicht[0].bearbeitetFuerTest()).as("einfacher Klick lädt das andere Modul").isEqualTo(b);
            assertThat(ansicht[0].formularOffenFuerTest()).isTrue();

            ansicht[0].pflichtfelderFuellenFuerTest("Beispielmodul Beta geändert");
            FormularAuswahl.standardFrage = () -> FormularAuswahl.Antwort.ABBRECHEN;
            FormularAuswahl.verwerfenFrage = () -> false;
            waehle(tabelle, a);
            assertThat(ansicht[0].bearbeitetFuerTest()).as("Abbrechen: das alte Modul bleibt im Formular").isEqualTo(b);
            return null;
        });
        fx(() -> {
            TableView<ModulZeile> tabelle = ansicht[0].tabelleFuerTest();
            assertThat(tabelle.getSelectionModel().getSelectedItem().id()).as("Abbrechen: die alte Auswahl bleibt").isEqualTo(b);
            FormularAuswahl.waechterZuruecksetzen();
            FormularAuswahl.standardFrage = () -> FormularAuswahl.Antwort.VERWERFEN;
            FormularAuswahl.verwerfenFrage = () -> true;
            waehle(tabelle, a);
            assertThat(ansicht[0].bearbeitetFuerTest()).as("Verwerfen: das angeklickte Modul wird geladen").isEqualTo(a);
            loesen(ansicht[0]);
            return null;
        });
        assertThat(modulService.alleModule(p.getId())).extracting(ModulZeile::name).doesNotContain("Beispielmodul Beta geändert");
    }

    @Test
    void kalenderEinfacherKlickLaedtDenAnderenEintragInsOffeneFormular() throws Exception {
        Studiengang p = profil();
        termin(p, "Beispieltermin Alpha", 9);
        termin(p, "Beispieltermin Beta", 14);
        List<KalenderTermin> termine = kalender.termineImZeitraum(p.getId(), HEUTE, HEUTE);
        KalenderTermin alpha = termine.stream().filter(t -> t.titel().equals("Beispieltermin Alpha")).findFirst().orElseThrow();
        KalenderTermin beta = termine.stream().filter(t -> t.titel().equals("Beispieltermin Beta")).findFirst().orElseThrow();
        fx(() -> {
            KalenderAnsicht ansicht = new KalenderAnsicht(kalender, jobService, modulService, klausurService, einstellungService, p, () -> { });
            szene(ansicht);
            ansicht.einzelklickFuerTest(alpha);
            assertThat(ansicht.bearbeitetFuerTest()).as("ohne Formular: der Klick wählt nur aus").isNull();

            ansicht.doppelklickFuerTest(alpha);
            assertThat(ansicht.bearbeitetFuerTest()).isEqualTo(String.valueOf(alpha.eintragId()));
            ansicht.einzelklickFuerTest(beta);
            assertThat(ansicht.bearbeitetFuerTest()).as("einfacher Klick lädt den anderen Eintrag").isEqualTo(String.valueOf(beta.eintragId()));

            TextField titel = alle(ansicht).stream().filter(n -> n instanceof TextField t && "Beispieltermin Beta".equals(t.getText()))
                    .map(n -> (TextField) n).findFirst().orElseThrow();
            titel.setText("Beispieltermin Beta geändert");
            FormularAuswahl.standardFrage = () -> FormularAuswahl.Antwort.ABBRECHEN;
            FormularAuswahl.verwerfenFrage = () -> false;
            ansicht.einzelklickFuerTest(alpha);
            assertThat(ansicht.bearbeitetFuerTest()).as("Abbrechen: der alte Eintrag bleibt").isEqualTo(String.valueOf(beta.eintragId()));

            FormularAuswahl.waechterZuruecksetzen();
            FormularAuswahl.standardFrage = () -> FormularAuswahl.Antwort.VERWERFEN;
            FormularAuswahl.verwerfenFrage = () -> true;
            ansicht.einzelklickFuerTest(alpha);
            assertThat(ansicht.bearbeitetFuerTest()).as("Verwerfen: der angeklickte Eintrag wird geladen").isEqualTo(String.valueOf(alpha.eintragId()));
            loesen(ansicht);
            return null;
        });
    }

    private Studiengang profil() {
        return studiengangService.profilAnlegen("Beispielfach Master", Abschluss.BACHELOR, 3, 180, 6, 0, 4, Semesterlage.WINTER);
    }

    private void termin(Studiengang p, String titel, int stunde) {
        kalender.eintragAnlegen(p.getId(), new KalenderEingabe(KalenderArt.SONSTIGES_TERMIN, titel, null, null, null, Set.of(HEUTE.getDayOfWeek()),
                LocalTime.of(stunde, 0), LocalTime.of(stunde + 1, 0), HEUTE, HEUTE, null, null, null, null, null, null));
    }

    /** Hängt die Seite aus ihrer Szene aus: Ein sichtbares, geändertes Formular würde sonst spätere Tests zu einer echten Rückfrage zwingen. */
    private static void loesen(Node seite) {
        if (seite.getScene() != null) {
            seite.getScene().setRoot(new javafx.scene.layout.Pane());
        }
    }

    private static ModulZeile zeile(TableView<ModulZeile> tabelle, Long id) {
        return tabelle.getItems().stream().filter(z -> z.id().equals(id)).findFirst().orElseThrow();
    }

    private static void waehle(TableView<ModulZeile> tabelle, Long id) {
        tabelle.getSelectionModel().select(zeile(tabelle, id));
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
        if (knoten instanceof javafx.scene.control.ScrollPane s && s.getContent() != null) {
            sammeln(s.getContent(), liste);
        }
    }

    private static Scene szene(Parent wurzel) {
        Scene szene = new Scene(wurzel, SeitenPruefung.BREITE, SeitenPruefung.HOEHE);
        szene.getStylesheets().add(MasterDetailUiTest.class.getResource("/studienplaner.css").toExternalForm());
        for (int i = 0; i < 3; i++) {
            wurzel.applyCss();
            wurzel.layout();
        }
        return szene;
    }
}
