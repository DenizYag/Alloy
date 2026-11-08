package de.studienplaner.ui;

import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Wertung;
import de.studienplaner.service.BereichsFarbe;
import de.studienplaner.service.HandbuchErgebnis;
import de.studienplaner.service.HandbuchModul;
import de.studienplaner.service.ImportPaket;
import de.studienplaner.service.ImportText;
import de.studienplaner.service.ImportVorschau;
import de.studienplaner.service.LeistungskontoErgebnis;
import de.studienplaner.service.LeistungskontoErgebnis.Bereich;
import de.studienplaner.service.LeistungskontoErgebnis.Modul;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Labeled;
import javafx.scene.control.TextField;
import javafx.scene.control.TitledPane;
import javafx.scene.layout.HBox;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/** Die Vorschau-Seite des Stine-Imports, gebaut allein aus einem erfundenen Paket (ohne Datei, Netz und Datenbank). */
@org.junit.jupiter.api.Tag("ui")
class ImportAnsichtTest {

    private static final boolean TOOLKIT = toolkitStarten();

    private static boolean toolkitStarten() {
        try {
            Platform.startup(() -> { });
            Platform.setImplicitExit(false);
            return true;
        } catch (IllegalStateException schonGestartet) {
            return true;
        } catch (Throwable keinToolkit) {
            return false;
        }
    }

    static void imFxThread(Runnable aktion) throws Exception {
        assumeTrue(TOOLKIT, "Kein JavaFX-Toolkit verfügbar");
        CountDownLatch fertig = new CountDownLatch(1);
        AtomicReference<Throwable> fehler = new AtomicReference<>();
        Platform.runLater(() -> {
            try {
                aktion.run();
            } catch (Throwable t) {
                fehler.set(t);
            } finally {
                fertig.countDown();
            }
        });
        assertThat(fertig.await(60, TimeUnit.SECONDS)).isTrue();
        if (fehler.get() != null) {
            throw new AssertionError(fehler.get());
        }
    }

    // ---------- erfundene Daten ----------

    private static Modul km(String kuerzel, String titel, String cp, String note, boolean b, String status) {
        return new Modul(kuerzel, titel, false, cp == null ? null : new BigDecimal(cp), note == null ? null : new BigDecimal(note), b,
                status, 5);
    }

    private static Bereich bereich(String name, String mindest, Modul... module) {
        return new Bereich(name, new BigDecimal(mindest), null, "Offen", List.of(module), 2);
    }

    private static HandbuchModul hm(String kuerzel, String titel, HandbuchModul.Typ typ, List<String> voraus, boolean oder) {
        return new HandbuchModul(kuerzel, titel, typ, null, new BigDecimal("6"), null, 56, 124, voraus.isEmpty() ? "Keine" : "x",
                voraus, oder, null, null, 90, null, null, null, Semesterlage.WINTER, false,
                Map.of(de.studienplaner.model.ModulFeld.SEMESTERLAGE, de.studienplaner.model.Herkunft.PDF), 3);
    }

    /** Vier Bereiche, sieben Module (zwei bestanden), ein Freiwahl-Modul ohne Kürzel, Hinweise. */
    static ImportVorschau vorschau() {
        var konto = new LeistungskontoErgebnis("Beispielkunde", List.of(
                bereich("Wirtschaftsinformatik Pflichtmodule", "12", km("QQ-A", "Alpha", "6", "1.7", false, "Bestanden"),
                        km("QQ-B", "Beta", null, null, false, "Offen")),
                bereich("Wahlpflichtbereich", "6", km("QQ-W1", "Wahl eins", null, null, false, "Offen")),
                bereich("Freier Wahlbereich", "3", km("FF-1", "Fremdes Fach", "3", null, true, "Bestanden"),
                        km(null, "Kurs ohne Kürzel", "3", null, false, "Offen")),
                bereich("Abschlussmodul", "6", km("QQ-ABS", "Abschluss", null, null, false, "Offen"))),
                null, new BigDecimal("27"), null, List.of());
        var handbuch = new HandbuchErgebnis("Bachelor Beispielkunde", "01.01.2030", true, List.of(
                hm("QQ-A", "Alpha", HandbuchModul.Typ.PFLICHT, List.of(), false),
                hm("QQ-B", "Beta", HandbuchModul.Typ.PFLICHT, List.of("QQ-A"), false),
                hm("QQ-W1", "Wahl eins", HandbuchModul.Typ.WAHLPFLICHT, List.of(), false),
                hm("QQ-W2", "Wahl zwei", HandbuchModul.Typ.WAHLPFLICHT, List.of(), false),
                hm("QQ-ABS", "Abschluss", HandbuchModul.Typ.PFLICHT, List.of("QQ-W1", "QQ-W2"), true),
                hm("QQ-P", "Nur Pflicht", HandbuchModul.Typ.PFLICHT, List.of(), false)), List.of());
        return ImportVorschau.erstellen(konto, handbuch);
    }

