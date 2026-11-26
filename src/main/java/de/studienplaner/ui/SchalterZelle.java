package de.studienplaner.ui;

import de.studienplaner.service.SchalterText;
import javafx.animation.TranslateTransition;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.css.PseudoClass;
import javafx.geometry.Pos;
import javafx.scene.AccessibleRole;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.util.Duration;

/**
 * Der EINE Schalter der App für reine Ein/Aus-Einstellungen (Optionen und Schalter in Formularen): ein Schieber, Knopf rechts = AN,
 * Knopf links = AUS, mit "An" oder "Aus" daneben und optional einer Beschriftung davor. Bedienung per Klick und Leertaste, der Fokus
 * ist sichtbar. Farben und Maße stehen nur in {@code studienplaner.css} (Klassen {@code schalter-*}); hier liegt nur das Verhalten.
 * Tabellen-Haken ({@link HakenSpalte}) und Auswahl in Listen bleiben Haken. Die Schnittstelle ähnelt der einer CheckBox
 * ({@link #isSelected}, {@link #setSelected}, {@link #selectedProperty}), damit Formulare einfach umsteigen.
 */
final class SchalterZelle extends HBox {

    /** Die Gleit-Animation des Knopfs in Millisekunden. */
    static final int ANIMATION_MS = 150;
    /** Zentral abschaltbar (später aus der Einstellung "Animationen aus"): false = der Knopf springt. */
    static boolean animation = true;

    private static final PseudoClass AN = PseudoClass.getPseudoClass("an");
    private static final PseudoClass GESPERRT = PseudoClass.getPseudoClass("gesperrt");
    /** Der Grund, warum der Schalter gerade nichts schaltet (Blase beim Klick); null = schaltbar. */
    private String sperrGrund;

    private final BooleanProperty selected = new SimpleBooleanProperty(false);
    private final Label beschriftung = new Label();
    private final StackPane spur = new StackPane();
    private final Region knopf = new Region();
    private final Label zustandText = new Label();
    private TranslateTransition gleiten;

    SchalterZelle() {
        this(null);
    }

    /** @param text die Beschriftung vor dem Schalter; null oder leer = nur der Schalter mit "An"/"Aus" */
    SchalterZelle(String text) {
        getStyleClass().add("schalter-zelle");
        setAlignment(Pos.CENTER_LEFT);
        setFillHeight(false); // der Schalter behält seine Höhe aus dem CSS, auch in einer hohen Zeile
        setFocusTraversable(true);
        setAccessibleRole(AccessibleRole.TOGGLE_BUTTON);

        beschriftung.getStyleClass().add("schalter-beschriftung");
        beschriftung.setMinWidth(Region.USE_PREF_SIZE);
        setText(text);

        spur.getStyleClass().add("schalter-spur");
        spur.setAlignment(Pos.CENTER_LEFT);
        spur.setMinWidth(Region.USE_PREF_SIZE);
        spur.setMaxWidth(Region.USE_PREF_SIZE);
        knopf.getStyleClass().add("schalter-knopf");
        knopf.setMinSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        knopf.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        spur.getChildren().add(knopf);
        zustandText.getStyleClass().add("schalter-text");
        zustandText.setMinWidth(Region.USE_PREF_SIZE);
        getChildren().addAll(spur, zustandText);

        selected.addListener((o, alt, neu) -> aktualisieren(true));
        // Die Strecke des Knopfs ergibt sich aus der Breite der Spur (aus dem CSS); sobald sie feststeht, sitzt der Knopf ohne Animation.
        spur.widthProperty().addListener((o, alt, neu) -> positionieren(false));
        knopf.widthProperty().addListener((o, alt, neu) -> positionieren(false));
        addEventHandler(MouseEvent.MOUSE_CLICKED, event -> {
            if (event.getButton() == MouseButton.PRIMARY) {
                requestFocus();
                umschalten();
                event.consume();
            }
        });
        addEventHandler(KeyEvent.KEY_PRESSED, event -> {
            if (event.getCode() == KeyCode.SPACE) {
                umschalten();
                event.consume();
            }
        });
        aktualisieren(false);
    }

