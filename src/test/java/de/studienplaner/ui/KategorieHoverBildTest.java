package de.studienplaner.ui;

import javafx.application.Platform;
import javafx.css.PseudoClass;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.skin.ComboBoxListViewSkin;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Text;
import javafx.stage.Stage;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static de.studienplaner.ui.ImportAblaufTest.imFx;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Runde 13c: Die farbigen Kategorie-Chips der Finanzen bleiben unter der Maus und mit Fokus lesbar (mindestens 4,5 : 1), in der Tabellenzelle
 * (bearbeitbare Auswahl „kategorie-wahl“) und im geöffneten Popup der Auswahl. Gerechnet wird mit der gerenderten Textfarbe und der Fläche darunter.
 */
@org.junit.jupiter.api.Tag("ui")
class KategorieHoverBildTest {

    static {
        try {
            Platform.startup(() -> { });
            Platform.setImplicitExit(false);
        } catch (IllegalStateException schonGestartet) {
            // Toolkit läuft schon
        }
    }

    private static final PseudoClass HOVER = PseudoClass.getPseudoClass("hover");
    private static final PseudoClass FOKUS = PseudoClass.getPseudoClass("focused");

    private static double kontrast(Node text, Color farbe) {
        Color grund = LesbarkeitPruefung.grund(text);
        return LesbarkeitPruefung.kontrast(LesbarkeitPruefung.mischen(farbe, grund), grund);
    }

    @Test
    void chipsBleibenUnterDerMausLesbar() throws Exception {
        ComboBox<String> zelle = new ComboBox<>();
        ComboBox<String> formular = new ComboBox<>();
        Stage[] fenster = new Stage[1];
        imFx(() -> {
            KategorieFarbe.zuordnen(Map.of("essen", 0, "miete", 1, "job", 2));
            for (ComboBox<String> box : java.util.List.of(zelle, formular)) {
                box.getItems().setAll("Essen", "Miete", "Job");
                box.setEditable(true);
                KategorieFarbe.auswahl(box, null);
                box.setValue("Essen");
                KategorieFarbe.setzen(box, "Essen");
            }
            zelle.getStyleClass().add("kategorie-wahl");
            Scene szene = new Scene(new VBox(8, zelle, formular), 400, 300);
            szene.getStylesheets().add(KategorieHoverBildTest.class.getResource("/studienplaner.css").toExternalForm());
            fenster[0] = new Stage();
            fenster[0].setScene(szene);
            fenster[0].show();
            formular.show();
        });
        AtomicBoolean bereit = new AtomicBoolean();
        long ende = System.nanoTime() + TimeUnit.SECONDS.toNanos(15);
        while (!bereit.get() && System.nanoTime() < ende) {
            imFx(() -> bereit.set(formular.getSkin() instanceof ComboBoxListViewSkin<?> skin && skin.getPopupContent() != null
                    && skin.getPopupContent().getScene() != null && skin.getPopupContent().lookupAll(".kategorie-bubble").stream()
                    .anyMatch(n -> n instanceof Label l && "Miete".equals(l.getText()))));
            if (!bereit.get()) {
                Thread.sleep(20);
            }
        }
        assertThat(bereit.get()).as("Popup mit Chips erschienen").isTrue();
        try {
            imFx(() -> {
                // Tabellenzelle und Formular: Text des Editors gegen die Fläche der Auswahl, ruhig, unter der Maus und mit Fokus
                for (ComboBox<String> box : java.util.List.of(zelle, formular)) {
                    for (PseudoClass zustand : new PseudoClass[] {null, HOVER, FOKUS}) {
                        if (zustand != null) {
                            box.pseudoClassStateChanged(zustand, true);
                        }
                        box.applyCss();
                        Text text = (Text) box.getEditor().lookup(".text");
                        assertThat(kontrast(text, (Color) text.getFill())).as((box == zelle ? "Zelle " : "Formular ") + zustand)
                                .isGreaterThanOrEqualTo(4.5);
                        if (zustand != null) {
                            box.pseudoClassStateChanged(zustand, false);
                        }
                    }
                }
                // Popup: jede Zeile unter der Maus und gewählt
                Node inhalt = ((ComboBoxListViewSkin<?>) formular.getSkin()).getPopupContent();
                for (Node n : inhalt.lookupAll(".list-cell")) {
                    if (!(n instanceof ListCell<?> c) || c.isEmpty()) {
                        continue;
                    }
                    c.pseudoClassStateChanged(HOVER, true);
                    inhalt.applyCss();
                    Label chip = (Label) c.getGraphic();
                    assertThat(kontrast(chip, (Color) chip.getTextFill())).as("Popup " + chip.getText()).isGreaterThanOrEqualTo(4.5);
                    c.pseudoClassStateChanged(HOVER, false);
                }
            });
        } finally {
            imFx(() -> fenster[0].close());
        }
    }
}
