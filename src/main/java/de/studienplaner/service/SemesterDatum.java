package de.studienplaner.service;

import java.time.LocalDate;

/**
 * Ein Semester mit Kalenderdaten (WiSe 01.10. bis 31.03., SoSe 01.04. bis 30.09.).
 *
 * @param nummer  Fachsemester (1, 2, ...)
 * @param name    z. B. "S2 SoSe 27" (siehe {@link SemesterName})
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
        int index = halbjahrIndex(heute) +(semester - Math.max(1, aktuellesSemester));
        return new Halbjahr(Math.floorDiv(index, 2), Math.floorMod(index, 2) == 1);
    }

    /**
     * P2: Die EINE Quelle für die Lage (WiSe/SoSe) eines Fachsemesters, dieselbe Zuordnung wie Namen und Prüfungsphasen. Die gespeicherte
     * Lage des 1. Fachsemesters zählt hier nicht (sie veraltet ohne Studienbeginn, siehe {@code StudiengangService.semesterHinweis}).
     */
    public static de.studienplaner.model.Semesterlage lage(int semester, int aktuellesSemester, LocalDate heute) {
        return halbjahr(semester, aktuellesSemester, heute).winter() ? de.studienplaner.model.Semesterlage.WINTER
                : de.studienplaner.model.Semesterlage.SOMMER;
    }

    /**
     * Umkehrung von {@link #halbjahr}: das Fachsemester, in dem dieses Datum liegt (Okt bis März = WiSe, April bis September = SoSe);
     * null, wenn es vor dem ersten Fachsemester liegt.
     */
    public static Integer nummerZuDatum(LocalDate datum, int aktuellesSemester, LocalDate heute) {
        int nummer = Math.max(1, aktuellesSemester) + halbjahrIndex(datum) - halbjahrIndex(heute);
        return nummer < 1 ? null : nummer;
    }

    /** SoSe des Jahres y hat den Index 2y, WiSe ab Oktober y den Index 2y+1 (Januar bis März gehören zum WiSe des Vorjahres). */
    private static int halbjahrIndex(LocalDate tag) {
        return tag.getMonthValue() >= 10 ? tag.getYear() * 2 + 1
                : tag.getMonthValue() <= 3 ? (tag.getYear() - 1) * 2 + 1 : tag.getYear() * 2;
    }

    /** Die Prüfungsphase des Fachsemesters (siehe halbjahr für die Zuordnung). */
    public static Pruefungsphase pruefungsphase(int semester, int aktuellesSemester, LocalDate heute) {
        Halbjahr h = halbjahr(semester, aktuellesSemester, heute);
        return h.winter()
                ? new Pruefungsphase(LocalDate.of(h.jahr() + 1, 1, 15), LocalDate.of(h.jahr() + 1, 3, 31))
                : new Pruefungsphase(LocalDate.of(h.jahr(), 7, 15), LocalDate.of(h.jahr(), 9, 30));
    }

    /** Von-bis eines Semesters, beide Tage gehören dazu. */
    public record Zeitraum(LocalDate von, LocalDate bis) {
        public boolean enthaelt(LocalDate tag) {
            return tag != null && !tag.isBefore(von) && !tag.isAfter(bis);
        }
    }

    /** Der Zeitraum des Fachsemesters: WiSe 01.10. bis 31.03., SoSe 01.04. bis 30.09. (Ende = Tag vor dem nächsten Start). */
    public static Zeitraum zeitraum(int semester, int aktuellesSemester, LocalDate heute) {
        Halbjahr h = halbjahr(semester, aktuellesSemester, heute);
        return h.winter() ? new Zeitraum(LocalDate.of(h.jahr(), 10, 1), LocalDate.of(h.jahr() + 1, 3, 31))
                : new Zeitraum(LocalDate.of(h.jahr(), 4, 1), LocalDate.of(h.jahr(), 9, 30));
    }

    /** Das Kalenderhalbjahr, in dem dieser Tag liegt (unabhängig vom aktuellen Fachsemester des Profils). */
    public static Zeitraum zeitraumZuDatum(LocalDate tag) {
        int index = halbjahrIndex(tag);
        return zeitraum(1, 1, LocalDate.of(Math.floorDiv(index, 2), Math.floorMod(index, 2) == 1 ? 10 : 4, 1));
    }

    /** "WiSe" oder "SoSe" (Kürzel aus {@link de.studienplaner.model.Semesterlage}). */
    public String lage() {
        return (winter ? de.studienplaner.model.Semesterlage.WINTER : de.studienplaner.model.Semesterlage.SOMMER).getKuerzel();
    }

    /** Kurzbezeichnung ohne das Wort "Semester", z. B. "7 (SoSe)". */
    public String bezeichnung() {
        return nummer + " (" + lage() + ")";
    }
}
