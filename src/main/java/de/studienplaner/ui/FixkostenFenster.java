package de.studienplaner.ui;

import de.studienplaner.service.FinanzFix;
import de.studienplaner.service.FinanzMuster;
import de.studienplaner.service.LebenRechnung;
import de.studienplaner.service.LebenService;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Runde 7: Das Fenster „Fixkosten“ (Finanzen › Auswertung). Oben Vorschläge (erkannte Zahlungen ohne Haken „Fix“, Posten mit ähnlichem Tag
 * oder Betrag), dann die Bündel, darunter grau die übrigen Fixkosten. Zusammenführen: eine Zeile auf eine andere ziehen oder mehrere wählen
 * und „Zusammenführen“; das Bündel braucht einen Namen und einen Rhythmus, der Betrag ist die Summe. Die Regeln stehen in {@link FinanzFix}.
 */
final class FixkostenFenster {

    private final Stage fenster = new Stage();
    private final LebenService dienst;
    private final Long profilId;
    private final Runnable geaendert;
    private final VBox empfohlen = new VBox(6);
    private final VBox buendelListe = new VBox(6);
    private final TableView<FinanzFix.Posten> tabelle = new TableView<>();
    private final Button zusammen = new Button("Zusammenführen");
    private final TextField name = new TextField();
    private final ComboBox<FinanzMuster.Rhythmus> rhythmus = new ComboBox<>();
    private final Label summe = new Label();
    private final Formularbausteine.GrundKnopf speichern;
    private final VBox formular = new VBox(8);
    private List<Long> ids = List.of();
    /** Name des Bündels, das gerade bearbeitet wird; null = ein neues. */
    private String bearbeitet;

    private FixkostenFenster(LebenService dienst, Long profilId, Runnable geaendert) {
        this.dienst = dienst;
        this.profilId = profilId;
        this.geaendert = geaendert;
        Button knopf = new Button("Speichern");
        knopf.getStyleClass().add("hauptknopf");
        knopf.setOnAction(e -> speichern());
        speichern = new Formularbausteine.GrundKnopf(knopf);
    }

    /** Öffnet das Fenster; mit {@code buendel} gleich im Bearbeiten dieses Bündels. {@code geaendert} läuft nach jeder Änderung. */
    static FixkostenFenster zeigen(Window besitzer, LebenService dienst, Long profilId, String buendel, Runnable geaendert) {
        FixkostenFenster f = new FixkostenFenster(dienst, profilId, geaendert);
        f.aufbauen(besitzer);
        if (buendel != null) {
            f.alle().stream().filter(b -> b.name().equalsIgnoreCase(buendel)).findFirst().ifPresent(f::bearbeiten);
        }
        f.fenster.show();
        return f;
    }

