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
    private final javafx.scene.control.ComboBox<NachholenService.Ab> abWahl = new javafx.scene.control.ComboBox<>();
    private final SchalterZelle limit = new SchalterZelle(LernHeuteText.LIMIT_SCHALTER);
    private final Label limitHinweis = new Label(LernHeuteText.LIMIT_HINWEIS);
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
        // ohne Platz steht in der Zeile genau ein Grund (ein Satz mit Datum), vollständig: die Spalte nimmt den Rest der Breite, die Zelle bricht um, der Tooltip
        // zeigt den Volltext
        TableColumn<NachholenService.Vorschlag, String> neu = spalte(LernHeuteText.SPALTE_NEU, 330,
                v -> v.neu() == null ? (v.grund() == null ? LernHeuteText.KEIN_PLATZ : "⚠ " + v.grund()) : v.neuBeginn().format(ALT) + (v.limitUeberschritten() ? " ⚠" : ""));
        neu.setCellFactory(s -> new TableCell<>() {
            @Override
            protected void updateItem(String text, boolean leer) {
                super.updateItem(text, leer);
                setText(leer ? null : text);
                setWrapText(true);
                NachholenService.Vorschlag v = leer || getTableRow() == null ? null : getTableRow().getItem();
                setTooltip(v == null || v.neu() != null ? null : TooltipFabrik.neu(text));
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
        // Nachholen ab (Heute, Morgen, In 3 Tagen, In 1 Woche) und der Schalter "Tageslimit überschreiten" (für jede Wahl, Standard aus)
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
        abWahl.valueProperty().addListener((o, alt, neuAb) -> neuLaden());
        limit.setGesperrt(null);
        limitHinweis.getStyleClass().add("materialplan-hinweis");
        limitHinweis.setMinWidth(Region.USE_PREF_SIZE);
        limit.selectedProperty().addListener((o, alt, an) -> neuLaden());
        Label abBeschriftung = Formularbausteine.beschriftung(LernHeuteText.AB_TITEL);
        HBox auswahl = new HBox(10, abBeschriftung, abWahl, limit, limitHinweis);
        auswahl.setAlignment(Pos.CENTER_LEFT);
        grundZeile.getStyleClass().add("lern-ueberfaellig"); // orange, mit ⚠ (nie nur Farbe)
        grundZeile.setWrapText(true);
        grundZeile.setMinHeight(Region.USE_PREF_SIZE);
        limitZeile.getStyleClass().add("lern-ueberfaellig");
        limitZeile.setWrapText(true);
        limitZeile.setMinHeight(Region.USE_PREF_SIZE);
        VBox wurzel = new VBox(10, erklaerung, auswahl, tabelle, grundZeile, limitZeile, keinPlatz, knoepfe);
        wurzel.setPadding(new Insets(15));
        Scene szene = new Scene(wurzel, 920, 480); // Platz für die Spalte "Neuer Platz" mit dem Grund (330) neben den festen Spalten (500)
        szene.getStylesheets().add(getClass().getResource("/studienplaner.css").toExternalForm());
        fenster.setScene(szene);
        FensterRahmen.einrichten(fenster); // Runde 15: eigene Titelleiste statt der Windows-Leiste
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
        // unten höchstens eine Sammelzeile (LernHeuteText.sammelzeile); der Grund je Einheit steht in ihrer Zeile
        int ueber = (int) vorschlaege.stream().filter(NachholenService.Vorschlag::limitUeberschritten).count();
        int ohnePlatz = (int) vorschlaege.stream().filter(v -> v.neu() == null).count();
        String sammel = LernHeuteText.sammelzeile(ohnePlatz, ueber, vorschau.heuteGrund());
        Label gezeigt = ohnePlatz > 0 ? keinPlatz : ueber > 0 ? limitZeile : grundZeile;
        for (Label zeile : List.of(keinPlatz, limitZeile, grundZeile)) {
            zeile.setText(zeile == gezeigt && sammel != null ? sammel : "");
            Formularbausteine.sichtbar(zeile, zeile == gezeigt && sammel != null);
        }
        Formularbausteine.sichtbar(limitHinweis, limit.isSelected());
        verschiebenGrund.setGrund(vorschlaege.isEmpty() ? LernHeuteText.NICHTS_ZU_VERTEILEN
                : vorschlaege.stream().anyMatch(v -> v.neu() != null) ? null : LernHeuteText.NICHTS_ZU_VERSCHIEBEN);
    }

    private void fragenUndVerschieben() {
        List<NachholenService.Vorschlag> mitPlatz = tabelle.getItems().stream().filter(v -> v.neu() != null).toList();
        if (mitPlatz.isEmpty() || !Formularbausteine.bestaetigen(LernHeuteText.frage(mitPlatz.size()), "", LernHeuteText.VERSCHIEBEN)) {
            return;
        }
        int anzahl;
        try {
            anzahl = service.verschieben(profilId, mitPlatz);
        } catch (IllegalArgumentException gesperrt) { // Fenster eines Material-Stücks (Kalender-Sperre): nichts verschoben, Blase am Knopf
            FehlerKonzept.amKnopf(gesperrt.getMessage(), verschieben);
            return;
        }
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
