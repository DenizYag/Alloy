package de.studienplaner.ui;

import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Gemeinsame Prüfung für ALLE Seiten: Im echten Fensterlayout (Leiste oben, Statuszeile unten, Seite im {@link SeitenRahmen}) bei
 * 1280 x 820 liegt die Navigationsleiste komplett im Fenster, die Seite endet über der Statuszeile, und ist der Inhalt höher als der
 * sichtbare Teil, scrollt er in der ScrollPane (senkrechte Leiste sichtbar), nie darüber hinaus.
 */
final class SeitenPruefung {

    static final double BREITE = 1280;
    static final double HOEHE = 820;

    private SeitenPruefung() {
    }

    /** Wie viel Platz der Inhalt wirklich braucht und was sichtbar ist. */
    record Mass(double leisteY, double leisteHoehe, double seiteUnten, double statusOben, double inhaltMin, double sichtbar,
                boolean leisteSichtbar, boolean aussenScrollt, java.util.List<String> gekuerzt) { }

    static Mass pruefe(String name, Node seite) {
        Region leiste = new Region();
        leiste.getStyleClass().add("nav-leiste");
        Label status = new Label("Gespeicherte Profile: 1");
        status.setPadding(new javafx.geometry.Insets(6, 10, 6, 10));
        HBox statusleiste = new HBox(10, status);
        BorderPane layout = new BorderPane();
        layout.setTop(leiste);
        layout.setBottom(statusleiste);
        ScrollPane rahmen = SeitenRahmen.umhuellen(seite);
        layout.setCenter(rahmen);
        Scene szene = new Scene(layout, BREITE, HOEHE);
        szene.getStylesheets().add(SeitenPruefung.class.getResource("/studienplaner.css").toExternalForm());
        for (int i = 0; i < 3; i++) {
            layout.applyCss();
            layout.layout();
        }
        Bounds l = leiste.localToScene(leiste.getBoundsInLocal());
        Bounds s = statusleiste.localToScene(statusleiste.getBoundsInLocal());
        Bounds m = rahmen.localToScene(rahmen.getBoundsInLocal());
        double inhalt = seite instanceof Region r ? r.minHeight(BREITE) : 0;
        assertThat(l.getMinY()).as(name + ": Leiste oben im Fenster").isGreaterThanOrEqualTo(0);
        assertThat(l.getMaxY()).as(name + ": Leiste komplett im Fenster").isLessThanOrEqualTo(HOEHE);
        assertThat(s.getMaxY()).as(name + ": Statuszeile im Fenster").isLessThanOrEqualTo(HOEHE + 0.5);
        assertThat(m.getMinY()).as(name + ": Seite beginnt unter der Leiste").isGreaterThanOrEqualTo(l.getMaxY() - 0.5);
        assertThat(m.getMaxY()).as(name + ": Seite endet über der Statuszeile").isLessThanOrEqualTo(s.getMinY() + 0.5);
        double sichtbar = rahmen.getViewportBounds().getHeight();
        if (inhalt > sichtbar + 1) {
            boolean balken = rahmen.lookupAll(".scroll-bar").stream()
                    .anyMatch(n -> n instanceof javafx.scene.control.ScrollBar b && b.getOrientation() == javafx.geometry.Orientation.VERTICAL
                            && b.isVisible());
            assertThat(balken).as(name + ": höher als das Fenster, also scrollt sie").isTrue();
        }
        // Keine verschachtelten senkrechten Leisten: Scrollt der Rahmen, hat der Inhalt keine eigene sichtbare senkrechte Leiste
        // (und umgekehrt). Seiten mit großen Tabellen müssen deshalb in den Rahmen passen und scrollen nur in der Tabelle.
        long aussen = rahmen.lookupAll(".scroll-bar").stream().filter(n -> n.getParent() == rahmen || n.getParent() instanceof Region p
                && p.getParent() == rahmen).filter(SeitenPruefung::senkrechtSichtbar).count();
        long innen = rahmen.lookupAll(".scroll-bar").stream().filter(SeitenPruefung::senkrechtSichtbar).count() - aussen;
        assertThat(aussen == 0 || innen == 0).as(name + ": zwei verschachtelte senkrechte Leisten (außen " + aussen + ", innen " + innen + ")")
                .isTrue();
        return new Mass(l.getMinY(), l.getHeight(), m.getMaxY(), s.getMinY(), inhalt, sichtbar, true, aussen > 0, gekuerzt(layout));
    }

    /** Wie {@link #pruefe}, aber die Seite darf als Ganzes nicht scrollen (nur Tabellen scrollen in sich). */
    static Mass pruefeOhneGesamtScroll(String name, Node seite) {
        Mass mass = pruefe(name, seite);
        assertThat(mass.aussenScrollt()).as(name + ": Seite scrollt als Ganzes (Inhalt " + mass.inhaltMin() + " px, sichtbar "
                + mass.sichtbar() + " px)").isFalse();
        return mass;
    }

    /** Alle Beschriftungen, die gerade mit "…" gekürzt erscheinen: "voller Text -> gezeigter Text". */
    static java.util.List<String> gekuerzt(Node wurzel) {
        java.util.List<String> liste = new java.util.ArrayList<>();
        for (Node n : wurzel.lookupAll(".text")) {
            if (n instanceof javafx.scene.text.Text t && t.getParent() instanceof javafx.scene.control.Labeled l && l.getText() != null
                    && !l.getText().equals(t.getText()) && t.getText() != null && t.getText().endsWith(l.getEllipsisString())
                    && sichtbarBis(l)) {
                liste.add(l.getText() + " -> " + t.getText() + " (" + String.join(".", l.getStyleClass()) + " in " + (l.getParent() == null ? "" : String.join(".", l.getParent().getStyleClass())) + ")");
            }
        }
        return liste;
    }

    private static boolean sichtbarBis(Node n) {
        for (Node k = n; k != null; k = k.getParent()) {
            if (!k.isVisible()) {
                return false;
            }
        }
        return n.getLayoutBounds().getWidth() > 0;
    }

    private static boolean senkrechtSichtbar(Node n) {
        return n instanceof javafx.scene.control.ScrollBar b && b.getOrientation() == javafx.geometry.Orientation.VERTICAL && b.isVisible()
                && b.getWidth() > 0 && b.getLayoutBounds().getHeight() > 0;
    }
}
