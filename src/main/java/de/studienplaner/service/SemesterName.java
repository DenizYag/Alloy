package de.studienplaner.service;

import java.time.LocalDate;

/**
 * Die EINE Stelle für den Namen eines Fachsemesters: "S1 WiSe 26/27" bzw. "S2 SoSe 27". Basis ist das Semester-Datum
 * ({@link SemesterDatum#halbjahr}), nie ein Anzeigetext. Das aktuelle Semester bekommt in Auswahllisten " (aktuell)"
 * ({@link #mitAktuell}), im schmalen Baum " · aktuell" ({@link #imBaum}).
 */
public final class SemesterName {

    private SemesterName() {
    }

    /** "S1 WiSe 26/27", "S2 SoSe 27" (Zuordnung des Fachsemesters zum Halbjahr wie überall über {@link SemesterDatum#halbjahr}). */
    public static String name(int semester, int aktuellesSemester, LocalDate heute) {
        return name(semester, SemesterDatum.halbjahr(semester, aktuellesSemester, heute));
    }

    public static String name(int semester, SemesterDatum.Halbjahr h) {
        return "S" + semester + " " + halbjahr(h);
    }

    /** Das Halbjahr allein, ohne Fachsemester-Nummer: "WiSe 24/25", "SoSe 25" (z. B. für den Studienbeginn). */
    public static String halbjahr(SemesterDatum.Halbjahr h) {
        return KlausurTerminParser.halbjahrText(h.jahr(), h.winter());
    }

    /** Auswahllisten: das aktuelle Semester heißt "S1 WiSe 26/27 (aktuell)". */
    public static String mitAktuell(String name, boolean aktuell) {
        return aktuell ? name + " (aktuell)" : name;
    }

    /** Schmaler Baum: "S1 WiSe 26/27 · aktuell". */
    public static String imBaum(String name, boolean aktuell) {
        return aktuell ? name + " · aktuell" : name;
    }
}