    private void aufbauen(Window besitzer) {
        TableColumn<FinanzFix.Posten, String> wer = Formularbausteine.spalte("Name", FinanzFix.Posten::name);
        TableColumn<FinanzFix.Posten, String> betrag = Formularbausteine.spalte("Betrag (Ø)", p -> euro(p));
        TableColumn<FinanzFix.Posten, String> tag = Formularbausteine.spalte("Tag", p -> p.tag() + ".");
        TableColumn<FinanzFix.Posten, String> anzahl = Formularbausteine.spalte("Buchungen", p -> String.valueOf(p.anzahl()));
        tabelle.getColumns().add(wer);
        tabelle.getColumns().add(betrag);
        tabelle.getColumns().add(tag);
        tabelle.getColumns().add(anzahl);
        Formularbausteine.spaltenBreiten(tabelle);
        Formularbausteine.rechts(betrag);
        tabelle.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        tabelle.getStyleClass().add("fix-frei");
        tabelle.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
        tabelle.getSelectionModel().getSelectedItems().addListener((javafx.collections.ListChangeListener<FinanzFix.Posten>) c ->
                zusammen.setDisable(tabelle.getSelectionModel().getSelectedItems().size() < 2));
        tabelle.setPlaceholder(Formularbausteine.grauerText("Keine weiteren Fixkosten. Setz den Haken „Fix“ unter Einnahmen und Ausgaben."));
        tabelle.setRowFactory(t -> zeileMitZiehen());
        tabelle.setPrefHeight(200);
        zusammen.setDisable(true);
        zusammen.setOnAction(e -> neu(new ArrayList<>(tabelle.getSelectionModel().getSelectedItems())));

        name.setPromptText("z. B. Katzenfutter");
        rhythmus.getItems().setAll(FinanzMuster.Rhythmus.values());
        rhythmus.setConverter(new javafx.util.StringConverter<>() {
            @Override
            public String toString(FinanzMuster.Rhythmus r) {
                return r == null ? "" : r.text();
            }

            @Override
            public FinanzMuster.Rhythmus fromString(String s) {
                return null;
            }
        });
        Formularbausteine.platzhalterAuswahl(rhythmus, "Rhythmus");
        name.textProperty().addListener((o, a, n) -> pruefen());
        rhythmus.valueProperty().addListener((o, a, n) -> pruefen());
        Button abbrechen = new Button("Abbrechen");
        abbrechen.setOnAction(e -> formularZu());
        HBox knoepfe = new HBox(8, speichern, abbrechen);
        knoepfe.setAlignment(Pos.CENTER_LEFT);
        HBox felder = new HBox(8, name, rhythmus, summe);
        felder.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(name, Priority.ALWAYS);
        formular.getChildren().setAll(Formularbausteine.abschnittskopf("Bündel"), felder, knoepfe);
        Formularbausteine.sichtbar(formular, false);

        Region luecke = new Region();
        HBox.setHgrow(luecke, Priority.ALWAYS);
        HBox tabellenKopf = new HBox(8, Formularbausteine.abschnittskopf("Weitere Fixkosten"), luecke, zusammen);
        HBox.setHgrow(tabellenKopf.getChildren().get(0), Priority.ALWAYS);
        tabellenKopf.setAlignment(Pos.BOTTOM_LEFT);
        VBox inhalt = new VBox(10, Formularbausteine.ueberschrift("Fixkosten"),
                Formularbausteine.grauerText("Zieh eine oder mehrere Zeilen (Strg + Klick) auf eine andere oder auf ein Bündel."),
                Formularbausteine.abschnittskopf("Empfohlen"), empfohlen, Formularbausteine.abschnittskopf("Bündel"), buendelListe,
                tabellenKopf, tabelle, formular);
        inhalt.setPadding(new Insets(16));
        inhalt.setPrefWidth(680);
        Scene szene = new Scene(new StackPane(inhalt, Sprechblase.installieren()));
        szene.getStylesheets().add(getClass().getResource("/studienplaner.css").toExternalForm());
        fenster.setScene(szene);
        fenster.setTitle("Fixkosten");
        fenster.setOnCloseRequest(e -> {
            e.consume();
            schliessenFragen();
        });
        if (besitzer != null) {
            fenster.initOwner(besitzer);
            fenster.initModality(Modality.WINDOW_MODAL);
        }
        anzeigen();
    }

    /**
     * Eine Zeile, die man auf eine andere ziehen kann: beide kommen ins neue Bündel. Runde 8: Ist die Zeile gewählt, zieht die ganze Auswahl
     * mit (Strg/Umschalt + Klick); auf ein Bündel oben gezogen, kommen alle in dieses Bündel.
     */
    private TableRow<FinanzFix.Posten> zeileMitZiehen() {
        TableRow<FinanzFix.Posten> r = new TableRow<>();
        r.setOnDragDetected(e -> {
            if (!r.isEmpty()) {
                List<Integer> mit = r.isSelected() ? List.copyOf(tabelle.getSelectionModel().getSelectedIndices()) : List.of(r.getIndex());
                ClipboardContent inhalt = new ClipboardContent();
                inhalt.putString(String.join(",", mit.stream().map(String::valueOf).toList()));
                r.startDragAndDrop(TransferMode.MOVE).setContent(inhalt);
                e.consume();
            }
        });
        r.setOnDragOver(e -> {
            if (!r.isEmpty() && e.getDragboard().hasString() && !gezogen(e.getDragboard().getString()).contains(r.getItem())) {
                e.acceptTransferModes(TransferMode.MOVE);
            }
        });
        r.setOnDragDropped(e -> {
            ziehen(gezogen(e.getDragboard().getString()), r.getItem());
            e.setDropCompleted(true);
        });
        return r;
    }

    /** Die gezogenen Posten aus dem Text des Ziehens („0,3,4“). */
    private List<FinanzFix.Posten> gezogen(String text) {
        List<FinanzFix.Posten> liste = new ArrayList<>();
        for (String t : text.split(",")) {
            try {
                int i = Integer.parseInt(t.strip());
                if (i >= 0 && i < tabelle.getItems().size()) {
                    liste.add(tabelle.getItems().get(i));
                }
            } catch (NumberFormatException keineZahl) {
                // fremder Text: nichts
            }
        }
        return liste;
    }

