package de.studienplaner.ui;

import de.studienplaner.service.TippText.Teil;
import javafx.animation.FadeTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.StackPane;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Die freie Fläche der Leiste zwischen den Menüpunkten und dem Profil: zeigt einen kurzen Tipp, klein und gedämpft. Der Tipp ist ein
 * Textfluss; einzelne Wörter darin sind Text-Links (Farbe aus dem Token, beim Darüberfahren unterstrichen, Zeiger) mit eigenem Ziel,
 * der übrige Text ist nicht klickbar. Der Tipp wird nie abgeschnitten: Reicht der Platz nicht für die volle Länge, wird er
 * ausgeblendet (die Leiste wählt dann einen anderen, der passt); der volle Text steht außerdem im Tooltip. Ein neuer Tipp blendet
 * in 200 ms ein. Der Tipp ist nicht fokussierbar (nicht in der Tab-Reihenfolge der Leiste). Steht die Maus darüber, meldet die
 * Anzeige es (die Diashow pausiert, damit man ein Wort anklicken kann).
 */
final class TippAnzeige extends StackPane {

    private static final Duration UEBERBLENDEN = Duration.millis(200);

    private final TextFlow fluss = new TextFlow();
    // Misst die Länge eines Kandidaten (unsichtbar, mit demselben CSS wie der gezeigte Tipp).
    private final TextFlow messFluss = new TextFlow();
    private final Tooltip tooltip = TooltipFabrik.neu("");
    private Consumer<Teil> beiLink = teil -> { };
    private Consumer<Boolean> beiMaus = ueber -> { };
    private Runnable beiBreite = () -> { };

    TippAnzeige() {
        getStyleClass().add("nav-tipp-bereich");
        // Die Fläche verlangt keinen Platz, sie nimmt nur, was die Leiste übrig lässt.
        setMinWidth(0);
        setPrefWidth(0);
        setAlignment(Pos.CENTER_LEFT);
        setPadding(new Insets(0, 12, 0, 12));
        fluss.getStyleClass().add("nav-tipp");
        fluss.setMinWidth(USE_PREF_SIZE);
        fluss.setMaxWidth(USE_PREF_SIZE);
        fluss.setFocusTraversable(false);
        fluss.setVisible(false);
        fluss.setOnMouseEntered(event -> beiMaus.accept(true));
        fluss.setOnMouseExited(event -> beiMaus.accept(false));
        messFluss.getStyleClass().add("nav-tipp");
        messFluss.setManaged(false);
        messFluss.setVisible(false);
        messFluss.setMouseTransparent(true);
        Tooltip.install(fluss, tooltip);
        getChildren().addAll(messFluss, fluss);
        widthProperty().addListener((o, vorher, jetzt) -> beiBreite.run());
    }

    /** Der Klick auf ein Link-Wort im Tipp. */
    void beiLink(Consumer<Teil> aktion) {
        this.beiLink = aktion;
    }

    /** Die Maus steht über dem Tipp (true) oder hat ihn verlassen (false). */
    void beiMaus(Consumer<Boolean> aktion) {
        this.beiMaus = aktion;
    }

    /** Die freie Breite hat sich geändert (ein Tipp, der nicht mehr passt, wird ersetzt). */
    void beiBreite(Runnable aktion) {
        this.beiBreite = aktion;
    }

    private static List<Text> knoten(List<Teil> teile, Consumer<Teil> beiKlick) {
        List<Text> liste = new ArrayList<>();
        for (Teil teil : teile) {
            Text text = new Text(teil.text());
            text.getStyleClass().add("nav-tipp-text");
            if (teil.istLink()) {
                text.getStyleClass().add("nav-tipp-link");
                text.setOnMouseClicked(event -> beiKlick.accept(teil));
            }
            liste.add(text);
        }
        return liste;
    }

    /** Passt der Tipp in die freie Breite? Gemessen wird in einem unsichtbaren Textfluss, der gezeigte Tipp bleibt unberührt. */
    boolean passt(List<Teil> teile) {
        messFluss.getChildren().setAll(knoten(teile, t -> { }));
        messFluss.applyCss();
        return messFluss.prefWidth(-1) <= frei();
    }

    private double frei() {
        return getWidth() - getPadding().getLeft() - getPadding().getRight();
    }

    /** Zeigt einen Tipp; null blendet ihn aus. */
    void zeigen(List<Teil> teile, String voll) {
        boolean neu = teile != null && !voll.equals(tooltip.getText());
        fluss.getChildren().setAll(teile == null ? List.of() : knoten(teile, beiLink));
        tooltip.setText(teile == null ? "" : voll);
        if (teile == null) {
            fluss.setVisible(false);
        } else if (neu) {
            FadeTransition blende = new FadeTransition(UEBERBLENDEN, fluss);
            blende.setFromValue(0.0);
            blende.setToValue(1.0);
            blende.play();
        }
        requestLayout();
    }

    /** Sicherheitsnetz: Was nicht ganz hineinpasst, bleibt unsichtbar (nie "…"). */
    @Override
    protected void layoutChildren() {
        fluss.setVisible(!fluss.getChildren().isEmpty() && fluss.prefWidth(-1) <= frei());
        super.layoutChildren();
    }

    TextFlow flussFuerTest() {
        return fluss;
    }

    /** Das Wort-Textstück mit diesem Text (nur für Tests). */
    Text wortFuerTest(String wort) {
        return fluss.getChildren().stream().map(k -> (Text) k).filter(t -> t.getText().equals(wort)).findFirst().orElseThrow();
    }

    String textFuerTest() {
        StringBuilder text = new StringBuilder();
        fluss.getChildren().forEach(k -> text.append(((Text) k).getText()));
        return text.toString();
    }
}
