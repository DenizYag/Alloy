package de.studienplaner.ui;

import de.studienplaner.service.AkzentFarbe;
import javafx.collections.ListChangeListener;
import javafx.scene.Parent;
import javafx.stage.Window;

/**
 * Runde 15d: hält die gewählte Akzentfarbe und setzt ihre Style-Klasse an den Wurzelknoten jeder Szene (Hauptfenster, Dialoge,
 * Popups). Die Farbwerte stehen nur in studienplaner.css; ein Wechsel wirkt sofort.
 */
final class Akzent {

    private static AkzentFarbe aktuell = AkzentFarbe.TUERKIS;
    private static boolean eingerichtet;

    private Akzent() {
    }

    static AkzentFarbe aktuell() {
        return aktuell;
    }

    /** Wählt die Farbe und wendet sie auf alle offenen und künftigen Fenster an. */
    static void anwenden(AkzentFarbe farbe) {
        aktuell = farbe;
        einrichten();
        Window.getWindows().forEach(Akzent::auf);
    }

    /** Neue Fenster bekommen die Klasse, sobald sie eine Szene haben. */
    private static void einrichten() {
        if (eingerichtet) {
            return;
        }
        eingerichtet = true;
        Window.getWindows().forEach(Akzent::beobachten); // auch das schon offene Hauptfenster
        Window.getWindows().addListener((ListChangeListener<Window>) aenderung -> {
            while (aenderung.next()) {
                aenderung.getAddedSubList().forEach(Akzent::beobachten);
            }
        });
    }

    private static void beobachten(Window fenster) {
        auf(fenster);
        wurzelBeobachten(fenster, fenster.getScene());
        fenster.sceneProperty().addListener((o, alt, neu) -> {
            wurzelBeobachten(fenster, neu);
            auf(fenster);
        });
    }

    /** FensterRahmen tauscht die Szenen-Wurzel aus; die neue Wurzel braucht die Klasse ebenfalls. */
    private static void wurzelBeobachten(Window fenster, javafx.scene.Scene szene) {
        if (szene != null) {
            szene.rootProperty().addListener((o, alt, neu) -> auf(fenster));
        }
    }

    private static void auf(Window fenster) {
        if (fenster.getScene() == null) {
            return;
        }
        Parent wurzel = fenster.getScene().getRoot();
        for (AkzentFarbe f : AkzentFarbe.values()) {
            wurzel.getStyleClass().remove(f.klasse());
        }
        wurzel.getStyleClass().add(aktuell.klasse());
    }
}
