package de.studienplaner.ui;

import de.studienplaner.service.Studienverlauf;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ListCell;
import javafx.scene.control.skin.ComboBoxListViewSkin;
import javafx.scene.input.MouseEvent;
import javafx.util.StringConverter;

import java.util.List;
import java.util.function.BiFunction;

/**
 * Die EINE Technik für ein Dropdown, dessen letzter Eintrag "Ältere anzeigen" bzw. "Weitere anzeigen" heißt (Studienbeginn und aktuelles
 * Semester im Profil-Formular): Ein Klick darauf hängt zwei Einträge an und schließt die Liste NICHT; Wegklicken oder Esc ohne Auswahl setzt
 * die Liste zurück, eine Auswahl bleibt als eigener Eintrag erhalten. Der Platzhalter steht grau in der Box (nie als Eintrag).
 * Die Einträge selbst liefert der Aufrufer ({@code eintraege}: Zusatz und mitgeführter Wert, ohne Platzhalter).
 */
final class MehrAuswahl {

    private final ComboBox<Studienverlauf.Eintrag> box;
    private final BiFunction<Integer, String, List<Studienverlauf.Eintrag>> eintraege;
    // Flag: Die Liste wird gerade umgebaut (kein Rückruf).
    private boolean umbau;
    // Flag: Die Liste wird nach einer Auswahl von "Mehr anzeigen" (Tastatur) neu geöffnet; das Schließen setzt nichts zurück.
    private boolean haeltOffen;
    // So viele Einträge hat "Mehr anzeigen" der Liste zusätzlich angehängt (je Klick 2); beim Schließen der Liste wieder 0.
    private int zusatz;

    /** @param geaendert läuft, wenn der Nutzer einen Eintrag wählt (nicht bei Umbau und nicht bei "Mehr anzeigen") */
    MehrAuswahl(ComboBox<Studienverlauf.Eintrag> box, String platzhalter,
                BiFunction<Integer, String, List<Studienverlauf.Eintrag>> eintraege, Runnable geaendert) {
        this.box = box;
        this.eintraege = eintraege;
        box.setMaxWidth(Double.MAX_VALUE);
        box.setConverter(new StringConverter<>() {
            @Override
            public String toString(Studienverlauf.Eintrag eintrag) {
                return eintrag == null ? "" : eintrag.text();
            }

            @Override
            public Studienverlauf.Eintrag fromString(String text) {
                return null;
            }
        });
        Formularbausteine.platzhalterAuswahl(box, platzhalter);
        box.setCellFactory(liste -> zelle());
        box.valueProperty().addListener((eigenschaft, vorher, jetzt) -> {
            if (umbau) {
                return;
            }
            if (jetzt != null && !jetzt.waehlbar()) {
                // "Mehr anzeigen" ist keine Auswahl (etwa per Tastatur gewählt): der alte Wert bleibt, die Liste wächst.
                wertSetzen(vorher);
                erweitern();
                haeltOffen = true;
                Platform.runLater(() -> {
                    if (!box.isShowing()) {
                        box.show();
                    }
                    haeltOffen = false;
                });
                return;
            }
            geaendert.run();
        });
        // Wegklicken, Esc oder eine Auswahl schließt die Liste: dann wieder nur die Grundliste; ein gewählter Wert bleibt als Eintrag stehen.
        box.setOnShown(ereignis -> klickFilterEinbauen());
        box.setOnHidden(ereignis -> {
            if (!haeltOffen && zusatz != 0) {
                zusatz = 0;
                aufbauen(wert());
            }
        });
    }

    /** Der gewählte Wert (Beginn "2024W" bzw. Semester-Nummer "3") oder null. */
    String wert() {
        Studienverlauf.Eintrag gewaehlt = box.getValue();
        return gewaehlt == null ? null : gewaehlt.wert();
    }

    /** Baut die Liste neu und wählt {@code waehle}; liegt er außerhalb der Liste, steht er als eigener Eintrag darin. Kein Rückruf. */
    void aufbauen(String waehle) {
        List<Studienverlauf.Eintrag> neu = eintraege.apply(zusatz, waehle);
        umbau = true;
        try {
            box.getItems().setAll(neu);
            box.setValue(neu.stream().filter(e -> waehle != null && waehle.equals(e.wert())).findFirst().orElse(null));
        } finally {
            umbau = false;
        }
    }

    private void wertSetzen(Studienverlauf.Eintrag eintrag) {
        umbau = true;
        try {
            box.setValue(eintrag);
        } finally {
            umbau = false;
        }
    }

