package de.studienplaner.ui;

/**
 * Schriftfarben der Eintragszeilen in "Heute", Tagesliste und "Anstehend": immer dunkel, unabhängig von Hintergrund,
 * Dringlichkeit, Hover und Auswahl (inline gesetzt, damit weder die Auswahl noch eine Zeilenfarbe sie auf Weiß kippt).
 * Der Kontrast zu allen Zeilenhintergründen ist mindestens 4,5 : 1 (siehe ListenFarbenTest).
 */
final class ListenFarben {

    /** Titel einer Zeile. */
    static final String TITEL = "-token-text";
    /** Nebentext in der Info-Box "Heute" (Zeilen liegen auf Weiß, dem hellen Rot der Frist von heute oder dem Blau der Auswahl). */
    static final String NEBEN_HEUTE = "-token-text-grau";
    /** Nebentext in den Kalenderlisten (dort gibt es zusätzlich den blauen Auswahl-Hintergrund, daher etwas dunkler). */
    static final String NEBEN_LISTE = "-token-text-grau";

    /** Alle Hintergründe, auf denen eine Zeile liegen kann. */
    static final java.util.List<String> HINTERGRUENDE = java.util.List.of("-token-flaeche", FristEtikett.HEUTE_HINTERGRUND,
            BearbeitetMarkierung.LISTE_FUELLUNG, "-gruppe-aktuell-grund");

    private ListenFarben() {
    }
}
