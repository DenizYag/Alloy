package de.studienplaner.ui;

import de.studienplaner.service.EffizienzText;
import de.studienplaner.service.Navigationsziel;
import de.studienplaner.service.Schnellsuche;
import javafx.geometry.Pos;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.SVGPath;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

/**
 * Phase 2 (9): die Schnellsuche (Strg + K) als Ebene im StackPane des Fensters, wie die Liste der Navigationsleiste: ein Suchfeld und
 * höchstens zwölf Treffer, nach Art gruppiert mit Symbol. ↑ ↓ wählen, Enter oder Klick öffnet (über den einen Wechselweg), Esc und ein Klick
 * daneben schließen. Suchen und Ordnen tut {@link Schnellsuche}; die Einträge kommen beim Öffnen einmal vom Service.
 */
final class SuchEbene extends StackPane {

    private final BiConsumer<Navigationsziel, Object> gehen;
    private final TextField feld = new TextField();
    private final VBox liste = new VBox(2);
    private List<Schnellsuche.Eintrag> alle = List.of();
    private List<Schnellsuche.Eintrag> treffer = List.of();
    private final List<HBox> zeilen = new ArrayList<>();
    private int gewaehlt;

    /** @param gehen führt zum Ziel eines Treffers (mit Kontext, kann null sein) */
    SuchEbene(BiConsumer<Navigationsziel, Object> gehen) {
        this.gehen = gehen;
        feld.setPromptText(EffizienzText.SUCHE_PLATZHALTER);
        feld.getStyleClass().add("such-feld");
        feld.textProperty().addListener((o, a, n) -> aktualisieren());
        feld.addEventFilter(KeyEvent.KEY_PRESSED, this::taste);
        Label hinweis = Formularbausteine.grauerText(EffizienzText.SUCHE_HINWEIS);
        VBox box = new VBox(8, feld, liste, hinweis);
        box.getStyleClass().addAll("nav-liste", "such-box", Leerklick.INHALTSFELD);
        box.setMaxWidth(Region.USE_PREF_SIZE);
        box.setMaxHeight(Region.USE_PREF_SIZE);
        getChildren().add(box);
        setAlignment(Pos.TOP_CENTER);
        getStyleClass().add("such-ebene");
        setVisible(false);
        setOnMousePressed(e -> {
            if (e.getTarget() == this) {
                schliessen();
            }
        });
    }

    boolean offen() {
        return isVisible();
    }

    /** Öffnet die Suche mit diesen Einträgen (leeres Feld, Fokus im Feld). */
    void oeffnen(List<Schnellsuche.Eintrag> eintraege) {
        alle = eintraege;
        feld.clear();
        aktualisieren();
        setVisible(true);
        feld.requestFocus();
    }

    void schliessen() {
        setVisible(false);
        alle = List.of();
    }

    /** Für Tests: Text eingeben und die gezeigten Treffer lesen. */
    void suchenFuerTest(String text) {
        feld.setText(text);
    }

    List<Schnellsuche.Eintrag> trefferFuerTest() {
        return treffer;
    }

    private void taste(KeyEvent e) {
        switch (e.getCode()) {
            case DOWN -> waehlen(gewaehlt + 1);
            case UP -> waehlen(gewaehlt - 1);
            case ENTER -> oeffnenTreffer(gewaehlt);
            case ESCAPE -> schliessen();
            default -> {
                return;
            }
        }
        e.consume();
    }

    private void aktualisieren() {
        treffer = Schnellsuche.suche(alle, feld.getText());
        liste.getChildren().clear();
        zeilen.clear();
        if (treffer.isEmpty() && !feld.getText().isBlank()) {
            liste.getChildren().add(Formularbausteine.grauerText(EffizienzText.SUCHE_LEER));
        }
        Schnellsuche.Art gruppe = null;
        for (int i = 0; i < treffer.size(); i++) {
            Schnellsuche.Eintrag t = treffer.get(i);
            if (t.art() != gruppe) {
                gruppe = t.art();
                liste.getChildren().add(kopf(gruppe));
            }
            HBox zeile = zeile(t, i);
            zeilen.add(zeile);
            liste.getChildren().add(zeile);
        }
        waehlen(0);
    }

    private static Node kopf(Schnellsuche.Art art) {
        SVGPath symbol = new SVGPath();
        symbol.setContent(art.symbol().pfad());
        symbol.getStyleClass().add("such-symbol");
        symbol.setScaleX(0.66);
        symbol.setScaleY(0.66);
        Label name = new Label(art.gruppe());
        name.getStyleClass().add("such-gruppe");
        HBox kopf = new HBox(6, new Group(symbol), name);
        kopf.setAlignment(Pos.CENTER_LEFT);
        return kopf;
    }

    private HBox zeile(Schnellsuche.Eintrag t, int nummer) {
        Label titel = new Label(t.titel());
        titel.getStyleClass().add("nav-eintrag-text");
        titel.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(titel, Priority.ALWAYS);
        Label zusatz = new Label(t.zusatz() == null ? "" : t.zusatz());
        zusatz.getStyleClass().add("such-zusatz");
        zusatz.setMinWidth(Region.USE_PREF_SIZE);
        // eine Zeile wie ein Eintrag der Navigationsliste; der Fokus bleibt im Suchfeld
        HBox zeile = new HBox(8, titel, zusatz);
        zeile.setAlignment(Pos.CENTER_LEFT);
        zeile.getStyleClass().addAll("nav-eintrag", "such-zeile");
        zeile.setOnMouseClicked(e -> oeffnenTreffer(nummer));
        zeile.setOnMouseEntered(e -> waehlen(nummer));
        return zeile;
    }

    private void waehlen(int nummer) {
        if (zeilen.isEmpty()) {
            gewaehlt = 0;
            return;
        }
        gewaehlt = Math.floorMod(nummer, zeilen.size());
        for (int i = 0; i < zeilen.size(); i++) {
            zeilen.get(i).getStyleClass().remove("nav-eintrag-aktuell");
            if (i == gewaehlt) {
                zeilen.get(i).getStyleClass().add("nav-eintrag-aktuell");
            }
        }
    }

    private void oeffnenTreffer(int nummer) {
        if (nummer < 0 || nummer >= treffer.size()) {
            return;
        }
        Schnellsuche.Eintrag t = treffer.get(nummer);
        schliessen();
        gehen.accept(t.ziel(), t.kontext());
    }
}
