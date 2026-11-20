package de.studienplaner.service;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Ein erfundener Auszug im Aufbau einer Sparkasse (Kopf, Buchungen mit Folgezeilen, Übertrag, Seitenfuß); nie echte Daten. */
class KontoauszugPdfTest {

    static final String AUSZUG = String.join("\n",
            "Beispielsparkasse", "Beispielstraße 1", "Kontoauszug 6/2026 Seite 1 von 2",
            "Datum Erläuterung Betrag EUR",
            "Kontostand am 31.05.2026, Auszug Nr. 5 1.000,00",
            "02.06.2026 Zahlungseingang 850,00",
            "Beispiel GmbH Lohn Mai",
            "03.06.2026 Kartenzahlung -12,34",
            "Beispiel Mensa Karte 1",
            "05.06.2026 Lastschrift -45,67",
            "Beispiel Versorger Abschlag Strom",
            "Mandat 1234567 Gläubiger-ID BEISPIEL",
            "Referenz ABC",
            "Diese Zeile gehört nicht mehr dazu",
            "Übertrag: 1.791,99",
            "Beispielsparkasse Fußzeile BLZ 000 000 00",
            "Kontoauszug 6/2026 Seite 2 von 2",
            "Datum Erläuterung Betrag EUR",
            "Übertrag: 1.791,99",
            "1 0.06.2026 Dauerauftrag -500,00",
            "Beispiel Vermieter Miete Juni",
            "12.06.2026 Lastschrift 20,00 S",
            "Beispiel Laden",
            "Kontostand am 30.06.2026 um 20:00 Uhr 1.271,99");

    @Test
    void buchungenMitZweckOhneKontostandUebertragUndFuss() {
        KontoauszugLeser.Ergebnis e = KontoauszugPdf.ausText(AUSZUG);
        assertThat(e.buchungen()).hasSize(5);
        assertThat(e.buchungen()).extracting(KontoauszugLeser.Buchung::datum).containsExactly(LocalDate.of(2026, 6, 2), LocalDate.of(2026, 6, 3),
                LocalDate.of(2026, 6, 5), LocalDate.of(2026, 6, 10), LocalDate.of(2026, 6, 12));
        assertThat(e.buchungen().get(0).betrag()).isEqualByComparingTo("850.00");
        assertThat(e.buchungen().get(0).text()).isEqualTo("Zahlungseingang Beispiel GmbH Lohn Mai");
        assertThat(KontoauszugLeser.rubrik(e.buchungen().get(0).text())).isEqualTo("Job");
        assertThat(e.buchungen().get(2).text()).as("höchstens drei Folgezeilen").doesNotContain("gehört nicht");
        assertThat(e.buchungen().get(3).betrag()).isEqualByComparingTo("-500.00");
        assertThat(KontoauszugLeser.rubrik(e.buchungen().get(3).text())).isEqualTo("Miete");
        assertThat(e.buchungen().get(4).betrag()).as("S = Soll = Ausgabe").isEqualByComparingTo("-20.00");
    }

    @Test
    void echtePdfMitPdfBoxUndKaputteDatei() throws Exception {
        ByteArrayOutputStream raus = new ByteArrayOutputStream();
        try (PDDocument d = new PDDocument()) {
            PDPage seite = new PDPage();
            d.addPage(seite);
            try (PDPageContentStream s = new PDPageContentStream(d, seite)) {
                s.beginText();
                s.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 10);
                s.setLeading(14);
                s.newLineAtOffset(40, 740);
                for (String z : List.of("Datum Erlauterung Betrag EUR", "03.06.2026 Kartenzahlung -12,34", "Beispiel Mensa", "Ubertrag: -12,34")) {
                    s.showText(z);
                    s.newLine();
                }
                s.endText();
            }
            d.save(raus);
        }
        KontoauszugLeser.Ergebnis e = KontoauszugPdf.lesen(raus.toByteArray());
        assertThat(e.buchungen()).singleElement().satisfies(b -> {
            assertThat(b.betrag()).isEqualByComparingTo("-12.34");
            assertThat(b.text()).isEqualTo("Kartenzahlung Beispiel Mensa");
        });
        assertThatThrownBy(() -> KontoauszugPdf.lesen(new byte[] {1, 2, 3})).isInstanceOf(IllegalArgumentException.class);
    }
}
