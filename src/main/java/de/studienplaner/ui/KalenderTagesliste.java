package de.studienplaner.ui;

import de.studienplaner.service.KalenderTermin;
import de.studienplaner.service.KalenderText;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;

import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * Tagesliste rechts neben der Monatsansicht (feste Breite 250): alle Termine des gewählten Tages,
 * chronologisch. ✎ und Doppelklick bearbeiten den ganzen Eintrag, ✕ löscht ihn. Die Liste rechnet nichts,
 * sie zeigt nur die KalenderTermine, die der Service geliefert hat.
 */
class KalenderTagesliste extends VBox {

    static final double BREITE = 250;

    private final Label ueberschrift = new Label();
    private final ListView<KalenderTermin> liste = new ListView<>();

    KalenderTagesliste(Consumer<KalenderTermin> bearbeiten, Consumer<KalenderTermin> loeschen) {
        ueberschrift.setFont(Font.font(null, FontWeight.BOLD, 14));
        ueberschrift.setWrapText(true);
        liste.setPlaceholder(new Label("Keine Einträge an diesem Tag."));
        liste.setCellFactory(l -> new ListCell<>() {
            private final Label zeit = new Label();
            private final Label titel = new Label();
            private final Label info = new Label();
            private final Button bearbeitenKnopf = Formularbausteine.symbolKnopf("✎", "Eintrag bearbeiten",
                    Formularbausteine.SYMBOL_GRAU);
            private final Button loeschenKnopf = Formularbausteine.symbolKnopf("✕", "Eintrag löschen",
                    Formularbausteine.SYMBOL_ROT);
            private final VBox inhalt;

            {
                zeit.setStyle("-fx-text-fill: #555555; -fx-font-size: 11px;");
                titel.setFont(Font.font(null, FontWeight.BOLD, 12));
                titel.setWrapText(true);
                info.setStyle(Formularbausteine.GRAUER_TEXT);
                info.setWrapText(true);
                Region abstand = new Region();
                HBox.setHgrow(abstand, Priority.ALWAYS);
                HBox kopf = new HBox(2, zeit, abstand, bearbeitenKnopf, loeschenKnopf);
                kopf.setAlignment(Pos.CENTER_LEFT);
                inhalt = new VBox(1, kopf, titel, info);
                bearbeitenKnopf.setOnAction(event -> bearbeiten.accept(getItem()));
                loeschenKnopf.setOnAction(event -> loeschen.accept(getItem()));
                setOnMouseClicked(event -> {
                    if (event.getClickCount() == 2 && !isEmpty()) {
                        bearbeiten.accept(getItem());
                    }
                });
                setPrefWidth(0); // die Zelle richtet sich nach der Listenbreite (Umbruch statt Bildlauf)
            }

            @Override
            protected void updateItem(KalenderTermin t, boolean leer) {
                super.updateItem(t, leer);
                if (leer || t == null) {
                    setGraphic(null);
                    return;
                }
                zeit.setText(KalenderText.tagesZeit(t));
                titel.setText(t.titel());
                // Nur vorhandene Teile: "Vorlesung · Hörsaal 3" (die Art steht immer).
                info.setText(KalenderText.infoZeile(t.art(), t.modulName(), t.ort()));
                setGraphic(inhalt);
            }
        });
        VBox.setVgrow(liste, Priority.ALWAYS);

        setSpacing(8);
        setPadding(new Insets(0));
        setMinWidth(BREITE);
        setPrefWidth(BREITE);
        setMaxWidth(BREITE);
        getChildren().addAll(ueberschrift, liste);
    }

    /** Zeigt den Tag mit seinen Terminen. */
    void zeigen(LocalDate tag, List<KalenderTermin> termine) {
        ueberschrift.setText(tag.getDayOfWeek().getDisplayName(TextStyle.FULL, Locale.GERMAN) + ", "
                + Datumsformat.datum(tag));
        liste.getItems().setAll(termine);
    }
}
