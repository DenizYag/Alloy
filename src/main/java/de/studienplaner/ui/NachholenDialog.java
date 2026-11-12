package de.studienplaner.ui;

import de.studienplaner.service.LernHeuteText;
import de.studienplaner.service.NachholenService;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.function.Function;

/**
 * Das Fenster "Überfälliges nachholen": die Vorschau (Tabelle alt, neu) aus {@link NachholenService#vorschau}. "Verschieben" fragt noch einmal
 * und verschiebt erst nach der Bestätigung; ohne Klick bleibt alles, wie es ist. Einheiten ohne Platz stehen orange da und bleiben liegen.
 */
final class NachholenDialog {

    private static final DateTimeFormatter ALT = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");

    private final NachholenService service;
    private final Long profilId;
    private final Runnable nachVerschieben;
    private final TableView<NachholenService.Vorschlag> tabelle = new TableView<>();
    private final Button verschieben = new Button(LernHeuteText.VERSCHIEBEN);
    private final Formularbausteine.GrundKnopf verschiebenGrund = new Formularbausteine.GrundKnopf(verschieben);
    private final Label keinPlatz = new Label();
    private final Label blaetter = new Label();
    private final javafx.scene.control.ComboBox<NachholenService.Ab> abWahl = new javafx.scene.control.ComboBox<>();
    private final SchalterZelle limit = new SchalterZelle(LernHeuteText.LIMIT_SCHALTER);
    private final Label grundZeile = new Label();
    private final Label limitZeile = new Label();
    private final Stage fenster = new Stage();

    private NachholenDialog(NachholenService service, Long profilId, Runnable nachVerschieben) {
        this.service = service;
        this.profilId = profilId;
        this.nachVerschieben = nachVerschieben;
    }

    static NachholenDialog zeigen(Window besitzer, NachholenService service, Long profilId, Runnable nachVerschieben) {
        NachholenDialog dialog = new NachholenDialog(service, profilId, nachVerschieben);
        dialog.aufbauen(besitzer);
        dialog.fenster.show();
        return dialog;
    }

