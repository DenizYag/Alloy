package de.studienplaner.ui;

import de.studienplaner.service.FinanzKategorien;
import javafx.scene.Node;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;

/**
 * Finanz-Kategorien als „Bubbles“ in ruhigen Farben (Runde 7: 30 Farben, CSS {@code kategorie-farbe-0} bis {@code -29}, keine zwei Kategorien
 * gleich; {@link FinanzKategorien#farben}). Dieselbe Kategorie hat überall dieselbe Farbe. Der Name steht immer dabei.
 */
final class KategorieFarbe {

    private static final String PRAEFIX = "kategorie-farbe-";

    /** Die Farben des gezeigten Profils; die Finanzseite setzt sie bei jedem Laden ({@link #zuordnen}). */
    private static java.util.Map<String, Integer> farben = java.util.Map.of();

    private KategorieFarbe() {
    }

    static void zuordnen(java.util.Map<String, Integer> neu) {
        farben = java.util.Map.copyOf(neu);
    }

    /** Gibt einem Knoten die Farbe der Kategorie (eine vorherige fällt weg); ohne Kategorie keine Farbe. */
    static void setzen(Node n, String kategorie) {
        n.getStyleClass().removeIf(c -> c.startsWith(PRAEFIX));
        if (kategorie != null && !kategorie.isBlank()) {
            // Runde 15: „Job ›“, „Job › Name“ und „Job (ohne Profil)“ tragen die Farbe von „Job“
            n.getStyleClass().add(PRAEFIX + FinanzKategorien.farbe(farben, de.studienplaner.service.JobKategorieAuswahl.kategorie(kategorie)));
        }
    }

    /** Die Einträge einer Auswahl als Bubbles; {@code ohneFarbe} (z. B. „Alle Kategorien“) bleibt schlicht. Das Feld selbst folgt dem Wert. */
    static void auswahl(ComboBox<String> box, String ohneFarbe) {
        box.setCellFactory(l -> new Zelle(ohneFarbe));
        box.setButtonCell(new Zelle(ohneFarbe));
        box.getStyleClass().add("kategorie-feld");
        box.valueProperty().addListener((o, a, n) -> setzen(box, n == null || n.equals(ohneFarbe) ? null : n));
    }

    private static final class Zelle extends ListCell<String> {
        private final String ohneFarbe;
        private final Label bubble = new Label();

        Zelle(String ohneFarbe) {
            this.ohneFarbe = ohneFarbe;
            bubble.getStyleClass().add("kategorie-bubble");
        }

        @Override
        protected void updateItem(String k, boolean leer) {
            super.updateItem(k, leer);
            if (leer || k == null) {
                setText(null);
                setGraphic(null);
                return;
            }
            if (k.equals(ohneFarbe)) {
                setText(k);
                setGraphic(null);
                return;
            }
            bubble.setText(k);
            setzen(bubble, k);
            setText(null);
            setGraphic(bubble);
        }
    }
}
