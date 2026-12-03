package de.studienplaner.service;

import de.studienplaner.model.ModulStatus;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Das PDF wird erzeugt, gespeichert und wieder gelesen; nur erfundene Daten. */
class NotenPdfTest {

    @TempDir
    Path ordner;

    private static ModulZeile modul(String name, ModulStatus status, Double note) {
        return new ModulZeile(1L, name, 6, 1, List.of(), null, null, "Pflicht", null, status, note, 0, 3, false, 1, null, "",
                false, null, 0, null, null, null);
    }

    @Test
    void zeigtNurBestandeneMitNoteUndGesamtnote() throws IOException {
        NotenPdf.Kopf kopf = new NotenPdf.Kopf("Testprofil", LocalDate.of(2026, 11, 15), new BigDecimal("1.00"), 12);
        byte[] pdf = NotenPdf.erzeugen(kopf, List.of(
                modul("Mathematik Übung", ModulStatus.BESTANDEN, 1.7),
                modul("Programmierung", ModulStatus.BESTANDEN, 2.0),
                modul("Offenes Modul", ModulStatus.OFFEN, null)));
        Path datei = ordner.resolve("noten.pdf");
        NotenPdf.schreiben(datei, pdf);
        String text;
        try (PDDocument d = Loader.loadPDF(Files.readAllBytes(datei))) {
            text = new PDFTextStripper().getText(d);
        }
        assertTrue(text.contains("Mathematik Übung") && text.contains("Programmierung"));
        assertTrue(text.contains("1,7") && text.contains("Gesamtnote: 1,0"));
        assertTrue(text.contains(Leistungseinheit.name()));
        assertFalse(text.contains("Offenes Modul"));
    }

    @Test
    void ohneBestandenesModulKeinPdf() {
        NotenPdf.Kopf kopf = new NotenPdf.Kopf("P", LocalDate.of(2026, 11, 15), null, 0);
        assertThrows(IllegalArgumentException.class,
                () -> NotenPdf.erzeugen(kopf, List.of(modul("Offen", ModulStatus.OFFEN, null))));
    }
}
