package de.studienplaner.ui;

import de.studienplaner.model.ModulStatus;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Wertung;
import de.studienplaner.service.LernplanAnalyse;
import de.studienplaner.service.LernplanAnalyse.Einheit;
import de.studienplaner.service.LernplanAnalyse.ModulErgebnis;
import de.studienplaner.service.LernplanAnalyse.Zustand;
import de.studienplaner.service.Lernstufenbewertung.Stufe;
import de.studienplaner.service.MaterialPlatzierung;
import de.studienplaner.service.ModulAnzeige;
import de.studienplaner.service.MaterialplanText;
import de.studienplaner.service.ModulZeile;
import de.studienplaner.service.Warnstufe;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Labeled;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.StackPane;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Nachbesserung 5 (Oberfläche ohne Datenbank, 1280 x 820, simulierte Ereignisse): N1 der Abschnitt "Material" im Panel des Wochenplans, N4 leere Tabellenzellen setzen alles
 * zurück, N5 die Spalte "Material" im Lern-Planer Schritt 1 mit vielen Arten und langen Namen. Erfundene Daten.
 */
@Tag("ui")
class Nachbesserung5AnsichtTest {

    private static final LocalDate HEUTE = LocalDate.of(2026, 11, 9); // Montag
    private static final LocalDate PRUEFUNG = LocalDate.of(2027, 2, 24);

