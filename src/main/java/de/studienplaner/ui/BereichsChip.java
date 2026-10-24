package de.studienplaner.ui;

import de.studienplaner.service.BereichsFarbe;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;

import java.util.function.Function;

/**
 * Der EINE Baustein für die Bereichsfarbe: der Name des Bereichs als dezenter Chip. Farben stehen nur in
 * {@code studienplaner.css} (Klassen {@code bereich-chip-<schluessel>}); wer einen Bereich zeigt, nimmt diesen Chip.
 */
final class BereichsChip {

    private BereichsChip() {
    }

    /** Der Chip; ohne Namen (kein Bereich) ein schlichtes "–". Ein zu langer Name wird gekürzt, der Tooltip zeigt ihn ganz. */
    static Label neu(String name, String farbSchluessel) {
        if (name == null || name.isBlank()) {
            return new Label("–");
        }
        Label chip = new Label(name);
        chip.getStyleClass().add("bereich-chip");
        // Die Klasse liefert Grund und Rand; ohne bekannte Farbe das neutrale Grau.
        chip.getStyleClass().add((farbSchluessel == null ? BereichsFarbe.GRAU : BereichsFarbe.wirksam(farbSchluessel, 0)).cssKlasse());
        chip.setMinWidth(0);
        chip.setTooltip(TooltipFabrik.neu(name));
        return chip;
    }

    /** Tabellenspalte, die Name und Farbe aus der Zeile liest und den Chip zeigt (linksbündig, nicht sortierbar). */
    static <S> TableColumn<S, S> spalte(String titel, Function<S, String> name, Function<S, String> farbe) {
        TableColumn<S, S> spalte = Formularbausteine.spalte(titel, zeile -> zeile);
        spalte.setSortable(false);
        spalte.setCellFactory(s -> new TableCell<>() {
            @Override
            protected void updateItem(S zeile, boolean leer) {
                super.updateItem(zeile, leer);
                setText(null);
                setAlignment(Pos.CENTER_LEFT);
                setGraphic(leer || zeile == null ? null : neu(name.apply(zeile), farbe.apply(zeile)));
            }
        });
        return spalte;
    }
}