    /** "Mehr anzeigen": zwei Einträge mehr, nur angehängt (die offene Liste springt nicht), bis zur Obergrenze; dann fehlt der Eintrag. */
    private void erweitern() {
        zusatz += 2;
        List<Studienverlauf.Eintrag> soll = eintraege.apply(zusatz, wert());
        umbau = true;
        try {
            List<Studienverlauf.Eintrag> items = box.getItems();
            items.removeIf(e -> !e.waehlbar());
            for (int i = 0; i < soll.size(); i++) {
                if (!items.contains(soll.get(i))) {
                    items.add(Math.min(i, items.size()), soll.get(i));
                }
            }
        } finally {
            umbau = false;
        }
    }

    /** Die Zelle der Liste; "Mehr anzeigen" steht kursiv und grau, denn es ist keine Auswahl, sondern eine Aktion. */
    private static ListCell<Studienverlauf.Eintrag> zelle() {
        return new ListCell<>() {
            @Override
            protected void updateItem(Studienverlauf.Eintrag eintrag, boolean leer) {
                super.updateItem(eintrag, leer);
                setText(leer || eintrag == null ? null : eintrag.text());
                getStyleClass().remove("auswahl-mehr");
                if (!leer && eintrag != null && !eintrag.waehlbar()) {
                    getStyleClass().add("auswahl-mehr");
                }
            }
        };
    }

    /**
     * Ein Klick auf "Mehr anzeigen" hängt zwei Einträge an und schließt die Liste NICHT. Die ComboBox schließt sich sonst bei jedem Klick
     * in ihrer Liste, noch bevor die Zelle das Ereignis sieht (Filter der Liste in ihrem Skin). Darum steht der Filter an der Wurzel des
     * Popup-Fensters, die vor der Liste dran ist: Er verbraucht Drücken, Loslassen und Klick auf diesen Eintrag, dann sieht die Liste nichts.
     */
    private void klickFilterEinbauen() {
        if (!(box.getSkin() instanceof ComboBoxListViewSkin<?> skin) || skin.getPopupContent() == null) {
            // Die Skin entsteht erst beim ersten Layout (Liste schon vor dem Layout geöffnet): einbauen, sobald sie da ist
            box.skinProperty().addListener(new javafx.beans.value.ChangeListener<javafx.scene.control.Skin<?>>() {
                @Override
                public void changed(javafx.beans.value.ObservableValue<? extends javafx.scene.control.Skin<?>> o,
                                    javafx.scene.control.Skin<?> alt, javafx.scene.control.Skin<?> neu) {
                    if (neu != null) {
                        box.skinProperty().removeListener(this);
                        klickFilterEinbauen();
                    }
                }
            });
            return;
        }
        if (skin.getPopupContent().getScene() == null) {
            // Das Popup-Fenster ist noch nicht aufgebaut: einbauen, sobald die Szene da ist (kein stiller Abbruch ohne zweiten Versuch)
            Node inhalt = skin.getPopupContent();
            inhalt.sceneProperty().addListener(new javafx.beans.value.ChangeListener<javafx.scene.Scene>() {
                @Override
                public void changed(javafx.beans.value.ObservableValue<? extends javafx.scene.Scene> o, javafx.scene.Scene alt,
                                    javafx.scene.Scene neu) {
                    if (neu != null) {
                        inhalt.sceneProperty().removeListener(this);
                        klickFilterEinbauen();
                    }
                }
            });
            return;
        }
        Node wurzel = skin.getPopupContent().getScene().getRoot();
        if (Boolean.TRUE.equals(wurzel.getProperties().get("mehr-filter"))) {
            return;
        }
        wurzel.getProperties().put("mehr-filter", true);
        wurzel.addEventFilter(MouseEvent.ANY, ereignis -> {
            if (ereignis.getEventType() != MouseEvent.MOUSE_PRESSED && ereignis.getEventType() != MouseEvent.MOUSE_RELEASED
                    && ereignis.getEventType() != MouseEvent.MOUSE_CLICKED) {
                return;
            }
            Node knoten = ereignis.getTarget() instanceof Node n ? n : null;
            while (knoten != null && !(knoten instanceof ListCell<?>)) {
                knoten = knoten.getParent();
            }
            if (knoten instanceof ListCell<?> zelle && zelle.getItem() instanceof Studienverlauf.Eintrag eintrag && !eintrag.waehlbar()) {
                ereignis.consume();
                if (ereignis.getEventType() == MouseEvent.MOUSE_RELEASED) {
                    erweitern();
                }
            }
        });
    }
}
