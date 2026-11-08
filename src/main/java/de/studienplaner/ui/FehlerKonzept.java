package de.studienplaner.ui;

import javafx.scene.Node;
import javafx.scene.control.DatePicker;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BooleanSupplier;

/**
 * Die drei Handgriffe des Fehlerkonzepts, die jedes Formular braucht (siehe {@link Sprechblase}): nach jeder Änderung Ränder, Knopf und
 * offene Blasen abgleichen ({@link #anwenden}); beim Klick Blasen zeigen, wenn etwas fehlt ({@link #zeigen}); einen Fehler, den erst der
 * Dienst meldet und der kein einzelnes Feld hat, als Blase am Knopf zeigen ({@link #amKnopf}). Einen roten Text im Formular gibt es nicht.
 * <p>
 * Beim Verlassen (Seitenwechsel, Fenster schließen) läuft das Speichern "still" ({@link #still(BooleanSupplier)}): Dann erscheinen weder
 * Blasen noch Fehlermeldungen; der Versuch merkt sich nur, dass das Formular ungültig war. Blasen gibt es nur nach dem Klick auf den Knopf.
 */
final class FehlerKonzept {

    /** Läuft gerade ein stiller Speicherversuch beim Verlassen? */
    private static boolean still;
    /** Hat der stille Versuch einen Fehler abgewiesen (ungültiges Formular), den sonst eine Blase gezeigt hätte? */
    private static boolean abgewiesen;
    /** Das Formular, das zuletzt seinen Zustand gemeldet hat (das, an dem der Nutzer gerade arbeitet), und ob ihm etwas fehlt; schwach. */
    private static java.lang.ref.WeakReference<Formularbausteine.GrundKnopf> zuletzt = new java.lang.ref.WeakReference<>(null);
    private static boolean zuletztUngueltig;

    private FehlerKonzept() {
    }

    /** Ergebnis eines stillen Speicherversuchs: {@code abgewiesen} = das Formular ist ungültig (nichts wurde gespeichert, nichts gezeigt). */
    record Versuch(boolean gelungen, boolean abgewiesen) {
    }

    /**
     * Führt das Speichern beim Verlassen aus, ohne dass Blasen oder rote Meldungen erscheinen. Ist das Formular ungültig, gibt das
     * Speichern {@code false} zurück und {@link Versuch#abgewiesen()} ist wahr; der Aufrufer entscheidet dann (zum Beispiel "verwerfen?").
     */
    static Versuch still(BooleanSupplier speichern) {
        boolean vorher = still;
        boolean vorherAbgewiesen = abgewiesen;
        still = true;
        abgewiesen = false;
        try {
            boolean gelungen = speichern.getAsBoolean();
            return new Versuch(gelungen, abgewiesen);
        } finally {
            still = vorher;
            abgewiesen = vorherAbgewiesen;
        }
    }

    /** Läuft gerade ein stiller Versuch (dann zeigt nichts eine Blase oder eine rote Meldung)? */
    static boolean still() {
        return still;
    }

    /** Im stillen Versuch: Der Fehler wird nicht gezeigt, sondern nur gemerkt. */
    static void abweisen() {
        abgewiesen = true;
    }

    /**
     * Fehlen dem Formular, an dem der Nutzer zuletzt gearbeitet hat (und das noch im Fenster zu sehen ist), Angaben (Knopf grau)? Damit
     * weiß die Rückfrage beim Verlassen, dass sich nichts speichern lässt, ohne es zu versuchen.
     */
    static boolean sichtbarUngueltig() {
        Formularbausteine.GrundKnopf knopf = zuletzt.get();
        return knopf != null && zuletztUngueltig && sichtbar(knopf);
    }

    private static boolean sichtbar(Node knoten) {
        if (knoten.getScene() == null) {
            return false;
        }
        for (Node n = knoten; n != null; n = n.getParent()) {
            if (!n.isVisible()) {
                return false;
            }
        }
        return true;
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
            zuletzt = new java.lang.ref.WeakReference<>(knopf);
            zuletztUngueltig = !fehler.isEmpty();
        }
        Sprechblase.abgleichen(fehler);
    }

    /** Der Klick auf den grauen Knopf: Blase an jedem Fehlerfeld, Fokus ins erste; true = es gab Fehler (der Aufrufer speichert dann nicht). */
    static boolean zeigen(List<Sprechblase.Ziel> fehler, Node knopf) {
        if (fehler.isEmpty()) {
            return false;
        }
        if (still) { // Verlassen: keine Blase, kein Fokussprung; das Speichern bricht ab und der Aufrufer fragt "verwerfen?"
            abweisen();
            return true;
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
        if (still) {
            abweisen();
            return;
        }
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
        if (still) {
            abweisen();
            return;
        }
        if (feld == null || !Sprechblase.moeglichAn(feld)) {
            amKnopf(text, knopf);
            return;
        }
        Sprechblase.zeigen(List.of(new Sprechblase.Ziel(feld, text)), knopf);
        AutoSpeichern.fehlerStumm();
    }

    /** Ein Fehler ohne einzelnes Feld (zum Beispiel die Ablehnung durch den Dienst): eine Blase am Knopf. */
    static void amKnopf(String text, Node knopf) {
        if (still) {
            abweisen();
            return;
        }
        if (!Sprechblase.moeglichAn(knopf)) {
            Statusband.zeigen(MeldungBox.Typ.FEHLER, text); // Das Formular ist nicht zu sehen: Der Fehler geht nie verloren
            return;
        }
        Sprechblase.zeigen(List.of(new Sprechblase.Ziel(null, text)), knopf);
        AutoSpeichern.fehlerStumm();
    }
}