    static ImportVorschauAnsicht ansicht(ImportVorschau vorschau, List<ImportPaket> importiert) {
        ImportVorschauAnsicht ansicht = new ImportVorschauAnsicht(vorschau, importiert::add, () -> { });
        Scene szene = new Scene(ansicht, 1200, 700);
        szene.getStylesheets().add(ImportAnsichtTest.class.getResource("/studienplaner.css").toExternalForm());
        schichten(ansicht);
        return ansicht;
    }

    private static void schichten(javafx.scene.Parent wurzel) {
        for (int i = 0; i < 3; i++) {
            wurzel.applyCss();
            wurzel.layout();
        }
    }

    static CheckBox haken(TitledPane zeile) {
        return (CheckBox) ((HBox) zeile.getGraphic()).getChildren().get(0);
    }

    private static List<Labeled> alleTexte(Node wurzel) {
        List<Labeled> liste = new ArrayList<>();
        sammeln(wurzel, liste);
        return liste;
    }

    private static void sammeln(Node knoten, List<Labeled> liste) {
        if (knoten instanceof Labeled l && l.getText() != null && !l.getText().isBlank()) {
            liste.add(l);
        }
        if (knoten instanceof javafx.scene.Parent p) {
            p.getChildrenUnmodifiable().forEach(k -> sammeln(k, liste));
        }
        if (knoten instanceof TitledPane t && t.getContent() != null) {
            sammeln(t.getContent(), liste);
        }
    }

    /** Der Text, den die Beschriftung wirklich zeichnet (bei zu wenig Platz mit "…"). */
    private static String angezeigt(Labeled label) {
        return label.lookupAll(".text").stream().filter(n -> n instanceof javafx.scene.text.Text)
                .map(n -> ((javafx.scene.text.Text) n).getText()).findFirst().orElse(label.getText());
    }

    // ---------- Tests ----------

    @Test
    void zusammenfassungUndAbwahlAendernDieZahlen() throws Exception {
        imFxThread(() -> {
            ImportVorschauAnsicht a = ansicht(vorschau(), new ArrayList<>());
            assertThat(a.zusammenfassungFuerTest().getText()).isEqualTo("5 Bereiche · 8 Module · 2 bestandene werden eingetragen");
            assertThat(a.hatAenderungen()).isFalse();

            haken(a.bereichZeilenFuerTest().get(0)).setSelected(false);
            assertThat(a.zusammenfassungFuerTest().getText()).isEqualTo("4 Bereiche · 6 Module · 1 bestandenes wird eingetragen");
            assertThat(a.hatAenderungen()).isTrue();
            assertThat(a.paketFuerTest().anzahlModule()).isEqualTo(6);

            haken(a.bereichZeilenFuerTest().get(0)).setSelected(true);
            assertThat(a.zusammenfassungFuerTest().getText()).startsWith("5 Bereiche · 8 Module");
        });
    }

    @Test
    void importierenIstOhneAuswahlGesperrtMitGrund() throws Exception {
        imFxThread(() -> {
            ImportVorschauAnsicht a = ansicht(vorschau(), new ArrayList<>());
            assertThat(a.importierenFuerTest().grund()).isNull();

            a.bereichZeilenFuerTest().forEach(z -> haken(z).setSelected(false));

            assertThat(a.importierenFuerTest().grund()).isEqualTo(ImportText.NICHTS_GEWAEHLT);
            assertThat(FehlerkonzeptHilfe.grau(a.importierenFuerTest().knopf())).isTrue();
            assertThat(a.zusammenfassungFuerTest().getText()).startsWith("0 Bereiche · 0 Module · keine bestandenen Module");
            haken(a.bereichZeilenFuerTest().get(1)).setSelected(true);
            assertThat(a.importierenFuerTest().grund()).isNull();
        });
    }

