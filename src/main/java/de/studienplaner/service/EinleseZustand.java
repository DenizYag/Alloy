package de.studienplaner.service;

import java.util.function.LongSupplier;

/**
 * Der Zustand eines Einlese-Schritts im Import (rein, ohne JavaFX; die Uhr ist austauschbar): LEER, LAEDT, FERTIG oder FEHLER.
 * Das Ergebnis erscheint frühestens {@link #MINDESTDAUER_MS} nach dem Start, auch wenn das Lesen sofort fertig war, damit man den
 * Vorgang sieht. Ein verspätetes Ergebnis eines älteren Laufs (der Text wurde inzwischen geändert) wird ignoriert.
 */
public final class EinleseZustand {

    public enum Art { LEER, LAEDT, FERTIG, FEHLER }

    public static final long MINDESTDAUER_MS = 600;

    private final LongSupplier uhr;
    private Art eingang = Art.LEER;
    private String text = "";
    private long start;
    private int lauf;

    public EinleseZustand(LongSupplier uhr) {
        this.uhr = uhr;
    }

    /** Beginnt einen neuen Lauf; die Nummer gehört zum Ergebnis, das dieser Lauf meldet. */
    public int starten() {
        eingang = Art.LAEDT;
        text = "";
        start = uhr.getAsLong();
        return ++lauf;
    }

    /** Das Lesen war erfolgreich; @return false, wenn der Lauf schon veraltet ist. */
    public boolean fertig(int nummer, String ergebnis) {
        return melden(nummer, Art.FERTIG, ergebnis);
    }

    public boolean fehler(int nummer, String meldung) {
        return melden(nummer, Art.FEHLER, meldung);
    }

    /** Nichts zu lesen (leeres Feld, keine Datei); ein noch laufendes Lesen zählt nicht mehr. */
    public void leeren() {
        eingang = Art.LEER;
        text = "";
        lauf++;
    }

    /** Die Art, die jetzt angezeigt wird: Ein Ergebnis bleibt bis zur Mindestdauer ein Laden. */
    public Art art() {
        return restMs() > 0 ? Art.LAEDT : eingang;
    }

    /** Der Text zu FERTIG oder FEHLER, sonst leer. */
    public String text() {
        Art art = art();
        return art == Art.FERTIG || art == Art.FEHLER ? text : "";
    }

    /** Wie lange das Laden noch angezeigt wird, obwohl ein Ergebnis da ist (0 = nichts mehr zu warten). */
    public long restMs() {
        if (eingang != Art.FERTIG && eingang != Art.FEHLER) {
            return 0;
        }
        return Math.max(0, MINDESTDAUER_MS - (uhr.getAsLong() - start));
    }

    private boolean melden(int nummer, Art art, String ergebnis) {
        if (nummer != lauf) {
            return false;
        }
        eingang = art;
        text = ergebnis == null ? "" : ergebnis;
        return true;
    }
}
