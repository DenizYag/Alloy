package de.studienplaner.service;

import java.util.List;

/**
 * Die zentrale Liste aller Allgemeinen Optionen mit Schlüssel, Standardwert und erlaubten Werten. Rein (ohne
 * Datenbank). Neue Optionen werden NUR hier ergänzt; Bezeichnungen und Erklärungen stehen in {@link OptionenText}.
 * Alle Werte sind ganze Zahlen aus einer festen Liste. Ein fehlender oder unbrauchbarer gespeicherter Wert ergibt den
 * Standardwert, nie einen Fehler.
 */
public enum Option {

    /** Dauer einer Einheit in Minuten (1 h oder 1,5 h). Wirkt in Lauf L2 auf neue Übungsblätter. */
    EINHEITSDAUER("einheitsdauer_minuten", Gruppe.KALENDER, 60, List.of(60, 90)),
    /** Wie die App die Punkte für Module nennt: 0 = LP (Standard), 1 = CP, 2 = ECTS, 3 = Credits ({@link Leistungseinheit}). */
    EINHEIT_BEZEICHNUNG("einheit_bezeichnung", Gruppe.ANZEIGE, 0, List.of(0, 1, 2, 3)),
    /** Wie viele Tage die Liste "Anstehend" im Kalender vorausschaut. */
    ANSTEHEND_TAGE("anstehend_tage", Gruppe.ANZEIGE, 30, List.of(14, 30, 60, 90)),
    /** Wie viele Einträge die Liste "Anstehend" höchstens zeigt. */
    ANSTEHEND_ANZAHL("anstehend_anzahl", Gruppe.ANZEIGE, 20, List.of(10, 20, 30, 50)),
    /** Zeigt die kurzen Tipps in der Leiste: 1 = ein (Standard), 0 = aus. */
    TIPPS_ANZEIGEN("tipps_anzeigen", Gruppe.ANZEIGE, 1, List.of(1, 0));

    /** Abschnitt der Seite, in der die Option steht (die Reihenfolge ist die der Seite). */
    public enum Gruppe { KALENDER, ANZEIGE }

    private final String schluessel;
    private final Gruppe gruppe;
    private final int standard;
    private final List<Integer> erlaubt;

    Option(String schluessel, Gruppe gruppe, int standard, List<Integer> erlaubt) {
        this.schluessel = schluessel;
        this.gruppe = gruppe;
        this.standard = standard;
        this.erlaubt = erlaubt;
    }

    public String getSchluessel() { return schluessel; }
    public Gruppe getGruppe() { return gruppe; }
    public int getStandard() { return standard; }
    public List<Integer> getErlaubt() { return erlaubt; }

    public boolean istErlaubt(int wert) {
        return erlaubt.contains(wert);
    }

    /** Liest einen gespeicherten Text; null, Müll oder ein nicht erlaubter Wert ergibt den Standard. */
    public int lesen(String roh) {
        if (roh == null) {
            return standard;
        }
        try {
            int wert = Integer.parseInt(roh.strip());
            return istErlaubt(wert) ? wert : standard;
        } catch (NumberFormatException kaputt) {
            return standard;
        }
    }
}