    @Test
    void importierenGibtDasPaketDerAuswahlWeiter() throws Exception {
        imFxThread(() -> {
            List<ImportPaket> importiert = new ArrayList<>();
            ImportVorschauAnsicht a = ansicht(vorschau(), importiert);
            haken(a.bereichZeilenFuerTest().get(3)).setSelected(false);

            a.importierenFuerTest().knopf().fire();

            assertThat(importiert).hasSize(1);
            assertThat(importiert.get(0).bereiche()).hasSize(4);
        });
    }

    @Test
    void farbeUndWertungWirkenAufChipUndPaket() throws Exception {
        imFxThread(() -> {
            ImportVorschauAnsicht a = ansicht(vorschau(), new ArrayList<>());
            HBox kopf = (HBox) a.bereichZeilenFuerTest().get(0).getGraphic();
            javafx.scene.control.Label chip = (javafx.scene.control.Label) kopf.getChildren().get(1);
            // Vorschlag: Wirtschaftsinformatik ist Lila
            assertThat(chip.getStyleClass()).contains("bereich-chip", BereichsFarbe.LILA.cssKlasse());

            a.farbWahlenFuerTest().get(0).setzen("SAND");

            assertThat(chip.getStyleClass()).contains(BereichsFarbe.SAND.cssKlasse()).doesNotContain(BereichsFarbe.LILA.cssKlasse());
            assertThat(a.paketFuerTest().bereiche().get(0).farbe()).isEqualTo("SAND");

            @SuppressWarnings("unchecked")
            ComboBox<Wertung> wertung = (ComboBox<Wertung>) kopf.getChildren().get(3);
            assertThat(wertung.getValue()).isEqualTo(Wertung.NORMAL);
            wertung.setValue(Wertung.VIERFACH);
            assertThat(a.paketFuerTest().bereiche().get(0).wertung()).isEqualTo(Wertung.VIERFACH);
            // Der Freie Wahlbereich ist mit "Zählt nicht" vorgeschlagen.
            @SuppressWarnings("unchecked")
            ComboBox<Wertung> frei = (ComboBox<Wertung>) ((HBox) a.bereichZeilenFuerTest().get(2).getGraphic()).getChildren().get(3);
            assertThat(frei.getValue()).isEqualTo(Wertung.OHNE);
        });
    }

    @Test
    void nurDasSelbstVergebeneKuerzelIstAenderbar() throws Exception {
        imFxThread(() -> {
            ImportVorschauAnsicht a = ansicht(vorschau(), new ArrayList<>());
            assertThat(a.kuerzelFelderFuerTest()).hasSize(1);
            TextField feld = a.kuerzelFelderFuerTest().get(0);
            assertThat(feld.getText()).isEqualTo("FW-1");

            feld.setText("MEIN-1");

            assertThat(a.paketFuerTest().bereiche().stream().flatMap(b -> b.module().stream()).map(ImportPaket.Modul::kuerzel))
                    .contains("MEIN-1").doesNotContain("FW-1");
            assertThat(a.hatAenderungen()).isTrue();
        });
    }

    @Test
    void ergebnisseAbwaehlenZeigtKeineBestandenenMehr() throws Exception {
        imFxThread(() -> {
            ImportVorschauAnsicht a = ansicht(vorschau(), new ArrayList<>());
            SchalterZelle ergebnisse = a.lookupAll(".schalter-zelle").stream().map(n -> (SchalterZelle) n)
                    .filter(c -> c.getText().equals(ImportText.ERGEBNISSE_UEBERNEHMEN)).findFirst().orElseThrow();

            ergebnisse.setSelected(false);

            assertThat(a.zusammenfassungFuerTest().getText()).isEqualTo("5 Bereiche · 8 Module · keine bestandenen Module");
            assertThat(a.paketFuerTest().anzahlBestanden()).isZero();
        });
    }

