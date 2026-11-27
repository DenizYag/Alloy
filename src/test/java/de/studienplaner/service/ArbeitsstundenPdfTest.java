package de.studienplaner.service;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Das PDF wird erzeugt und wieder gelesen; nur erfundene Daten. */
class ArbeitsstundenPdfTest {

    private static final LocalDate HEUTE = LocalDate.of(2026, 11, 15);

    private static ArbeitsstundenEinsatz e(String datum, int minuten, String job, int weg) {
        return new ArbeitsstundenEinsatz(LocalDate.parse(datum), LocalTime.of(9, 0), LocalTime.of(9, 0).plusMinutes(minuten),
                minuten, job, weg);
    }

    private static ArbeitsstundenPdf.Kopf kopf(boolean alle, String name, boolean weg, boolean unterschrift) {
        return new ArbeitsstundenPdf.Kopf(LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 31), alle ? "Alle Jobs" : "Kellner", alle,
                HEUTE, name, weg, unterschrift);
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
    void umlauteUndEszettBleibenErhaltenUndKopfStimmt() throws IOException {
        byte[] pdf = ArbeitsstundenPdf.erzeugen(kopf(false, null, true, false), List.of(e("2026-10-05", 90, "Café Müßig Öl", 30)));
        String t = text(pdf);
        assertTrue(t.contains("Café Müßig Öl"), t);
        assertTrue(t.contains("Arbeitsstunden"));
        assertTrue(t.contains("Zeitraum: 01.10.2026 bis 31.10.2026"), t);
        assertTrue(t.contains("Erstellt am: 15.11.2026"), t);
        assertTrue(t.contains("Montag"), t);
        assertTrue(t.contains("09:00") && t.contains("10:30"), t);
        assertTrue(t.contains("Seite 1 von 1"), t);
    }

    @Test
    void alleDatenImPdfSindDeutschKeinJahrMonatTag() throws IOException {
        String t = text(ArbeitsstundenPdf.erzeugen(kopf(true, null, true, true), List.of(e("2026-10-05", 90, "Kellner", 30))));
        assertFalse(java.util.regex.Pattern.compile("\\d{4}-\\d{2}-\\d{2}").matcher(t).find(), t);
        assertTrue(t.contains("05.10.2026") && t.contains("15.11.2026"), t);
    }

    @Test
    void nameNurAufWunsch() throws IOException {
        List<ArbeitsstundenEinsatz> eins = List.of(e("2026-10-05", 60, "Kellner", 0));
        assertFalse(text(ArbeitsstundenPdf.erzeugen(kopf(false, null, false, false), eins)).contains("Name:"));
        assertFalse(text(ArbeitsstundenPdf.erzeugen(kopf(false, "  ", false, false), eins)).contains("Name:"));
        assertTrue(text(ArbeitsstundenPdf.erzeugen(kopf(false, "Erika Beispiel", false, false), eins)).contains("Name: Erika Beispiel"));
    }

    @Test
    void summenMitUndOhneWegzeit() throws IOException {
        List<ArbeitsstundenEinsatz> eins = List.of(e("2026-10-05", 90, "Kellner", 30), e("2026-10-06", 150, "Kellner", 30));
        String mit = text(ArbeitsstundenPdf.erzeugen(kopf(false, null, true, false), eins));
        assertTrue(mit.contains("Arbeitszeit ohne Wegzeit") && mit.contains("4,00 h"), mit);
        assertTrue(mit.contains("Wegzeit gesamt") && mit.contains("1,00 h"), mit);
        assertTrue(mit.contains("Gesamt mit Wegzeit") && mit.contains("5,00 h"), mit);
        assertTrue(mit.contains("Woche 41"), mit);
        assertTrue(mit.contains("Summe Oktober 2026"), mit);
        String ohne = text(ArbeitsstundenPdf.erzeugen(kopf(false, null, false, false), eins));
        assertFalse(ohne.contains("Wegzeit"), ohne);
        assertTrue(ohne.contains("Arbeitszeit gesamt") && ohne.contains("4,00 h"), ohne);
    }

    @Test
    void alleJobsHabenAbschnitteUndGesamtsumme() throws IOException {
        List<ArbeitsstundenEinsatz> eins = List.of(e("2026-10-05", 60, "Büro", 0), e("2026-10-06", 120, "Kellner", 0));
        String t = text(ArbeitsstundenPdf.erzeugen(kopf(true, null, false, false), eins));
        assertTrue(t.contains("Job: Büro") && t.contains("Job: Kellner"), t);
        assertTrue(t.contains("Gesamt Büro") && t.contains("Gesamt Kellner"), t);
        assertTrue(t.contains("Gesamt aller Jobs") && t.contains("3,00 h"), t);
    }

    @Test
    void unterschriftsfeldNurAufWunsch() throws IOException {
        List<ArbeitsstundenEinsatz> eins = List.of(e("2026-10-05", 60, "Kellner", 0));
        assertFalse(text(ArbeitsstundenPdf.erzeugen(kopf(false, null, false, false), eins)).contains("Unterschrift"));
        String mit = text(ArbeitsstundenPdf.erzeugen(kopf(false, null, false, true), eins));
        assertTrue(mit.contains("Unterschrift") && mit.contains("Ort, Datum"), mit);
    }

