package de.studienplaner.service;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.Optional;

/** Zeiträume des Arbeitsstunden-Exports (rein): Standard "letzter Monat", Monat, eigener Zeitraum, Semester, Prüfung, Dateiname. */
public final class ArbeitsstundenZeitraum {

    public record Zeitraum(LocalDate von, LocalDate bis) {
    }

    private ArbeitsstundenZeitraum() {
    }

    /** Der Standard im Dialog: der Monat vor dem heutigen. */
    public static YearMonth standardMonat(LocalDate heute) {
        return YearMonth.from(heute).minusMonths(1);
    }

    public static Zeitraum monat(YearMonth monat) {
        return new Zeitraum(monat.atDay(1), monat.atEndOfMonth());
    }

    /** Der Zeitraum des Fachsemesters (WiSe 1.10. bis 31.3., SoSe 1.4. bis 30.9.), wie überall über {@link SemesterDatum}. */
    public static Zeitraum semester(int semester, int aktuellesSemester, LocalDate heute) {
        SemesterDatum.Zeitraum z = SemesterDatum.zeitraum(semester, aktuellesSemester, heute);
        return new Zeitraum(z.von(), z.bis());
    }

    /** Der Grund, warum der Zeitraum nicht geht; leer = in Ordnung. */
    public static Optional<String> pruefen(LocalDate von, LocalDate bis) {
        if (von == null || bis == null) {
            return Optional.of(ArbeitsstundenText.DATUM_FEHLT);
        }
        return bis.isBefore(von) ? Optional.of(ArbeitsstundenText.ENDE_VOR_BEGINN) : Optional.empty();
    }

    private static final int NAME_MAX = 60;

    /**
     * "Arbeitsstunden_CafeMai_11-2026.pdf"; bei allen Jobs "AlleJobs" statt des Namens. Zeitraum deutsch geordnet: MM-JJJJ, bei
     * mehreren ganzen Monaten MM-JJJJ_bis_MM-JJJJ, sonst tagesgenau TT-MM-JJJJ_bis_TT-MM-JJJJ. Leerzeichen im Namen entfallen,
     * unzulässige Zeichen werden zu "-".
     */
    public static String dateiname(String jobName, boolean alleJobs, LocalDate von, LocalDate bis) {
        boolean ganzeMonate = von.getDayOfMonth() == 1 && bis.equals(YearMonth.from(bis).atEndOfMonth());
        YearMonth ersterMonat = YearMonth.from(von);
        YearMonth letzterMonat = YearMonth.from(bis);
        String zeitraum = !ganzeMonate ? von.format(TAG) + "_bis_" + bis.format(TAG)
                : ersterMonat.equals(letzterMonat) ? ersterMonat.format(MONAT)
                : ersterMonat.format(MONAT) + "_bis_" + letzterMonat.format(MONAT);
        return "Arbeitsstunden_" + dateinameTeil(alleJobs ? ArbeitsstundenText.ALLE_JOBS : jobName) + "_" + zeitraum + ".pdf";
    }

    private static final DateTimeFormatter MONAT = DateTimeFormatter.ofPattern("MM-yyyy");
    private static final DateTimeFormatter TAG = DateTimeFormatter.ofPattern("dd-MM-yyyy");

    private static String dateinameTeil(String name) {
        String s = (name == null ? "" : name).replaceAll("[\\\\/:*?\"<>|]", "-").replaceAll("\\s+", "");
        s = (s.length() > NAME_MAX ? s.substring(0, NAME_MAX) : s).replaceAll("\\.+$", "");
        return s.isEmpty() ? "Job" : s;
    }
}
