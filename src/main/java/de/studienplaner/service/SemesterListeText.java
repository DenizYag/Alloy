package de.studienplaner.service;

import java.util.List;
import java.util.stream.IntStream;

/**
 * Die Spalte "Semester" der Tabelle Module (reine Klasse, kein Spring, kein JavaFX): Steht ein Modul in jedem Semester des Studienverlaufs (S1 bis zum letzten),
 * steht dort "Alle Semester" statt einer langen Liste. Das letzte Semester ist wie im Semesterbaum des Planers die größte der Zahlen Regelstudienzeit,
 * aktuelles Semester und höchstes geplantes Semester (höchstens {@link Studienverlauf#MAX_SEMESTER}); "Alle Semester" gilt erst ab zwei Semestern.
 */
public final class SemesterListeText {

    /** In der Spalte "Semester" (Plan): "Alle Semester"; "Jedes Semester" heißt dagegen das Angebot des Moduls (Spalte "Angeboten"). */
    public static final String ALLE = "Alle Semester";

    private SemesterListeText() {
    }

    /** Das letzte Semester des Studienverlaufs. */
    public static int letztes(int regelstudienzeit, int aktuellesSemester, int hoechstesGeplant) {
        return Math.min(Studienverlauf.MAX_SEMESTER, Math.max(hoechstesGeplant, Math.max(regelstudienzeit, aktuellesSemester)));
    }

    /** Die Spalte "Semester" kurz (Lauf Material-Wochen): "S4, S5", bei jedem Semester des Verlaufs "Alle Semester", ohne Semester "–". Das Halbjahr steht im Tooltip. */
    public static String kurz(List<Integer> geplant, int letztes) {
        if (geplant.isEmpty()) {
            return "–";
        }
        return jedes(geplant, letztes) ? ALLE : geplant.stream().map(n -> "S" + n).collect(java.util.stream.Collectors.joining(", "));
    }

    /** Deckt die Liste jedes Semester von 1 bis {@code letztes} ab (und sind es mindestens zwei)? */
    public static boolean jedes(List<Integer> geplant, int letztes) {
        return letztes >= 2 && geplant.containsAll(IntStream.rangeClosed(1, letztes).boxed().toList());
    }
}
