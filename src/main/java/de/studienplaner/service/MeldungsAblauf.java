package de.studienplaner.service;

import java.util.Optional;

/**
 * Die reine Logik der Meldung, die von unten einblendet (ohne JavaFX, getestet): Wie lange bleibt welche Art stehen, eine neue
 * Meldung ersetzt die laufende (keine Warteschlange, kein Stapeln) und die Maus über der Meldung hält die Zeit an. Die Oberfläche
 * ruft {@link #tick} in festen Schritten auf und blendet aus, wenn es {@code true} ergibt.
 */
public final class MeldungsAblauf {

    public enum Art { ERFOLG, HINWEIS, WARNUNG, FEHLER }

    /** Die gerade gezeigte Meldung; {@code nummer} zählt hoch, damit die Oberfläche eine ersetzte Meldung erkennt. */
    public record Meldung(Art art, String text, long nummer) {
    }

    public static final long DAUER_ERFOLG_MS = 3000;
    public static final long DAUER_SONST_MS = 6000;
    /** Die Meldung nach dem PDF-Speichern mit "Ordner öffnen": lang genug, um den Link in Ruhe zu finden. */
    public static final long DAUER_PDF_GESPEICHERT_MS = 15_000;
    /** Dauer einer Meldung, die erst der Nutzer schließt. */
    public static final long DAUERHAFT = Long.MAX_VALUE;

    private Meldung aktuell;
    private long rest;
    private boolean pausiert;
    private long zaehler;

    /** Wie lange eine Art stehen bleibt: Erfolg 3 Sekunden, Hinweis, Warnung und Fehler 6 Sekunden. */
    public static long dauer(Art art) {
        return art == Art.ERFOLG ? DAUER_ERFOLG_MS : DAUER_SONST_MS;
    }

    /** Lesezeit je Zeichen (etwa 15 Zeichen je Sekunde): Eine lange Meldung bleibt so lange stehen, dass man sie ganz lesen kann (Runde 8). */
    static final long MS_JE_ZEICHEN = 70;

    /** Wie {@link #dauer(Art)}, aber nie kürzer als die Lesezeit des Textes. */
    public static long dauer(Art art, String text) {
        return Math.max(dauer(art), text == null ? 0 : text.length() * MS_JE_ZEICHEN);
    }

    /**
     * Zeigt eine Meldung und ersetzt die laufende. Ein leerer Text schließt die laufende Meldung und zeigt nichts.
     *
     * @return die neue Meldung, leer bei leerem Text
     */
    public Optional<Meldung> zeigen(Art art, String text) {
        return zeigen(art, text, dauer(art));
    }

    /** Wie {@link #zeigen(Art, String)}, aber mit eigener Dauer (zum Beispiel {@link #DAUER_PDF_GESPEICHERT_MS}). */
    public Optional<Meldung> zeigen(Art art, String text, long dauerMs) {
        pausiert = false;
        if (text == null || text.isBlank()) {
            aktuell = null;
            return Optional.empty();
        }
        aktuell = new Meldung(art, text, ++zaehler);
        rest = dauerMs;
        return Optional.of(aktuell);
    }

    /** Wie {@link #zeigen}, aber die Meldung bleibt stehen, bis der Nutzer sie schließt oder ihre Aktion wählt (zum Beispiel "Stand übernehmen"). */
    public Optional<Meldung> zeigenDauerhaft(Art art, String text) {
        return zeigen(art, text, DAUERHAFT);
    }

    /** Die Maus liegt über der Meldung: Die Zeit läuft nicht weiter. */
    public void pausieren() {
        pausiert = true;
    }

    /** Die Maus ist weg: Die Restzeit läuft weiter (sie beginnt nicht von vorn). */
    public void fortsetzen() {
        pausiert = false;
    }

    public void schliessen() {
        aktuell = null;
        pausiert = false;
    }

    /** @return true, wenn die Zeit der Meldung in diesem Schritt abgelaufen ist (sie ist dann geschlossen) */
    public boolean tick(long millis) {
        if (aktuell == null || pausiert) {
            return false;
        }
        rest -= millis;
        if (rest > 0) {
            return false;
        }
        aktuell = null;
        return true;
    }

    public Optional<Meldung> aktuell() {
        return Optional.ofNullable(aktuell);
    }
}
