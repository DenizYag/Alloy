package de.studienplaner.ui;

import javafx.scene.Node;

import java.util.ArrayList;
import java.util.List;

/**
 * Sagt allen offenen Anzeigen des Lernfortschritts Bescheid, sobald sich etwas geändert hat (Haken gesetzt oder entfernt, Einheiten nachgeholt):
 * die Box "Lernfortschritt", die Karte "Heute", der Reiter "Heute" im Lern-Planer, die Spalte "Bilanz" und "x von n" im Materialplan. Gemessen:
 * Die Box wurde nur beim Aufbau des Menüs berechnet; der Haken in der Karte "Heute" zeichnete nur seine eigene Zeile neu. Eine Anzeige meldet sich
 * mit {@link #binden} an und ist nur angemeldet, solange sie in einer Szene hängt (Seitenwechsel räumt auf). Nur der Oberflächen-Thread ruft auf.
 */
final class Fortschrittsmelder {

    private static final List<Runnable> HOERER = new ArrayList<>();

    private Fortschrittsmelder() {
    }

    /** Es hat sich etwas geändert: alle angemeldeten Anzeigen rechnen neu. */
    static void melden() {
        for (Runnable hoerer : List.copyOf(HOERER)) {
            hoerer.run();
        }
    }

    /** Meldet die Aktion an, solange der Knoten in einer Szene hängt. */
    static void binden(Node knoten, Runnable aktion) {
        knoten.sceneProperty().addListener((o, alt, neu) -> {
            HOERER.remove(aktion);
            if (neu != null) {
                HOERER.add(aktion);
            }
        });
        if (knoten.getScene() != null) {
            HOERER.add(aktion);
        }
    }

    /** Wie viele Anzeigen gerade angemeldet sind (für Tests). */
    static int angemeldetFuerTest() {
        return HOERER.size();
    }
}
