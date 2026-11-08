package de.studienplaner.ui;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Studiengang;
import de.studienplaner.service.FehlerText;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.StatistikService;
import de.studienplaner.service.StudiengangService;
import javafx.application.Platform;
import javafx.event.Event;
import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.StackPane;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Fehlerkonzept im Profilformular (Pilot): Fehlt etwas, haben die Felder sofort den roten Rand, der Speichern-Knopf ist grau und bleibt
 * klickbar, es steht noch keine Blase da. Der Klick zeigt an jedem fehlerhaften Feld eine Blase (in der Reihenfolge des Formulars), der
 * Fokus geht ins erste; Korrektur, Klick woanders und Escape nehmen sie weg; beim Automatisch-Speichern erscheinen sie auch. Fenster
 * 1280 x 820, erfundene Daten, Speicher-Datenbank.
 */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({StudiengangService.class, StatistikService.class, ModulService.class, de.studienplaner.service.KlausurService.class,
        de.studienplaner.service.FehlversuchService.class})
@Tag("ui")
class ProfilFehlerkonzeptTest {

    static {
        try {
            Platform.startup(() -> { });
            Platform.setImplicitExit(false);
        } catch (IllegalStateException schonGestartet) {
            // Toolkit läuft schon (anderer UI-Test)
        }
    }

    @Autowired
    private StudiengangService service;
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

    private record Fenster(ProfilFormular formular, Scene szene, StackPane wurzel) {
        @SuppressWarnings("unchecked")
        <T extends Node> T feld(String id) {
            Node knoten = formular.lookup("#" + id);
            assertThat(knoten).as("Feld " + id).isNotNull();
            return (T) knoten;
        }

        Button speichern() {
            return formular.lookupAll(".button").stream().filter(n -> n instanceof Button b && "Speichern".equals(b.getText()))
                    .map(n -> (Button) n).findFirst().orElseThrow();
        }

        List<String> blasen() {
            return wurzel.lookupAll(".sprechblase").stream().map(n -> ((Label) n).getText()).toList();
        }
    }

    private Fenster neuesFenster() {
        ProfilFormular formular = new ProfilFormular(service, statistikService, p -> { }, () -> { }, p -> true, () -> { }, true);
        StackPane wurzel = new StackPane(formular, Sprechblase.installieren());
        wurzel.getStylesheets().add(Sprechblase.class.getResource("/studienplaner.css").toExternalForm());
        Scene szene = new Scene(wurzel, 1280, 820);
        formular.neu();
        wurzel.applyCss();
        wurzel.layout();
        return new Fenster(formular, szene, wurzel);
    }

    @Test
    void fehltEtwasIstDasNeueFormularNeutralUndDerKnopfGrauAberKlickbarOhneBlase() throws Exception {
        fx(() -> {
            Fenster f = neuesFenster();
            for (String id : List.of("nutzer-name", "studiengang-name", "abschluss")) {
                assertThat(FehlerZelle.hat(f.feld(id))).as("unberührt: kein roter Rand " + id).isFalse();
            }
            assertThat(FehlerZelle.hat(f.feld("regelstudienzeit"))).as("vorbelegt: kein Fehler").isFalse();
            assertThat(f.speichern().getStyleClass()).contains("knopf-unvollstaendig").doesNotContain("hauptknopf");
            assertThat(f.speichern().isDisabled()).as("klickbar").isFalse();
            assertThat(f.blasen()).as("vor dem Klick keine Blase").isEmpty();
            return null;
        });
    }

    @Test
    void derKlickZeigtAnJedemFehlerhaftenFeldEineBlaseInDerReihenfolgeDesFormularsUndDerFokusGehtInsErste() throws Exception {
        fx(() -> {
            Fenster f = neuesFenster();
            f.speichern().fire();
            assertThat(f.blasen()).containsExactly(FehlerText.PROFIL_NAME, FehlerText.PROFIL_STUDIENGANG, FehlerText.PROFIL_ABSCHLUSS);
            assertThat(f.szene().getFocusOwner()).as("Fokus ins erste fehlerhafte Feld").isSameAs(f.feld("nutzer-name"));
            for (Node blase : f.wurzel().lookupAll(".sprechblase")) {
                Bounds b = blase.localToScene(blase.getBoundsInLocal());
                assertThat(b.getMinX()).isGreaterThanOrEqualTo(0);
                assertThat(b.getMinY()).isGreaterThanOrEqualTo(0);
                assertThat(b.getMaxX()).isLessThanOrEqualTo(1280);
                assertThat(b.getMaxY()).isLessThanOrEqualTo(820);
            }
            return null;
        });
    }

