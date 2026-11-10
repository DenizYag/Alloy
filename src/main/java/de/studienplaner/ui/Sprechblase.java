package de.studienplaner.ui;

import de.studienplaner.service.BlasenLage;
import javafx.event.EventHandler;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Polyline;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.stream.Collectors;

/**
 * Die Sprechblasen des Fehlerkonzepts: Nach einem Klick auf einen grauen Speichern-, Weiter- oder Übernehmen-Knopf steht an JEDEM
 * fehlerhaften Feld eine Blase mit einem kurzen Satz ({@link de.studienplaner.service.FehlerText}), der Fokus geht ins erste Feld. Eine
 * Blase ohne eigenes Feld steht am Knopf. Sie verschwindet bei der Korrektur ({@link #abgleichen}), bei einem Klick woanders und mit
 * Escape. Wie das Statusband eine Ebene über dem Inhalt (kein Popup): Sie verlässt das Fenster nie ({@link BlasenLage}) und verschiebt
 * kein Layout. Aussehen nur in studienplaner.css (sprechblase, sprechblase-pfeil).
 */
final class Sprechblase {

    /**
     * Eine Blase: {@code feld} ist das fehlerhafte Feld, null = die Blase steht am Knopf. Mit {@code linkText} steht ein Link unter dem
     * Satz: Der Klick schließt die Blase und führt {@code linkAktion} aus (nur die Blase am Knopf eines grauen Links nutzt das).
     */
    record Ziel(Node feld, String text, String linkText, Runnable linkAktion) {
        Ziel(Node feld, String text) {
            this(feld, text, null, null);
        }
    }

    private record Offen(Node feld, Node blase, Pane ebene) {
    }

    private static final double MAX_BREITE = 280;
    private static final double PFEIL_BREITE = 12;
    private static final double PFEIL_HOEHE = 6;

    // Jedes Fenster mit Blasen (das Hauptfenster, ein Dialog mit einem Formular) hat seine eigene Ebene.
    private static final Map<Scene, Pane> EBENEN = new WeakHashMap<>();
    private static Scene szene;
    private static final List<Offen> OFFEN = new ArrayList<>();
    private static final String AKTIV = "sprechblase-aktiv";
    // Ein Klick in eine Blase mit Link schließt sie nicht vorab (sonst käme der Link nie zum Zug).
    private static final EventHandler<MouseEvent> KLICK = event -> {
        for (javafx.event.EventTarget t = event.getTarget(); t instanceof Node n; t = n.getParent()) {
            if (n.getStyleClass().contains(AKTIV)) {
                return;
            }
        }
        schliessen();
    };
    private static final EventHandler<KeyEvent> TASTE = event -> {
        if (event.getCode() == KeyCode.ESCAPE) {
            schliessen();
        }
    };

    private Sprechblase() {
    }

    /**
     * Die Ebene, die über den Inhalt eines Fensters gelegt wird (im Hauptfenster unter dem Statusband, in einem Dialog über dem Formular);
     * StudienplanerFx und jeder Dialog mit Formular rufen es einmal auf.
     */
    static Node installieren() {
        Pane ebene = new Pane();
        ebene.getStyleClass().add("sprechblasen-ebene");
        ebene.setPickOnBounds(false);
        // Klicks gehen durch (pickOnBounds aus, die Ebene selbst hat keine Fläche); nur eine Blase mit Link nimmt Klicks an.
        ebene.sceneProperty().addListener((eigenschaft, vorher, jetzt) -> {
            if (vorher != null && EBENEN.get(vorher) == ebene) {
                EBENEN.remove(vorher);
            }
            if (jetzt != null) {
                EBENEN.put(jetzt, ebene);
            }
        });
        return ebene;
    }

    private static Pane ebeneVon(Node knoten) {
        return knoten == null || knoten.getScene() == null ? null : EBENEN.get(knoten.getScene());
    }

    /** Kann an diesem Knoten eine Blase stehen (sein Fenster hat eine Ebene)? */
    static boolean moeglichAn(Node knoten) {
        return ebeneVon(knoten) != null;
    }

    /** Wie viele Blasen stehen gerade da? */
    static int anzahl() {
        return OFFEN.size();
    }

    /**
     * Zeigt an jedem Ziel eine Blase und setzt den Fokus ins erste fehlerhafte Feld; die vorherigen Blasen sind weg.
     *
     * @param knopf der Knopf, an dem Blasen ohne Feld stehen
     */
    static void zeigen(List<Ziel> ziele, Node knopf) {
        if (FehlerKonzept.still()) { // Verlassen: keine Blase, kein Fokussprung (zentral, auch für Formulare, die direkt zeigen)
            if (!ziele.isEmpty()) {
                FehlerKonzept.abweisen();
            }
            return;
        }
        schliessen();
        ziele.stream().map(Ziel::feld).filter(feld -> feld != null).findFirst().ifPresent(Node::requestFocus);
        Node probe = ziele.stream().map(Ziel::feld).filter(feld -> feld != null).findFirst().orElse(knopf);
        Pane ebene = ebeneVon(probe);
        if (ebene == null || ziele.isEmpty()) {
            return;
        }
        szene = ebene.getScene();
        for (Ziel ziel : ziele) {
            Node anker = ziel.feld() != null ? ziel.feld() : knopf;
            if (anker == null || anker.getScene() != szene) {
                continue;
            }
            Node blase = blaseBauen(ziel, anker, ebene);
            OFFEN.add(new Offen(ziel.feld(), blase, ebene));
        }
        if (!OFFEN.isEmpty()) {
            szene.addEventFilter(MouseEvent.MOUSE_PRESSED, KLICK);
            szene.addEventFilter(KeyEvent.KEY_PRESSED, TASTE);
        }
    }

