package de.studienplaner.ui;

import de.studienplaner.service.AppBereiche;
import de.studienplaner.service.WidgetRegeln;
import de.studienplaner.service.WidgetService;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.Dragboard;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.function.Function;

/**
 * Einstellungen, Reiter „Widget“: links die Inhalte als Karten zum Ziehen (Reihenfolge) mit Schalter (zeigen oder nicht), rechts die Vorschau
 * des Widgets mit echten Daten. Nur Inhalte eingeschalteter Bereiche stehen in der Liste; die anderen behalten ihren Platz. Sofort gespeichert.
 */
final class WidgetAbschnitt extends HBox {

    private static final String FORMAT = "widget-inhalt";

    private final WidgetService dienst;
    private final Function<List<WidgetRegeln.Inhalt>, Node> vorschau;
    private final Runnable geaendert;
    private final VBox liste = new VBox(8);
    private final StackPane vorschauFlaeche = new StackPane();

    /** @param vorschau baut das Widget für diese Inhalte (wie das echte, nur zum Ansehen) */
    WidgetAbschnitt(WidgetService dienst, Function<List<WidgetRegeln.Inhalt>, Node> vorschau, Runnable geaendert) {
        super(40);
        this.dienst = dienst;
        this.vorschau = vorschau;
        this.geaendert = geaendert;
        VBox links = new VBox(8, Formularbausteine.abschnittskopf("Inhalte"), Formularbausteine.erklaertesLabel("Ziehen zum Ordnen",
                "Zieh eine Karte an eine andere Stelle; der Schalter blendet den Inhalt im Widget ein oder aus."), liste);
        links.setPrefWidth(360);
        links.setMinWidth(360);
        VBox rechts = new VBox(8, Formularbausteine.abschnittskopf("Vorschau"), vorschauFlaeche);
        vorschauFlaeche.getStyleClass().add("widget-vorschau");
        vorschauFlaeche.setPadding(new Insets(16));
        vorschauFlaeche.setAlignment(Pos.TOP_CENTER);
        vorschauFlaeche.setMouseTransparent(true); // nur ansehen
        getChildren().addAll(links, rechts);
        aufbauen();
    }

    private void aufbauen() {
        liste.getChildren().clear();
        List<WidgetRegeln.Eintrag> alle = dienst.inhalte();
        for (WidgetRegeln.Eintrag e : WidgetRegeln.einstellbar(alle, AppBereiche::sichtbar)) {
            liste.getChildren().add(karte(e));
        }
        vorschauFlaeche.getChildren().setAll(vorschau.apply(WidgetRegeln.sichtbar(alle, AppBereiche::sichtbar)));
    }

    private Node karte(WidgetRegeln.Eintrag e) {
        Label griff = new Label("⠿");
        griff.getStyleClass().add("widget-griff");
        Label name = Formularbausteine.beschriftung(e.inhalt().titel());
        Region luecke = new Region();
        HBox.setHgrow(luecke, Priority.ALWAYS);
        SchalterZelle schalter = new SchalterZelle();
        schalter.setSelected(e.an());
        schalter.selectedProperty().addListener((o, a, n) -> speichern(dienst.inhalte().stream()
                .map(x -> x.inhalt() == e.inhalt() ? new WidgetRegeln.Eintrag(x.inhalt(), n) : x).toList()));
        HBox karte = new HBox(10, griff, name, luecke, schalter);
        karte.setAlignment(Pos.CENTER_LEFT);
        karte.getStyleClass().add("widget-einstellung");
        karte.setUserData(e.inhalt());
        javafx.scene.control.Tooltip.install(griff, TooltipFabrik.geteilt("Ziehen zum Ordnen"));
        karte.setOnDragDetected(ev -> {
            Dragboard db = karte.startDragAndDrop(TransferMode.MOVE);
            ClipboardContent c = new ClipboardContent();
            c.putString(FORMAT + ":" + e.inhalt().name());
            db.setContent(c);
            db.setDragView(karte.snapshot(null, null));
            ev.consume();
        });
        karte.setOnDragOver(ev -> {
            if (ev.getGestureSource() != karte && ev.getDragboard().hasString() && ev.getDragboard().getString().startsWith(FORMAT)) {
                ev.acceptTransferModes(TransferMode.MOVE);
                karte.pseudoClassStateChanged(javafx.css.PseudoClass.getPseudoClass("ziel"), true);
            }
            ev.consume();
        });
        karte.setOnDragExited(ev -> karte.pseudoClassStateChanged(javafx.css.PseudoClass.getPseudoClass("ziel"), false));
        karte.setOnDragDropped(ev -> {
            String text = ev.getDragboard().getString();
            boolean ok = text != null && text.startsWith(FORMAT);
            if (ok) {
                ablegen(WidgetRegeln.Inhalt.valueOf(text.substring(FORMAT.length() + 1)), e.inhalt());
            }
            ev.setDropCompleted(ok);
            ev.consume();
        });
        return karte;
    }

    /** Legt {@code was} vor {@code vor} (auch für Tests ohne Maus). */
    void ablegen(WidgetRegeln.Inhalt was, WidgetRegeln.Inhalt vor) {
        speichern(WidgetRegeln.verschieben(dienst.inhalte(), was, vor));
    }

    private void speichern(List<WidgetRegeln.Eintrag> neu) {
        dienst.inhalteSetzen(neu);
        Statusband.zeigen(MeldungBox.Typ.ERFOLG, "Widget gespeichert.");
        aufbauen();
        geaendert.run();
    }

    VBox listeFuerTest() {
        return liste;
    }

    StackPane vorschauFuerTest() {
        return vorschauFlaeche;
    }
}