    @Test
    void vieleEinsaetzeBrechenUmKopfWiederholtSichSeitenzahlStimmt() throws IOException {
        List<ArbeitsstundenEinsatz> eins = new ArrayList<>();
        for (int tag = 0; tag < 150; tag++) {
            eins.add(e(LocalDate.of(2026, 10, 1).plusDays(tag % 31).toString(), 60 + tag % 7, "Kellner im Gartenlokal", 15));
        }
        byte[] pdf = ArbeitsstundenPdf.erzeugen(kopf(false, null, true, true), eins);
        int n = seiten(pdf);
        assertTrue(n >= 4, "Seiten: " + n);
        String t = text(pdf);
        for (int i = 1; i <= n; i++) {
            assertTrue(t.contains("Seite " + i + " von " + n), "fehlt: Seite " + i);
        }
        assertFalse(t.contains("Seite 1 von " + (n + 1)));
        int koepfe = t.split("Wochentag", -1).length - 1;
        assertEquals(n, koepfe, "Tabellenkopf je Seite");
    }

    @Test
    void einsatzOhneUhrzeitZaehltNullUndHatFussnote() throws IOException {
        // P7: Vorher stand hier eine Nachtschicht (damals 0 Minuten); sie zählt jetzt, ohne Uhrzeit bleibt es 0.
        ArbeitsstundenEinsatz ohneUhrzeit = new ArbeitsstundenEinsatz(LocalDate.of(2026, 10, 5), null,
                null, ArbeitRechnung.minuten(null, null), "Kellner", 0);
        String t = text(ArbeitsstundenPdf.erzeugen(kopf(false, null, false, false), List.of(ohneUhrzeit)));
        assertTrue(t.contains("0,00 h *"), t);
        assertTrue(t.contains(ArbeitsstundenText.FUSSNOTE), t);
    }

    @Test
    void nachtschichtZaehltAchtStundenMitFolgetag() throws IOException {
        ArbeitsstundenEinsatz nachtschicht = new ArbeitsstundenEinsatz(LocalDate.of(2026, 10, 5), LocalTime.of(22, 0),
                LocalTime.of(6, 0), ArbeitRechnung.minuten(LocalTime.of(22, 0), LocalTime.of(6, 0)), "Kellner", 0);
        String t = text(ArbeitsstundenPdf.erzeugen(kopf(false, null, false, false), List.of(nachtschicht)));
        assertTrue(t.contains("06:00 +1"), t);
        assertTrue(t.contains("8,00 h"), t);
        assertFalse(t.contains(ArbeitsstundenText.FUSSNOTE), t);
    }

    @Test
    void nichtDarstellbareZeichenWerdenFragezeichenOhneAbsturz() throws IOException {
        String t = text(ArbeitsstundenPdf.erzeugen(kopf(false, null, false, false), List.of(e("2026-10-05", 60, "Café ş日", 0))));
        assertTrue(t.contains("Café ??"), t);
    }

    @Test
    void ohneEinsaetzeKeinPdf() {
        assertThrows(IllegalArgumentException.class, () -> ArbeitsstundenPdf.erzeugen(kopf(false, null, false, false), List.of()));
    }

    @Test
    void schreibenLegtDieDateiAnUndRaeumtAuf(@TempDir Path ordner) throws IOException {
        Path ziel = ordner.resolve("Arbeitsstunden_2026-10.pdf");
        byte[] pdf = ArbeitsstundenPdf.erzeugen(kopf(false, null, false, false), List.of(e("2026-10-05", 60, "Kellner", 0)));
        ArbeitsstundenPdf.schreiben(ziel, pdf);
        assertEquals(pdf.length, Files.size(ziel));
        try (var liste = Files.list(ordner)) {
            assertEquals(1, liste.count(), "keine Nebendatei");
        }
    }

    @Test
    void schreibenScheitertSauberOhneDenPfadzuNennen(@TempDir Path ordner) throws IOException {
        // Das Ziel ist ein gefüllter Ordner: Das Ersetzen geht auf jedem System nicht (wie bei einer geöffneten Datei).
        Path ziel = ordner.resolve("ziel.pdf");
        Files.createDirectory(ziel);
        Files.writeString(ziel.resolve("alt.txt"), "alt");
        IOException fehler = assertThrows(IOException.class, () -> ArbeitsstundenPdf.schreiben(ziel, new byte[] {1, 2, 3}));
        assertEquals(ArbeitsstundenText.NICHT_GESPEICHERT, fehler.getMessage());
        assertFalse(fehler.getMessage().contains(ordner.toString()));
        assertEquals("alt", Files.readString(ziel.resolve("alt.txt")));
        assertFalse(Files.exists(ordner.resolve("ziel.pdf.tmp")), "Nebendatei aufgeräumt");
    }

    @Test
    void schreibgeschuetzteDateiBleibtUnveraendert(@TempDir Path ordner) throws IOException {
        Path ziel = ordner.resolve("ziel.pdf");
        Files.writeString(ziel, "alt");
        assertTrue(ziel.toFile().setReadOnly());
        try {
            org.junit.jupiter.api.Assumptions.assumeTrue(System.getProperty("os.name").startsWith("Windows"),
                    "Ersetzen einer schreibgeschützten Datei scheitert nur unter Windows");
            assertThrows(IOException.class, () -> ArbeitsstundenPdf.schreiben(ziel, new byte[] {1, 2, 3}));
            assertEquals("alt", Files.readString(ziel));
            assertFalse(Files.exists(ordner.resolve("ziel.pdf.tmp")));
        } finally {
            ziel.toFile().setWritable(true);
        }
    }
}
