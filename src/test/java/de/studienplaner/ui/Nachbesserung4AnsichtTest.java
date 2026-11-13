package de.studienplaner.ui;

import de.studienplaner.service.LernplanAnalyse;
import de.studienplaner.service.LernplanAnalyse.Einheit;
import de.studienplaner.service.LernplanAnalyse.ModulErgebnis;
import de.studienplaner.service.LernplanText;
import de.studienplaner.service.Lernstufenbewertung.Stufe;
import de.studienplaner.service.LernplanAnalyse.Zustand;
import de.studienplaner.service.MaterialPlatzierung;
import de.studienplaner.service.Navigationsziel;
import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Labeled;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.PickResult;
import javafx.scene.layout.StackPane;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Nachbesserung 4 (Oberfläche ohne Datenbank, simulierte Mausereignisse bei 1280 x 820): Q1 der Link "Klausur-Planer" im Panel, Q4 das Ziehen einer
 * Material-Einheit außerhalb ihres Fensters wird blockiert, Q6 "Neu mischen" mit echtem Drücken und Loslassen. Erfundene Daten.
 */
@Tag("ui")
class Nachbesserung4AnsichtTest {

    private static final LocalDate HEUTE = LocalDate.of(2027, 1, 25); // Montag
    private static final LocalDate MI = LocalDate.of(2027, 1, 27);
    private static final LocalDate DO = LocalDate.of(2027, 1, 28);
    private static final LocalDate FR = LocalDate.of(2027, 1, 29);
    private static final LocalDate SA = LocalDate.of(2027, 1, 30);
    private static final LocalDate SO = LocalDate.of(2027, 1, 31);
    private static final LocalDate PRUEFUNG = LocalDate.of(2027, 2, 17);

