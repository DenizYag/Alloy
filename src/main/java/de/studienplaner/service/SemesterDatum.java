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

    /** Kalenderhalbjahr eines Fachsemesters: jahr = Startjahr (WiSe 2027/28 hat jahr 2027). */
    public record Halbjahr(int jahr, boolean winter) {
    }

    /**
     * Prüfungsphase eines Semesters: 2,5 Monate vor Semesterende bis zum Semesterende.
     * WiSe 15.01.-31.03., SoSe 15.07.-30.09. Beide Grenzen gehören dazu.
     */
    public record Pruefungsphase(LocalDate von, LocalDate bis) {
        private static final java.time.format.DateTimeFormatter TAG_MONAT =
                java.time.format.DateTimeFormatter.ofPattern("dd.MM.");
        private static final java.time.format.DateTimeFormatter VOLL =
                java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy");

        public boolean enthaelt(LocalDate tag) {
            return tag != null && !tag.isBefore(von) && !tag.isAfter(bis);
        }

        /** "15.01.2028 – 31.03.2028" */
        public String text() {
            return VOLL.format(von) + " – " + VOLL.format(bis);
        }

        /** "15.01.–31.03.2028" */
        public String kurz() {
            return TAG_MONAT.format(von) + "–" + VOLL.format(bis);
        }
    }

    /**
     * Ordnet ein Fachsemester dem Kalenderhalbjahr zu: Das aktuelle Fachsemester entspricht dem Kalendersemester,
     * in dem "heute" liegt (Okt bis März = WiSe, April bis September = SoSe); die anderen zählen davon aus.
     * Dieselbe Zuordnung gilt für die Bezeichnungen im Planer.
     */
    public static Halbjahr halbjahr(int semester, int aktuellesSemester, LocalDate heute) {
        // SoSe des Jahres y hat den Index 2y, WiSe ab Oktober y den Index 2y+1.
        int heuteIndex = heute.getMonthValue() >= 10 ? heute.getYear() * 2 + 1
                : heute.getMonthValue() <= 3 ? (heute.getYear() - 1) * 2 + 1 : heute.getYear() * 2;
        int index = heuteIndex + (semester - Math.max(1, aktuellesSemester));
        return new Halbjahr(Math.floorDiv(index, 2), Math.floorMod(index, 2) == 1);
    }

    /** Die Prüfungsphase des Fachsemesters (siehe halbjahr für die Zuordnung). */
    public static Pruefungsphase pruefungsphase(int semester, int aktuellesSemester, LocalDate heute) {
        Halbjahr h = halbjahr(semester, aktuellesSemester, heute);
        return h.winter()
                ? new Pruefungsphase(LocalDate.of(h.jahr() + 1, 1, 15), LocalDate.of(h.jahr() + 1, 3, 31))
                : new Pruefungsphase(LocalDate.of(h.jahr(), 7, 15), LocalDate.of(h.jahr(), 9, 30));
    }

    /** "WiSe" oder "SoSe". */
    public String lage() {
        return winter ? "WiSe" : "SoSe";
    }

    /** Kurzbezeichnung ohne das Wort "Semester", z. B. "7 (SoSe)". */
    public String bezeichnung() {
        return nummer + " (" + lage() + ")";
    }
}
