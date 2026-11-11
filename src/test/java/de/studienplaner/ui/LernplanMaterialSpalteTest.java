package de.studienplaner.ui;

import de.studienplaner.model.ModulStatus;
import de.studienplaner.service.MaterialplanText;
import de.studienplaner.ui.LernplanSeiteTest.Spez;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.Labeled;
import javafx.scene.control.ScrollBar;
import javafx.scene.layout.StackPane;
import javafx.scene.text.Text;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Lern-Planer Schritt 1: Spalte "Material" mit Kurzstatus und Link "Materialplan ›" je Modul (dasselbe Formular und dieselbe Sperre wie im
 * Modul-Panel) bei 1280 x 820, Klicks mit simulierten Ereignissen. Erfundene Module.
 */
@Tag("ui")
class LernplanMaterialSpalteTest {

    /** Ein Zugriff mit festen Daten: Status und Kurzstatus je Modul, und was geöffnet wurde. */
    private static final class Zugriff implements MaterialZugriff {
        final Map<Long, ModulStatus> stati = new HashMap<>();
        final Map<Long, String> kurz = new HashMap<>();
        final List<String> geoeffnet = new ArrayList<>();
        final List<Long> versuche = new ArrayList<>();

        @Override
        public Map<Long, ModulStatus> stati() {
            return stati;
        }

        @Override
        public Map<Long, String> kurzstatus(Collection<Long> modulIds) {
            Map<Long, String> karte = new HashMap<>();
            modulIds.forEach(id -> karte.put(id, kurz.getOrDefault(id, MaterialplanText.KEIN_MATERIAL)));
            return karte;
        }

        @Override
        public void oeffnen(long modulId, String modulName) {
            geoeffnet.add(modulId + ":" + modulName);
        }

