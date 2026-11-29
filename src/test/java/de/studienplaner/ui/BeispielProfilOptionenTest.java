package de.studienplaner.ui;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Studiengang;
import de.studienplaner.service.BeispielProfilText;
import de.studienplaner.service.EinstellungService;
import de.studienplaner.service.StudiengangService;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Labeled;
import javafx.scene.layout.StackPane;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/** Der Abschnitt „Beispielprofil“ in den Optionen (Nachbesserung 4, Q10): Knöpfe, Rückfragen, Fehler als Blase, nie das aktuelle Profil. Erfundene Daten. */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({EinstellungService.class, StudiengangService.class})
@Tag("ui")
class BeispielProfilOptionenTest {

    static {
        try {
            Platform.startup(() -> { });
            Platform.setImplicitExit(false);
        } catch (IllegalStateException schonGestartet) {
            // Toolkit läuft schon (anderer UI-Test)
        }
    }

    @Autowired
    private EinstellungService einstellungService;
    @Autowired
    private StudiengangService studiengangService;

    @AfterEach
    void aufraeumen() {
        OptionenAnsicht.frage = Formularbausteine::bestaetigen;
        Sprechblase.schliessen();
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

    private static List<String> texte(Node wurzel) {
        List<Node> alle = new ArrayList<>();
        sammeln(wurzel, alle);
        return alle.stream().filter(n -> n instanceof Labeled).map(n -> ((Labeled) n).getText()).filter(t -> t != null && !t.isBlank()).toList();
    }

    private static void sammeln(Node knoten, List<Node> liste) {
        liste.add(knoten);
        if (knoten instanceof Parent p) {
            p.getChildrenUnmodifiable().forEach(k -> sammeln(k, liste));
        }
    }

    /** Eine Aktion mit Zählern; {@code vorhanden} und {@code fehler} stellt der Test ein. */
    private static final class Aktion implements OptionenAnsicht.BeispielAktion {
        Optional<Long> vorhanden = Optional.empty();
        Optional<String> fehler = Optional.empty();
        int angelegt;
        int geloescht;

        @Override
        public Optional<Long> vorhanden() {
            return vorhanden;
        }

        @Override
        public Optional<String> anlegen() {
            angelegt++;
            return fehler;
        }

        @Override
        public Optional<String> loeschen() {
            geloescht++;
            return fehler;
        }

        final List<Long> geoeffnet = new ArrayList<>();

        @Override
        public void oeffnen(Long profilId) {
            geoeffnet.add(profilId);
        }
    }

    /** Runde 15: mit Beispielprofil steht „zurücksetzen“ statt „anlegen“; es geht auch im Beispielprofil selbst und öffnet danach das neue. */
    @Test
    void zuruecksetzenFragtLegtNeuAnUndOeffnetImBeispielprofilDasNeue() throws Exception {
        Long id = profil();
        fx(() -> {
            Aktion aktion = new Aktion();
            aktion.vorhanden = Optional.of(id); // das gerade benutzte Profil ist das Beispielprofil
            StackPane[] huelle = new StackPane[1];
            OptionenAnsicht ansicht = seite(aktion, id, huelle);
            assertThat(ansicht.beispielZuruecksetzenFuerTest().isVisible()).isTrue();
            assertThat(ansicht.beispielAnlegenFuerTest().isVisible()).isFalse();
            assertThat(SeitenPruefung.pruefe("Optionen mit Zurücksetzen", huelle[0]).gekuerzt()).isEmpty();
            List<String> fragen = new ArrayList<>();
            boolean[] antwort = {false};
            OptionenAnsicht.frage = (titel, text, ja) -> {
                fragen.add(titel + "|" + ja);
                return antwort[0];
            };

            ansicht.beispielZuruecksetzenFuerTest().fire();
            assertThat(fragen).containsExactly("Beispielprofil zurücksetzen?|Zurücksetzen");
            assertThat(aktion.angelegt).as("Nein: nichts passiert").isZero();

            antwort[0] = true;
            ansicht.beispielZuruecksetzenFuerTest().fire();
            assertThat(aktion.angelegt).isEqualTo(1);
            assertThat(aktion.geoeffnet).as("das neue Beispielprofil öffnen").containsExactly(id);

            aktion.vorhanden = Optional.of(id + 1000); // ein anderes Profil ist das Beispielprofil: nichts öffnen
            ansicht.beispielZuruecksetzenFuerTest().fire();
            assertThat(aktion.angelegt).isEqualTo(2);
            assertThat(aktion.geoeffnet).hasSize(1);
            return null;
        });
    }

    private OptionenAnsicht seite(Aktion aktion, Long profilId, StackPane[] huelle) {
        OptionenAnsicht ansicht = new OptionenAnsicht(einstellungService, profilId);
        ansicht.beispielSetzen(aktion);
        huelle[0] = new StackPane(ansicht, Sprechblase.installieren());
        Scene szene = new Scene(huelle[0], SeitenPruefung.BREITE, SeitenPruefung.HOEHE);
        szene.getStylesheets().add(BeispielProfilOptionenTest.class.getResource("/studienplaner.css").toExternalForm());
        for (int i = 0; i < 3; i++) {
            huelle[0].applyCss();
            huelle[0].layout();
        }
        return ansicht;
    }

    private Long profil() {
        Studiengang p = studiengangService.profilAnlegen("Beispielfach Tau", Abschluss.BACHELOR, 3, 180, 6, 0, 4, Semesterlage.WINTER);
        return p.getId();
    }

    @Test
    void derAbschnittZeigtBeideKnoepfeOhneAbgeschnittenenText() throws Exception {
        Long id = profil();
        fx(() -> {
            StackPane[] huelle = new StackPane[1];
            OptionenAnsicht ansicht = seite(new Aktion(), id, huelle);
            assertThat(texte(ansicht)).contains(BeispielProfilText.ANLEGEN, BeispielProfilText.LOESCHEN);
            assertThat(ansicht.beispielAnlegenFuerTest().getText()).isEqualTo("Beispielprofil anlegen");
            assertThat(ansicht.beispielLoeschenFuerTest().getText()).isEqualTo("Beispielprofil löschen");
            assertThat(SeitenPruefung.pruefe("Optionen mit Beispielprofil", new OptionenAnsicht(einstellungService, id)).gekuerzt()).isEmpty();
            return null;
        });
    }

    @Test
    void anlegenFragtErstUndLegtNurNachJaAn() throws Exception {
        Long id = profil();
        fx(() -> {
            Aktion aktion = new Aktion();
            StackPane[] huelle = new StackPane[1];
            OptionenAnsicht ansicht = seite(aktion, id, huelle);
            List<String> fragen = new ArrayList<>();
            boolean[] antwort = {false};
            OptionenAnsicht.frage = (titel, text, ja) -> {
                fragen.add(titel);
                return antwort[0];
            };

            ansicht.beispielAnlegenFuerTest().fire();
            assertThat(fragen).containsExactly(BeispielProfilText.ANLEGEN_TITEL);
            assertThat(aktion.angelegt).as("Nein: nichts passiert").isZero();

            antwort[0] = true;
            ansicht.beispielAnlegenFuerTest().fire();
            assertThat(aktion.angelegt).isEqualTo(1);
            return null;
        });
    }

    @Test
    void istDasBeispielprofilSchonDaFragtDieAppBeispielprofilErsetzen() throws Exception {
        Long id = profil();
        fx(() -> {
            Aktion aktion = new Aktion();
            aktion.vorhanden = Optional.of(id + 1000);
            StackPane[] huelle = new StackPane[1];
            OptionenAnsicht ansicht = seite(aktion, id, huelle);
            List<String> fragen = new ArrayList<>();
            OptionenAnsicht.frage = (titel, text, ja) -> {
                fragen.add(titel + "|" + ja);
                return true;
            };

            ansicht.beispielAnlegenFuerTest().fire();

            assertThat(fragen).containsExactly("Beispielprofil ersetzen?|Ersetzen");
            assertThat(aktion.angelegt).isEqualTo(1);
            return null;
        });
    }

    @Test
    void loeschenFragtNurWennEinsDaIstUndNieDasAktuelleProfil() throws Exception {
        Long id = profil();
        fx(() -> {
            Aktion aktion = new Aktion();
            StackPane[] huelle = new StackPane[1];
            OptionenAnsicht ansicht = seite(aktion, id, huelle);
            List<String> fragen = new ArrayList<>();
            OptionenAnsicht.frage = (titel, text, ja) -> {
                fragen.add(titel);
                return true;
            };

            ansicht.beispielLoeschenFuerTest().fire(); // keins da: Blase, keine Frage
            assertThat(fragen).isEmpty();
            assertThat(Sprechblase.anzahl()).isEqualTo(1);
            assertThat(texte(huelle[0])).contains(BeispielProfilText.KEIN_BEISPIEL);
            Sprechblase.schliessen();

            aktion.vorhanden = Optional.of(id); // das Beispielprofil ist das gerade benutzte Profil: nie löschen
            ansicht.beispielLoeschenFuerTest().fire();
            assertThat(fragen).isEmpty();
            assertThat(aktion.geloescht).isZero();
            assertThat(texte(huelle[0])).contains(BeispielProfilText.ZUERST_WECHSELN);
            Sprechblase.schliessen();

            aktion.vorhanden = Optional.of(id + 1000); // ein anderes Profil ist das Beispielprofil: fragen, dann löschen
            ansicht.beispielLoeschenFuerTest().fire();
            assertThat(fragen).containsExactly(BeispielProfilText.LOESCHEN_TITEL);
            assertThat(aktion.geloescht).isEqualTo(1);
            return null;
        });
    }

    @Test
    void scheitertDieSicherungStehtDerFehlerAlsBlaseAmKnopf() throws Exception {
        Long id = profil();
        fx(() -> {
            Aktion aktion = new Aktion();
            aktion.fehler = Optional.of(BeispielProfilText.SICHERUNG_FEHLT);
            StackPane[] huelle = new StackPane[1];
            OptionenAnsicht ansicht = seite(aktion, id, huelle);
            OptionenAnsicht.frage = (titel, text, ja) -> true;

            ansicht.beispielAnlegenFuerTest().fire();

            assertThat(Sprechblase.anzahl()).isEqualTo(1);
            assertThat(texte(huelle[0])).contains(BeispielProfilText.SICHERUNG_FEHLT);
            return null;
        });
    }
}