    private void aufbauen(Window besitzer) {
        Label erklaerung = new Label(LernHeuteText.NACHHOLEN_ERKLAERUNG);
        erklaerung.setWrapText(true);
        erklaerung.setMinHeight(Region.USE_PREF_SIZE);
        tabelle.getColumns().add(spalte(LernHeuteText.SPALTE_MODUL, 150, v -> v.einheit().modul()));
        tabelle.getColumns().add(spalte(LernHeuteText.SPALTE_EINHEIT, 220, v -> v.einheit().titel()));
        tabelle.getColumns().add(spalte(LernHeuteText.SPALTE_GEPLANT, 130, v -> v.einheit().beginn().format(ALT)));
        TableColumn<NachholenService.Vorschlag, String> neu = spalte(LernHeuteText.SPALTE_NEU, 190,
                v -> v.neu() == null ? LernHeuteText.KEIN_PLATZ : v.neuBeginn().format(ALT) + (v.limitUeberschritten() ? " ⚠" : ""));
        neu.setCellFactory(s -> new TableCell<>() {
            @Override
            protected void updateItem(String text, boolean leer) {
                super.updateItem(text, leer);
                setText(leer ? null : text);
                NachholenService.Vorschlag v = leer || getTableRow() == null ? null : getTableRow().getItem();
                // orange: bleibt liegen (kein Platz) oder liegt über dem Tageslimit; bei leerer Zelle wird alles zurückgesetzt
                pseudoClassStateChanged(Formularbausteine.WARNFELD, v != null && (v.neu() == null || v.limitUeberschritten()));
            }
        });
        tabelle.getColumns().add(neu);
        tabelle.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        tabelle.setPlaceholder(new Label(LernHeuteText.NICHTS_ZU_VERTEILEN));
        VBox.setVgrow(tabelle, Priority.ALWAYS);
        keinPlatz.getStyleClass().add("lern-ueberfaellig"); // orange, mit ⚠ (nie nur Farbe)
        keinPlatz.setWrapText(true);
        keinPlatz.setMinHeight(Region.USE_PREF_SIZE);

        verschiebenGrund.setHinweis(LernHeuteText.NACHHOLEN_TIPP);
        verschieben.setOnAction(event -> fragenUndVerschieben());
        Button schliessen = new Button(LernHeuteText.SCHLIESSEN);
        schliessen.setOnAction(event -> fenster.close());
        HBox knoepfe = new HBox(10, verschiebenGrund, schliessen);
        knoepfe.setAlignment(Pos.CENTER_LEFT);
        blaetter.getStyleClass().add("lern-ueberfaellig"); // Blätter werden nie verschoben: nur der Hinweis "Frist vorbei"
        blaetter.setWrapText(true);
        blaetter.setMinHeight(Region.USE_PREF_SIZE);
        // Nachholen ab (Heute, Morgen, In 3 Tagen, In 1 Woche) und der Schalter "Tageslimit heute überschreiten" (nur bei Heute, Standard aus)
        abWahl.getItems().setAll(NachholenService.Ab.values());
        abWahl.setConverter(new javafx.util.StringConverter<>() {
            @Override
            public String toString(NachholenService.Ab ab) {
                return ab == null ? "" : LernHeuteText.abText(ab);
            }

            @Override
            public NachholenService.Ab fromString(String text) {
                return null;
            }
        });
        abWahl.setValue(NachholenService.Ab.HEUTE);
        abWahl.valueProperty().addListener((o, alt, neuAb) -> {
            limit.setGesperrt(neuAb == NachholenService.Ab.HEUTE ? null : LernHeuteText.LIMIT_TIPP);
            if (neuAb != NachholenService.Ab.HEUTE) {
                limit.setSelected(false);
            }
            neuLaden();
        });
        limit.setGesperrt(null);
        limit.selectedProperty().addListener((o, alt, an) -> neuLaden());
        Label abBeschriftung = Formularbausteine.beschriftung(LernHeuteText.AB_TITEL);
        HBox auswahl = new HBox(10, abBeschriftung, abWahl, limit);
        auswahl.setAlignment(Pos.CENTER_LEFT);
        grundZeile.getStyleClass().add("lern-ueberfaellig"); // orange, mit ⚠ (nie nur Farbe)
        grundZeile.setWrapText(true);
        grundZeile.setMinHeight(Region.USE_PREF_SIZE);
        limitZeile.getStyleClass().add("lern-ueberfaellig");
        limitZeile.setWrapText(true);
        limitZeile.setMinHeight(Region.USE_PREF_SIZE);
        VBox wurzel = new VBox(10, erklaerung, auswahl, tabelle, grundZeile, limitZeile, keinPlatz, blaetter, knoepfe);
        wurzel.setPadding(new Insets(15));
        Scene szene = new Scene(wurzel, 780, 480);
        szene.getStylesheets().add(getClass().getResource("/studienplaner.css").toExternalForm());
        fenster.setScene(szene);
        fenster.setTitle(LernHeuteText.NACHHOLEN_TITEL);
        fenster.initOwner(besitzer);
        fenster.initModality(Modality.WINDOW_MODAL);
        neuLaden();
    }

    private static TableColumn<NachholenService.Vorschlag, String> spalte(String titel, double breite,
                                                                        Function<NachholenService.Vorschlag, String> wert) {
        TableColumn<NachholenService.Vorschlag, String> s = new TableColumn<>(titel);
        s.setCellValueFactory(z -> new ReadOnlyStringWrapper(wert.apply(z.getValue())));
        s.setMinWidth(breite);
        s.setPrefWidth(breite);
        s.setSortable(false);
        s.setReorderable(false);
        return s;
    }

