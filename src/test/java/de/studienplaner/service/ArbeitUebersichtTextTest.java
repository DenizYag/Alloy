package de.studienplaner.service;

import de.studienplaner.model.BewerbungStatus;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.Month;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ArbeitUebersichtTextTest {

    @Test
    void einsaetzeUndSaldo() {
        assertThat(ArbeitUebersichtText.einsaetze(720, Month.DECEMBER)).isEqualTo("12 Std. im Dezember");
        assertThat(ArbeitUebersichtText.einsaetze(90, Month.MAY)).isEqualTo("1,5 Std. im Mai");
        assertThat(ArbeitUebersichtText.einsaetze(0, Month.MAY)).isEqualTo("Noch kein Einsatz");
        assertThat(ArbeitUebersichtText.saldo(180)).isEqualTo("+3 Std.");
        assertThat(ArbeitUebersichtText.saldo(-120)).isEqualTo("−2 Std.");
        assertThat(ArbeitUebersichtText.saldo(0)).isEqualTo("±0 Std.");
    }

    @Test
    void jobsUndBewerbungen() {
        assertThat(ArbeitUebersichtText.jobs(0)).isEqualTo("Noch kein Job");
        assertThat(ArbeitUebersichtText.jobs(1)).isEqualTo("1 Job");
        assertThat(ArbeitUebersichtText.jobs(2)).isEqualTo("2 Jobs");
        assertThat(ArbeitUebersichtText.bewerbungen(0, 0, null)).isEqualTo("Noch keine Bewerbung");
        assertThat(ArbeitUebersichtText.bewerbungen(6, 4, LocalDate.of(2026, 12, 12))).isEqualTo("4 offen · nächste Frist 12.12.");
        assertThat(ArbeitUebersichtText.bewerbungen(2, 0, null)).isEqualTo("0 offen");
    }

    @Test
    void naechsteFristNurVonOffenenUndNichtVergangene() {
        LocalDate heute = LocalDate.of(2026, 12, 3);
        BewerbungZeile alt = zeile(BewerbungStatus.MERKLISTE, LocalDate.of(2026, 12, 1));
        BewerbungZeile spaet = zeile(BewerbungStatus.BEWORBEN, LocalDate.of(2026, 12, 20));
        BewerbungZeile bald = zeile(BewerbungStatus.BEWORBEN, LocalDate.of(2026, 12, 12));
        BewerbungZeile absage = zeile(BewerbungStatus.ABSAGE, LocalDate.of(2026, 12, 5));
        assertThat(BereichKennzahlen.bewerbungen(List.of(alt, spaet, bald, absage), heute)).isEqualTo("2 offen · nächste Frist 12.12.");
    }

    private static BewerbungZeile zeile(BewerbungStatus status, LocalDate frist) {
        return new BewerbungZeile(null, "Muster GmbH", "Stelle", status, null, null, frist, null, null, null, null);
    }
}