    @Test
    void beiDerKorrekturVerschwindetDieBlaseUndAmEndeWirdDerKnopfZurHauptaktion() throws Exception {
        fx(() -> {
            Fenster f = neuesFenster();
            f.speichern().fire();
            ((TextField) f.feld("nutzer-name")).setText("Beispielname");
            assertThat(f.blasen()).containsExactly(FehlerText.PROFIL_STUDIENGANG, FehlerText.PROFIL_ABSCHLUSS);
            assertThat(FehlerZelle.hat(f.feld("nutzer-name"))).isFalse();
            ((TextField) f.feld("studiengang-name")).setText("Beispiel");
            ((ComboBox<Abschluss>) f.feld("abschluss")).setValue(Abschluss.BACHELOR);
            assertThat(f.blasen()).isEmpty();
            assertThat(Sprechblase.anzahl()).isZero();
            assertThat(f.speichern().getStyleClass()).contains("hauptknopf").doesNotContain("knopf-unvollstaendig");
            return null;
        });
    }

    @Test
    void einKlickWoandersSchliesstDieBlasenDerRoteRandBleibt() throws Exception {
        fx(() -> {
            Fenster f = neuesFenster();
            f.speichern().fire();
            Event.fireEvent(f.feld("studiengang-name"), new MouseEvent(MouseEvent.MOUSE_PRESSED, 0, 0, 0, 0, MouseButton.PRIMARY, 1, false,
                    false, false, false, true, false, false, true, false, false, null));
            assertThat(f.blasen()).isEmpty();
            assertThat(FehlerZelle.hat(f.feld("nutzer-name"))).isTrue();
            return null;
        });
    }

    /** Seitenwechsel bei ungültigem, geändertem Formular (Option an): keine Blase, keine Meldung; "Zurück" lässt alles stehen, nichts geht verloren. */
    @Test
    void beimSeitenwechselMitOptionAnGibtEsKeineBlasenUndNichtsGehtVerloren() throws Exception {
        Studiengang p = service.profilAnlegen("Blase auto", Abschluss.BACHELOR, 3, 180, 6, 0, 4, Semesterlage.WINTER, "Beispielname");
        AutoSpeichern.an = () -> true;
        int[] gefragt = new int[1];
        FormularAuswahl.verwerfenFrage = () -> {
            gefragt[0]++;
            return false; // Zurück
        };
        long vorher = fx(() -> Statusband.gezaehlt());
        try {
            fx(() -> {
                Fenster f = neuesFenster();
                f.formular().bearbeiten(service.alleProfile().stream().filter(s -> s.getId().equals(p.getId())).findFirst().orElseThrow());
                ((TextField) f.feld("studiengang-name")).setText("");
                assertThat(f.formular().verlassenErlaubt()).as("Zurück: man bleibt").isFalse();
                assertThat(gefragt[0]).as("Frage 'Änderungen verwerfen?'").isEqualTo(1);
                assertThat(f.blasen()).as("beim Wechsel keine Blase").isEmpty();
                assertThat(f.formular().hatAenderungen()).isTrue();
                return null;
            });
        } finally {
            FormularAuswahl.verwerfenFrage = AenderungenDialog::verwerfenFragen;
        }
        assertThat(fx(() -> Statusband.gezaehlt())).as("keine rote Meldung zusätzlich").isEqualTo(vorher);
        assertThat(service.alleProfile().stream().filter(s -> s.getId().equals(p.getId())).findFirst().orElseThrow().getName())
                .isEqualTo("Blase auto");
    }

    @Test
    void sindAlleAngabenDaSpeichertDerKlickOhneBlase() throws Exception {
        fx(() -> {
            Fenster f = neuesFenster();
            ((TextField) f.feld("nutzer-name")).setText("Beispielname");
            ((TextField) f.feld("studiengang-name")).setText("Blase Gueltig");
            ((ComboBox<Abschluss>) f.feld("abschluss")).setValue(Abschluss.BACHELOR);
            f.speichern().fire();
            assertThat(f.blasen()).isEmpty();
            return null;
        });
        assertThat(service.alleProfile()).extracting(Studiengang::getName).contains("Blase Gueltig");
    }
}
