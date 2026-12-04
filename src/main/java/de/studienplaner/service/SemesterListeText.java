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
    public static final String ALLE = Sprache.t("Alle Semester", "All semesters");

    private SemesterListeText() {
    }

    /** Das letzte Semester des Studienverlaufs. */
    public static int letztes(int regelstudienzeit, int aktuellesSemester, int hoechstesGeplant) {
        return Math.min(Studienverlauf.MAX_SEMESTER, Math.max(hoechstesGeplant, Math.max(regelstudienzeit, aktuellesSemester)));
    }

    /** P6: wie oben; das höchste geplante Semester kommt aus den Modul-Zeilen. */
    public static int letztes(int regelstudienzeit, int aktuellesSemester, List<ModulZeile> zeilen) {
        return letztes(regelstudienzeit, aktuellesSemester, zeilen.stream().flatMap(z -> z.geplanteSemester().stream()).mapToInt(Integer::intValue)
                .max().orElse(0));
    }

    /**
     * Die Zelle der Spalte "Semester" (Lauf Regeln-Anzeigen): der volle Text wie überall ("S4 WiSe 26/27"), bei mehreren der erste und " +n"; alle stehen im
     * Tooltip ({@link #tooltip}). Jedes Semester des Verlaufs: "Alle Semester"; keines: "–".
     *
     * @param mitLage die Semester mit Halbjahr in ihrer Reihenfolge
     */
    public static String zelle(List<String> mitLage, boolean jedes) {
        if (mitLage.isEmpty()) {
            return "–"; // bleibt deutsch: Gedankenstrich ohne Sprache
        }
        if (jedes) {
            return ALLE;
        }
        return mitLage.get(0) + (mitLage.size() > 1 ? " +" + (mitLage.size() - 1) : "");
    }

    /** Der Tooltip der Zelle: alle Semester mit Halbjahr. */
    public static String tooltip(List<String> mitLage) {
        return String.join(", ", mitLage);
    }

    /** Deckt die Liste jedes Semester von 1 bis {@code letztes} ab (und sind es mindestens zwei)? */
    public static boolean jedes(List<Integer> geplant, int letztes) {
        return letztes >= 2 && geplant.containsAll(IntStream.rangeClosed(1, letztes).boxed().toList());
    }
}
