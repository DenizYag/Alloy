package de.studienplaner.ui;

import de.studienplaner.model.Wertung;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ListCell;
import javafx.scene.control.Tooltip;
import javafx.util.Duration;
import javafx.util.StringConverter;

/**
 * Das Dropdown "Wertung" (Modulbereich- und Modul-Formular): wie ein Modul in die Gesamtnote eingeht.
 * Beim Modul gibt es zusätzlich "Wie der Bereich" (Wert null). Jeder Eintrag trägt seine Erklärung als Tooltip.
 */
final class WertungAuswahl {

    static final String WIE_BEREICH = "Wie der Bereich";
    private static final String WIE_BEREICH_TIPP =
            "Das Modul übernimmt die Wertung seines Bereichs.";

    private WertungAuswahl() {
    }

    /** @param mitBereich true beim Modul: erster Eintrag "Wie der Bereich" (null) und Standard */
    static ComboBox<Wertung> erstellen(boolean mitBereich) {
        ComboBox<Wertung> box = new ComboBox<>();
        if (mitBereich) {
            box.getItems().add(null);
        }
        box.getItems().addAll(Wertung.values());
        box.setValue(mitBereich ? null : Wertung.NORMAL);
        box.setConverter(new StringConverter<>() {
            @Override
            public String toString(Wertung wertung) {
                return wertung == null ? WIE_BEREICH : wertung.getAnzeigename();
            }

            @Override
            public Wertung fromString(String text) {
                return null;
            }
        });
        box.setMaxWidth(Double.MAX_VALUE);
        box.setCellFactory(liste -> new ListCell<>() {
            @Override
            protected void updateItem(Wertung wertung, boolean leer) {
                super.updateItem(wertung, leer);
                setText(leer ? null : (wertung == null ? WIE_BEREICH : wertung.getAnzeigename()));
                setTooltip(leer ? null : tooltip(wertung == null ? WIE_BEREICH_TIPP : wertung.getErklaerung()));
            }
        });
        // Der Wert null ("Wie der Bereich") gilt für die Zelle als leer: Der Text kommt deshalb aus dem Wert der Box.
        box.setButtonCell(new ListCell<>() {
            @Override
            protected void updateItem(Wertung wertung, boolean leer) {
                super.updateItem(wertung, leer);
                Wertung wert = box.getValue();
                setText(wert == null ? (mitBereich ? WIE_BEREICH : null) : wert.getAnzeigename());
            }
        });
        // Das geschlossene Menü zeigt denselben Satz für den gewählten Eintrag.
        Tooltip gewaehlt = tooltip("");
        box.valueProperty().addListener((o, alt, neu) -> gewaehlt.setText(satz(neu)));
        gewaehlt.setText(satz(box.getValue()));
        box.setTooltip(gewaehlt);
        return box;
    }

    private static String satz(Wertung wertung) {
        return wertung == null ? WIE_BEREICH_TIPP : wertung.getErklaerung();
    }

    private static Tooltip tooltip(String text) {
        Tooltip tipp = new Tooltip(text);
        tipp.setShowDelay(Duration.ZERO);
        tipp.setHideDelay(Duration.ZERO);
        tipp.setShowDuration(Duration.seconds(30));
        tipp.setWrapText(true);
        tipp.setMaxWidth(320);
        return tipp;
    }
}
