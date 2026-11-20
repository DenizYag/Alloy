package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.charset.Charset;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

/** Erfundene Kontoauszüge in drei Bank-Formaten (Vorspann, Soll/Haben, englisch); nie echte Daten. */
class KontoauszugLeserTest {

    @Test
    void deutscherAuszugMitVorspannUndAnfuehrungszeichen() {
        String csv = String.join("\n",
                "\"Kontonummer:\";\"DE00 0000 0000 0000 0000 00\";",
                "\"Zeitraum:\";\"01.11.2026 - 13.11.2026\";",
                "",
                "\"Buchungstag\";\"Wertstellung\";\"Buchungstext\";\"Beguenstigter/Zahlungspflichtiger\";\"Verwendungszweck\";\"Betrag (EUR)\"",
                "\"03.11.2026\";\"03.11.2026\";\"Lastschrift\";\"Beispiel Markt\";\"Einkauf; Filiale 1\";\"-23,45\"",
                "\"01.11.2026\";\"01.11.2026\";\"Gutschrift\";\"Beispiel GmbH\";\"Nettolohn Oktober\";\"1.234,56\"",
                "\"02.11.2026\";\"02.11.2026\";\"Dauerauftrag\";\"Beispiel Vermieter\";\"Miete November\";\"-450,00\"",
                "\"kaputt\";\"x\";\"x\";\"x\";\"x\";\"abc\"");
        KontoauszugLeser.Ergebnis e = KontoauszugLeser.lesen(csv);
        assertThat(e.buchungen()).hasSize(3);
        assertThat(e.uebersprungen()).isEqualTo(1);
        KontoauszugLeser.Buchung b = e.buchungen().get(0);
        assertThat(b.datum()).isEqualTo(LocalDate.of(2026, 11, 3));
        assertThat(b.betrag()).isEqualByComparingTo("-23.45");
        assertThat(b.text()).isEqualTo("Beispiel Markt Einkauf; Filiale 1");
        assertThat(e.buchungen().get(1).betrag()).isEqualByComparingTo("1234.56");
        assertThat(KontoauszugLeser.rubrik(e.buchungen().get(1).text())).as("Nettolohn ist Job, nicht Netto").isEqualTo("Job");
        assertThat(KontoauszugLeser.rubrik(e.buchungen().get(2).text())).isEqualTo("Miete");
        assertThat(KontoauszugLeser.rubrik("Beispiel Laden")).isEqualTo("Sonstiges");
        assertThat(e.buchungen().get(0).schluessel()).isEqualTo(KontoauszugLeser.lesen(csv).buchungen().get(0).schluessel());
    }

    @Test
    void sollHabenKurzesDatumUndWindowsZeichensatz() {
        String csv = "Datum;Auftraggeber;Verwendungszweck;Soll;Haben\n05.11.26;Beispiel Bäckerei;Brötchen;3,20;\n06.11.26;Beispiel Eltern;Zuschuss;;100,00\n";
        KontoauszugLeser.Ergebnis e = KontoauszugLeser.lesen(csv.getBytes(Charset.forName("windows-1252")));
        assertThat(e.buchungen()).extracting(KontoauszugLeser.Buchung::betrag).usingElementComparator(BigDecimal::compareTo)
                .containsExactly(new BigDecimal("-3.20"), new BigDecimal("100.00"));
        assertThat(e.buchungen().get(0).text()).contains("Bäckerei");
        assertThat(e.buchungen().get(0).datum()).isEqualTo(LocalDate.of(2026, 11, 5));
    }

    @Test
    void englischeSpaltenKommaTrennerUndKeineTabelle() {
        String csv = "Date,Payee,Description,Amount\n2026-11-07,Beispiel Shop,\"Order 1,2\",\"-1,234.50\"\n";
        assertThat(KontoauszugLeser.lesen(csv).buchungen()).singleElement()
                .satisfies(b -> assertThat(b.betrag()).isEqualByComparingTo("-1234.50"));
        KontoauszugLeser.Ergebnis leer = KontoauszugLeser.lesen("nur Text\nohne Tabelle");
        assertThat(KontoauszugLeser.fehler(leer)).isPresent();
    }
}