    @AfterEach
    void aufraeumen() {
        LernplanSeiteTest.ohnePlatzStuecke = List.of();
        LernplanSeiteTest.stuecke = Map.of();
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
            szene.getStylesheets().add(Nachbesserung5AnsichtTest.class.getResource("/studienplaner.css").toExternalForm());
        }
        for (int i = 0; i < 3; i++) {
            wurzel.applyCss();
            wurzel.layout();
        }
    }

    // ---------------------------------------------------------------- N1: Abschnitt "Material"

    private static LernplanAnalyse.Ergebnis ergebnis(List<Einheit> einheiten) {
        ModulErgebnis m = new ModulErgebnis(1, "Beispielmodul Alpha", 6, PRUEFUNG, 15, 150 * 60L, 0, 0, einheiten.stream().mapToInt(Einheit::dauerMinuten).sum(), 0,
                Stufe.LUECKE, Zustand.LUECKE, List.of(), new TreeMap<>());
        return new LernplanAnalyse.Ergebnis(List.of(m), new LernplanAnalyse.Bericht(150 * 60L, m.planbarMin(), 0, 0, 0, List.of()), einheiten);
    }

    private static MaterialPlatzierung.Stueck blatt(int nr, LocalDate freigabe) {
        return new MaterialPlatzierung.Stueck(1, "Beispielmodul Alpha", "Blatt " + nr, true, freigabe, freigabe.plusDays(1), PRUEFUNG, LocalTime.of(10, 0), LocalTime.of(10, 0));
    }

    private static LernplanWochenplanAnsicht ansicht(Map<Einheit, MaterialPlatzierung.Stueck> stuecke, List<MaterialPlatzierung.Stueck> ohnePlatz, StackPane[] huelle) {
        LernplanWochenplanAnsicht a = new LernplanWochenplanAnsicht(ergebnis(new ArrayList<>(stuecke.keySet())), Map.of(1L, "Beispielmodul Alpha"), List.of(), List.of(), HEUTE, HEUTE,
                () -> { });
        a.materialSetzen(stuecke, (gezeigt, datum, start) -> java.util.Optional.empty(), ohnePlatz);
        huelle[0] = new StackPane(a);
        rendern(huelle[0]);
        return a;
    }

    @Test
    void n1_einBlattStehtMitTitelTerminUndAbgabeEinKlickSpringtInDieWocheUndKeinPlatzSteht() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            LocalDate mo = LocalDate.of(2026, 11, 16);
            Einheit einheit = new Einheit(1, mo, 10 * 60 + 30, 90);
            StackPane[] huelle = new StackPane[1];
            LernplanWochenplanAnsicht a = ansicht(Map.of(einheit, blatt(1, mo)), List.of(blatt(2, mo.plusWeeks(1))), huelle);

            assertThat(texte(a.rechtsFuerTest())).contains("Material", "Blatt 1 · Mo 16.11. 10:30 · Abgabe Di 17.11. 10:00", "Blatt 2 · kein Platz");
            assertThat(texte(a.rechtsFuerTest())).as("die gezeigte Woche (ab 09.11.) hat kein Material: Hinweis mit der Woche").contains("Material liegt ab KW 47.");
            assertThat(a.montagFuerTest()).isEqualTo(HEUTE);

            Button zeile = alle(a.rechtsFuerTest()).stream().filter(n -> n instanceof Button b && b.getText().startsWith("Blatt 1")).map(n -> (Button) n).findFirst().orElseThrow();
            zeile.fire();

            assertThat(a.montagFuerTest()).as("ein Klick springt in die Woche des Termins").isEqualTo(mo);
            assertThat(texte(a.rechtsFuerTest())).as("dort liegt Material: kein Hinweis").doesNotContain("Material liegt ab KW 47.");
            assertThat(texte(a.rechtsFuerTest()).stream().noneMatch(t -> t.contains("…"))).isTrue();
        });
    }

    @Test
    void n1_hoechstensAchtZeilenSichtbarDanachScrolltNurDieListe() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            Map<Einheit, MaterialPlatzierung.Stueck> stuecke = new LinkedHashMap<>();
            for (int i = 0; i < 12; i++) {
                LocalDate tag = LocalDate.of(2026, 11, 9).plusDays(i);
                stuecke.put(new Einheit(1, tag, 11 * 60, 60), blatt(i + 1, tag));
            }
            StackPane[] huelle = new StackPane[1];
            LernplanWochenplanAnsicht a = ansicht(stuecke, List.of(), huelle);

            assertThat(a.materialZeilenFuerTest()).as("alle zwölf Zeilen sind in der Liste").hasSize(12);
            ScrollPane liste = alle(a.rechtsFuerTest()).stream().filter(n -> n instanceof ScrollPane).map(n -> (ScrollPane) n).findFirst().orElseThrow();
            assertThat(liste.getViewportBounds().getHeight()).as("sichtbar sind acht Zeilen").isEqualTo(8 * LernplanWochenplanAnsicht.MATERIAL_ZEILE_HOEHE, org.assertj.core.data.Offset.offset(1.0));
            assertThat(alle(a.rechtsFuerTest()).stream().filter(n -> n instanceof ScrollPane)).as("nur die Liste scrollt").hasSize(1);
            assertThat(MaterialplanText.MATERIAL_ZEILEN).isEqualTo(8);
            assertThat(SeitenPruefung.gekuerzt(a)).isEmpty();
        });
    }

    @Test
    void n1_ohneMaterialGibtEsKeinenAbschnitt() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            StackPane[] huelle = new StackPane[1];
            LernplanWochenplanAnsicht a = ansicht(Map.of(), List.of(), huelle);

            assertThat(texte(a.rechtsFuerTest())).doesNotContain("Material");
            assertThat(a.materialZeilenFuerTest()).isEmpty();
        });
    }

    @Test
    void n1_imAblaufZeigtSchritt2DenAbschnittMaterialRechtsOhneAbgeschnittenenText() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            LocalDate mo = LocalDate.of(2027, 1, 25);
            LernplanSeiteTest.stuecke = Map.of(new Einheit(1, mo, 10 * 60 + 30, 90), blatt(1, mo));
            LernplanSeiteTest.ohnePlatzStuecke = List.of(blatt(2, mo.plusWeeks(1)));
            LernplanAssistent a = new LernplanAssistent(LernplanSeiteTest.dienst(List.of(new LernplanSeiteTest.Spez(1, "Beispiel A", 6, LernplanSeiteTest.FERN, 60))), 1L,
                    () -> { }, z -> { });
            StackPane huelle = new StackPane(a, Sprechblase.installieren());
            rendern(huelle);
            a.fussFuerTest().weiter().knopf().fire();
            rendern(huelle);

            assertThat(a.schrittFuerTest()).isEqualTo(1);
            assertThat(texte(a)).contains("Material", "Blatt 1 · Mo 25.01. 10:30 · Abgabe Di 26.01. 10:00", "Blatt 2 · kein Platz");
            assertThat(SeitenPruefung.gekuerzt(a)).as("kein … in Schritt 2").isEmpty();
            SeitenPruefung.pruefe("Lern-Planer Schritt 2 mit Material", a);
        });
    }

    // ---------------------------------------------------------------- N4: leere Zellen setzen alles zurück

    private static ModulZeile zeile(Warnstufe stufe) {
        return new ModulZeile(1L, "Beispielmodul Alpha", 6, 2, List.of(), Semesterlage.WINTER, null, null, null, ModulStatus.OFFEN, null, 2, 4, false, 1, stufe, "Beispielhinweis", false,
                null, 0, null, Wertung.NORMAL, null);
    }

    /** Zeigt die Zeile in der Spalte und leert die Tabelle danach: Jede Zelle der Spalte ist dann leer und trägt nichts mehr von der Zeile. */
    private static <T> void erstMitWertDannLeer(TableColumn<ModulZeile, T> spalte, ModulZeile zeile) {
        TableView<ModulZeile> tabelle = new TableView<>();
        tabelle.getColumns().add(spalte);
        tabelle.setItems(javafx.collections.FXCollections.observableArrayList(zeile));
        StackPane huelle = new StackPane(tabelle);
        rendern(huelle);
        List<TableCell<?, ?>> gefuellt = zellen(tabelle, spalte).stream().filter(z -> !z.isEmpty()).toList();
        assertThat(gefuellt).as("die Zelle zeigt zuerst den Wert").isNotEmpty();

        tabelle.getItems().clear();
        rendern(huelle);

        for (TableCell<?, ?> z : zellen(tabelle, spalte)) {
            assertThat(z.isEmpty()).isTrue();
            assertThat(z.getText()).as("Text").isNull();
            assertThat(z.getGraphic()).as("Grafik").isNull();
            assertThat(z.getTooltip()).as("Tooltip").isNull();
            assertThat(z.getPseudoClassStates()).as("keine orange Markierung").doesNotContain(Formularbausteine.WARNFELD);
        }
    }

    private static List<TableCell<?, ?>> zellen(TableView<?> tabelle, TableColumn<?, ?> spalte) {
        List<TableCell<?, ?>> liste = new ArrayList<>();
        for (Node n : tabelle.lookupAll(".table-cell")) {
            if (n instanceof TableCell<?, ?> z && z.getTableColumn() == spalte) {
                liste.add(z);
            }
        }
        return liste;
    }

    @Test
    void n4_dieVersuchZelleBehaeltNachDerOrangenZeileNichtsZurueck() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            erstMitWertDannLeer(Formularbausteine.versuchSpalte(), zeile(Warnstufe.LETZTER_VERSUCH));
            erstMitWertDannLeer(Formularbausteine.versuchSpalte(), zeile(Warnstufe.AUFGEBRAUCHT));
        });
    }

    @Test
    void n4_auchDieAnderenZellenBausteineWerdenBeiLeererZeileZurueckgesetzt() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            erstMitWertDannLeer(ModulZelle.<ModulZeile>spalte("Modul", z -> ModulAnzeige.von(z.name(), "BA-1")), zeile(Warnstufe.KEINE));
            erstMitWertDannLeer(HakenSpalte.<ModulZeile>anzeige("Plan", z -> true, z -> "Beispieltipp"), zeile(Warnstufe.KEINE));
        });
    }

    // ---------------------------------------------------------------- N5: Spalte "Material" im Lern-Planer Schritt 1

    private static final class Zugriff implements MaterialZugriff {
        static final String AUFSCHLUESSELUNG = "4 Folien, 2 Skript, 6 Blätter, 2 Beispielpraktikum mit besonders langem erfundenem Namen, 3 Beispielvertiefung mit noch längerem Namen, "
                + "5 Beispielergänzung mit sehr langem Namen";

        @Override
        public Map<Long, ModulStatus> stati() {
            return Map.of(1L, ModulStatus.OFFEN);
        }

        @Override
        public Map<Long, String> kurzstatus(Collection<Long> modulIds) {
            return Map.of(1L, AUFSCHLUESSELUNG);
        }

        @Override
        public Map<Long, String> kurzsumme(Collection<Long> modulIds) {
            return Map.of(1L, "22 Stück");
        }

        @Override
        public void oeffnen(long modulId, String modulName) {
        }

        @Override
        public void versuchPlanen(long modulId) {
        }
    }

    @Test
    void n5_dieSpalteMaterialZeigtDieSummeDenTooltipMitAllenArtenDenGanzenLinkUndEinenKleinenSchalter() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            LernplanAssistent a = new LernplanAssistent(LernplanSeiteTest.dienst(List.of(new LernplanSeiteTest.Spez(1, "Beispiel A", 6, LernplanSeiteTest.FERN, 60))), 1L,
                    () -> { }, z -> { });
            a.materialplanSetzen(new Zugriff());
            StackPane huelle = new StackPane(a, Sprechblase.installieren());
            rendern(huelle);

            assertThat(texte(a)).contains("22 Stück", MaterialplanText.LINK);
            assertThat(texte(a)).as("die Aufschlüsselung steht nicht in der Zelle").doesNotContain(Zugriff.AUFSCHLUESSELUNG);
            javafx.scene.control.Label summe = alle(a).stream().filter(n -> n instanceof javafx.scene.control.Label l && "22 Stück".equals(l.getText())).map(n -> (javafx.scene.control.Label) n)
                    .findFirst().orElseThrow();
            assertThat(summe.getTooltip()).as("die Aufschlüsselung im Tooltip").isNotNull();
            assertThat(summe.getTooltip().getText()).isEqualTo(Zugriff.AUFSCHLUESSELUNG);

            Node link = alle(a).stream().filter(n -> n instanceof javafx.scene.control.Hyperlink h && MaterialplanText.LINK.equals(h.getText())).findFirst().orElseThrow();
            Node schalter = alle(a).stream().filter(n -> n.getStyleClass().contains("schalter-zelle")).findFirst().orElseThrow();
            assertThat(schalter.getStyleClass()).as("kompakte Variante").contains("schalter-klein");
            assertThat(schalter.getLayoutBounds().getHeight()).as("klein: höchstens 20 px").isLessThanOrEqualTo(20);
            assertThat(a.tabelleFuerTest().getFixedCellSize()).as("Zeilenhöhe höchstens 44 px").isLessThanOrEqualTo(44);
            assertThat(((javafx.scene.control.Hyperlink) link).getWidth()).as("der Link ist nie gekürzt").isGreaterThanOrEqualTo(((javafx.scene.control.Hyperlink) link).prefWidth(-1) - 1);
            assertThat(SeitenPruefung.gekuerzt(a)).as("kein … in Schritt 1; Tabelle " + a.tabelleFuerTest().getWidth() + " Spalten " + a.tabelleFuerTest().getColumns().stream().map(c -> c.getText() + "=" + c.getWidth()).toList()).isEmpty();
            SeitenPruefung.pruefe("Lern-Planer Schritt 1 mit Material", a);
        });
    }
}