        @Override
        public void versuchPlanen(long modulId) {
            versuche.add(modulId);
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

    private static List<Hyperlink> links(Node wurzel) {
        return alle(wurzel).stream().filter(n -> n instanceof Hyperlink h && MaterialplanText.LINK.equals(h.getText()))
                .map(n -> (Hyperlink) n).toList();
    }

    private static javafx.scene.control.TableCell<?, ?> zelleVon(Node knoten) {
        Node n = knoten;
        while (n != null && !(n instanceof javafx.scene.control.TableCell)) {
            n = n.getParent();
        }
        return (javafx.scene.control.TableCell<?, ?>) n;
    }

    private static List<String> texte(Node wurzel) {
        return alle(wurzel).stream().filter(n -> n instanceof Labeled).map(n -> ((Labeled) n).getText()).filter(t -> t != null).toList();
    }

    private static Zugriff zugriff() {
        Zugriff z = new Zugriff();
        z.stati.put(1L, ModulStatus.OFFEN);
        z.stati.put(2L, ModulStatus.BESTANDEN);
        z.stati.put(3L, ModulStatus.NICHT_BESTANDEN);
        z.kurz.put(1L, "6 Folien, 5 Blätter");
        return z;
    }

    private static LernplanAssistent aufbauen(Zugriff zugriff) {
        LernplanAssistent a = new LernplanAssistent(LernplanSeiteTest.dienst(List.of(
                new Spez(1, "Beispielmodul Alpha", 6, LernplanSeiteTest.FERN, 60), new Spez(2, "Beispielmodul Beta", 6, LernplanSeiteTest.FERN, 60),
                new Spez(3, "Beispielmodul Gamma", 6, LernplanSeiteTest.FERN, 60))), 1L, () -> { }, z -> { });
        a.materialplanSetzen(zugriff);
        return a;
    }

    private static StackPane imFenster(LernplanAssistent a) {
        StackPane huelle = new StackPane(a, Sprechblase.installieren());
        Scene szene = new Scene(huelle, SeitenPruefung.BREITE, SeitenPruefung.HOEHE);
        szene.getStylesheets().add(LernplanMaterialSpalteTest.class.getResource("/studienplaner.css").toExternalForm());
        rendern(huelle);
        return huelle;
    }

    private static List<String> blasen(Node wurzel) {
        return wurzel.lookupAll(".sprechblase").stream().map(n -> ((Label) n).getText()).toList();
    }

    @Test
    void dieSpalteMaterialZeigtKurzstatusUndLinkOhneAbschneidenOhneQuerscrollerBei1280() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            // wie in der App: Kürzel statt Namen in der Spalte Modul, dazu eine graue Zeile "schon in einem anderen Plan"
            LernplanSeiteTest.kuerzel = Map.of(1L, "ALP-1", 2L, "BET-2", 3L, "GAM-3");
            LernplanSeiteTest.ausgeschlossen = List.of(new de.studienplaner.service.LernplanService.Ausschluss("DEL-4", 9L, "Mein Plan"));
            LernplanAssistent a;
            StackPane huelle;
            try {
                a = aufbauen(zugriff());
                huelle = imFenster(a);
            } finally {
                LernplanSeiteTest.kuerzel = Map.of();
                LernplanSeiteTest.ausgeschlossen = List.of();
            }

            assertThat(a.tabelleFuerTest().getColumns()).extracting(c -> Formularbausteine.spaltenTitel(c).isBlank() ? "⚠" : Formularbausteine.spaltenTitel(c))
                    .containsExactly("⚠", "Im Plan", "Modul", "LP", "Prüfungsdatum", "Termin", "Ziel-Stufe", "Material", "Status");
            assertThat(texte(huelle)).contains("6 Folien, 5 Blätter", MaterialplanText.KEIN_MATERIAL);
            assertThat(links(a)).as("ein Link je Modul").hasSize(3);

            for (Node n : alle(a.tabelleFuerTest())) {
                if (n instanceof Text t && !t.getText().isEmpty()) {
                    assertThat(t.getText()).as("nichts abgekürzt").doesNotContain("…");
                }
                if (n instanceof ScrollBar b && b.isVisible() && b.getOrientation() == javafx.geometry.Orientation.HORIZONTAL) {
                    org.junit.jupiter.api.Assertions.fail("Die Tabelle hat einen Querscroller");
                }
            }
            double breite = a.tabelleFuerTest().getColumns().stream().mapToDouble(c -> c.getWidth()).sum();
            assertThat(breite).as("alle Spalten passen in die Tabelle " + a.tabelleFuerTest().getColumns().stream().map(c -> Formularbausteine.spaltenTitel(c) + "=" + c.getWidth() + "[" + c.getMinWidth() + "/" + c.getPrefWidth() + "/" + c.getMaxWidth() + "]").toList()).isLessThanOrEqualTo(a.tabelleFuerTest().getWidth());
            assertThat(texte(huelle)).as("graue Zeile: Status und Link bleiben ganz").contains("Im Plan", "Plan öffnen");
            // Text, Link und Schalter liegen ganz in der Zelle der Spalte Material (nichts abgeschnitten, nichts ragt in die Nachbarspalte)
            for (SchalterZelle s : schalter(a.tabelleFuerTest())) {
                javafx.scene.control.TableCell<?, ?> zelle = zelleVon(s);
                javafx.geometry.Bounds zb = zelle.localToScene(zelle.getBoundsInLocal());
                javafx.geometry.Bounds sb = s.localToScene(s.getBoundsInLocal());
                assertThat(sb.getMaxX()).as("Schalter rechts in der Zelle").isLessThanOrEqualTo(zb.getMaxX());
                assertThat(sb.getMaxY()).as("Schalter unten in der Zelle").isLessThanOrEqualTo(zb.getMaxY());
                assertThat(sb.getMinY()).as("Schalter oben in der Zelle").isGreaterThanOrEqualTo(zb.getMinY());
            }
            for (Hyperlink l : links(a.tabelleFuerTest())) {
                javafx.scene.control.TableCell<?, ?> zelle = zelleVon(l);
                javafx.geometry.Bounds zb = zelle.localToScene(zelle.getBoundsInLocal());
                javafx.geometry.Bounds lb = l.localToScene(l.getBoundsInLocal());
                assertThat(lb.getMaxX()).as("Link rechts in der Zelle").isLessThanOrEqualTo(zb.getMaxX());
                assertThat(lb.getMinY()).as("Link oben in der Zelle").isGreaterThanOrEqualTo(zb.getMinY());
            }
            SeitenPruefung.pruefe("Lernplan Module mit Material", a);
        });
    }

    @Test
    void auchMitLangenModulnamenOhneKuerzelGibtEsKeinenQuerscroller() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            LernplanAssistent a = new LernplanAssistent(LernplanSeiteTest.dienst(List.of(
                    new Spez(1, "Beispielmodul Mit Sehr Langem Namen Alpha", 6, LernplanSeiteTest.FERN, 60),
                    new Spez(2, "Beispielmodul Mit Sehr Langem Namen Beta", 6, LernplanSeiteTest.FERN, 60))), 1L, () -> { }, z -> { });
            a.materialplanSetzen(zugriff());
            imFenster(a);

            for (Node n : alle(a.tabelleFuerTest())) {
                if (n instanceof ScrollBar b && b.isVisible() && b.getOrientation() == javafx.geometry.Orientation.HORIZONTAL) {
                    org.junit.jupiter.api.Assertions.fail("Die Tabelle hat einen Querscroller");
                }
            }
            double breite = a.tabelleFuerTest().getColumns().stream().mapToDouble(c -> c.getWidth()).sum();
            assertThat(breite).as("alle Spalten passen in die Tabelle " + a.tabelleFuerTest().getWidth() + " " + a.tabelleFuerTest().getColumns().stream().map(c -> c.getWidth() + "[" + c.getMinWidth() + "/" + c.getMaxWidth() + "]").toList()).isLessThanOrEqualTo(a.tabelleFuerTest().getWidth());
            assertThat(texte(a)).as("Kurzstatus und Link bleiben ganz").contains("6 Folien, 5 Blätter", MaterialplanText.LINK);
        });
    }

    @Test
    void einOffenesModulOeffnetDasFormularBestandenUndNichtBestandenZeigenEineBlaseOhneFormular() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            Zugriff zugriff = zugriff();
            LernplanAssistent a = aufbauen(zugriff);
            StackPane huelle = imFenster(a);
            List<Hyperlink> links = links(a);

            links.get(0).fire();
            assertThat(zugriff.geoeffnet).as("das Formular des Moduls Alpha").containsExactly("1:Beispielmodul Alpha");
            assertThat(Sprechblase.anzahl()).isZero();

            long still = Statusband.gezaehlt();
            links.get(1).fire();
            assertThat(zugriff.geoeffnet).as("bestanden: nichts öffnet").hasSize(1);
            assertThat(blasen(huelle)).containsExactly("Modul ist schon bestanden.");
            assertThat(Statusband.gezaehlt()).as("nichts im Statusband").isEqualTo(still);

            links.get(2).fire();
            assertThat(zugriff.geoeffnet).as("nicht bestanden: nichts öffnet").hasSize(1);
            assertThat(blasen(huelle)).containsExactly("Plane zuerst einen neuen Versuch.");
            Hyperlink versuch = alle(huelle).stream().filter(n -> n instanceof Hyperlink h && MaterialplanText.VERSUCH_PLANEN.equals(h.getText()))
                    .map(n -> (Hyperlink) n).findFirst().orElseThrow();
            // ein echter Mausdruck auf den Link schließt die Blase nicht vorab; der Klick führt zur Versuchsseite des Moduls
            javafx.event.Event.fireEvent(versuch, new javafx.scene.input.MouseEvent(javafx.scene.input.MouseEvent.MOUSE_PRESSED, 1, 1, 1, 1,
                    javafx.scene.input.MouseButton.PRIMARY, 1, false, false, false, false, true, false, false, true, false, false, null));
            assertThat(Sprechblase.anzahl()).as("die Blase steht noch").isEqualTo(1);
            versuch.fire();
            assertThat(zugriff.versuche).containsExactly(3L);
            assertThat(Sprechblase.anzahl()).as("nach dem Klick zu").isZero();
            assertThat(zugriff.geoeffnet).hasSize(1);
        });
    }

    private static List<SchalterZelle> schalter(Node wurzel) {
        return alle(wurzel).stream().filter(n -> n instanceof SchalterZelle).map(n -> (SchalterZelle) n).toList();
    }

    @Test
    void derSchalterStoffEinplanenSitztJeModulInDerSpalteMaterialUndGehoertZumEntwurf() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            LernplanAssistent a = aufbauen(zugriff());
            StackPane huelle = imFenster(a);
            List<SchalterZelle> schalter = schalter(a);

            assertThat(schalter).as("ein Schalter je Modul, kein globaler über der Tabelle").hasSize(3);
            assertThat(texte(huelle)).contains(MaterialplanText.STOFF).doesNotContain("Lernmaterial als Einheiten verwenden");
            assertThat(schalter.get(0).isSelected()).as("Modul mit Material: Standard An").isTrue();
            assertThat(schalter.get(0).istGesperrt()).isFalse();
            assertThat(schalter.get(1).isSelected()).as("ohne Material: Aus und grau").isFalse();
            assertThat(schalter.get(1).istGesperrt()).isTrue();
            assertThat(schalter.get(2).istGesperrt()).isTrue();
            assertThat(a.entwurfFuerTest().materialModul(1)).isNull();
            String vorher = a.entwurfAlsText();

            schalter.get(0).setSelected(false);

            assertThat(a.entwurfFuerTest().materialModul(1)).as("die Wahl gehört zum Plan-Entwurf").isFalse();
            assertThat(a.entwurfFuerTest().materialFuer(1)).isFalse();
            assertThat(a.entwurfAlsText()).as("sie wird mit zwischengespeichert").isNotEqualTo(vorher).contains("\"materialModule\":{\"1\":false}");
            assertThat(a.hatAenderungen()).as("gewählt heißt geändert: das Verlassen fragt").isTrue();
            // der Zustand wird beim Fortsetzen wieder gezeigt
            LernplanAssistent fortgesetzt = aufbauen(zugriff());
            StackPane huelle2 = imFenster(fortgesetzt);
            fortgesetzt.entwurfLaden(a.entwurfAlsText(), 0);
            rendern(huelle2);
            assertThat(fortgesetzt.entwurfFuerTest().materialModul(1)).isFalse();
            assertThat(schalter(fortgesetzt).get(0).isSelected()).isFalse();
            SeitenPruefung.pruefe("Lernplan Module mit Schalter je Modul", a);
        });
    }

    @Test
    void einSchalterOhneMaterialIstGrauUndZeigtBeimKlickEineBlaseOhneZuSchalten() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            LernplanAssistent a = aufbauen(zugriff());
            StackPane huelle = imFenster(a);
            SchalterZelle ohne = schalter(a).get(1);
            String vorher = a.entwurfAlsText();

            ohne.fire();

            assertThat(blasen(huelle)).containsExactly(MaterialplanText.STOFF_OHNE_MATERIAL);
            assertThat(ohne.isSelected()).isFalse();
            assertThat(a.entwurfAlsText()).as("nichts geändert").isEqualTo(vorher);
        });
    }

    @Test
    void eineGraueZeileIstGanzGrauLinkUndSchalterZeigenNurDieErklaerungDerZeile() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            // Modul 4 steht schon in einem anderen Plan (graue Zeile) und hat Material
            LernplanSeiteTest.ausgeschlossen = List.of(new de.studienplaner.service.LernplanService.Ausschluss("Beispielmodul Delta", 9L, "Mein Plan",
                    new de.studienplaner.service.LernplanService.ModulKopf(4L, "Beispielmodul Delta", 6, LernplanSeiteTest.FERN)));
            LernplanAssistent a;
            StackPane huelle;
            Zugriff zugriff = zugriff();
            zugriff.stati.put(4L, ModulStatus.OFFEN);
            zugriff.kurz.put(4L, "3 Folien");
            try {
                a = aufbauen(zugriff);
                huelle = imFenster(a);
            } finally {
                LernplanSeiteTest.ausgeschlossen = List.of();
            }
            Hyperlink link = links(a).get(3);
            SchalterZelle schalter = schalter(a).get(3);
            String erklaerung = de.studienplaner.service.LernplanText.gesperrtTipp("Mein Plan");

            assertThat(link.getStyleClass()).as("der Link ist grau").contains("text-link-gesperrt");
            assertThat(schalter.istGesperrt()).as("der Schalter ist grau").isTrue();

            link.fire();
            assertThat(blasen(huelle)).as("Link: dieselbe Erklärung wie die Zeile, nicht die des Materialplans").containsExactly(erklaerung);
            assertThat(zugriff.geoeffnet).as("der Materialplan öffnet nicht").isEmpty();

            schalter.fire();
            assertThat(blasen(huelle)).as("Schalter: dieselbe Erklärung, keine zweite Meldung").containsExactly(erklaerung);
            assertThat(Sprechblase.anzahl()).isEqualTo(1);
            assertThat(a.entwurfFuerTest().materialModul(4)).as("nichts geschaltet").isNull();
        });
    }

    @Test
    void auchEineZeileOhnePruefterminIstGrauMitDemTextDerZeile() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            LernplanAssistent a = new LernplanAssistent(LernplanSeiteTest.dienst(List.of(
                    new Spez(1, "Beispielmodul Alpha", 6, LernplanSeiteTest.FERN, 60), new Spez(2, "Beispielmodul Beta", 6, null, 60))), 1L, () -> { }, z -> { });
            Zugriff zugriff = zugriff();
            a.materialplanSetzen(zugriff);
            StackPane huelle = imFenster(a);
            // Beta hat keinen Prüfungstermin: Die Zeile ist grau, also auch Link und Schalter
            Hyperlink link = links(a).get(1);
            SchalterZelle schalter = schalter(a).get(1);

            assertThat(link.getStyleClass()).contains("text-link-gesperrt");
            link.fire();
            assertThat(blasen(huelle)).containsExactly(de.studienplaner.service.LernplanText.OHNE_TERMIN_TIPP);
            schalter.fire();
            assertThat(blasen(huelle)).containsExactly(de.studienplaner.service.LernplanText.OHNE_TERMIN_TIPP);
            assertThat(zugriff.geoeffnet).isEmpty();
        });
    }

    @Test
    void nachDemSpeichernImFormularStehtDerNeueKurzstatusSofortInDerTabelle() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            Zugriff zugriff = zugriff();
            LernplanAssistent a = aufbauen(zugriff);
            StackPane huelle = imFenster(a);
            zugriff.kurz.put(1L, "2 Folien, 8 Blätter");

            Fortschrittsmelder.melden();
            rendern(huelle);

            assertThat(texte(huelle)).contains("2 Folien, 8 Blätter").doesNotContain("6 Folien, 5 Blätter");
        });
    }
}
