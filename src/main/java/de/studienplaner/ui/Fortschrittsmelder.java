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
    /** Eigener Kanal: Der Materialplan eines Moduls wurde gespeichert oder gelöscht (der Lern-Planer rechnet seinen Entwurf neu). */
    private static final List<Runnable> MATERIALPLAN = new ArrayList<>();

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
        binden(HOERER, knoten, aktion);
    }

    /** Der Materialplan eines Moduls hat sich geändert (gespeichert oder gelöscht). */
    static void materialplanMelden() {
        for (Runnable hoerer : List.copyOf(MATERIALPLAN)) {
            hoerer.run();
        }
    }

    /** Meldet die Aktion für Änderungen am Materialplan an, solange der Knoten in einer Szene hängt. */
    static void materialplanBinden(Node knoten, Runnable aktion) {
        binden(MATERIALPLAN, knoten, aktion);
    }

    private static void binden(List<Runnable> liste, Node knoten, Runnable aktion) {
        knoten.sceneProperty().addListener((o, alt, neu) -> {
            liste.remove(aktion);
            if (neu != null) {
                liste.add(aktion);
            }
        });
        if (knoten.getScene() != null) {
            liste.add(aktion);
        }
    }

    /** Meldet alle Hörer für Änderungen am Materialplan ab (Tests räumen so offene Seiten anderer Tests weg). */
    static void materialplanZuruecksetzenFuerTest() {
        MATERIALPLAN.clear();
    }

    /** Meldet alle Anzeigen ab (Tests räumen so Anzeigen früherer Tests mit geschlossenem Spring-Kontext weg). */
    static void zuruecksetzenFuerTest() {
        HOERER.clear();
        MATERIALPLAN.clear();
    }

    /** Wie viele Anzeigen gerade angemeldet sind (für Tests). */
    static int angemeldetFuerTest() {
        return HOERER.size();
    }
}
