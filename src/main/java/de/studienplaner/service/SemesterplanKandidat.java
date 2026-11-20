package de.studienplaner.service;

/**
 * Ein Modul in Schritt 2 des Semester-Planers: nicht bestanden, Lage passt zum Semester.
 *
 * @param sperrgrund      null = wählbar; sonst die fehlende Voraussetzung in einfachen Worten (Tooltip der ⚠-Spalte)
 * @param pflichtbereich  das Modul gehört zu einem Pflichtbereich
 * @param wahlFrei        das Modul gehört zu einem Wahl- oder Freibereich (immer niedrigere Priorität)
 * @param bereichPosition die Stelle seines Bereichs in der Reihenfolge des Profils (ohne Bereich: ganz hinten)
 */
public record SemesterplanKandidat(long modulId, String name, int lp, Integer regelsemester, String bereichName, String bereichFarbe,
                                   boolean pflichtbereich, boolean wahlFrei, int bereichPosition, String sperrgrund) {

    public boolean gesperrt() {
        return sperrgrund != null;
    }
}
