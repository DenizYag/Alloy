package de.studienplaner.service;

import de.studienplaner.model.ModulStatus;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

/**
 * Erzeugt das PDF "Notenübersicht" (rein, ohne JavaFX und Spring; Muster {@link ArbeitsstundenPdf}): die bestandenen, benoteten Module
 * mit Note und Punkten. Die Gesamtnote kommt fertig aus {@link PrognoseService#aktuelleGesamtnote}, hier wird nichts gerechnet.
 */
public final class NotenPdf {

    /** @param gesamtnote null = noch keine; @param punkte Summe der Punkte der Module mit Note (aus den PrognoseDaten) */
    public record Kopf(String profilName, LocalDate erstellt, BigDecimal gesamtnote, int punkte) {
    }

    private static final float SEITE_B = PDRectangle.A4.getWidth();
    private static final float SEITE_H = PDRectangle.A4.getHeight();
    private static final float RAND = 48;
    private static final float ZEILE = 16;
    private static final float[] SPALTEN = {RAND, 370, 440}; // Modul, Note, Punkte (linke Kante)

    private NotenPdf() {
    }

    /** Nur BESTANDEN mit Note, sortiert nach Bereich und Name; @throws IllegalArgumentException wenn keines übrig bleibt. */
    public static byte[] erzeugen(Kopf kopf, List<ModulZeile> module) throws IOException {
        List<ModulZeile> zeilen = module.stream()
                .filter(m -> m.status() == ModulStatus.BESTANDEN && m.note() != null)
                .sorted(Comparator.comparing((ModulZeile m) -> m.bereichName() == null ? "" : m.bereichName(), String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(ModulZeile::name, String.CASE_INSENSITIVE_ORDER))
                .toList();
        if (zeilen.isEmpty()) {
            throw new IllegalArgumentException(NotenPdfText.KNOPF_GRUND);
        }
        PDFont normal = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
        PDFont fett = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
        try (PDDocument dokument = new PDDocument(); ByteArrayOutputStream aus = new ByteArrayOutputStream()) {
            dokument.getDocumentInformation().setTitle(NotenPdfText.TITEL);
            PDPageContentStream s = neueSeite(dokument);
            float y = SEITE_H - 56;
            text(s, NotenPdfText.TITEL, fett, 18, RAND, y);
            y -= 26;
            for (String z : List.of(NotenPdfText.profil(kopf.profilName()), NotenPdfText.erstellt(kopf.erstellt()),
                    NotenPdfText.gesamtnote(kopf.gesamtnote()), NotenPdfText.punkte(kopf.punkte()))) {
                text(s, z, normal, 10, RAND, y);
                y -= 15;
            }
            y -= 10;
            y = tabellenKopf(s, fett, y);
            for (ModulZeile m : zeilen) {
                if (y < 56) { // neue Seite mit wiederholtem Tabellenkopf
                    s.close();
                    s = neueSeite(dokument);
                    y = tabellenKopf(s, fett, SEITE_H - 56);
                }
                text(s, m.name(), normal, 9, SPALTEN[0] + 3, y);
                text(s, PrognoseText.stufe(BigDecimal.valueOf(m.note())), normal, 9, SPALTEN[1], y);
                text(s, String.valueOf(m.creditPoints()), normal, 9, SPALTEN[2], y);
                y -= ZEILE;
            }
            s.close();
            dokument.save(aus);
            return aus.toByteArray();
        }
    }

    /** Schreibt erst in eine Nebendatei, dann an den Zielort; die Meldung enthält nie einen Pfad. */
    public static void schreiben(Path ziel, byte[] pdf) throws IOException {
        Path temp = ziel.resolveSibling(ziel.getFileName() + ".tmp");
        try {
            Files.write(temp, pdf);
            Files.move(temp, ziel, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException | RuntimeException e) {
            try {
                Files.deleteIfExists(temp);
            } catch (IOException ignoriert) {
                // Aufräumen ist nur eine Gefälligkeit
            }
            throw new IOException(NotenPdfText.NICHT_GESPEICHERT);
        }
    }

    private static PDPageContentStream neueSeite(PDDocument dokument) throws IOException {
        PDPage seite = new PDPage(PDRectangle.A4);
        dokument.addPage(seite);
        return new PDPageContentStream(dokument, seite);
    }

    private static float tabellenKopf(PDPageContentStream s, PDFont fett, float y) throws IOException {
        s.setNonStrokingColor(0.88f);
        s.addRect(RAND, y - 4, SEITE_B - 2 * RAND, ZEILE);
        s.fill();
        text(s, NotenPdfText.SPALTE_MODUL, fett, 9, SPALTEN[0] + 3, y);
        text(s, NotenPdfText.SPALTE_NOTE, fett, 9, SPALTEN[1], y);
        text(s, NotenPdfText.spaltePunkte(), fett, 9, SPALTEN[2], y);
        return y - ZEILE - 2;
    }

    private static void text(PDPageContentStream s, String t, PDFont f, float groesse, float x, float y) throws IOException {
        s.setNonStrokingColor(0f);
        s.beginText();
        s.setFont(f, groesse);
        s.newLineAtOffset(x, y);
        s.showText(ArbeitsstundenPdf.reinText(t, f));
        s.endText();
    }
}