    @AfterEach
    void aufraeumen() {
        Sprechblase.schliessen();
        LernplanSeiteTest.stuecke = Map.of();
        LernplanSeiteTest.mischenAntwort = true;
        LernplanSeiteTest.MISCH_AUFRUFE.clear();
        LernplanSeiteTest.warnungenModul1 = List.of();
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

    private static List<String> texte(Node wurzel) {
        return alle(wurzel).stream().filter(n -> n instanceof Labeled).map(n -> ((Labeled) n).getText()).filter(t -> t != null && !t.isBlank()).toList();
    }

    private static void rendern(Parent wurzel) {
        Scene szene = wurzel.getScene() != null ? wurzel.getScene() : new Scene(wurzel, SeitenPruefung.BREITE, SeitenPruefung.HOEHE);
        if (szene.getStylesheets().isEmpty()) {
            szene.getStylesheets().add(Nachbesserung4AnsichtTest.class.getResource("/studienplaner.css").toExternalForm());
        }
        for (int i = 0; i < 3; i++) {
            wurzel.applyCss();
            wurzel.layout();
        }
    }

    private static void maus(Node ziel, javafx.event.EventType<MouseEvent> art, double x, double y) {
        MouseEvent e = new MouseEvent(art, x, y, x, y, MouseButton.PRIMARY, 1, false, false, false, false, art != MouseEvent.MOUSE_RELEASED, false, false, false,
                false, false, new PickResult(ziel, x, y));
        javafx.event.Event.fireEvent(ziel, e);
    }

    private static void hover(Node knoten, boolean wert) throws ReflectiveOperationException {
        knoten.hoverProperty();
        java.lang.reflect.Field feld = Node.class.getDeclaredField("hover");
        feld.setAccessible(true);
        ((javafx.beans.property.ReadOnlyBooleanWrapper) feld.get(knoten)).set(wert);
    }

    // ---------------------------------------------------------------- Q4: Ziehen im Wochenplan (echter UI-Weg)

    private static LernplanAnalyse.Ergebnis ergebnis(List<Einheit> einheiten) {
        ModulErgebnis m = new ModulErgebnis(1, "Mathematik", 6, PRUEFUNG, 3, 150 * 60L, 0, 0, einheiten.stream().mapToInt(Einheit::dauerMinuten).sum(), 0,
                Stufe.LUECKE, Zustand.LUECKE, List.of(), new TreeMap<>());
        return new LernplanAnalyse.Ergebnis(List.of(m), new LernplanAnalyse.Bericht(150 * 60L, m.planbarMin(), 0, 0, 0, List.of()), einheiten);
    }

    private static Node block(LernplanWochenplanAnsicht a, LocalDate tag) {
        return alle(a.spaltenFuerTest().get(tag)).stream().filter(n -> n instanceof KalenderZeitansicht.BlockKnoten).findFirst().orElseThrow();
    }

    private static double[] mitte(Node block) {
        Bounds b = block.localToScene(block.getBoundsInLocal());
        return new double[] {(b.getMinX() + b.getMaxX()) / 2, b.getMinY() + 4};
    }

    private static double[] ziel(LernplanWochenplanAnsicht a, LocalDate tag, int minute) {
        Node spalte = a.spaltenFuerTest().get(tag);
        Bounds b = spalte.localToScene(spalte.getLayoutBounds());
        return new double[] {(b.getMinX() + b.getMaxX()) / 2, b.getMinY() + minute / 1440.0 * b.getHeight()};
    }

    /** Zieht den Block des Tages {@code von} dorthin und lässt los; liefert, ob er noch im Zug war. */
    private static void ziehen(LernplanWochenplanAnsicht a, LocalDate von, LocalDate nach, int minute) {
        Node block = block(a, von);
        double[] start = mitte(block);
        double[] hin = ziel(a, nach, minute);
        maus(block, MouseEvent.MOUSE_PRESSED, start[0], start[1]);
        maus(block, MouseEvent.MOUSE_DRAGGED, hin[0], hin[1]);
        maus(block, MouseEvent.MOUSE_RELEASED, hin[0], hin[1]);
    }

    @Test
    void q4_einBlattWirdVorDerFreigabeUndNachDerAbgabeNichtAbgelegtAberImFensterSchon() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            Einheit einheit = new Einheit(1, FR, 14 * 60, 90);
            MaterialPlatzierung.Stueck blatt = new MaterialPlatzierung.Stueck(1, "Mathematik", "Blatt 3", true, DO, SA.plusDays(1), PRUEFUNG, LocalTime.of(10, 0));
            List<Object[]> aufrufe = new ArrayList<>();
            LernplanWochenplanAnsicht a = new LernplanWochenplanAnsicht(ergebnis(List.of(einheit)), Map.of(1L, "Mathematik"), List.of(), List.of(), HEUTE, HEUTE,
                    () -> { });
            a.verschiebenSetzen((gezeigt, datum, start) -> {
                aufrufe.add(new Object[] {datum, start});
                return List.of("Der Arbeitsabstand ist kürzer als eingestellt."); // eine weiche Regel: nur Warnung, keine Sperre
            });
            a.materialSetzen(Map.of(einheit, blatt), (gezeigt, datum, start) -> MaterialPlatzierung.fensterSperre(blatt, datum, LocalTime.of(start / 60, start % 60)));
            StackPane huelle = new StackPane(a, Sprechblase.installieren());
            rendern(huelle);

            Node knoten = block(a, FR);
            assertThat(texte(knoten)).as("die Material-Einheit trägt den kurzen Titel des Stücks (Nachbesserung 7)").contains("B3");

            // vor der Freigabe (Mittwoch): blockiert, der Block springt zurück, die Blase nennt den Grund
            ziehen(a, FR, MI, 10 * 60);
            assertThat(aufrufe).as("nichts wird verschoben").isEmpty();
            assertThat(a.zugLaeuftFuerTest()).isFalse();
            assertThat(knoten.getTranslateX()).isZero();
            assertThat(knoten.getTranslateY()).isZero();
            assertThat(Sprechblase.anzahl()).isEqualTo(1);
            assertThat(texte(huelle)).contains("Blatt 3 ist erst ab Do 28.01. um 10:00 Uhr verfügbar.");
            Sprechblase.schliessen();

            // am Freigabetag vor der Uhrzeit: ebenfalls gesperrt
            ziehen(a, FR, DO, 8 * 60);
            assertThat(aufrufe).isEmpty();
            assertThat(texte(huelle)).anySatisfy(t -> assertThat(t).startsWith("Blatt 3 ist erst ab Do 28.01."));
            Sprechblase.schliessen();

            // nach der Abgabe (Sonntag): gesperrt mit dem Satz zur Abgabe
            ziehen(a, FR, SO, 10 * 60);
            assertThat(aufrufe).isEmpty();
            assertThat(texte(huelle)).contains("Blatt 3 muss bis So 31.01. abgegeben sein.");
            Sprechblase.schliessen();

            // im Fenster (Donnerstag ab Freigabe): geht, auch wenn eine weiche Regel warnt
            ziehen(a, FR, DO, 15 * 60);
            assertThat(aufrufe).as("im Fenster wird verschoben, die weiche Regel blockiert nicht").hasSize(1);
            assertThat(aufrufe.get(0)[0]).isEqualTo(DO);
            assertThat(Sprechblase.anzahl()).isZero();
        });
    }

    @Test
    void q4_eineNormaleLerneinheitLaesstSichUeberallHinZiehen() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            Einheit einheit = new Einheit(1, FR, 14 * 60, 90);
            List<LocalDate> aufrufe = new ArrayList<>();
            LernplanWochenplanAnsicht a = new LernplanWochenplanAnsicht(ergebnis(List.of(einheit)), Map.of(1L, "Mathematik"), List.of(), List.of(), HEUTE, HEUTE,
                    () -> { });
            a.verschiebenSetzen((gezeigt, datum, start) -> {
                aufrufe.add(datum);
                return List.of();
            });
            a.materialSetzen(Map.of(), (gezeigt, datum, start) -> java.util.Optional.empty());
            StackPane huelle = new StackPane(a, Sprechblase.installieren());
            rendern(huelle);

            assertThat(texte(block(a, FR))).as("ohne Stück steht LE und der Modulname (Nachbesserung 7)").contains("LE Mathematik");
            ziehen(a, FR, MI, 10 * 60);
            assertThat(aufrufe).containsExactly(MI);
            assertThat(Sprechblase.anzahl()).isZero();
        });
    }

    // ---------------------------------------------------------------- Q6: Neu mischen mit echtem Drücken und Loslassen

    private static LernplanAssistent inSchritt2(StackPane[] huelle) {
        LernplanAssistent a = new LernplanAssistent(LernplanSeiteTest.dienst(List.of(new LernplanSeiteTest.Spez(1, "Beispielmodul Alpha", 6, LernplanSeiteTest.FERN, 60))),
                1L, () -> { }, z -> { });
        huelle[0] = new StackPane(a, Sprechblase.installieren());
        Scene szene = new Scene(huelle[0], SeitenPruefung.BREITE, SeitenPruefung.HOEHE);
        szene.getStylesheets().add(Nachbesserung4AnsichtTest.class.getResource("/studienplaner.css").toExternalForm());
        rendern(huelle[0]);
        a.fussFuerTest().weiter().knopf().fire();
        rendern(huelle[0]);
        return a;
    }

    private static Button mischenKnopf(Node wurzel) {
        return alle(wurzel).stream().filter(n -> n instanceof Button b && (LernplanText.NEU_MISCHEN.equals(b.getText()) || LernplanText.NEU_MISCHEN_HOVER.equals(b.getText())))
                .map(n -> (Button) n).findFirst().orElseThrow();
    }

    @Test
    void q6_jederKlickAufNeuMischenZaehltAuchMitDemTextBeimDarueberfahrenUndDieBlaseNenntDasErgebnis() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            StackPane[] huelle = new StackPane[1];
            LernplanAssistent a = inSchritt2(huelle);
            LernplanSeiteTest.MISCH_AUFRUFE.clear();

            for (int klick = 1; klick <= 3; klick++) {
                Button knopf = mischenKnopf(a); // nach jedem Mischen ist die Ansicht neu gebaut: der Knopf ist ein neuer Knoten
                try {
                    hover(knopf, true);
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException(e);
                }
                rendern(huelle[0]);
                double breite = knopf.getWidth();
                assertThat(knopf.getText()).as("beim Darüberfahren steht der andere Text").isEqualTo(LernplanText.NEU_MISCHEN_HOVER);
                Node eltern = knopf.getParent();
                Bounds b = knopf.localToScene(knopf.getBoundsInLocal());
                double x = (b.getMinX() + b.getMaxX()) / 2;
                double y = (b.getMinY() + b.getMaxY()) / 2;

                maus(knopf, MouseEvent.MOUSE_PRESSED, x, y);
                assertThat(knopf.getWidth()).as("Drücken ändert Breite und Platz nicht").isEqualTo(breite);
                assertThat(knopf.getParent()).as("derselbe Knoten bis zum Loslassen").isSameAs(eltern);
                maus(knopf, MouseEvent.MOUSE_RELEASED, x, y);

                assertThat(LernplanSeiteTest.MISCH_AUFRUFE).as("Klick " + klick + " ist angekommen").hasSize(klick);
            }
        });
    }

    @Test
    void q6_nachDemMischenStehtDieBlaseNeuGemischtAmKnopfUndNieImStatusband() throws Exception {
        StackPane[] huelle = new StackPane[1];
        LernplanAssistent[] a = new LernplanAssistent[1];
        ImportAnsichtTest.imFxThread(() -> {
            a[0] = inSchritt2(huelle);
            mischenKnopf(a[0]).fire();
        });
        ImportAnsichtTest.imFxThread(() -> { }); // die Blase kommt nach dem Layout (runLater)
        ImportAnsichtTest.imFxThread(() -> {
            rendern(huelle[0]);
            assertThat(Sprechblase.anzahl()).isEqualTo(1);
            assertThat(texte(huelle[0])).contains(LernplanText.NEU_GEMISCHT);
            assertThat(LernplanText.NEU_GEMISCHT).doesNotContain("…");
        });
    }

    @Test
    void q6_gibtEsKeineAndereVerteilungStehtDieBlase() throws Exception {
        StackPane[] huelle = new StackPane[1];
        ImportAnsichtTest.imFxThread(() -> {
            LernplanSeiteTest.mischenAntwort = false;
            LernplanAssistent a = inSchritt2(huelle);
            mischenKnopf(a).fire();
            rendern(huelle[0]);
            assertThat(Sprechblase.anzahl()).isEqualTo(1);
            assertThat(texte(huelle[0])).contains(LernplanText.NEU_MISCHEN_UNMOEGLICH);
        });
    }

    // ---------------------------------------------------------------- Q1: Link "Klausur-Planer" im Panel

    @Test
    void q1_derLinkKlausurPlanerImPanelOeffnetDenPlanerMitDemModul() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            List<Object[]> aufrufe = new ArrayList<>();
            LernplanAssistent a = new LernplanAssistent(LernplanSeiteTest.dienst(List.of(new LernplanSeiteTest.Spez(4, "Beispielmodul Ohne", 6, null, 0))), 1L,
                    () -> { }, z -> { });
            a.navigationMitKontextSetzen((ziel, kontext) -> aufrufe.add(new Object[] {ziel, kontext}));
            StackPane huelle = new StackPane(a);
            Scene szene = new Scene(huelle, SeitenPruefung.BREITE, SeitenPruefung.HOEHE);
            szene.getStylesheets().add(Nachbesserung4AnsichtTest.class.getResource("/studienplaner.css").toExternalForm());
            rendern(huelle);
            a.tabelleFuerTest().getSelectionModel().select(0);
            rendern(huelle);

            Hyperlink planer = alle(a.panelFuerTest()).stream().filter(n -> n instanceof Hyperlink h && "Klausur-Planer".equals(h.getText())).map(n -> (Hyperlink) n)
                    .findFirst().orElseThrow();
            planer.fire();

            assertThat(aufrufe).hasSize(1);
            assertThat(aufrufe.get(0)[0]).isEqualTo(Navigationsziel.PLANER);
            PlanerEinstieg einstieg = (PlanerEinstieg) aufrufe.get(0)[1];
            assertThat(einstieg.modulId()).as("mit diesem Modul, nicht nur mit dem Semester").isEqualTo(4L);
            assertThat(einstieg.zurueckKnopf()).isTrue();
        });
    }
}
