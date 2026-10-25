package de.studienplaner.service;

/**
 * Wie viele Lerneinheiten pro Woche zu einem Modul passen (rein). Tabelle nach LP: 3 und 4 LP 1 bis 2, 6 LP 2 bis 3, 8 und 9 LP 3 bis 4;
 * andere LP nehmen die nächstliegende Zeile (bei gleichem Abstand die kleinere). Mehr als die Obergrenze ist nur eine Warnung.
 */
public record Einheitenspanne(int min, int max) {

    private static final int[] LP = {3, 4, 6, 8, 9};
    private static final Einheitenspanne[] SPANNE = {
            new Einheitenspanne(1, 2), new Einheitenspanne(1, 2), new Einheitenspanne(2, 3),
            new Einheitenspanne(3, 4), new Einheitenspanne(3, 4)};

    public static Einheitenspanne von(int lp) {
        int beste = 0;
        for (int i = 1; i < LP.length; i++) {
            if (Math.abs(LP[i] - lp) < Math.abs(LP[beste] - lp)) {
                beste = i;
            }
        }
        return SPANNE[beste];
    }
}
