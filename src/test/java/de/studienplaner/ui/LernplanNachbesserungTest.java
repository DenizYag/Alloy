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
import javafx.scene.control.Label;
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
 * Lern-Planer Schritt 2 (Nachbesserung 2): "Neu mischen" neben "Neu berechnen", die orange Hinweiszeile bei Material ohne Platz, die Warnung nach dem Ziehen,
 * Neuberechnung nach einer Änderung des Materialplans mit der Frage "Entwurf ersetzen?". Bei 1280 x 820, Klicks mit simulierten Ereignissen, erfundene Module.
 */
@Tag("ui")
class LernplanNachbesserungTest {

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
        LernplanAssistent.mischStartwert = () -> 42L;
        LernplanSeiteTest.mischenAntwort = true;
        LernplanSeiteTest.MISCH_AUFRUFE.clear();
    }

    @AfterEach
    void aufraeumen() {
        Fortschrittsmelder.materialplanZuruecksetzenFuerTest(); // offene Seiten dieser Tests dürfen später keine echte Rückfrage öffnen
        LernplanSeiteTest.warnungenModul1 = List.of();
        LernplanSeiteTest.mischenAntwort = true;
        LernplanAssistent.mischStartwert = () -> new java.util.Random().nextLong();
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

    private static List<String> blasen(Node wurzel) {
        return wurzel.lookupAll(".sprechblase").stream().map(n -> ((Label) n).getText()).toList();
    }

    private static Button knopf(Node wurzel, String text) {
        return alle(wurzel).stream().filter(n -> n instanceof Button b && text.equals(b.getText())).map(n -> (Button) n).findFirst().orElseThrow();
    }

    private static LernplanAssistent inSchritt2(StackPane[] huelle) {
        LernplanAssistent a = new LernplanAssistent(LernplanSeiteTest.dienst(List.of(new Spez(1, "Beispielmodul Alpha", 6, LernplanSeiteTest.FERN, 60))),
                1L, () -> { }, z -> { });
        a.materialplanSetzen(new Zugriff());
        huelle[0] = new StackPane(a, Sprechblase.installieren());
        Scene szene = new Scene(huelle[0], SeitenPruefung.BREITE, SeitenPruefung.HOEHE);
        szene.getStylesheets().add(LernplanNachbesserungTest.class.getResource("/studienplaner.css").toExternalForm());
        rendern(huelle[0]);
        a.fussFuerTest().weiter().knopf().fire();
        rendern(huelle[0]);
        assertThat(a.schrittFuerTest()).isEqualTo(1);
        return a;
    }

    private static LernplanAnalyse.Einheit einheit(int tage) {
        return new LernplanAnalyse.Einheit(1, LocalDate.of(2027, 1, 25).plusDays(tage), 9 * 60, 90);
    }

    @Test
    void neuMischenStehtRechtsNebenNeuBerechnenMitFesterBreiteUndTooltip() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            StackPane[] huelle = new StackPane[1];
            LernplanAssistent a = inSchritt2(huelle);
            Button berechnen = knopf(a, LernplanText.NEU_BERECHNEN);
            Button mischen = knopf(a, LernplanText.NEU_MISCHEN);

            assertThat(mischen.getParent()).as("beide in einer Zeile").isSameAs(berechnen.getParent());
            assertThat(mischen.localToScene(mischen.getBoundsInLocal()).getMinX()).as("rechts neben Neu berechnen")
                    .isGreaterThan(berechnen.localToScene(berechnen.getBoundsInLocal()).getMaxX());
            assertThat(mischen.getMinWidth()).as("feste Breite").isEqualTo(mischen.getMaxWidth()).isEqualTo(mischen.getPrefWidth());
            assertThat(berechnen.getMinWidth()).isEqualTo(berechnen.getMaxWidth());
            assertThat(mischen.getTooltip().getText()).isEqualTo("Gefällt dir nicht?");
            assertThat(texte(a)).doesNotContain("…");
            double vorher = mischen.getWidth();
            mischen.setText("Neu mischen und noch etwas mehr");
            rendern(huelle[0]);
            assertThat(mischen.getWidth()).as("nichts springt").isEqualTo(vorher);
            mischen.setText(LernplanText.NEU_MISCHEN);
            SeitenPruefung.pruefe("Lernplan Wochenplan mit Neu mischen", a);
        });
    }

    @Test
    void einKlickAufNeuMischenSetztDenStartwertUndNeuBerechnenBringtDieStandardVerteilungZurueck() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            StackPane[] huelle = new StackPane[1];
            LernplanAssistent a = inSchritt2(huelle);

            knopf(a, LernplanText.NEU_MISCHEN).fire();

            assertThat(LernplanSeiteTest.MISCH_AUFRUFE).containsExactly(42L);
            assertThat(a.entwurfFuerTest().mischStart()).as("der Startwert wird gespeichert").isEqualTo(42L);
            assertThat(a.entwurfAlsText()).contains("\"mischStart\":42");
            assertThat(gefragt).as("ohne verschobene Einheiten keine Frage").isZero();
            assertThat(blasen(huelle[0])).isEmpty();

            knopf(a, LernplanText.NEU_BERECHNEN).fire();
            assertThat(a.entwurfFuerTest().mischStart()).as("Standard-Verteilung").isNull();
        });
    }

    @Test
    void istKeineAndereVerteilungMoeglichSteheDerHinweisAlsBlaseAmKnopfNieImStatusband() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            StackPane[] huelle = new StackPane[1];
            LernplanAssistent a = inSchritt2(huelle);
            LernplanSeiteTest.mischenAntwort = false;
            long still = Statusband.gezaehlt();

            knopf(a, LernplanText.NEU_MISCHEN).fire();

            assertThat(blasen(huelle[0])).containsExactly("Keine andere Verteilung möglich.");
            assertThat(a.entwurfFuerTest().mischStart()).isNull();
            assertThat(Statusband.gezaehlt()).isEqualTo(still);
        });
    }

    @Test
    void hatDerEntwurfVerschobeneEinheitenFragtNeuMischenEntwurfErsetzenNeinLaesstAllesWieEsIst() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            StackPane[] huelle = new StackPane[1];
            LernplanAssistent a = inSchritt2(huelle);
            a.entwurfFuerTest().verschiebungSetzen(einheit(1), einheit(3));

            antwort = false;
            knopf(a, LernplanText.NEU_MISCHEN).fire();
            assertThat(gefragt).as("fragt immer").isEqualTo(1);
            assertThat(a.entwurfFuerTest().verschiebungen()).as("Nein: nichts ersetzt").hasSize(1);
            assertThat(a.entwurfFuerTest().mischStart()).isNull();

            antwort = true;
            knopf(a, LernplanText.NEU_MISCHEN).fire();
            assertThat(gefragt).isEqualTo(2);
            assertThat(a.entwurfFuerTest().verschiebungen()).as("Ja: ersetzt").isEmpty();
            assertThat(a.entwurfFuerTest().mischStart()).isEqualTo(42L);
        });
    }

    @Test
    void materialOhnePlatzZeigtInSchritt2EineOrangeHinweiszeileMitZahlUndRat() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            LernplanSeiteTest.warnungenModul1 = List.of(MaterialplanText.keinPlatz("Beispielmodul Alpha", "Blatt 3"),
                    MaterialplanText.keinPlatz("Beispielmodul Alpha", "Blatt 4"), "Eine andere Warnung");
            StackPane[] huelle = new StackPane[1];
            LernplanAssistent a = inSchritt2(huelle);

            assertThat(a.materialHinweisFuerTest()).isNotNull();
            assertThat(a.materialHinweisFuerTest().getText()).isEqualTo("Für 2 Stücke Lernmaterial ist vor der Frist kein Platz frei. Verlängere die Frist oder ändere die lernfreie Zeit.");
            assertThat(texte(a)).contains(a.materialHinweisFuerTest().getText());
            SeitenPruefung.pruefe("Lernplan Wochenplan mit Hinweiszeile", a);
        });
    }

    @Test
    void ohneMaterialOhnePlatzGibtEsKeineHinweiszeile() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            StackPane[] huelle = new StackPane[1];
            LernplanAssistent a = inSchritt2(huelle);

            assertThat(a.materialHinweisFuerTest()).isNull();
        });
    }

    @Test
    void eineAenderungDesMaterialplansRechnetDenEntwurfNeuOhneVerschiebungenOhneFrage() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            StackPane[] huelle = new StackPane[1];
            LernplanAssistent a = inSchritt2(huelle);
            assertThat(a.materialHinweisFuerTest()).isNull();
            LernplanSeiteTest.warnungenModul1 = List.of(MaterialplanText.keinPlatz("Beispielmodul Alpha", "Blatt 3"));

            Fortschrittsmelder.materialplanMelden(); // der Materialplan wurde gespeichert, auch die Frist

            assertThat(gefragt).as("keine verschobenen Einheiten: keine Frage").isZero();
            assertThat(a.schrittFuerTest()).as("der Nutzer bleibt in Schritt 2").isEqualTo(1);
            assertThat(a.materialHinweisFuerTest()).as("der Wochenplan hat sich neu gerechnet").isNotNull();
            assertThat(a.materialHinweisFuerTest().getText()).startsWith("Für 1 Stück Lernmaterial");
        });
    }

    @Test
    void eineAenderungDesMaterialplansFragtBeiVerschobenenEinheitenEntwurfErsetzen() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            StackPane[] huelle = new StackPane[1];
            LernplanAssistent a = inSchritt2(huelle);
            a.entwurfFuerTest().verschiebungSetzen(einheit(1), einheit(3));
            LernplanSeiteTest.warnungenModul1 = List.of(MaterialplanText.keinPlatz("Beispielmodul Alpha", "Blatt 3"));

            antwort = false;
            Fortschrittsmelder.materialplanMelden();
            assertThat(gefragt).isEqualTo(1);
            assertThat(a.entwurfFuerTest().verschiebungen()).as("Nein: Entwurf bleibt").hasSize(1);
            assertThat(a.materialHinweisFuerTest()).as("nichts neu gerechnet").isNull();

            antwort = true;
            Fortschrittsmelder.materialplanMelden();
            assertThat(gefragt).isEqualTo(2);
            assertThat(a.entwurfFuerTest().verschiebungen()).as("Ja: ersetzt").isEmpty();
            assertThat(a.materialHinweisFuerTest()).as("neu gerechnet, Hinweis steht").isNotNull();
        });
    }

    @Test
    void zieheIchEineMaterialEinheitVorDieFreigabeStehtDieOrangeWarnungAlsZeileUndImStatusbandUndBlockiertNichts() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            StackPane[] huelle = new StackPane[1];
            LernplanAssistent a = inSchritt2(huelle);
            LernplanSeiteTest.verschiebenVerstoesse = List.of("„Blatt 3“ erscheint erst am 30.11.2026.");
            try {
                long still = Statusband.gezaehlt();

                a.wochenplanFuerTest().verschiebeFuerTest(einheit(1), LocalDate.of(2027, 1, 22), 9 * 60);

                assertThat(a.entwurfFuerTest().verschiebungen()).as("die Einheit liegt trotzdem dort: nichts blockiert").hasSize(1);
                assertThat(a.ziehHinweisFuerTest()).as("orange Zeile über dem Wochenplan").isNotNull();
                assertThat(a.ziehHinweisFuerTest().getText()).isEqualTo("Einheit verschoben, aber: „Blatt 3“ erscheint erst am 30.11.2026.");
                assertThat(Statusband.gezaehlt()).as("zusätzlich im Statusband").isGreaterThan(still);

                LernplanSeiteTest.verschiebenVerstoesse = List.of();
                a.wochenplanFuerTest().verschiebeFuerTest(einheit(3), LocalDate.of(2027, 1, 28), 9 * 60);
                assertThat(a.ziehHinweisFuerTest()).as("ein regelkonformes Ziehen nimmt die Zeile weg").isNull();
            } finally {
                LernplanSeiteTest.verschiebenVerstoesse = List.of();
            }
        });
    }

    @Test
    void dieFrageEntwurfErsetzenIstZentralUndOhneAuslassungspunkte() {
        assertThat(LernplanText.ENTWURF_ERSETZEN_TITEL).isEqualTo("Entwurf ersetzen?");
        assertThat(LernplanText.NEU_MISCHEN).isEqualTo("Neu mischen");
        assertThat(LernplanText.NEU_MISCHEN_TIPP).isEqualTo("Gefällt dir nicht?");
        assertThat(LernplanText.NEU_MISCHEN_UNMOEGLICH).isEqualTo("Keine andere Verteilung möglich.");
        assertThat(LernplanText.ENTWURF_ERSETZEN_FRAGE).doesNotContain("…");
        // Lauf Wiederkehr (D): höchstens zwei kurze Sätze
        assertThat(de.studienplaner.service.LernHeuteText.NACHHOLEN_ERKLAERUNG).isEqualTo("Überfällige Einheiten bekommen neue Termine. Es wird nichts gelöscht.")
                .doesNotContain("…");
    }
}
