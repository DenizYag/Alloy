package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Erfundene Zeilen im Aufbau eines Depot-Transaktionsexports (Komma, alles in Anführungszeichen, Punkt als Dezimalzeichen). */
class DepotImportTest {

    @Test
    void kaeufeVerkaeufeErtraegeUndKeineKartenzahlungen() {
        String csv = String.join("\n",
                "\"datetime\",\"date\",\"account\",\"category\",\"type\",\"name\",\"amount\",\"currency\",\"description\"",
                "\"2026-09-02T08:00:00.000000Z\",\"2026-09-02\",\"DEFAULT\",\"TRADING\",\"SAVINGS_PLAN\",\"Beispiel-ETF\",\"-100.00\",\"EUR\",\"\"",
                "\"2026-10-02T08:00:00.000000Z\",\"2026-10-02\",\"DEFAULT\",\"TRADING\",\"SAVINGS_PLAN\",\"Beispiel-ETF\",\"-100.00\",\"EUR\",\"\"",
                "\"2026-10-15T08:00:00.000000Z\",\"2026-10-15\",\"DEFAULT\",\"TRADING\",\"BUY\",\"Beispiel AG\",\"-300.00\",\"EUR\",\"\"",
                "\"2026-10-20T08:00:00.000000Z\",\"2026-10-20\",\"DEFAULT\",\"TRADING\",\"SELL\",\"Beispiel AG\",\"150.00\",\"EUR\",\"\"",
                "\"2026-10-21T08:00:00.000000Z\",\"2026-10-21\",\"DEFAULT\",\"TRADING\",\"BUY_CANCELLED\",\"Beispiel AG\",\"-50.00\",\"EUR\",\"\"",
                "\"2026-10-25T08:00:00.000000Z\",\"2026-10-25\",\"DEFAULT\",\"CASH\",\"CARD_TRANSACTION\",\"\",\"-20.00\",\"EUR\",\"Einkauf Beispielladen\"",
                "\"2026-11-01T08:00:00.000000Z\",\"2026-11-01\",\"DEFAULT\",\"CASH\",\"INTEREST_PAYMENT\",\"\",\"3.50\",\"EUR\",\"\"");
        DepotImport.Ergebnis e = DepotImport.lesen(csv);
        assertThat(e.kaeufe()).isEqualTo(3);
        assertThat(e.netto()).isEqualTo(350.0);       // 500 gekauft − 150 verkauft
        assertThat(e.jeMonat()).isEqualTo(250.0);     // September 100, Oktober 400
        assertThat(e.ertraege()).isEqualTo(3.5);
        assertThat(e.von()).isEqualTo(LocalDate.of(2026, 9, 2));
        assertThat(e.uebersprungen()).isEqualTo(1);   // storniert
    }

    @Test
    void ohneDatumOderBetragEineVerstaendlicheMeldung() {
        assertThatThrownBy(() -> DepotImport.lesen("a,b\nx,y")).hasMessageContaining("Datum und Betrag");
        assertThatThrownBy(() -> DepotImport.lesen("date,amount\n2026-01-01,-5.00")).hasMessageContaining("kein Kauf");
    }
}
