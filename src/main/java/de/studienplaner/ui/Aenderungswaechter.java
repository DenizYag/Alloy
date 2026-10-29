package de.studienplaner.ui;

import java.util.function.LongSupplier;

/**
 * Wächter der Rückfrage "Änderungen speichern?" (reine Logik, getestet): Er sorgt dafür, dass nie zwei Dialoge zugleich offen
 * sind und dass für DIESELBE Aktion nicht nacheinander noch einmal gefragt wird. Hat der Nutzer geantwortet (Speichern oder
 * Verwerfen), gilt die Entscheidung kurz weiter (Freigabe): Löst eine Aktion mehrere Prüfungen hintereinander aus (z. B. erst
 * die Seite, dann das Hauptfenster), erscheint nur der erste Dialog.
 */
final class Aenderungswaechter {

    /** So lange gilt eine Antwort für weitere Prüfungen derselben Aktion. */
    static final long FREIGABE_MS = 1000;

    private final LongSupplier uhr;
    private boolean dialogOffen;
    private long freigabeBis = Long.MIN_VALUE;

    Aenderungswaechter(LongSupplier uhrMillis) {
        this.uhr = uhrMillis;
    }

    /** Für Tests: vergisst eine frühere Antwort (sonst gilt sie noch eine Sekunde). */
    void zuruecksetzen() {
        dialogOffen = false;
        freigabeBis = Long.MIN_VALUE;
    }

    /** Ist gerade ein Dialog offen? Dann darf kein zweiter erscheinen. */
    boolean dialogOffen() {
        return dialogOffen;
    }

    void dialogBeginnt() {
        dialogOffen = true;
    }

    void dialogEndet() {
        dialogOffen = false;
    }

    /** Der Nutzer hat gerade Speichern oder Verwerfen gewählt: Weitere Prüfungen derselben Aktion fragen nicht noch einmal. */
    void freigeben() {
        freigabeBis = uhr.getAsLong() + FREIGABE_MS;
    }

    /** Gilt die letzte Antwort noch für diese Prüfung? */
    boolean freigegeben() {
        return uhr.getAsLong() <= freigabeBis;
    }
}
