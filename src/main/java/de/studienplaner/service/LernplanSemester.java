package de.studienplaner.service;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.TreeSet;

/**
 * Die Semester, aus denen man beim Lernplan wählt (rein): alle Semester, in denen im Profil ein Versuch vorkommt, dazu das aktuelle
 * und das nächste (aus der Uhr), aufsteigend und ohne Doppelte. Vorbelegt ist das aktuelle Semester.
 */
public final class LernplanSemester {

    /** Ein wählbares Semester: Fachsemester-Nummer und Text wie im Planer ("WiSe 2026/27"). */
    public record Wahl(int nummer, String text, boolean aktuell) {
        public Wahl(int nummer, String text) {
            this(nummer, text, false);
        }

        /** Gleich sind zwei Wahlen mit derselben Nummer und demselben Text; die Markierung "aktuell" zählt nicht. */
        @Override
        public boolean equals(Object o) {
            return o instanceof Wahl w && w.nummer == nummer && w.text.equals(text);
        }

        @Override
        public int hashCode() {
            return 31 * nummer + text.hashCode();
        }
    }

    private LernplanSemester() {
    }

    public static List<Wahl> optionen(Collection<Integer> vorkommend, int aktuell, LocalDate heute) {
        TreeSet<Integer> nummern = new TreeSet<>();
        vorkommend.stream().filter(n -> n != null && n >= 1).forEach(nummern::add);
        nummern.add(Math.max(1, aktuell));
        nummern.add(Math.max(1, aktuell) + 1);
        return nummern.stream().map(n -> new Wahl(n, SemesterName.name(n, aktuell, heute), n == Math.max(1, aktuell))).toList();
    }

    /** Die Vorbelegung: das aktuelle Semester. */
    public static Wahl vorbelegung(List<Wahl> optionen, int aktuell) {
        return optionen.stream().filter(w -> w.nummer() == Math.max(1, aktuell)).findFirst().orElse(optionen.get(0));
    }

    /** "Lernplan S3 WiSe 26/27" */
    public static String standardName(Wahl semester) {
        return Sprache.t("Lernplan ", "Study plan ") + semester.text();
    }
}