    private void neuLaden() {
        NachholenService.Ab ab = abWahl.getValue() == null ? NachholenService.Ab.HEUTE : abWahl.getValue();
        NachholenService.Vorschau vorschau = service.vorschau(profilId, ab, limit.isSelected());
        List<NachholenService.Vorschlag> vorschlaege = vorschau.vorschlaege();
        tabelle.getItems().setAll(vorschlaege);
        grundZeile.setText(vorschau.heuteGrund() == null ? "" : "⚠ " + LernHeuteText.heuteKeinPlatz(vorschau.heuteGrund()));
        Formularbausteine.sichtbar(grundZeile, vorschau.heuteGrund() != null);
        int ueber = (int) vorschlaege.stream().filter(NachholenService.Vorschlag::limitUeberschritten).count();
        limitZeile.setText(ueber == 0 ? "" : "⚠ " + LernHeuteText.limitWarnung(ueber));
        Formularbausteine.sichtbar(limitZeile, ueber > 0);
        int ohnePlatz = (int) vorschlaege.stream().filter(v -> v.neu() == null).count();
        keinPlatz.setText(ohnePlatz == 0 ? "" : "⚠ " + LernHeuteText.keinPlatzWarnung(ohnePlatz));
        Formularbausteine.sichtbar(keinPlatz, ohnePlatz > 0);
        int blatt = service.ueberfaelligeBlaetter(profilId);
        blaetter.setText(blatt == 0 ? "" : "⚠ " + LernHeuteText.blaetterHinweis(blatt));
        Formularbausteine.sichtbar(blaetter, blatt > 0);
        verschiebenGrund.setGrund(vorschlaege.isEmpty() ? LernHeuteText.NICHTS_ZU_VERTEILEN
                : vorschlaege.stream().anyMatch(v -> v.neu() != null) ? null : LernHeuteText.NICHTS_ZU_VERSCHIEBEN);
    }

    private void fragenUndVerschieben() {
        List<NachholenService.Vorschlag> mitPlatz = tabelle.getItems().stream().filter(v -> v.neu() != null).toList();
        if (mitPlatz.isEmpty() || !Formularbausteine.bestaetigen(LernHeuteText.NACHHOLEN_TITEL, LernHeuteText.frage(mitPlatz.size()), LernHeuteText.VERSCHIEBEN)) {
            return;
        }
        int anzahl = service.verschieben(profilId, mitPlatz);
        int ohnePlatz = tabelle.getItems().size() - mitPlatz.size();
        if (ohnePlatz > 0) {
            Statusband.zeigen(MeldungBox.Typ.WARNUNG, LernHeuteText.verschobenTeilweise(anzahl, ohnePlatz));
        } else {
            Statusband.zeigen(MeldungBox.Typ.ERFOLG, LernHeuteText.verschoben(anzahl));
        }
        neuLaden();
        nachVerschieben.run();
    }

    // ---------- für Tests ----------

    List<NachholenService.Vorschlag> zeilenFuerTest() {
        return List.copyOf(tabelle.getItems());
    }

    String platzhalterFuerTest() {
        return ((Label) tabelle.getPlaceholder()).getText();
    }

    String blaetterFuerTest() {
        return blaetter.isVisible() ? blaetter.getText() : "";
    }

    String keinPlatzFuerTest() {
        return keinPlatz.isVisible() ? keinPlatz.getText() : "";
    }

    javafx.scene.control.ComboBox<NachholenService.Ab> abWahlFuerTest() {
        return abWahl;
    }

    SchalterZelle limitFuerTest() {
        return limit;
    }

    String grundFuerTest() {
        return grundZeile.isVisible() ? grundZeile.getText() : "";
    }

    String limitWarnungFuerTest() {
        return limitZeile.isVisible() ? limitZeile.getText() : "";
    }

    Parent wurzelFuerTest() {
        return fenster.getScene().getRoot();
    }

    boolean verschiebenGesperrtFuerTest() {
        return verschieben.isDisabled();
    }

    Stage fensterFuerTest() {
        return fenster;
    }
}
