package de.studienplaner.ui;

import de.studienplaner.service.LernHeuteText;
import de.studienplaner.service.NachholenService;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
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
                v -> v.neu() == null ? LernHeuteText.KEIN_PLATZ : v.neuBeginn().format(ALT));
        neu.setCellFactory(s -> new TableCell<>() {
            @Override
            protected void updateItem(String text, boolean leer) {
                super.updateItem(text, leer);
                setText(leer ? null : text);
                NachholenService.Vorschlag v = leer || getTableRow() == null ? null : getTableRow().getItem();
                pseudoClassStateChanged(Formularbausteine.WARNFELD, v != null && v.neu() == null); // orange: bleibt liegen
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
        VBox wurzel = new VBox(10, erklaerung, tabelle, keinPlatz, blaetter, knoepfe);
        wurzel.setPadding(new Insets(15));
        Scene szene = new Scene(wurzel, 780, 420);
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
        List<NachholenService.Vorschlag> vorschlaege = service.vorschau(profilId);
        tabelle.getItems().setAll(vorschlaege);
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

    boolean verschiebenGesperrtFuerTest() {
        return verschieben.isDisabled();
    }

    Stage fensterFuerTest() {
        return fenster;
    }
}
