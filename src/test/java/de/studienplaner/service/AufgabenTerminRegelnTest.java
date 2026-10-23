package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;

class AufgabenTerminRegelnTest {

    private static final LocalDate MO = LocalDate.of(2026, 10, 19);

    @Test
    void serienFristIstDerNaechsteFristWochentag() {
        LocalDateTime frist = AufgabenTerminRegeln.serienFrist(DayOfWeek.MONDAY, DayOfWeek.SUNDAY, MO,
                LocalTime.of(8, 0), LocalTime.of(23, 59));
        assertThat(frist).isEqualTo(LocalDateTime.of(2026, 10, 25, 23, 59));
    }

    @Test
    void gleicherWochentagNichtSpaeterRueckEinWocheVor() {
        // Montag 08:00 bis Montag 07:00: erst die Folgewoche; Montag 08:00 bis Montag 09:00: am selben Tag.
        assertThat(AufgabenTerminRegeln.serienFrist(DayOfWeek.MONDAY, DayOfWeek.MONDAY, MO, LocalTime.of(8, 0),
                LocalTime.of(7, 0))).isEqualTo(LocalDateTime.of(2026, 10, 26, 7, 0));
        assertThat(AufgabenTerminRegeln.serienFrist(DayOfWeek.MONDAY, DayOfWeek.MONDAY, MO, LocalTime.of(8, 0),
                LocalTime.of(9, 0))).isEqualTo(LocalDateTime.of(2026, 10, 19, 9, 0));
    }

    @Test
    void fristWandertMitSolangeSieNichtEigensGesetztIst() {
        LocalDate frist = LocalDate.of(2026, 10, 25);
        assertThat(AufgabenTerminRegeln.fristNachVerfuegbar(MO, MO.plusDays(2), frist, false))
                .isEqualTo(LocalDate.of(2026, 10, 27));
        assertThat(AufgabenTerminRegeln.fristNachVerfuegbar(MO, MO.minusDays(3), frist, false))
                .isEqualTo(LocalDate.of(2026, 10, 22));
        assertThat(AufgabenTerminRegeln.fristNachVerfuegbar(MO, MO.plusDays(2), frist, true)).isEqualTo(frist);
        assertThat(AufgabenTerminRegeln.fristNachVerfuegbar(null, MO, frist, false)).isEqualTo(frist);
    }

    @Test
    void fristVorVerfuegbarWirdAngehoben() {
        LocalDateTime von = LocalDateTime.of(2026, 10, 28, 8, 0);
        // Vor dem Beginn: das früheste Datum, an dem die Uhrzeit nicht davor liegt.
        assertThat(AufgabenTerminRegeln.fristAngehoben(von, LocalDate.of(2026, 10, 25), LocalTime.of(23, 59)))
                .isEqualTo(LocalDate.of(2026, 10, 28));
        assertThat(AufgabenTerminRegeln.fristAngehoben(von, LocalDate.of(2026, 10, 25), LocalTime.of(7, 0)))
                .isEqualTo(LocalDate.of(2026, 10, 29));
        // Nicht davor: unverändert; fehlende Werte ändern nichts.
        assertThat(AufgabenTerminRegeln.fristAngehoben(von, LocalDate.of(2026, 10, 28), LocalTime.of(8, 0)))
                .isEqualTo(LocalDate.of(2026, 10, 28));
        assertThat(AufgabenTerminRegeln.fristAngehoben(null, LocalDate.of(2026, 10, 25), LocalTime.of(7, 0)))
                .isEqualTo(LocalDate.of(2026, 10, 25));
    }
}
