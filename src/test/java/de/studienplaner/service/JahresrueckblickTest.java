package de.studienplaner.service;

import de.studienplaner.model.Versuchsergebnis;
import de.studienplaner.service.LebenRechnung.Buchung;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class JahresrueckblickTest {

    private static Buchung buchung(LocalDate datum, String betrag, boolean einnahme, String rubrik) {
        return new Buchung(1L, datum, new BigDecimal(betrag), einnahme, rubrik, null, false);
    }

    private static Erfolge.Abzeichen abzeichen(Erfolge.Erfolg erfolg, boolean erreicht, LocalDate datum) {
        return new Erfolge.Abzeichen(erfolg, "Titel " + erfolg.name(), erreicht, datum, null, false, erreicht ? 1 : 0);
    }

    @Test
    void zaehltPunkteSchnittFinanzenUndErfolgeNurImJahr() {
        List<SemesterRueckblick.Ergebnis> versuche = List.of(
                new SemesterRueckblick.Ergebnis(1, Versuchsergebnis.BESTANDEN, 1.0, 6, 1),
                new SemesterRueckblick.Ergebnis(2, Versuchsergebnis.BESTANDEN, 3.0, 6, 1),
                new SemesterRueckblick.Ergebnis(3, Versuchsergebnis.NICHT_BESTANDEN, null, 6, 1));
        List<Buchung> buchungen = List.of(
                buchung(LocalDate.of(2026, 1, 10), "1000", true, "Gehalt"),
                buchung(LocalDate.of(2026, 2, 10), "300", false, "Miete"),
                buchung(LocalDate.of(2026, 2, 11), "500", false, FinanzKategorien.SPAREN),
                buchung(LocalDate.of(2026, 3, 1), "200", false, FinanzKategorien.UMBUCHUNG),
                buchung(LocalDate.of(2026, 6, 1), "999", false, "Spaeter")); // nach dem letzten Monat
        List<Erfolge.Abzeichen> abzeichen = List.of(
                abzeichen(Erfolge.Erfolg.ERSTE_KLAUSUR, true, LocalDate.of(2026, 2, 1)),
                abzeichen(Erfolge.Erfolg.KLAUSUREN_10, true, LocalDate.of(2025, 12, 31)),
                abzeichen(Erfolge.Erfolg.KLAUSUREN_25, false, null));

        Jahresrueckblick j = Jahresrueckblick.von(2026, YearMonth.of(2026, 3), versuche, 150, 90, buchungen, abzeichen);

        assertThat(j.lp()).isEqualTo(12);
        assertThat(j.bestandene()).isEqualTo(2);
        assertThat(j.schnitt()).isEqualByComparingTo("2.0");
        assertThat(j.lernMinuten()).isEqualTo(150);
        assertThat(j.arbeitMinuten()).isEqualTo(90);
        assertThat(j.einnahmen()).isEqualByComparingTo("1000");
        assertThat(j.ausgaben()).isEqualByComparingTo("300"); // Sparen und Umbuchung zählen nie
        assertThat(j.ersparnis()).isEqualByComparingTo("700");
        assertThat(j.erfolge()).containsExactly("Titel ERSTE_KLAUSUR");
    }

    @Test
    void leeresJahrIstNullUndOhneNote() {
        Jahresrueckblick j = Jahresrueckblick.von(2026, YearMonth.of(2026, 12), List.of(), -5, 0, List.of(), List.of());
        assertThat(j.lp()).isZero();
        assertThat(j.schnitt()).isNull();
        assertThat(j.lernMinuten()).isZero();
        assertThat(j.ersparnis()).isEqualByComparingTo("0");
        assertThat(j.erfolge()).isEmpty();
    }

    @Test
    void besterMonatUndLerntage() {
        Jahresrueckblick j = Jahresrueckblick.von(2026, YearMonth.of(2026, 12), List.of(), 600, 0, List.of(), List.of(), 9,
                java.util.Map.of(YearMonth.of(2026, 3), 100, YearMonth.of(2026, 5), 300, YearMonth.of(2026, 7), 300), java.util.Map.of());
        assertThat(j.lernTage()).isEqualTo(9);
        assertThat(j.lernMonat()).isEqualTo(new Jahresrueckblick.Monatsbest(YearMonth.of(2026, 5), 300));
        assertThat(j.arbeitMonat()).isNull();
    }
}