    /** Die kompakte Form für Tabellenzellen (CSS-Klasse schalter-klein): kleinere Spur und Schrift, kein Innenabstand. */
    SchalterZelle klein() {
        getStyleClass().add("schalter-klein");
        return this;
    }

    BooleanProperty selectedProperty() {
        return selected;
    }

    boolean isSelected() {
        return selected.get();
    }

    void setSelected(boolean an) {
        selected.set(an);
    }

    /** Wie ein Klick oder die Leertaste (für Tests und Code). */
    void fire() {
        if (!isDisabled()) {
            umschalten();
        }
    }

    /** Die Beschriftung vor dem Schalter (ändert sich zum Beispiel mit der Art im Formular); leer = keine. */
    void setText(String text) {
        boolean da = text != null && !text.isBlank();
        beschriftung.setText(da ? text : "");
        if (da && !getChildren().contains(beschriftung)) {
            getChildren().add(0, beschriftung);
        } else if (!da) {
            getChildren().remove(beschriftung);
        }
        aktualisieren(false);
    }

    String getText() {
        return beschriftung.getText();
    }

    /** Lange Beschriftungen umbrechen statt abzuschneiden. */
    void setWrapText(boolean umbrechen) {
        beschriftung.setWrapText(umbrechen);
        beschriftung.setMinWidth(umbrechen ? 0 : Region.USE_PREF_SIZE);
    }

    void setTooltip(Tooltip tooltip) {
        Tooltip.install(this, tooltip);
    }

    /** Der Text neben dem Schalter: "An" oder "Aus". */
    String zustandText() {
        return zustandText.getText();
    }

    Label beschriftungFuerTest() {
        return beschriftung;
    }

    Region knopfFuerTest() {
        return knopf;
    }

    StackPane spurFuerTest() {
        return spur;
    }

    /**
     * Grau, aber klickbar: Ein Klick (oder die Leertaste) schaltet nichts, sondern zeigt {@code grund} als Sprechblase am Schalter
     * ({@link FehlerKonzept#amKnopf}); der Zustand bleibt, wie er ist. {@code null} oder leer = wieder ein normaler Schalter.
     */
    void setGesperrt(String grund) {
        sperrGrund = grund == null || grund.isBlank() ? null : grund;
        pseudoClassStateChanged(GESPERRT, sperrGrund != null);
    }

    boolean istGesperrt() {
        return sperrGrund != null;
    }

    private void umschalten() {
        if (sperrGrund != null) {
            FehlerKonzept.amKnopf(sperrGrund, this);
            return;
        }
        selected.set(!selected.get());
    }

    private void aktualisieren(boolean animiert) {
        boolean an = selected.get();
        pseudoClassStateChanged(AN, an);
        spur.pseudoClassStateChanged(AN, an);
        zustandText.setText(an ? SchalterText.AN : SchalterText.AUS);
        setAccessibleText((getText().isEmpty() ? "" : getText() + ": ") + zustandText.getText());
        positionieren(animiert);
    }

    /** Knopf rechts = AN, links = AUS. */
    private void positionieren(boolean animiert) {
        double strecke = strecke();
        double ziel = selected.get() ? strecke : 0;
        if (gleiten != null) {
            gleiten.stop();
        }
        if (!animiert || !animation || !Bewegung.an.getAsBoolean() || getScene() == null) {
            knopf.setTranslateX(ziel);
            return;
        }
        gleiten = new TranslateTransition(Duration.millis(ANIMATION_MS), knopf);
        gleiten.setToX(ziel);
        gleiten.play();
    }

    /** Der Weg des Knopfs von ganz links nach ganz rechts: Innenbreite der Spur minus Knopfbreite. */
    private double strecke() {
        double innen = spur.getWidth() - spur.getPadding().getLeft() - spur.getPadding().getRight();
        return Math.max(0, innen - knopf.getWidth());
    }
}