    /** Alle Blasen weg. */
    static void schliessen() {
        for (Offen offen : OFFEN) {
            offen.ebene().getChildren().remove(offen.blase());
        }
        OFFEN.clear();
        if (szene != null) {
            szene.removeEventFilter(MouseEvent.MOUSE_PRESSED, KLICK);
            szene.removeEventFilter(KeyEvent.KEY_PRESSED, TASTE);
            szene = null;
        }
    }

    /** Nach jeder Änderung im Formular: Blasen an Feldern, die jetzt in Ordnung sind, verschwinden; ist keine mehr da, ist alles zu. */
    static void abgleichen(List<Ziel> aktuell) {
        if (OFFEN.isEmpty()) {
            return;
        }
        Set<Node> nochFehler = aktuell.stream().map(Ziel::feld).filter(feld -> feld != null).collect(Collectors.toSet());
        OFFEN.removeIf(offen -> {
            boolean weg = aktuell.isEmpty() || offen.feld() != null && !nochFehler.contains(offen.feld());
            if (weg) {
                offen.ebene().getChildren().remove(offen.blase());
            }
            return weg;
        });
        if (OFFEN.isEmpty()) {
            schliessen();
        }
    }

    private static Node blaseBauen(Ziel ziel, Node anker, Pane ebene) {
        Label satz = new Label(ziel.text());
        satz.getStyleClass().add("sprechblase");
        boolean mitLink = ziel.linkText() != null && ziel.linkAktion() != null;
        if (mitLink) {
            Hyperlink link = new Hyperlink(ziel.linkText());
            link.getStyleClass().add("text-link");
            link.setOnAction(event -> {
                schliessen();
                ziel.linkAktion().run();
            });
            satz.setGraphic(link);
            satz.setContentDisplay(ContentDisplay.BOTTOM);
            satz.setGraphicTextGap(4);
            satz.setAlignment(Pos.TOP_LEFT);
        }
        satz.setWrapText(true);
        satz.setMaxWidth(MAX_BREITE);
        satz.setMinHeight(Region.USE_PREF_SIZE);
        // Offene Linie: Der Rand läuft nur an den zwei schrägen Seiten, die Füllung deckt den Rand des Satzes an der Nahtstelle ab.
        Polyline pfeil = new Polyline(0.0, 0.0, PFEIL_BREITE / 2, PFEIL_HOEHE, PFEIL_BREITE, 0.0);
        pfeil.getStyleClass().add("sprechblase-pfeil");
        pfeil.setViewOrder(-1); // über dem Satz gezeichnet, auch wenn er in der Reihenfolge darunter steht
        VBox blase = new VBox(satz, pfeil);
        blase.setAlignment(Pos.TOP_LEFT);
        blase.setManaged(false);
        blase.setMouseTransparent(!mitLink);
        if (mitLink) {
            blase.getStyleClass().add(AKTIV);
        }
        ebene.getChildren().add(blase);
        blase.applyCss();

        double breite = Math.min(blase.prefWidth(-1), MAX_BREITE + satz.getInsets().getLeft() + satz.getInsets().getRight());
        double hoehe = blase.prefHeight(breite);
        var feld = ebene.sceneToLocal(anker.localToScene(anker.getBoundsInLocal()));
        BlasenLage.Lage lage = BlasenLage.berechne(feld.getMinX(), feld.getMinY(), feld.getWidth(), feld.getHeight(),
                breite, hoehe, ebene.getScene().getWidth(), ebene.getScene().getHeight());

        // Der Pfeil sitzt unter dem Satz (Blase über dem Feld) oder darüber (Blase unter dem Feld) und zeigt zum Feld.
        // 1 px Überlappung mit dem Satz (Rand), damit Pfeil und Blase ohne Naht ineinander übergehen.
        double links = lage.pfeilX() - PFEIL_BREITE / 2;
        if (lage.unten()) {
            pfeil.getPoints().setAll(0.0, PFEIL_HOEHE, PFEIL_BREITE / 2, 0.0, PFEIL_BREITE, PFEIL_HOEHE);
            VBox.setMargin(pfeil, new Insets(0, 0, -1, links));
        } else {
            VBox.setMargin(pfeil, new Insets(-1, 0, 0, links));
        }
        if (lage.unten()) {
            blase.getChildren().setAll(pfeil, satz);
        }
        blase.resize(breite, hoehe);
        blase.setLayoutX(lage.x()); // nicht relocate: Die Grenzen eines noch nicht gelayouteten Knotens stimmen noch nicht
        blase.setLayoutY(lage.y());
        blase.layout();
        return blase;
    }
}
