package de.studienplaner.service;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Das PDF wird im Test selbst erzeugt (kein Binärfile im Repository). */
class HandbuchTextQuelleTest {

    private static byte[] pdf(List<List<String>> seiten) throws IOException {
        try (PDDocument dokument = new PDDocument()) {
            for (List<String> zeilen : seiten) {
                PDPage seite = new PDPage();
                dokument.addPage(seite);
                try (PDPageContentStream inhalt = new PDPageContentStream(dokument, seite)) {
                    inhalt.beginText();
                    inhalt.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 11);
                    inhalt.newLineAtOffset(50, 750);
                    inhalt.setLeading(14);
                    for (String zeile : zeilen) {
                        inhalt.showText(zeile);
                        inhalt.newLine();
                    }
                    inhalt.endText();
                }
            }
            ByteArrayOutputStream aus = new ByteArrayOutputStream();
            dokument.save(aus);
            return aus.toByteArray();
        }
    }

    @Test
    void liefertDenTextJeSeiteInDerReihenfolgeDerZeilen() throws IOException {
        byte[] daten = pdf(List.of(List.of("Studiengang", "Beispielkunde"),
                List.of("Modultyp Pflicht", "Titel Größe und Übung", "Sigle ZZ-PDF")));

        List<String> seiten = HandbuchTextQuelle.seiten(daten);

        assertThat(seiten).hasSize(2);
        assertThat(seiten.get(0)).contains("Studiengang").contains("Beispielkunde");
        assertThat(seiten.get(1).lines().map(String::strip).toList())
                .containsSubsequence("Modultyp Pflicht", "Titel Größe und Übung", "Sigle ZZ-PDF");
    }

    @Test
    void ausDemErzeugtenPdfEntstehtEinModul(@TempDir Path ordner) throws IOException {
        Path datei = ordner.resolve("handbuch.pdf");
        Files.write(datei, pdf(List.of(List.of("Studiengang", "Beispielkunde", "Stand: 01.02.2030"),
                List.of("Modultyp Pflicht, empfohlenes Semester: 3", "Titel Erprobung", "Sigle ZZ-PDF",
                        "Voraussetzungen für die Teilnahme Verbindlich: Keine", "Gesamtarbeitsaufwand des Moduls 6 LP"))));

        HandbuchErgebnis e = HandbuchParser.lesen(HandbuchTextQuelle.seiten(datei));

        assertThat(e.module()).hasSize(1);
        assertThat(e.module().get(0).kuerzel()).isEqualTo("ZZ-PDF");
        assertThat(e.module().get(0).cp()).isEqualByComparingTo("6");
        assertThat(e.stand()).isEqualTo("01.02.2030");
    }

    @Test
    void keinPdfOderFehlendeDateiSindVerstaendlicheFehler(@TempDir Path ordner) throws IOException {
        assertThatThrownBy(() -> HandbuchTextQuelle.seiten("Das ist kein PDF".getBytes()))
                .isInstanceOf(ImportFehler.class).hasMessage(ImportText.HANDBUCH_DATEI);
        assertThatThrownBy(() -> HandbuchTextQuelle.seiten(ordner.resolve("gibtEsNicht.pdf")))
                .isInstanceOf(ImportFehler.class).hasMessage(ImportText.HANDBUCH_DATEI);
    }
}
