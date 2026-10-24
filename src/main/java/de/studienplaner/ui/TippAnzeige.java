package de.studienplaner.ui;

import de.studienplaner.service.Navigationsziel;
import javafx.animation.FadeTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.StackPane;
import javafx.util.Duration;

import java.util.function.Consumer;

/**
 * Die freie Fläche der Leiste zwischen den Menüpunkten und dem Profil: zeigt einen kurzen Tipp, klein und gedämpft. Hat der Tipp
 * ein Ziel, ist er klickbar wie ein Text-Link (der Klick geht über den Rückruf an den einzigen Wechselweg der App). Der Tipp wird
 * nie abgeschnitten: Reicht der Platz nicht für die volle Länge, wird er ausgeblendet; der volle Text steht außerdem im Tooltip.
 * Ein Wechsel blendet den neuen Text in 150 ms ein. Der Tipp ist nicht fokussierbar (nicht in der Tab-Reihenfolge der Leiste).
 */
final class TippAnzeige extends StackPane {

    private static final Duration UEBERBLENDEN = Duration.millis(150);

    private final Label text = new Label();
    private final Tooltip tooltip = TooltipFabrik.neu("");
    private Navigationsziel ziel;
    private Consumer<Navigationsziel> beiKlick = z -> { };

    TippAnzeige() {
        getStyleClass().add("nav-tipp-bereich");
        // Die Fläche verlangt keinen Platz, sie nimmt nur, was die Leiste übrig lässt.
        setMinWidth(0);
        setPrefWidth(0);
        setAlignment(Pos.CENTER_LEFT);
        setPadding(new Insets(0, 12, 0, 12));
        text.getStyleClass().add("nav-tipp");
        text.setMinWidth(USE_PREF_SIZE);
        text.setMaxWidth(USE_PREF_SIZE);
        text.setFocusTraversable(false);
        text.setVisible(false);
        text.setOnMouseClicked(event -> {
            if (ziel != null) {
                beiKlick.accept(ziel);
            }
        });
        Tooltip.install(text, tooltip);
        getChildren().add(text);
    }

    /** Der Klick auf einen Tipp mit Ziel. */
    void beiKlick(Consumer<Navigationsziel> aktion) {
        this.beiKlick = aktion;
    }

    /** Zeigt einen Tipp; null blendet ihn aus. */
    void zeigen(String neuerText, Navigationsziel neuesZiel) {
        ziel = neuesZiel;
        boolean geaendert = neuerText != null && !neuerText.equals(text.getText());
        text.setText(neuerText == null ? "" : neuerText);
        tooltip.setText(neuerText == null ? "" : neuerText);
        text.getStyleClass().remove("nav-tipp-link");
        if (neuesZiel != null) {
            text.getStyleClass().add("nav-tipp-link");
        }
        // Ohne Ziel ist der Tipp reine Anzeige: Er fängt keine Mausereignisse der Leiste ab.
        text.setMouseTransparent(neuesZiel == null);
        if (neuerText == null) {
            text.setVisible(false);
        } else if (geaendert) {
            FadeTransition blende = new FadeTransition(UEBERBLENDEN, text);
            blende.setFromValue(0.0);
            blende.setToValue(1.0);
            blende.play();
        }
        requestLayout();
    }

    /** Passt die volle Länge in die freie Fläche? Sonst bleibt der Tipp unsichtbar (nie "…"). */
    @Override
    protected void layoutChildren() {
        double frei = getWidth() - getPadding().getLeft() - getPadding().getRight();
        text.setVisible(!text.getText().isEmpty() && text.prefWidth(-1) <= frei);
        super.layoutChildren();
    }

    Label textFuerTest() {
        return text;
    }
}