    /** Eine Zeile auf eine andere gezogen: das Formular für ein neues Bündel aus beiden. */
    void ziehen(FinanzFix.Posten von, FinanzFix.Posten auf) {
        ziehen(List.of(von), auf);
    }

    /** Runde 8: mehrere Zeilen auf eine andere gezogen: das Formular für ein neues Bündel aus allen. */
    void ziehen(List<FinanzFix.Posten> von, FinanzFix.Posten auf) {
        List<FinanzFix.Posten> alle = new ArrayList<>(List.of(auf));
        von.stream().filter(p -> p != auf).forEach(alle::add);
        neu(alle);
    }

    /** Runde 8: Posten auf ein bestehendes Bündel gezogen: sie kommen hinein (Name und Rhythmus des Bündels). */
    void inBuendel(List<FinanzFix.Posten> posten, FinanzFix.Buendel b) {
        if (posten.isEmpty()) {
            return;
        }
        dienst.buendeln(profilId, posten.stream().flatMap(p -> p.ids().stream()).toList(), b.name(), b.rhythmus());
        fertig();
    }

    private List<LebenRechnung.Buchung> buchungen() {
        return dienst.buchungen(profilId);
    }

    private List<FinanzFix.Buendel> alle() {
        return FinanzFix.buendel(buchungen());
    }

    private void anzeigen() {
        List<LebenRechnung.Buchung> alle = buchungen();
        List<FinanzFix.Posten> frei = FinanzFix.posten(alle.stream().filter(b -> b.fix() && b.buendel() == null).toList());
        tabelle.setItems(FXCollections.observableArrayList(frei));
        // 1. Vorschläge: erkannte Zahlungen ohne Haken, dann Posten, die zusammenpassen könnten
        empfohlen.getChildren().clear();
        List<FinanzFix.Posten> ohneHaken = FinanzFix.posten(alle.stream().filter(b -> !b.fix()).toList());
        for (FinanzMuster.Wiederkehrend w : FinanzMuster.wiederkehrend(alle, dienst.heute())) {
            ohneHaken.stream().filter(p -> p.einnahme() == w.einnahme() && p.name().equalsIgnoreCase(w.name()) && p.anzahl() > 1).findFirst()
                    .filter(p -> empfohlen.getChildren().size() < 3)
                    .ifPresent(p -> empfohlen.getChildren().add(vorschlagZeile(p.name() + " " + euro(p) + " · " + w.rhythmus().text() + " erkannt",
                            "Fix", () -> {
                                p.ids().forEach(id -> dienst.fixSetzen(profilId, id, true));
                                fertig();
                            })));
        }
        for (FinanzFix.Vorschlag v : FinanzFix.vorschlaege(frei, 3)) {
            String text = String.join(" + ", v.posten().stream().map(p -> p.name() + " " + euro(p)).toList()) + " · " + v.grund();
            empfohlen.getChildren().add(vorschlagZeile(text, "Bündeln", () -> neu(v.posten())));
        }
        if (empfohlen.getChildren().isEmpty()) {
            empfohlen.getChildren().add(Formularbausteine.grauerText("Gerade nichts."));
        }
        // 2. die Bündel
        buendelListe.getChildren().clear();
        for (FinanzFix.Buendel b : alle()) {
            Label text = new Label(b.anzeige() + " · " + b.rhythmus().text() + " · " + LebenRechnung.euro(b.betrag(), false));
            text.getStyleClass().add("leben-wert");
            Region l = new Region();
            HBox.setHgrow(l, Priority.ALWAYS);
            Button aendern = symbol("✎", "Bündel ändern", () -> bearbeiten(b));
            Button weg = symbol("✕", "Bündel auflösen (die Buchungen bleiben Fix)", () -> {
                dienst.buendelAufloesen(profilId, b.name());
                fertig();
            });
            weg.getStyleClass().add(Formularbausteine.SYMBOL_ROT);
            HBox zeile = new HBox(8, text, l, aendern, weg);
            zeile.setAlignment(Pos.CENTER_LEFT);
            zeile.getStyleClass().add("buendel-ziel");
            // Runde 8: Zeilen aus der Tabelle hierher ziehen = in dieses Bündel
            zeile.setOnDragOver(e -> {
                if (e.getDragboard().hasString()) {
                    e.acceptTransferModes(TransferMode.MOVE);
                }
            });
            zeile.setOnDragEntered(e -> zeile.pseudoClassStateChanged(ZIEL, true));
            zeile.setOnDragExited(e -> zeile.pseudoClassStateChanged(ZIEL, false));
            zeile.setOnDragDropped(e -> {
                inBuendel(gezogen(e.getDragboard().getString()), b);
                e.setDropCompleted(true);
            });
            buendelListe.getChildren().add(zeile);
        }
        if (buendelListe.getChildren().isEmpty()) {
            buendelListe.getChildren().add(Formularbausteine.grauerText("Noch keine."));
        }
    }

