package de.studienplaner.ui;

import de.studienplaner.model.ModulStatus;
import de.studienplaner.service.LernplanAnalyse;
import de.studienplaner.service.LernplanText;
import de.studienplaner.service.MaterialplanText;
import de.studienplaner.ui.LernplanSeiteTest.Spez;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Labeled;
import javafx.scene.layout.StackPane;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Nachbesserung 3, Lern-Planer: "Neu mischen" wechselt beim Darüberfahren zu "Gefällt dir nicht?" (P8a, feste Breite), "Weiter" rechnet neu, wenn sich seit der
 * letzten Rechnung etwas geändert hat, und fragt bei verschobenen Einheiten "Entwurf ersetzen?" (P5), die orange Zeile steht dann in Schritt 2 (P4). Bei
 * 1280 x 820, erfundene Module.
 */
@Tag("ui")
class WochenplanNachbesserung3Test {

    private int gefragt;
    private boolean antwort;

    @BeforeEach
    void vorbereiten() {
        gefragt = 0;
        antwort = true;
        LernplanAssistent.ersetzenFrage = () -> {
            gefragt++;
            return antwort;
        };
    }

    @AfterEach
    void aufraeumen() {
        Fortschrittsmelder.materialplanZuruecksetzenFuerTest();
        LernplanSeiteTest.warnungenModul1 = List.of();
        LernplanAssistent.ersetzenFrage = () -> Formularbausteine.bestaetigen(LernplanText.ENTWURF_ERSETZEN_TITEL, LernplanText.ENTWURF_ERSETZEN_FRAGE,
                LernplanText.ENTWURF_ERSETZEN_JA);
    }

    private static final class Zugriff implements MaterialZugriff {
        @Override
        public Map<Long, ModulStatus> stati() {
            return Map.of(1L, ModulStatus.OFFEN);
        }

        @Override
        public Map<Long, String> kurzstatus(Collection<Long> modulIds) {
            return Map.of(1L, "6 Blätter");
        }

        @Override
        public void oeffnen(long modulId, String modulName) {
        }

        @Override
        public void versuchPlanen(long modulId) {
        }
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

    private static void rendern(Node wurzel) {
        for (int i = 0; i < 3; i++) {
            wurzel.applyCss();
            ((Parent) wurzel).layout();
        }
    }

    private static List<String> texte(Node wurzel) {
        return alle(wurzel).stream().filter(n -> n instanceof Labeled).map(n -> ((Labeled) n).getText()).filter(t -> t != null && !t.isBlank()).toList();
    }

    private static Button knopf(Node wurzel, String text) {
        return alle(wurzel).stream().filter(n -> n instanceof Button b && text.equals(b.getText())).map(n -> (Button) n).findFirst().orElseThrow();
    }

    /** Ein Assistent in Schritt 1 (noch nichts gerechnet nach dem Aufbau, außer der ersten Rechnung). */
    private static LernplanAssistent inSchritt1(StackPane[] huelle) {
        LernplanAssistent a = new LernplanAssistent(LernplanSeiteTest.dienst(List.of(new Spez(1, "Beispielmodul Alpha", 6, LernplanSeiteTest.FERN, 60))),
                1L, () -> { }, z -> { });
        a.materialplanSetzen(new Zugriff());
        huelle[0] = new StackPane(a, Sprechblase.installieren());
        Scene szene = new Scene(huelle[0], SeitenPruefung.BREITE, SeitenPruefung.HOEHE);
        szene.getStylesheets().add(WochenplanNachbesserung3Test.class.getResource("/studienplaner.css").toExternalForm());
        rendern(huelle[0]);
        return a;
    }

    /** Simuliert die Maus über dem Knopf (JavaFX setzt hover sonst nur über echte Mausbewegungen einer sichtbaren Bühne). */
    private static void hover(Node knoten, boolean wert) throws ReflectiveOperationException {
        knoten.hoverProperty(); // legt die Eigenschaft an
        java.lang.reflect.Field feld = Node.class.getDeclaredField("hover");
        feld.setAccessible(true);
        ((javafx.beans.property.ReadOnlyBooleanWrapper) feld.get(knoten)).set(wert);
    }

