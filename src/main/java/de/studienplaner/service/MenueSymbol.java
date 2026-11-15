package de.studienplaner.service;

/** Die Piktogramme der Kacheln und Bereiche: einfache Linienzeichnungen (SVG-Pfad, 24 x 24), keine Emojis. */
public enum MenueSymbol {
    BEREICHE("M3 3h8v8H3z M13 3h8v8h-8z M3 13h8v8H3z M13 13h8v8h-8z"),
    MODULE("M5 3h13v15H7a2 2 0 0 0-2 2z M5 20a2 2 0 0 0 2 1h11 M9 7h6 M9 11h6"),
    PLANER("M3 21h4v-7H3z M10 21h4V9h-4z M17 21h4V3h-4z"),
    KLAUSUR("M6 2h9l5 5v15H6z M14 2v6h6 M9 13h8 M9 17h8"),
    KALENDER("M4 5h16v16H4z M4 10h16 M8 3v4 M16 3v4"),
    LERNEN("M12 3a9 9 0 1 0 0.01 0z M12 7v5l3 2"),
    /** Achsen, Linie mit Knicken und Pfeilspitze nach oben rechts. */
    PROGNOSE("M3 3v18h18 M6 17l4-5 3 3 6-8 M15 7h4v4"),
    /** Kalender mit Wochenraster (Kästchen in Spalten). */
    SEMESTERPLANER("M3 4h18v17H3z M3 9h18 M9 9v12 M15 9v12 M7 2v4 M17 2v4"),
    /** Aktentasche mit Griff und Verschluss. */
    JOB("M3 8h18v12H3z M8 8V5a1 1 0 0 1 1-1h6a1 1 0 0 1 1 1v3 M3 13h18 M10 12v3h4v-3");

    private final String pfad;

    MenueSymbol(String pfad) {
        this.pfad = pfad;
    }

    public String pfad() {
        return pfad;
    }
}