    private static final javafx.css.PseudoClass ZIEL = javafx.css.PseudoClass.getPseudoClass("ziel");

    private static Button symbol(String zeichen, String tipp, Runnable aktion) {
        Button b = new Button(zeichen);
        b.getStyleClass().add("symbol-knopf");
        b.setTooltip(TooltipFabrik.neu(tipp));
        b.setOnAction(e -> aktion.run());
        return b;
    }

    private static HBox vorschlagZeile(String text, String knopfText, Runnable aktion) {
        Label l = new Label(text);
        l.setWrapText(true);
        Region luecke = new Region();
        HBox.setHgrow(luecke, Priority.ALWAYS);
        Button k = new Button(knopfText);
        k.setOnAction(e -> aktion.run());
        HBox zeile = new HBox(8, l, luecke, k);
        zeile.setAlignment(Pos.CENTER_LEFT);
        return zeile;
    }

    private static String euro(FinanzFix.Posten p) {
        return LebenRechnung.euro(p.einnahme() ? p.betrag() : p.betrag().negate(), true);
    }

    /** Formular für ein neues Bündel aus diesen Posten. */
    private void neu(List<FinanzFix.Posten> posten) {
        bearbeitet = null;
        ids = posten.stream().flatMap(p -> p.ids().stream()).toList();
        name.setText("");
        rhythmus.setValue(FinanzMuster.Rhythmus.MONATLICH);
        summe.setText("= " + LebenRechnung.euro(posten.stream().map(FinanzFix.Posten::betrag).reduce(BigDecimal.ZERO, BigDecimal::add), false));
        formularAuf();
    }

    private void bearbeiten(FinanzFix.Buendel b) {
        bearbeitet = b.name();
        ids = b.ids();
        name.setText(b.name());
        rhythmus.setValue(b.rhythmus());
        summe.setText("= " + LebenRechnung.euro(b.betrag(), false));
        formularAuf();
    }

    private void formularAuf() {
        Formularbausteine.sichtbar(formular, true);
        pruefen();
        name.requestFocus();
    }

    private void formularZu() {
        Formularbausteine.sichtbar(formular, false);
        ids = List.of();
        bearbeitet = null;
        name.setText("");
    }

    /** Ohne Namen oder Rhythmus ist „Speichern“ grau; der Klick zeigt den Grund. */
    private void pruefen() {
        speichern.setFehler(FinanzFix.nameFehler(name.getText()).orElse(rhythmus.getValue() == null ? "Wähle den Rhythmus." : null));
    }

    boolean speichern() {
        String fehler = speichern.fehler();
        if (fehler != null) {
            FehlerKonzept.amKnopf(fehler, speichern);
            return false;
        }
        if (bearbeitet == null) {
            dienst.buendeln(profilId, ids, name.getText(), rhythmus.getValue());
        } else {
            dienst.buendelAendern(profilId, bearbeitet, name.getText(), rhythmus.getValue());
        }
        formularZu();
        fertig();
        return true;
    }

    private void fertig() {
        anzeigen();
        geaendert.run();
    }

    boolean hatAenderungen() {
        return formular.isVisible() && !name.getText().strip().isEmpty() && !name.getText().strip().equalsIgnoreCase(bearbeitet == null ? "" : bearbeitet);
    }

    private void schliessenFragen() {
        FormularAuswahl.Ergebnis e = FormularAuswahl.pruefen(hatAenderungen(), AenderungenDialog::fragen, this::speichern, this::formularZu);
        if (e.weiter()) {
            fenster.close();
        }
    }

    // ---------- für Tests

    TableView<FinanzFix.Posten> tabelleFuerTest() {
        return tabelle;
    }

    VBox empfohlenFuerTest() {
        return empfohlen;
    }

    VBox buendelFuerTest() {
        return buendelListe;
    }

    TextField nameFuerTest() {
        return name;
    }

    Formularbausteine.GrundKnopf speichernFuerTest() {
        return speichern;
    }

    Button zusammenFuerTest() {
        return zusammen;
    }

    void schliessenFuerTest() {
        fenster.close();
    }
}
