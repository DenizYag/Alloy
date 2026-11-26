package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Runde 12 (Prüfung 26.11.2026): reine Logik, nur erfundene Werte. */
class Runde12LogikTest {

    /** R10-8: Die IBAN im Vorspann ist die des eigenen Kontos (8 Zeichen); IBANs in Buchungen zählen nicht; mehrere Konten geben keinen Teil. */
    @Test
    void eigenerIbanTeilKommtNurAusDemVorspann() {
        KontoauszugLeser.Ergebnis csv = KontoauszugLeser.lesen(String.join("\n", "Konto;DE00 1234 5678 9000 0007",
                "Buchungstag;Verwendungszweck;Betrag", "03.11.2026;Umbuchung DE00 1111 2222 3333 0008;-50,00"));
        assertThat(csv.eigenerIbanTeil()).isEqualTo("DE000007");
        assertThat(KontoauszugLeser.lesen(String.join("\n", "Buchungstag;Verwendungszweck;Betrag",
                "03.11.2026;Umbuchung DE00 1111 2222 3333 0008;-50,00")).eigenerIbanTeil()).isNull();

        KontoauszugLeser.Ergebnis pdf = KontoauszugPdf.ausText(String.join("\n", "Beispielbank", "IBAN DE00 1234 5678 9000 0009",
                "03.11.2026 Beispiel Mensa -4,50", "Max Muster DE00 1111 2222 3333 0008"));
        assertThat(pdf.eigenerIbanTeil()).isEqualTo("DE000009");
        assertThat(pdf.buchungen()).hasSize(1);

        assertThat(KontoauszugLeser.zusammen(List.of(csv, csv)).eigenerIbanTeil()).isEqualTo("DE000007");
        assertThat(KontoauszugLeser.zusammen(List.of(csv, pdf)).eigenerIbanTeil()).isNull();
    }

    /** R11-6: Zeitraum des Gewicht-Diagramms (Woche ist Standard) und das Mittel im gezeigten Abschnitt. */
    @Test
    void gewichtZeitraumZeigtNurDenAbschnittMitSeinemMittel() {
        java.time.LocalDate heute = java.time.LocalDate.of(2026, 11, 21);
        List<LebenRechnung.Gewicht> liste = List.of(new LebenRechnung.Gewicht(heute.minusYears(2), 90.0),
                new LebenRechnung.Gewicht(heute.minusDays(20), 80.0), new LebenRechnung.Gewicht(heute.minusDays(7), 78.0),
                new LebenRechnung.Gewicht(heute.minusDays(1), 77.0));
        assertThat(GewichtZeitraum.STANDARD).isEqualTo(GewichtZeitraum.WOCHE);
        assertThat(java.util.Arrays.stream(GewichtZeitraum.values()).map(GewichtZeitraum::titel))
                .containsExactly("Woche", "Monat", "3 Monate", "6 Monate", "1 Jahr");
        assertThat(GewichtZeitraum.WOCHE.ab(heute)).isEqualTo(heute.minusDays(7));
        assertThat(GewichtZeitraum.WOCHE.im(liste, heute)).extracting(LebenRechnung.Gewicht::kg).containsExactly(78.0, 77.0);
        assertThat(GewichtZeitraum.WOCHE.mittel(liste, heute)).contains(77.5);
        assertThat(GewichtZeitraum.MONAT.mittel(liste, heute)).contains(78.3);
        assertThat(GewichtZeitraum.JAHR.im(liste, heute)).hasSize(3);
        assertThat(GewichtZeitraum.WOCHE.mittelZeile(77.5)).isEqualTo("Mittel (Woche): 77,5 kg");
        assertThat(GewichtZeitraum.WOCHE.mittel(List.of(), heute)).isEmpty();
    }
}