    @Test
    void hinweiseStehenNurMitWarnungenInKlartextMitModulNamen() throws Exception {
        imFxThread(() -> {
            ImportVorschauAnsicht a = ansicht(vorschau(), new ArrayList<>());
            assertThat(a.hinweiseFuerTest().isVisible()).isTrue();
            assertThat(a.hinweiseFuerTest().getText()).startsWith(ImportText.HINWEISE_TITEL + " (");
            String alle = alleTexte(a.hinweiseFuerTest()).stream().map(Labeled::getText).reduce("", (x, y) -> x + "|" + y);
            assertThat(alle).contains("Nicht übernommen").contains("Bitte prüfen").contains("QQ-ABS Abschluss");
            assertThat(alle).doesNotContain("…");

            var sauber = new LeistungskontoErgebnis("Beispielkunde", List.of(bereich("Grundlagen", "6",
                    km("QQ-A", "Alpha", null, null, false, "Offen"))), null, null, null, List.of());
            // ohne Punkte hat das Modul einen Hinweis; mit Punkten entsteht keiner
            var mitPunkten = new LeistungskontoErgebnis("Beispielkunde", List.of(bereich("Grundlagen", "6",
                    km("QQ-A", "Alpha", "6", null, true, "Bestanden"))), null, new BigDecimal("6"), null, List.of());
            assertThat(ansicht(ImportVorschau.erstellen(sauber, null), new ArrayList<>()).hinweiseFuerTest().isVisible()).isTrue();
            ImportVorschauAnsicht ohne = ansicht(ImportVorschau.erstellen(mitPunkten, null), new ArrayList<>());
            assertThat(ohne.hinweiseFuerTest().isVisible()).isFalse();
        });
    }

    @Test
    void alleTexteSindVollstaendigUndOhneAuslassungspunkte() throws Exception {
        imFxThread(() -> {
            ImportVorschauAnsicht a = ansicht(vorschau(), new ArrayList<>());
            a.bereichZeilenFuerTest().forEach(z -> z.setExpanded(true));
            a.hinweiseFuerTest().setExpanded(true);
            schichten(a);

            for (Labeled l : alleTexte(a)) {
                assertThat(l.getText()).as("Text").doesNotContain("…").doesNotContain("...");
                if (l.getScene() != null && l.isVisible() && !l.getText().isBlank() && l.getStyleClass().contains("import-hinweis")
                        || l.getStyleClass().contains("import-zusammenfassung") || l.getStyleClass().contains("bereich-chip")) {
                    assertThat(angezeigt(l)).as("angezeigter Text").isEqualTo(l.getText());
                }
            }
            // Status der Module: Note mit Komma, offene Module "offen"
            String alle = alleTexte(a).stream().map(Labeled::getText).reduce("", (x, y) -> x + "|" + y);
            assertThat(alle).contains("bestanden 1,7").contains("|offen|").contains("aus Handbuch").contains("aus Stine")
                    .contains("Vorschlag").contains("6 LP");
        });
    }

    @Test
    void verlassenOhneAenderungFragtNichts() throws Exception {
        imFxThread(() -> {
            ImportVorschauAnsicht a = ansicht(vorschau(), new ArrayList<>());
            assertThat(a.verlassenErlaubt()).isTrue();
        });
    }

    @Test
    void ohneBereichStehtDieMarkierungMitDropdownUndFehlendeAngabenAlsZeile() throws Exception {
        imFxThread(() -> {
            ImportVorschauAnsicht a = ansicht(vorschau(), new ArrayList<>());
            TitledPane sammel = a.bereichZeilenFuerTest().get(4);
            assertThat(sammel.isExpanded()).isTrue(); // der Sammelbereich steht offen
            schichten(a);

            String alle = alleTexte(a).stream().map(Labeled::getText).reduce("", (x, y) -> x + "|" + y);
            assertThat(alle).contains(ImportText.BEREICH_FEHLT).contains("Nicht zugeordnet").contains("Fehlt: ");
            // Das Modul QQ-P steht in "Nicht zugeordnet" und hat das Dropdown mit allen Bereichen
            @SuppressWarnings("unchecked")
            ComboBox<ImportVorschau.Bereich> wahl = (ComboBox<ImportVorschau.Bereich>) a.moduleFuerTest(4).lookupAll(".combo-box").stream()
                    .filter(n -> n instanceof ComboBox).findFirst().orElseThrow();
            assertThat(wahl.getItems()).hasSize(5);
            assertThat(wahl.getValue().name()).isEqualTo("Nicht zugeordnet");
            assertThat(a.zusammenfassungFuerTest().getText()).startsWith("5 Bereiche · 8 Module");

            wahl.setValue(wahl.getItems().get(0));

            // Der Sammelbereich bleibt leer und wird nicht angelegt, das Modul liegt im Pflichtbereich.
            assertThat(a.zusammenfassungFuerTest().getText()).startsWith("4 Bereiche · 8 Module");
            assertThat(a.paketFuerTest().bereiche().get(0).module()).extracting(ImportPaket.Modul::kuerzel).contains("QQ-P");
            assertThat(a.moduleFuerTest(4).getChildren()).isEmpty();
            assertThat(a.hatAenderungen()).isTrue();
        });
    }

