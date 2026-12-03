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
    /** Runde 13 (P4): Stoppuhr mit Krone und Zeiger (Lern-Timer; die Uhr ohne Krone ist der Lern-Planer). */
    TIMER("M12 7a7 7 0 1 0 0.01 0z M12 10v4l3 2 M10 2h4 M12 2v5"),
    /** Notizblock mit Zeilen. */
    NOTIZEN("M6 3h12v18H6z M9 7h6 M9 11h6 M9 15h4"),
    /** Herz. */
    // Herz mit Pulslinie (Lifestyle: Gesundheit, Sport, Alltag)
    LEBEN("M12 20.5C5 15.5 3 12 3 8.8 3 6.1 5.1 4 7.7 4c1.7 0 3.3.9 4.3 2.3C13 4.9 14.6 4 16.3 4 18.9 4 21 6.1 21 8.8c0 3.2-2 6.7-9 11.7z M6.5 11.5h3l1.5-2.5 2 5 1.5-2.5h3"),
    /** Aktentasche mit Griff und Verschluss. */
    JOB("M3 8h18v12H3z M8 8V5a1 1 0 0 1 1-1h6a1 1 0 0 1 1 1v3 M3 13h18 M10 12v3h4v-3"),
    /** Fahne am Mast (Ziele). */
    ZIELE("M5 21V4 M5 4h12l-2 4 2 4H5");

    private final String pfad;

    MenueSymbol(String pfad) {
        this.pfad = pfad;
    }

    public String pfad() {
        return pfad;
    }
}
