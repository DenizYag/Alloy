package de.studienplaner.service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * Reine Regeln für "Verfügbar ab" und "Abgabe bis" EINES Termins einer wöchentlichen Aufgabe (Ausnahme "Nur diesen Termin"):
 * die Frist der Serie, das Mitwandern der Frist beim Verschieben von "Verfügbar ab" und das Anheben einer Frist, die sonst vor
 * "Verfügbar ab" läge. Service und Formular rufen nur diese Klasse.
 */
public final class AufgabenTerminRegeln {

    private AufgabenTerminRegeln() {
    }

    /**
     * Die Frist des Termins laut Serie (ohne Ausnahme-Datum): der nächste Frist-Wochentag nach "Verfügbar ab"; am selben
     * Wochentag, aber nicht später als der Beginn, erst die Folgewoche.
     */
    public static LocalDateTime serienFrist(DayOfWeek verfuegbarWochentag, DayOfWeek fristWochentag, LocalDate ursprung,
                                            LocalTime beginn, LocalTime fristUhr) {
        long tage = Math.floorMod(fristWochentag.getValue() - verfuegbarWochentag.getValue(), 7);
        LocalDateTime frist = LocalDateTime.of(ursprung.plusDays(tage), fristUhr);
        return frist.isAfter(LocalDateTime.of(ursprung, beginn)) ? frist : frist.plusWeeks(1);
    }

    /** Verschiebt der Nutzer "Verfügbar ab", wandert eine nicht eigens gesetzte Frist um dieselben Tage mit. */
    public static LocalDate fristNachVerfuegbar(LocalDate alteVon, LocalDate neueVon, LocalDate frist, boolean eigens) {
        if (eigens || alteVon == null || neueVon == null || frist == null) {
            return frist;
        }
        return frist.plusDays(java.time.temporal.ChronoUnit.DAYS.between(alteVon, neueVon));
    }

    /**
     * Die Frist darf nie vor "Verfügbar ab" liegen: Läge sie davor, gilt das früheste Datum, an dem sie mit ihrer Uhrzeit
     * nicht davor liegt; sonst bleibt sie.
     */
    public static LocalDate fristAngehoben(LocalDateTime verfuegbar, LocalDate frist, LocalTime fristUhr) {
        if (verfuegbar == null || frist == null || fristUhr == null || !frist.atTime(fristUhr).isBefore(verfuegbar)) {
            return frist;
        }
        LocalDate tag = verfuegbar.toLocalDate();
        return tag.atTime(fristUhr).isBefore(verfuegbar) ? tag.plusDays(1) : tag;
    }
}
