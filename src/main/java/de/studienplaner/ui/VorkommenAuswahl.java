package de.studienplaner.ui;

import de.studienplaner.service.KalenderTermin;
import javafx.scene.Node;
import javafx.scene.input.MouseEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Merkt sich das gewählte Vorkommen eines Eintrags (Eintrag-ID plus Beginn) und sorgt dafür, dass Hover und
 * Auswahl immer ALLE Darstellungen dieses Vorkommens treffen: beide Teile einer Aufgabe (START und ENDE), die
 * gestrichelte Linie, den Marker im Zeitraster, den Chip im Monat. Gleiche Auswahl für Monat, Woche und Tag.
 */
class VorkommenAuswahl {

    /** Eine Darstellung eines Vorkommens: wie sie "gewählt" bzw. "hervorgehoben" aussieht. */
    private record Ziel(Consumer<Boolean> gewaehlt, Consumer<Boolean> hervorgehoben) {
    }

    private final Map<String, List<Ziel>> ziele = new HashMap<>();
    private String gewaehlt;

    /** Schlüssel eines Vorkommens: Eintrag-ID plus Beginn des Termins. */
    static String schluessel(KalenderTermin termin) {
        return termin.eintragId() + "|" + termin.start();
    }

    /** Vor jedem Neuaufbau einer Ansicht aufrufen: Die alten Darstellungen gibt es nicht mehr. */
    void leeren() {
        ziele.clear();
    }

    /**
     * Meldet eine Darstellung an. Sie bekommt sofort den aktuellen Auswahlzustand, und Hover über sie
     * hebt alle Darstellungen desselben Vorkommens hervor (auch sie selbst).
     */
    void anmelden(Node knoten, String schluessel, Consumer<Boolean> gewaehltSetzen,
                  Consumer<Boolean> hervorgehobenSetzen) {
        ziele.computeIfAbsent(schluessel, k -> new ArrayList<>()).add(new Ziel(gewaehltSetzen, hervorgehobenSetzen));
        gewaehltSetzen.accept(schluessel.equals(gewaehlt));
        if (knoten != null) {
            knoten.addEventHandler(MouseEvent.MOUSE_ENTERED, event -> hover(schluessel, true));
            knoten.addEventHandler(MouseEvent.MOUSE_EXITED, event -> hover(schluessel, false));
        }
    }

    /** Eine Darstellung ohne eigenen Hover (z. B. die gestrichelte Linie, die dem Hover der Teile folgt). */
    void anmelden(String schluessel, Consumer<Boolean> gewaehltSetzen, Consumer<Boolean> hervorgehobenSetzen) {
        anmelden(null, schluessel, gewaehltSetzen, hervorgehobenSetzen);
    }

    void hover(String schluessel, boolean an) {
        for (Ziel ziel : ziele.getOrDefault(schluessel, List.of())) {
            ziel.hervorgehoben().accept(an);
        }
    }

    /** Wählt ein Vorkommen (null hebt die Auswahl auf). */
    void waehlen(String schluessel) {
        String alt = gewaehlt;
        gewaehlt = schluessel;
        if (alt != null) {
            for (Ziel ziel : ziele.getOrDefault(alt, List.of())) {
                ziel.gewaehlt().accept(false);
            }
        }
        if (schluessel != null) {
            for (Ziel ziel : ziele.getOrDefault(schluessel, List.of())) {
                ziel.gewaehlt().accept(true);
            }
        }
    }

    /**
     * Klick auf eine Darstellung: einfacher Klick wählt das Vorkommen, Doppelklick führt die Aktion aus (die
     * Auswahl bleibt). Das Ereignis wird verbraucht, damit der Hintergrund es nicht als Klick ins Leere sieht.
     */
    void klick(Node knoten, String schluessel, Runnable doppelklick) {
        knoten.setOnMouseClicked(event -> {
            if (event.getClickCount() == 2) {
                doppelklick.run();
            } else {
                waehlen(schluessel);
            }
            event.consume();
        });
    }

    /** Klick auf eine leere Fläche. */
    void aufheben() {
        waehlen(null);
    }
}
