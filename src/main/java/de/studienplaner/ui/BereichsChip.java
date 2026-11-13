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
        chip.setTooltip(TooltipFabrik.geteilt(name));
        return chip;
    }

    // Ein eigenes, nie gezeigtes Fenster-Inhalt zum Messen: Der Chip bekommt darin die Schrift und den Innenabstand aus studienplaner.css.
    private static javafx.scene.layout.StackPane messWurzel;

    /** Die Breite, die der Chip mit diesem Namen braucht (Schrift, Innenabstand und Rand aus der CSS); nur im FX-Thread. */
    static double breite(String name) {
        if (messWurzel == null) {
            messWurzel = new javafx.scene.layout.StackPane(); // die Wurzel (.root) gibt die Schrift der App weiter
            javafx.scene.Scene szene = new javafx.scene.Scene(messWurzel);
            szene.getStylesheets().add(BereichsChip.class.getResource("/studienplaner.css").toExternalForm());
        }
        Label chip = neu(name, null);
        messWurzel.getChildren().setAll(chip);
        chip.applyCss();
        double breite = Math.ceil(chip.prefWidth(-1));
        messWurzel.getChildren().clear();
        return breite;
    }

    /** Die Breite des Chips für das längste Wort des Namens: so schmal darf eine Spalte mit umbrechendem Chip werden, ohne dass etwas gekürzt wird. */
    static double wortBreite(String name) {
        return name == null ? 0 : java.util.Arrays.stream(name.split("\\s+")).mapToDouble(BereichsChip::breite).max().orElse(0);
    }

    /** Tabellenspalte, die Name und Farbe aus der Zeile liest und den Chip zeigt (linksbündig, nicht sortierbar). */
    static <S> TableColumn<S, S> spalte(String titel, Function<S, String> name, Function<S, String> farbe) {
        return spalte(titel, name, farbe, false);
    }

    /**
     * Wie oben; mit {@code umbrechen} bricht ein langer Name im Chip um (die Zeile wird höher), statt gekürzt zu werden: für die wachsende Spalte "Bereich" im
     * Klausur-Planer (Nachbesserung 6), deren Breite mindestens {@link #wortBreite} ist.
     */
    static <S> TableColumn<S, S> spalte(String titel, Function<S, String> name, Function<S, String> farbe, boolean umbrechen) {
        TableColumn<S, S> spalte = Formularbausteine.spalte(titel, zeile -> zeile);
        spalte.setSortable(false);
        spalte.setCellFactory(s -> new TableCell<>() {
            // Name und Farbe des Chips, der gerade in der Zelle steht: Ändert sich nichts, bleibt der Chip (kein neuer Knoten, kein neues CSS)
            private String gezeigt;

            @Override
            protected void updateItem(S zeile, boolean leer) {
                super.updateItem(zeile, leer);
                setText(null);
                setAlignment(Pos.CENTER_LEFT);
                if (leer || zeile == null) {
                    gezeigt = null;
                    setGraphic(null);
                    return;
                }
                String chipName = name.apply(zeile);
                String chipFarbe = farbe.apply(zeile);
                String neu = chipName + '\u0000' + chipFarbe;
                if (getGraphic() == null || !neu.equals(gezeigt)) {
                    Label chip = neu(chipName, chipFarbe);
                    if (umbrechen) {
                        chip.setWrapText(true);
                        chip.setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE); // die Zeile wächst mit, statt die zweite Zeile zu kürzen
                    }
                    setGraphic(chip);
                    gezeigt = neu;
                }
            }
        });
        return spalte;
    }
}