    @Test
    void neuMischenZeigtBeimDarueberfahrenGefaelltDirNichtMitFesterBreite() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            StackPane[] huelle = new StackPane[1];
            LernplanAssistent a = inSchritt1(huelle);
            a.fussFuerTest().weiter().knopf().fire();
            rendern(huelle[0]);
            Button mischen = knopf(a, LernplanText.NEU_MISCHEN);
            double breite = mischen.getWidth();

            try {
                hover(mischen, true);
                rendern(huelle[0]);
                assertThat(mischen.getText()).as("beim Darüberfahren").isEqualTo("Gefällt dir nicht?");
                assertThat(mischen.getWidth()).as("feste Breite, nichts springt").isEqualTo(breite);
                assertThat(mischen.getBoundsInLocal().getWidth()).isLessThanOrEqualTo(mischen.getWidth());
                assertThat(SeitenPruefung.gekuerzt(a)).as("der Text passt in den Knopf").isEmpty();

                hover(mischen, false);
                rendern(huelle[0]);
                assertThat(mischen.getText()).as("Maus weg").isEqualTo(LernplanText.NEU_MISCHEN);
                assertThat(mischen.getWidth()).isEqualTo(breite);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        });
    }

    @Test
    void weiterRechnetNeuWennSichSeitDerLetztenRechnungEtwasGeaendertHatUndDieOrangeZeileSteht() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            StackPane[] huelle = new StackPane[1];
            LernplanAssistent a = inSchritt1(huelle);
            // Der Materialplan ändert sich (Fenster mit Speichern), ohne dass der Lern-Planer es gemeldet bekam: "Weiter" holt es nach.
            LernplanSeiteTest.warnungenModul1 = List.of(MaterialplanText.keinPlatz("Beispielmodul Alpha", "Blatt 3"));

            a.fussFuerTest().weiter().knopf().fire();
            rendern(huelle[0]);

            assertThat(a.schrittFuerTest()).isEqualTo(1);
            assertThat(a.materialHinweisFuerTest()).as("Wochenplan ist neu gerechnet, die orange Zeile steht").isNotNull();
            assertThat(texte(a)).contains(MaterialplanText.keinPlatzHinweis(1));
            assertThat(gefragt).as("ohne verschobene Einheiten keine Frage").isZero();
        });
    }

    @Test
    void hatDerEntwurfVerschobeneEinheitenFragtWeiterEntwurfErsetzenJaRechnetNeuNeinLaesstAllesStehen() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            StackPane[] huelle = new StackPane[1];
            LernplanAssistent a = inSchritt1(huelle);
            a.entwurfFuerTest().verschiebungSetzen(new LernplanAnalyse.Einheit(1, LocalDate.of(2027, 1, 26), 9 * 60, 90),
                    new LernplanAnalyse.Einheit(1, LocalDate.of(2027, 1, 28), 9 * 60, 90));
            LernplanSeiteTest.warnungenModul1 = List.of(MaterialplanText.keinPlatz("Beispielmodul Alpha", "Blatt 3"));
            antwort = false;

            a.fussFuerTest().weiter().knopf().fire();
            rendern(huelle[0]);
            assertThat(gefragt).as("fragt Entwurf ersetzen?").isEqualTo(1);
            assertThat(a.entwurfFuerTest().verschiebungen()).as("Nein: die verschobene Einheit bleibt").hasSize(1);
            assertThat(a.materialHinweisFuerTest()).as("Nein: der alte Plan bleibt").isNull();

            // zurück zu Schritt 1 und wieder Weiter, dieses Mal mit Ja
            knopf(a, "Zurück").fire();
            rendern(huelle[0]);
            antwort = true;
            a.fussFuerTest().weiter().knopf().fire();
            rendern(huelle[0]);
            assertThat(gefragt).isEqualTo(2);
            assertThat(a.entwurfFuerTest().verschiebungen()).as("Ja: ersetzt").isEmpty();
            assertThat(a.materialHinweisFuerTest()).as("Ja: neu gerechnet").isNotNull();
            SeitenPruefung.pruefe("Lern-Planer Schritt 2 nach Neuberechnung", a);
        });
    }
}
