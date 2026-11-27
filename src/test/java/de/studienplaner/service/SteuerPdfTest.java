package de.studienplaner.service;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/** P6: Rauchtest der Steuer-Liste als PDF: wird erzeugt, lässt sich lesen und enthält die Kernwerte; nur erfundene Daten. */
class SteuerPdfTest {

    private static SteuerRechnung.Ergebnis ergebnis(List<SteuerRechnung.Uebertrag> liste) {
        return new SteuerRechnung.Ergebnis(SteuerWerte.fuer(2026), List.of(), 1230, 0, 0, 450.5, Optional.of(120.0), List.of(),
                List.of("Beispielhinweis Fahrtkosten"), liste);
    }

    private static String text(byte[] pdf) throws IOException {
        try (PDDocument d = Loader.loadPDF(pdf)) {
            return new PDFTextStripper().getText(d);
        }
    }

    private static int seiten(byte[] pdf) throws IOException {
        try (PDDocument d = Loader.loadPDF(pdf)) {
            return d.getNumberOfPages();
        }
    }

    @Test
    void listeMitKernwertenAufEinerSeite() throws IOException {
        byte[] pdf = SteuerPdf.erzeugen(2026, ergebnis(List.of(new SteuerRechnung.Uebertrag("Weg", "Anlage N, Zeile 31: Entfernung", "12 km"),
                new SteuerRechnung.Uebertrag("Arbeitsmittel", "Anlage N, Zeile 41: Arbeitsmittel", "230,00 €"))), LocalDate.of(2026, 11, 13));
        assertThat(seiten(pdf)).isEqualTo(1);
        String t = text(pdf);
        assertThat(t).contains("Steuern 2026").contains("Erstellt am 13.11.2026").contains("Anlage N, Zeile 31: Entfernung").contains("12 km")
                .contains("230,00 €").contains(SteuerRechnung.euro(450.5)).contains("Erstattung etwa " + SteuerRechnung.euro(120.0))
                .contains("Beispielhinweis Fahrtkosten");
        assertThat(SteuerPdf.dateiname(2026)).isEqualTo("Steuern-2026-Liste.pdf");
    }

    @Test
    void langeListeBrichtAufWeitereSeitenUm() throws IOException {
        List<SteuerRechnung.Uebertrag> liste = new ArrayList<>();
        for (int i = 1; i <= 80; i++) {
            liste.add(new SteuerRechnung.Uebertrag("Posten " + i, "Beispielzeile " + i, i + ",00 €"));
        }
        byte[] pdf = SteuerPdf.erzeugen(2026, ergebnis(liste), LocalDate.of(2026, 11, 13));
        assertThat(seiten(pdf)).isGreaterThan(1);
        assertThat(text(pdf)).contains("Beispielzeile 1").contains("Beispielzeile 80");
    }
}
