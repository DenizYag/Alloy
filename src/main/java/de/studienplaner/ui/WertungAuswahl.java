package de.studienplaner.ui;

import de.studienplaner.service.Sprache;

import de.studienplaner.service.Leistungseinheit;
import de.studienplaner.model.Wertung;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ListCell;
import javafx.scene.control.Tooltip;
import javafx.util.Duration;
import javafx.util.StringConverter;

import java.util.function.Function;

/**
 * Das Dropdown "Wertung": wie ein Modul in die Gesamtnote eingeht (Modulbereich- und Modul-Formular, Reiter "Wertungen" der
 * Prognose). Mit {@code mitNull} gibt es als ersten Eintrag den Wert null (Sprache.t("Wie der Bereich", "Same as area"), nur bei einem Modul in einem
 * Bereich). Ein Bereich hat immer eine Wertung, sein Dropdown hat keinen leeren Eintrag. Jeder Eintrag trägt seine Erklärung als
 * Tooltip, ohne Verzögerung.
 */
final class WertungAuswahl {

    static final String WIE_BEREICH = Sprache.t("Wie der Bereich", "Same as area");
    private static final String WIE_BEREICH_TIPP = de.studienplaner.service.WertungsHilfe.WIE_BEREICH_TIPP;

    private WertungAuswahl() {
    }

    /** Für die Formulare. @param mitBereich true beim Modul: erster Eintrag Sprache.t("Wie der Bereich", "Same as area") (null) und Standard */
    static ComboBox<Wertung> erstellen(boolean mitBereich) {
        return erstellen(w -> w == null ? WIE_BEREICH : w.getAnzeigename(), w -> w == null ? WIE_BEREICH : w.getKurzname(),
                WIE_BEREICH_TIPP, mitBereich);
    }

    /**
     * @param text     der Text eines Eintrags (null = der Eintrag ohne Wertung)
     * @param nullTipp Tooltip des Eintrags ohne Wertung
     * @param mitNull  gibt es den Eintrag ohne Wertung?
     */
    static ComboBox<Wertung> erstellen(Function<Wertung, String> text, String nullTipp, boolean mitNull) {
        return erstellen(text, text, nullTipp, mitNull);
    }

    /**
     * @param text      der Text eines Eintrags in der aufgeklappten Liste (mit Beispielen)
     * @param knopfText der kurze Text im geschlossenen Knopf (nie abgeschnitten)
     */
    static ComboBox<Wertung> erstellen(Function<Wertung, String> text, Function<Wertung, String> knopfText, String nullTipp,
                                       boolean mitNull) {
        ComboBox<Wertung> box = new ComboBox<>();
        if (mitNull) {
            box.getItems().add(null);
        }
        box.getItems().addAll(Wertung.values());
        box.setValue(mitNull ? null : Wertung.NORMAL);
        box.setConverter(new StringConverter<>() {
            @Override
            public String toString(Wertung wertung) {
                return text.apply(wertung);
            }

            @Override
            public Wertung fromString(String eingabe) {
                return null;
            }
        });
        box.setMaxWidth(Double.MAX_VALUE);
        box.setCellFactory(liste -> new ListCell<>() {
            @Override
            protected void updateItem(Wertung wertung, boolean leer) {
                super.updateItem(wertung, leer);
                setText(leer ? null : text.apply(wertung));
                setTooltip(leer ? null : tooltip(Leistungseinheit.text(wertung == null ? nullTipp : wertung.getErklaerung())));
            }
        });
        // Der Wert null gilt für die Zelle als leer: Der Text kommt deshalb aus dem Wert der Box.
        box.setButtonCell(new ListCell<>() {
            @Override
            protected void updateItem(Wertung wertung, boolean leer) {
                super.updateItem(wertung, leer);
                Wertung wert = box.getValue();
                setText(wert == null && !mitNull ? null : knopfText.apply(wert));
            }
        });
        // Das geschlossene Menü zeigt denselben Satz für den gewählten Eintrag.
        Tooltip gewaehlt = tooltip(satz(box.getValue(), nullTipp));
        box.valueProperty().addListener((o, alt, neu) -> gewaehlt.setText(satz(neu, nullTipp)));
        box.setTooltip(gewaehlt);
        return box;
    }

    private static String satz(Wertung wertung, String nullTipp) {
        return Leistungseinheit.text(wertung == null ? nullTipp : wertung.getErklaerung());
    }

    private static Tooltip tooltip(String text) {
        Tooltip tipp = TooltipFabrik.neu(text);
        tipp.setHideDelay(Duration.ZERO);
        tipp.setWrapText(true);
        tipp.setMaxWidth(320);
        return tipp;
    }
}
