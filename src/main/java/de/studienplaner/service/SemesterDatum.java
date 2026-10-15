package de.studienplaner.service;

import java.time.LocalDate;

/**
 * Ein Semester mit Kalenderdaten (WiSe 01.10. bis 31.03., SoSe 01.04. bis 30.09.).
 *
 * @param nummer  Fachsemester (1, 2, ...)
 * @param name    wie im Planer, z. B. "Semester 2 (SoSe)"
 * @param winter  true = Wintersemester (WiSe), false = Sommersemester (SoSe)
 * @param aktuell true beim aktuellen Semester des Profils
 */
public record SemesterDatum(int nummer, String name, boolean winter, LocalDate start, LocalDate ende,
                            boolean aktuell) {

    /** "WiSe" oder "SoSe". */
    public String lage() {
        return winter ? "WiSe" : "SoSe";
    }

    /** Kurzbezeichnung ohne das Wort "Semester", z. B. "7 (SoSe)". */
    public String bezeichnung() {
        return nummer + " (" + lage() + ")";
    }
}
