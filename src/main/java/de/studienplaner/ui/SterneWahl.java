package de.studienplaner.ui;

import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.css.PseudoClass;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.SVGPath;

import java.util.ArrayList;
import java.util.List;

/**
 * 1 bis 5 Sterne zum Anklicken (Schlafqualität): Darüberfahren zeigt, wie viele es wären; ein Klick setzt; ein Klick auf denselben Stern nimmt die
 * Angabe zurück (keine Angabe). Tastatur: ← → ändern, Entf löscht. Wert null = keine Angabe. Farben in der CSS (sterne-*).
 */
final class SterneWahl extends HBox {

    private static final String STERN = "M12 2.5l2.9 6 6.6.9-4.8 4.6 1.2 6.5L12 17.4l-5.9 3.1 1.2-6.5-4.8-4.6 6.6-.9z";
    private static final PseudoClass AN = PseudoClass.getPseudoClass("an");

    private final ObjectProperty<Integer> wert = new SimpleObjectProperty<>();
    private final List<SVGPath> sterne = new ArrayList<>();

    SterneWahl() {
        super(2);
        setAlignment(Pos.CENTER_LEFT);
        getStyleClass().add("sterne-wahl");
        setFocusTraversable(true);
        for (int i = 1; i <= 5; i++) {
            int n = i;
            SVGPath s = new SVGPath();
            s.setContent(STERN);
            s.getStyleClass().add("stern");
            StackPane platz = new StackPane(s);
            platz.setCursor(Cursor.HAND);
            javafx.scene.control.Tooltip.install(platz, TooltipFabrik.geteilt(n + (n == 1 ? " Stern" : " Sterne")));
            platz.setOnMouseEntered(e -> zeigen(n));
            platz.setOnMouseExited(e -> zeigen(wert.get() == null ? 0 : wert.get()));
            platz.setOnMouseClicked(e -> {
                wert.set(Integer.valueOf(n).equals(wert.get()) ? null : n);
                requestFocus();
            });
            sterne.add(s);
            getChildren().add(platz);
        }
        setOnKeyPressed(e -> {
            int jetzt = wert.get() == null ? 0 : wert.get();
            if (e.getCode() == KeyCode.RIGHT) {
                wert.set(Math.min(5, jetzt + 1));
            } else if (e.getCode() == KeyCode.LEFT) {
                wert.set(jetzt <= 1 ? null : jetzt - 1);
            } else if (e.getCode() == KeyCode.DELETE || e.getCode() == KeyCode.BACK_SPACE) {
                wert.set(null);
            } else {
                return;
            }
            e.consume();
        });
        wert.addListener((o, a, n) -> zeigen(n == null ? 0 : n));
        zeigen(0);
    }

    private void zeigen(int anzahl) {
        for (int i = 0; i < sterne.size(); i++) {
            sterne.get(i).pseudoClassStateChanged(AN, i < anzahl);
        }
    }

    ObjectProperty<Integer> wertProperty() {
        return wert;
    }

    Integer getWert() {
        return wert.get();
    }

    void setWert(Integer w) {
        wert.set(w == null || w < 1 || w > 5 ? null : w);
    }
}