    @Test
    void fuerModuleMitHandbuchSteht_FehltNurWoAngabenFehlen() throws Exception {
        imFxThread(() -> {
            ImportVorschauAnsicht a = ansicht(vorschau(), new ArrayList<>());
            a.bereichZeilenFuerTest().forEach(z -> z.setExpanded(true));
            schichten(a);

            List<String> fehlt = alleTexte(a).stream().map(Labeled::getText).filter(t -> t.startsWith("Fehlt: ")).toList();
            // Das Handbuch-Modul im Test hat Präsenz und Selbststudium, aber keine Prüfungsform und Semesterlage nur teilweise
            assertThat(fehlt).isNotEmpty().allMatch(t -> !t.contains("…"));
            // Das Freiwahl-Modul meldet nie "Fehlt"
            assertThat(a.moduleFuerTest(2).getChildren()).hasSize(2);
            assertThat(alleTexte(a.moduleFuerTest(2)).stream().map(Labeled::getText)).noneMatch(t -> t.startsWith("Fehlt"));
        });
    }
    @Test
    void bereichszeileZeigtDieNoetigenPunkteInDerEinheitDesProfils() throws Exception {
        imFxThread(() -> {
            de.studienplaner.service.Leistungseinheit.zuruecksetzen();
            ImportVorschauAnsicht a = ansicht(vorschau(), new ArrayList<>());
            List<String> zeilen = alleTexte(a).stream().map(Labeled::getText).filter(t -> t.endsWith(" nötig")).toList();
            assertThat(zeilen).contains("12 LP nötig", "6 LP nötig", "3 LP nötig");
            de.studienplaner.service.Leistungseinheit.setzen(de.studienplaner.service.Leistungseinheit.Bezeichnung.CP);
            try {
                ImportVorschauAnsicht cp = ansicht(vorschau(), new ArrayList<>());
                assertThat(alleTexte(cp).stream().map(Labeled::getText)).contains("12 CP nötig").doesNotContain("12 LP nötig");
            } finally {
                de.studienplaner.service.Leistungseinheit.zuruecksetzen();
            }
        });
    }

    @Test
    void wertungKnopfZeigtNurDenKurztextUndDieListeDenVollenOhnePunkte() throws Exception {
        imFxThread(() -> {
            ComboBox<Wertung> box = WertungAuswahl.erstellen(false);
            box.setValue(Wertung.OHNE);
            Scene szene = new Scene(new javafx.scene.layout.StackPane(box), 300, 100);
            szene.getStylesheets().add(ImportAnsichtTest.class.getResource("/studienplaner.css").toExternalForm());
            schichten(szene.getRoot());
            assertThat(box.getButtonCell().getText()).isEqualTo("Zählt nicht");
            javafx.scene.control.ListView<Wertung> liste = new javafx.scene.control.ListView<>(box.getItems());
            liste.setCellFactory(box.getCellFactory());
            Scene listenSzene = new Scene(liste, 400, 200);
            listenSzene.getStylesheets().add(ImportAnsichtTest.class.getResource("/studienplaner.css").toExternalForm());
            schichten(liste);
            List<String> zellen = liste.lookupAll(".list-cell").stream().map(k -> ((javafx.scene.control.ListCell<?>) k).getText())
                    .filter(t -> t != null).toList();
            assertThat(zellen).containsExactlyInAnyOrder(Wertung.NORMAL.getAnzeigename(), Wertung.VIERFACH.getAnzeigename(),
                    Wertung.OHNE.getAnzeigename());
            assertThat(zellen).allSatisfy(t -> assertThat(t).doesNotContain("…"));
        });
    }
}
