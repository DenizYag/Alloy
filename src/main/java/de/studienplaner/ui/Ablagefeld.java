package de.studienplaner.ui;

import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.VBox;

import java.io.File;
import java.util.List;
import java.util.function.Consumer;

/**
 * Ein sichtbares Feld für jeden Datei-Import: gestrichelter Rahmen von Anfang an, in der Mitte „Datei hierher ziehen“ und darunter, welche
 * Dateien passen. Ziehen und Ablegen läuft über {@link DateiZiehen} (blauer Rahmen, solange eine passende Datei darüber ist); ein Klick oder
 * Enter öffnet die Dateiauswahl. Das Feld ist zugleich der Ort für Fehler des Imports ({@code FehlerKonzept.amKnopf}).
 */
final class Ablagefeld extends VBox {

    static final double BREITE = 300;
    static final String ZIEHEN = de.studienplaner.service.Sprache.t("Datei hierher ziehen oder klicken", "Drag a file here or click");

    /**
     * @param was       wofür, z. B. „Training importieren“ (fett oben)
     * @param formate   welche Dateien, z. B. „CSV oder JSON, z. B. Liftosaur-Export“
     * @param endungen  angenommene Endungen (klein, mit Punkt)
     * @param waehlen   öffnet die Dateiauswahl
     * @param ablegen   bekommt die abgelegten passenden Dateien
     */
    Ablagefeld(String was, String formate, List<String> endungen, Runnable waehlen, Consumer<List<File>> ablegen) {
        Label titel = new Label(was);
        titel.getStyleClass().add("ablagefeld-was");
        Label symbol = new Label("⇩");
        symbol.getStyleClass().add("ablagefeld-symbol");
        Label ziehen = new Label(ZIEHEN);
        ziehen.getStyleClass().add("ablagefeld-titel");
        javafx.scene.layout.HBox mitte = new javafx.scene.layout.HBox(6, symbol, ziehen);
        mitte.setAlignment(Pos.CENTER);
        Label art = new Label(formate);
        art.getStyleClass().add("ablagefeld-formate");
        art.setWrapText(true);
        art.setTextAlignment(javafx.scene.text.TextAlignment.CENTER);
        getChildren().addAll(titel, mitte, art);
        this.ziehen = ziehen;
        setSpacing(4);
        setAlignment(Pos.CENTER);
        getStyleClass().add("ablagefeld");
        setPrefWidth(BREITE);
        setMaxWidth(BREITE);
        setMinHeight(USE_PREF_SIZE);
        setFocusTraversable(true);
        setOnMouseClicked(e -> waehlen.run());
        setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ENTER || e.getCode() == KeyCode.SPACE) {
                waehlen.run();
                e.consume();
            }
        });
        DateiZiehen.einrichten(this, endungen, ablegen);
    }

    private final Label ziehen;

    /** Während ein langer Import läuft: Feld gesperrt, statt „Datei hierher ziehen“ steht „Wird gelesen“. */
    void beschaeftigt(boolean ja) {
        setDisable(ja);
        ziehen.setText(ja ? LESEN : ZIEHEN);
    }

    static final String LESEN = de.studienplaner.service.Sprache.t("Wird gelesen, bitte warten", "Reading, please wait");

    /** Wie oben, aber so breit wie der Platz (zum Beispiel in einer Spalte der Übersicht). */
    Ablagefeld breit() {
        setPrefWidth(USE_COMPUTED_SIZE);
        setMaxWidth(Double.MAX_VALUE);
        return this;
    }
}
