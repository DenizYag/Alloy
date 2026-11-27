package de.studienplaner.ui;

import java.util.Objects;

/**
 * Zustandslogik des Bearbeiten-Modus für Planer und Kalender (ohne Oberfläche, getestet).
 * <p>
 * Zwei Dinge sind unabhängig: die AUSWAHL (einfacher Klick, blau) und die BEARBEITETE Zeile bzw. der bearbeitete
 * Eintrag (per Doppelklick ins Formular geladen, Kennzeichnung in Bernstein). Der Bearbeiten-Modus endet nur durch
 * Speichern (Aktualisieren), Abbrechen, Löschen, einen Leerklick oder das Laden eines anderen Eintrags. Ein einfacher
 * Klick ändert ihn nie, und ein Doppelklick auf den Eintrag, der schon bearbeitet wird, lädt nichts neu (die Eingaben
 * gehen nie verloren).
 *
 * @param <K> der Schlüssel eines Eintrags (Versuch-ID, Eintrag-ID, "klausur-<id>")
 */
final class BearbeitenZustand<K> {

    /** Was die UI nach einem Ereignis tun soll. */
    enum Folge {
        /** Nichts ändert sich. */
        NICHTS,
        /** Den Eintrag ohne Rückfrage ins Formular laden. */
        LADEN,
        /** Erst "Änderungen speichern?", nur bei Erfolg den Eintrag laden. */
        FRAGEN_UND_LADEN,
        /** Den Bearbeiten-Modus ohne Rückfrage beenden (Formular zurück in den Ausgangszustand). */
        BEENDEN,
        /** Erst "Änderungen speichern?", nur bei Erfolg beenden. */
        FRAGEN_UND_BEENDEN
    }

    private K bearbeitet;
    // Das Vorkommen (z. B. der Tag einer Serie), das im Formular steht; null bei Einträgen ohne Serie.
    private Object vorkommen;
    private boolean aenderungen;

    /** Schlüssel des bearbeiteten Eintrags; null = Ausgangszustand (Erstellen). */
    K bearbeiteteId() {
        return bearbeitet;
    }

    boolean bearbeitetWird(K schluessel) {
        return bearbeitet != null && Objects.equals(bearbeitet, schluessel);
    }

    /** Dirty-Flag: Das Formular enthält ungespeicherte Änderungen. */
    void aenderungenSetzen(boolean wert) {
        this.aenderungen = wert;
    }

    boolean aenderungen() {
        return aenderungen;
    }

    /** Doppelklick oder ✎ auf einen Eintrag (mit dem Dirty-Flag des Zustands). */
    Folge doppelklick(K schluessel) {
        return doppelklick(schluessel, aenderungen);
    }

    /** Wie oben, mit ausdrücklichem Stand der Änderungen (ohne Vorkommen). */
    Folge doppelklick(K schluessel, boolean ungespeichert) {
        return doppelklick(schluessel, null, ungespeichert);
    }

    /**
     * Wie oben für Einträge mit Vorkommen: Der Schlüssel ist Eintrag UND Vorkommen. Ein anderer Tag derselben Serie ist ein
     * anderes Ziel und lädt neu (bei ungespeicherten Änderungen erst die Rückfrage); nur derselbe Tag lädt nichts neu.
     */
    Folge doppelklick(K schluessel, Object vorkommenNeu, boolean ungespeichert) {
        if (bearbeitet != null && bearbeitet.equals(schluessel) && Objects.equals(vorkommen, vorkommenNeu)) {
            return Folge.NICHTS; // derselbe Eintrag am selben Tag: das Formular zeigt ihn schon, nichts wird neu geladen
        }
        // Auch im Neu-Modus (nichts bearbeitet) gehen Eingaben nie ohne Rückfrage verloren.
        return ungespeichert ? Folge.FRAGEN_UND_LADEN : Folge.LADEN;
    }

    /** Einfacher Klick auf einen Eintrag: wählt ihn nur aus. */
    Folge einzelklick(K schluessel) {
        return Folge.NICHTS;
    }

    /**
     * Runde 13c (Master-Detail): einfacher Klick, während ein Eintrag im Formular steht: lädt den angeklickten Eintrag wie ein
     * Doppelklick (bei ungespeicherten Änderungen erst die Rückfrage). Ohne bearbeiteten Eintrag (Ausgangszustand, Neu) wählt er nur aus.
     */
    Folge einzelklickImFormular(K schluessel, Object vorkommenNeu, boolean ungespeichert) {
        return bearbeitet == null ? Folge.NICHTS : doppelklick(schluessel, vorkommenNeu, ungespeichert);
    }

    /** Klick ins Leere (mit dem Dirty-Flag des Zustands). */
    Folge leerklick() {
        return leerklick(aenderungen);
    }

    Folge leerklick(boolean ungespeichert) {
        if (bearbeitet == null) {
            return Folge.NICHTS;
        }
        return ungespeichert ? Folge.FRAGEN_UND_BEENDEN : Folge.BEENDEN;
    }

    /** Der Eintrag wurde ins Formular geladen. */
    void geladen(K schluessel) {
        geladen(schluessel, null);
    }

    /** Wie oben mit dem Vorkommen, das im Formular steht. */
    void geladen(K schluessel, Object vorkommenGeladen) {
        bearbeitet = schluessel;
        vorkommen = vorkommenGeladen;
        aenderungen = false;
    }

    /** Aktualisieren, Anlegen oder Löschen ist gelungen: wieder Ausgangszustand. */
    void speichern() {
        beendet();
    }

    /** Abbrechen: wieder Ausgangszustand. */
    void abbrechen() {
        beendet();
    }

    /** Der Bearbeiten-Modus ist zu Ende. */
    void beendet() {
        bearbeitet = null;
        vorkommen = null;
        aenderungen = false;
    }
}
