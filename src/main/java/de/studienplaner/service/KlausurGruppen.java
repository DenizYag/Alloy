package de.studienplaner.service;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Sortierung und Gruppierung der Klausurübersicht (reine Logik, ohne JavaFX und Datenbank).
 * Semester absteigend (höchstes oben), Zeilen ohne Semester ganz unten unter "Ohne Semester". Innerhalb eines
 * Semesters nach Datum aufsteigend (ohne Datum zuletzt), dann nach Uhrzeit und Modulname. Vor jedem Semester
 * steht genau eine Kopfzeile. Jede Zeile und Kopfzeile kennt den Stand ihres Semesters (abgeschlossen, aktuell,
 * kommend), damit die UI nichts rechnen muss.
 */
public final class KlausurGruppen {

    /** Stand eines Semesters im Verhältnis zum aktuellen Semester des Profils. */
    public enum Stand { ABGESCHLOSSEN, AKTUELL, KOMMEND, OHNE_SEMESTER }

    /** Kopfzeile ODER Datenzeile: genau eines von kopf und zeile ist gesetzt. */
    public record Eintrag(String kopf, KlausurZeile zeile, Stand stand) {
        public boolean istKopf() {
            return kopf != null;
        }
    }

    /** Text der Kopfzeile ohne Semester. */
    public static final String OHNE_SEMESTER = Sprache.t("Ohne Semester", "No semester");

    private KlausurGruppen() {
    }

    /** Der Stand eines Semesters: kleiner als das aktuelle = abgeschlossen, gleich = aktuell, größer = kommend. */
    public static Stand stand(Integer semester, int aktuellesSemester) {
        if (semester == null) {
            return Stand.OHNE_SEMESTER;
        }
        int aktuell = Math.max(1, aktuellesSemester);
        return semester < aktuell ? Stand.ABGESCHLOSSEN : semester == aktuell ? Stand.AKTUELL : Stand.KOMMEND;
    }

    /**
     * @param aktuellesSemester das aktuelle Fachsemester des Profils
     * @param heute             das heutige Datum (bestimmt das Kalendersemester des aktuellen Semesters)
     */
    public static List<Eintrag> gruppieren(List<KlausurZeile> zeilen, int aktuellesSemester, LocalDate heute) {
        List<KlausurZeile> sortiert = new ArrayList<>(zeilen);
        sortiert.sort(Comparator
                .comparing((KlausurZeile z) -> z.semester() == null)
                .thenComparing(KlausurZeile::semester, Comparator.nullsLast(Comparator.<Integer>reverseOrder()))
                .thenComparing(KlausurZeile::datum, Comparator.nullsLast(Comparator.<LocalDate>naturalOrder()))
                .thenComparing(KlausurZeile::uhrzeit, Comparator.nullsLast(Comparator.<LocalTime>naturalOrder()))
                .thenComparing(KlausurZeile::terminNr, Comparator.nullsLast(Comparator.<Integer>naturalOrder()))
                .thenComparing(KlausurZeile::modulName, String.CASE_INSENSITIVE_ORDER));
        List<Eintrag> ergebnis = new ArrayList<>();
        boolean erster = true;
        Integer aktuelleGruppe = null;
        for (KlausurZeile z : sortiert) {
            Stand stand = stand(z.semester(), aktuellesSemester);
            if (erster || !Objects.equals(aktuelleGruppe, z.semester())) {
                ergebnis.add(new Eintrag(z.semester() == null ? OHNE_SEMESTER
                        : kopfText(z.semester(), aktuellesSemester, heute), null, stand));
                aktuelleGruppe = z.semester();
                erster = false;
            }
            ergebnis.add(new Eintrag(null, z, stand));
        }
        return ergebnis;
    }

    /** Die EINE Markierung in Semester-Auswahllisten: das aktuelle Semester heißt zum Beispiel "S3 WiSe 26/27 (aktuell)". */
    public static String mitAktuellMarke(String text, boolean aktuell) {
        return SemesterName.mitAktuell(text, aktuell);
    }

    /** "S3 WiSe 26/27", mit Zusatz " · abgeschlossen" (kleiner als das aktuelle Semester) bzw. " · aktuell" (das aktuelle). */
    public static String kopfText(int semester, int aktuellesSemester, LocalDate heute) {
        String zusatz = switch (stand(semester, aktuellesSemester)) {
            case ABGESCHLOSSEN -> Sprache.t(" · abgeschlossen", " · completed");
            case AKTUELL -> Sprache.t(" · aktuell", " · current");
            default -> "";
        };
        return SemesterName.name(semester, aktuellesSemester, heute) + zusatz;
    }
}
