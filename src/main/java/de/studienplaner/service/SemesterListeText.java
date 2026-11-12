package de.studienplaner.service;

import java.util.List;
import java.util.stream.IntStream;

/**
 * Die Spalte "Semester" der Tabelle Module (reine Klasse, kein Spring, kein JavaFX): Steht ein Modul in jedem Semester des Studienverlaufs (S1 bis zum letzten),
 * steht dort "Jedes Semester" statt einer langen Liste. Das letzte Semester ist wie im Semesterbaum des Planers die größte der Zahlen Regelstudienzeit,
 * aktuelles Semester und höchstes geplantes Semester (höchstens {@link Studienverlauf#MAX_SEMESTER}); "Jedes Semester" gilt erst ab zwei Semestern.
 */
public final class SemesterListeText {

    public static final String JEDES = "Jedes Semester";

    private SemesterListeText() {
    }

    /** Das letzte Semester des Studienverlaufs. */
    public static int letztes(int regelstudienzeit, int aktuellesSemester, int hoechstesGeplant) {
        return Math.min(Studienverlauf.MAX_SEMESTER, Math.max(hoechstesGeplant, Math.max(regelstudienzeit, aktuellesSemester)));
    }

    /** Deckt die Liste jedes Semester von 1 bis {@code letztes} ab (und sind es mindestens zwei)? */
    public static boolean jedes(List<Integer> geplant, int letztes) {
        return letztes >= 2 && geplant.containsAll(IntStream.rangeClosed(1, letztes).boxed().toList());
    }
}
