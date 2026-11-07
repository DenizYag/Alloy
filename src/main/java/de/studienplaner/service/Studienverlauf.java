package de.studienplaner.service;

import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Studiengang;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reine Rechnung rund um den Studienbeginn (ohne JavaFX und Spring, die Uhr kommt als Parameter). Der Beginn steht als Text
 * "2024W" (WiSe 24/25) oder "2025S" (SoSe 25). Das Fachsemester ist die Zahl der Halbjahre seit dem Beginn (das Beginn-Semester
 * zählt als 1) plus die angerechneten Fachsemester. Die Zuordnung Halbjahr zu Datum kommt aus {@link SemesterDatum}, die
 * Anzeige aus {@link SemesterName}. Die Regelstudienzeit ist nie eine Obergrenze, nur {@link #MAX_SEMESTER}.
 */
public final class Studienverlauf {

    /** Gleiche Kappe wie im Planer, bei den Modulen und im Klausur-Termin-Import. */
    public static final int MAX_SEMESTER = 20;

    private static final Pattern BEGINN = Pattern.compile("(\\d{4})([WS])");

    private Studienverlauf() {
    }

    /** Ein Eintrag einer Liste; {@code wert} ist bei {@link Art#BEGINN} der Beginn ("2024W"), bei {@link Art#SEMESTER} die Nummer ("3"). */
    public record Eintrag(Art art, String wert, String text) {
        public boolean waehlbar() {
            return art == Art.BEGINN || art == Art.SEMESTER;
        }
    }

    /** Platzhalter und der Eintrag "Ältere anzeigen" bzw. "Weitere anzeigen" (AELTERE) sind keine Auswahl; ein Beginn und ein Semester sind wählbar. */
    public enum Art { PLATZHALTER, BEGINN, SEMESTER, AELTERE }

    /** Der Beginn als Text: "2024W" oder "2025S". */
    public static String beginnText(SemesterDatum.Halbjahr h) {
        return h.jahr() + (h.winter() ? "W" : "S");
    }

    /** Liest "2024W" oder "2025S"; null bei leer oder unlesbar. */
    public static SemesterDatum.Halbjahr beginn(String text) {
        if (text == null) {
            return null;
        }
        Matcher m = BEGINN.matcher(text.strip());
        return m.matches() ? new SemesterDatum.Halbjahr(Integer.parseInt(m.group(1)), "W".equals(m.group(2))) : null;
    }

    /**
     * Das aktuelle Fachsemester aus Beginn und angerechneten Fachsemestern (null = 0, Negatives zählt als 0), höchstens
     * {@link #MAX_SEMESTER}. null, wenn der Beginn leer, unlesbar oder noch nicht erreicht ist; dann gilt die alte Rechnung
     * (das gespeicherte aktuelle Semester).
     */
    public static Integer fachsemester(String beginn, Integer angerechnet, LocalDate heute) {
        SemesterDatum.Halbjahr start = beginn(beginn);
        if (start == null) {
            return null;
        }
        int seitBeginn = index(halbjahrHeute(heute)) - index(start) + 1;
        if (seitBeginn < 1) {
            return null;
        }
        int zusatz = angerechnet == null ? 0 : Math.max(0, angerechnet);
        return Math.min(MAX_SEMESTER, seitBeginn + zusatz);
    }

    /** Lage des heutigen Halbjahrs (Okt bis März Winter, April bis September Sommer); gilt für das aktuelle Fachsemester. */
    public static Semesterlage lageHeute(LocalDate heute) {
        return halbjahrHeute(heute).winter() ? Semesterlage.WINTER : Semesterlage.SOMMER;
    }

    /**
     * Lage des 1. Fachsemesters, wenn das Fachsemester {@code fachsemester} im heutigen Halbjahr liegt: ungerade Fachsemester
     * haben dieselbe Lage wie das erste, gerade die andere (wie {@code Studiengang.semesterlage}).
     */
    public static Semesterlage lageErstesSemester(int fachsemester, LocalDate heute) {
        Semesterlage jetzt = lageHeute(heute);
        return fachsemester % 2 == 1 ? jetzt : jetzt.andere();
    }

    /**
     * Die Liste für das Dropdown: Platzhalter, dann die Halbjahre von heute plus 1 rückwärts (neueste zuerst), zuletzt
     * "Ältere anzeigen". Ohne Zusatz reicht sie so weit zurück, dass ein Studium in der Regelstudienzeit ihren Beginn findet
     * (Regelstudienzeit Halbjahre, heute eingeschlossen); jeder Zusatz bringt ein Halbjahr mehr, höchstens bis zum Beginn, der
     * das Fachsemester {@link #MAX_SEMESTER} ergibt. Ist das erreicht, fehlt "Ältere anzeigen".
     */
    public static List<Eintrag> beginnListe(int regelstudienzeit, int anzahlZusatz, LocalDate heute) {
        return beginnListe(regelstudienzeit, anzahlZusatz, heute, null);
    }

    /**
     * Wie oben; ein gewählter oder gespeicherter Beginn {@code mitgefuehrt} ("2019W"), der nicht in der Liste steht, steht als eigener
     * Eintrag an seiner Stelle (neueste zuerst). null oder unlesbar = nur die Liste.
     */
    public static List<Eintrag> beginnListe(int regelstudienzeit, int anzahlZusatz, LocalDate heute, String mitgefuehrt) {
        int hoechstens = MAX_SEMESTER + 1;
        int anzahl = Math.min(hoechstens, Math.max(1, regelstudienzeit) + 1 + Math.max(0, anzahlZusatz));
        int heuteIndex = index(halbjahrHeute(heute));
        List<Eintrag> liste = new ArrayList<>();
        liste.add(new Eintrag(Art.PLATZHALTER, null, ProfilText.BEGINN_PLATZHALTER));
        for (int i = 0; i < anzahl; i++) {
            SemesterDatum.Halbjahr h = halbjahr(heuteIndex + 1 - i);
            liste.add(new Eintrag(Art.BEGINN, beginnText(h), SemesterName.halbjahr(h)));
        }
        SemesterDatum.Halbjahr h = beginn(mitgefuehrt);
        if (h != null && liste.stream().noneMatch(e -> beginnText(h).equals(e.wert()))) {
            int stelle = 1;
            while (stelle < liste.size() && liste.get(stelle).waehlbar() && index(beginn(liste.get(stelle).wert())) > index(h)) {
                stelle++;
            }
            liste.add(stelle, new Eintrag(Art.BEGINN, beginnText(h), SemesterName.halbjahr(h)));
        }
        if (anzahl < hoechstens) {
            liste.add(new Eintrag(Art.AELTERE, null, ProfilText.AELTERE_ANZEIGEN));
        }
        return liste;
    }

    /**
     * Die Liste für das Dropdown "Aktuelles Semester" (ohne Platzhalter): S1 bis Regelstudienzeit plus 4 plus {@code anzahlZusatz},
     * höchstens {@link #MAX_SEMESTER}, zuletzt "Weitere anzeigen" (fehlt bei der Obergrenze). Die Namen kommen aus der Lage des 1. Fachsemesters
     * und dem heutigen Datum: Bezugspunkt ist das erste Fachsemester, das heute liegt (S1 bei passender Lage, sonst S2); es heißt "(aktuell)".
     * Ein gewählter oder gespeicherter Wert {@code mitgefuehrt} ("15"), der nicht in der Liste steht, steht als eigener Eintrag an seiner Stelle.
     */
    public static List<Eintrag> semesterListe(Semesterlage ersteLage, int regelstudienzeit, int anzahlZusatz, LocalDate heute,
                                              String mitgefuehrt) {
        int anzahl = Math.min(MAX_SEMESTER, Math.max(1, regelstudienzeit) + 4 + Math.max(0, anzahlZusatz));
        int bezug = Studiengang.semesterlage(ersteLage, 1) == lageHeute(heute) ? 1 : 2;
        Integer extra = null;
        try {
            int n = mitgefuehrt == null ? 0 : Integer.parseInt(mitgefuehrt.strip());
            extra = n > anzahl && n <= MAX_SEMESTER ? n : null;
        } catch (NumberFormatException unlesbar) {
            // kein Wert mitgeführt
        }
        List<Eintrag> liste = new ArrayList<>();
        for (int n = 1; n <= anzahl; n++) {
            liste.add(semesterEintrag(n, bezug, heute));
        }
        if (extra != null) {
            liste.add(semesterEintrag(extra, bezug, heute));
        }
        if (anzahl < MAX_SEMESTER) {
            liste.add(new Eintrag(Art.AELTERE, null, ProfilText.WEITERE_ANZEIGEN));
        }
        return liste;
    }

    private static Eintrag semesterEintrag(int nummer, int bezug, LocalDate heute) {
        return new Eintrag(Art.SEMESTER, String.valueOf(nummer), SemesterName.mitAktuell(SemesterName.name(nummer, bezug, heute), nummer == bezug));
    }

    /** Der neutrale Hinweis, sobald das Fachsemester über der Regelstudienzeit liegt (erst ab Überschreitung); sonst leer. */
    public static Optional<String> hinweisRegelstudienzeit(int fachsemester, int regelstudienzeit) {
        return regelstudienzeit >= 1 && fachsemester > regelstudienzeit
                ? Optional.of(ProfilText.regelstudienzeitUeberschritten(fachsemester, regelstudienzeit))
                : Optional.empty();
    }

    // SemesterDatum.halbjahr(1, 1, heute) ist das Halbjahr von heute (Fachsemester 1 = aktuelles Semester).
    private static SemesterDatum.Halbjahr halbjahrHeute(LocalDate heute) {
        return SemesterDatum.halbjahr(1, 1, heute);
    }

    // Gleiche Zählung wie in SemesterDatum: SoSe y = 2y, WiSe ab Oktober y = 2y + 1.
    private static int index(SemesterDatum.Halbjahr h) {
        return h.jahr() * 2 + (h.winter() ? 1 : 0);
    }

    private static SemesterDatum.Halbjahr halbjahr(int index) {
        return new SemesterDatum.Halbjahr(Math.floorDiv(index, 2), Math.floorMod(index, 2) == 1);
    }
}
