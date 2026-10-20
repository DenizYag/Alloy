package de.studienplaner.ui;

import de.studienplaner.service.FristDringlichkeit.Frist;
import de.studienplaner.service.FristDringlichkeit.Stufe;
import javafx.scene.control.Label;

/**
 * Das Etikett (kleine Pille, 10 px, fett) vor der zweiten Zeile einer Frist oder Klausur: "FRIST", "KLAUSUR" mit der
 * Dringlichkeit. HEUTE: rot (#C62828, weißer Text, ⚠), MORGEN: orange (#EF6C00), BALD und SPAETER: grau mit Rand. Einen
 * sehr hellen roten Hintergrund (#FFEBEE) bekommt der ganze Eintrag bei HEUTE. Die Stufe berechnet der Service
 * (FristDringlichkeit), die UI färbt nur.
 */
final class FristEtikett {

    static final String HEUTE_HINTERGRUND = "#FFEBEE";

    private FristEtikett() {
    }

    /** Setzt Text und Farbe der Pille; ohne Frist ist sie unsichtbar. */
    static void anwenden(Label pille, Frist frist) {
        pille.setVisible(frist != null);
        pille.setManaged(frist != null);
        if (frist == null) {
            pille.setText("");
            return;
        }
        pille.setText(frist.etikett());
        String farbe = switch (frist.stufe()) {
            case UEBERFAELLIG -> "-fx-background-color: #B71C1C; -fx-text-fill: white;";
            case HEUTE -> "-fx-background-color: #C62828; -fx-text-fill: white;";
            case MORGEN -> "-fx-background-color: #EF6C00; -fx-text-fill: white;";
            case BALD, SPAETER -> "-fx-background-color: #F5F5F5; -fx-text-fill: #616161;"
                    + " -fx-border-color: #9E9E9E; -fx-border-radius: 8; -fx-border-width: 1;";
        };
        pille.setStyle("-fx-font-size: 10px; -fx-font-weight: bold; -fx-padding: 0 5 0 5; -fx-background-radius: 8; "
                + farbe);
    }

    static Label neu() {
        Label pille = new Label();
        anwenden(pille, null);
        return pille;
    }

    /** Hintergrund eines ganzen Eintrags: bei HEUTE sehr hell rot, sonst leer. */
    static String hintergrund(Frist frist) {
        return frist != null && frist.stufe() == Stufe.HEUTE ? "-fx-background-color: " + HEUTE_HINTERGRUND + ";" : "";
    }
}
