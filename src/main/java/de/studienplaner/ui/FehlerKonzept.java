package de.studienplaner.ui;

import javafx.scene.Node;
import javafx.scene.control.DatePicker;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Die drei Handgriffe des Fehlerkonzepts, die jedes Formular braucht (siehe {@link Sprechblase}): nach jeder Änderung Ränder, Knopf und
 * offene Blasen abgleichen ({@link #anwenden}); beim Klick Blasen zeigen, wenn etwas fehlt ({@link #zeigen}); einen Fehler, den erst der
 * Dienst meldet und der kein einzelnes Feld hat, als Blase am Knopf zeigen ({@link #amKnopf}). Einen roten Text im Formular gibt es nicht.
 */
final class FehlerKonzept {

    private FehlerKonzept() {
    }

    /**
     * Roter Rand an jedem Feld mit Fehler (immer, auch vor dem Klick), Knopf grau oder Hauptaktion, offene Blasen an korrigierten Feldern weg.
     *
     * @param felder alle Felder des Formulars, die einen Fehler haben können (die ohne Fehler verlieren den Rand)
     * @param knopf  der Speichern-, Weiter- oder Übernehmen-Knopf; null, wenn es keinen eigenen gibt
     */
    static void anwenden(Collection<? extends Node> felder, List<Sprechblase.Ziel> fehler, Formularbausteine.GrundKnopf knopf) {
        Set<Node> fehlerhaft = new HashSet<>();
        fehler.forEach(ziel -> fehlerhaft.add(ziel.feld()));
        for (Node feld : felder) {
            if (feld != null) {
                FehlerZelle.setzen(feld, fehlerhaft.contains(feld));
            }
        }
        if (knopf != null) {
            knopf.setGrund(null); // bleibt klickbar: Der Klick zeigt die Blasen
            knopf.unvollstaendig(!fehler.isEmpty());
        }
        Sprechblase.abgleichen(fehler);
    }

    /** Der Klick auf den grauen Knopf: Blase an jedem Fehlerfeld, Fokus ins erste; true = es gab Fehler (der Aufrufer speichert dann nicht). */
    static boolean zeigen(List<Sprechblase.Ziel> fehler, Node knopf) {
        if (fehler.isEmpty()) {
            return false;
        }
        Node probe = fehler.stream().map(Sprechblase.Ziel::feld).filter(feld -> feld != null).findFirst().orElse(knopf);
        if (!Sprechblase.moeglichAn(probe)) { // kein Fenster mit Blasenebene (zum Beispiel in einem Test): Der Fehler geht nie verloren
            Statusband.zeigen(MeldungBox.Typ.FEHLER, fehler.stream().map(Sprechblase.Ziel::text).collect(java.util.stream.Collectors.joining(" ")));
        } else {
            Sprechblase.zeigen(fehler, knopf);
        }
        AutoSpeichern.fehlerStumm(); // Der Grund steht schon an den Feldern: beim Zwischenspeichern keine zweite rote Meldung
        return true;
    }

    /** Ein Datumsfeld, dessen Text es als Datum nicht gibt (leer ist erlaubt): der Fehler mit seinem Feld, sonst null. */
    static Sprechblase.Ziel datumZiel(DatePicker feld) {
        if (!feld.isVisible()) {
            return null;
        }
        try {
            Datumsformat.datumLesen(feld.getEditor().getText());
            return null;
        } catch (IllegalArgumentException ungueltig) {
            return new Sprechblase.Ziel(feld, ungueltig.getMessage());
        }
    }

    /** Wie {@link #datumZiel}, für mehrere Felder (nur die sichtbaren mit ungültigem Text). */
    static List<Sprechblase.Ziel> datumZiele(List<DatePicker> felder) {
        return felder.stream().map(FehlerKonzept::datumZiel).filter(ziel -> ziel != null).toList();
    }

    /**
     * Der Dienst hat ein Datum abgelehnt, das es nicht gibt: Blase an jedem Datumsfeld mit rotem Rand ({@link FehlerZelle}), sonst am Knopf.
     */
    static void datumFehler(List<DatePicker> felder, String text, Node knopf) {
        List<Sprechblase.Ziel> ziele = felder.stream().filter(FehlerZelle::hat).map(feld -> new Sprechblase.Ziel(feld, text)).toList();
        if (ziele.isEmpty() || !Sprechblase.moeglichAn(knopf)) {
            amKnopf(text, knopf);
        } else {
            Sprechblase.zeigen(ziele, knopf);
            AutoSpeichern.fehlerStumm();
        }
    }

    /** Ein Fehler, der zu einem Feld passt: Blase am Feld (ohne Feld oder ohne Blasenebene am Knopf). */
    static void amFeld(Node feld, String text, Node knopf) {
        if (feld == null || !Sprechblase.moeglichAn(feld)) {
            amKnopf(text, knopf);
            return;
        }
        Sprechblase.zeigen(List.of(new Sprechblase.Ziel(feld, text)), knopf);
        AutoSpeichern.fehlerStumm();
    }

    /** Ein Fehler ohne einzelnes Feld (zum Beispiel die Ablehnung durch den Dienst): eine Blase am Knopf. */
    static void amKnopf(String text, Node knopf) {
        if (!Sprechblase.moeglichAn(knopf)) {
            Statusband.zeigen(MeldungBox.Typ.FEHLER, text); // Das Formular ist nicht zu sehen: Der Fehler geht nie verloren
            return;
        }
        Sprechblase.zeigen(List.of(new Sprechblase.Ziel(null, text)), knopf);
        AutoSpeichern.fehlerStumm();
    }
}
