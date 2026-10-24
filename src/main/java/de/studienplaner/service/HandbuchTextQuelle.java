package de.studienplaner.service;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Die einzige Stelle mit PDFBox: liest ein PDF lokal und liefert den Text je Seite. */
public final class HandbuchTextQuelle {

    private HandbuchTextQuelle() {
    }

    public static List<String> seiten(Path datei) {
        try {
            return seiten(Files.readAllBytes(datei));
        } catch (IOException e) {
            throw new ImportFehler(ImportText.HANDBUCH_DATEI);
        }
    }

    public static List<String> seiten(byte[] pdf) {
        try (PDDocument dokument = Loader.loadPDF(pdf)) {
            PDFTextStripper leser = new PDFTextStripper();
            leser.setSortByPosition(true);
            List<String> seiten = new ArrayList<>();
            for (int seite = 1; seite <= dokument.getNumberOfPages(); seite++) {
                leser.setStartPage(seite);
                leser.setEndPage(seite);
                seiten.add(leser.getText(dokument));
            }
            return seiten;
        } catch (IOException | RuntimeException e) {
            throw new ImportFehler(ImportText.HANDBUCH_DATEI);
        }
    }
}
