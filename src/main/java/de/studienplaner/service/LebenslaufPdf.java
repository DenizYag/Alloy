package de.studienplaner.service;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;

/**
 * Runde 15 (Karriere): erzeugt den Lebenslauf als PDF (rein, ohne JavaFX und Spring): A4 hoch, schlicht, Helvetica wie
 * {@link ArbeitsstundenPdf} (Zeichen und Umbruch von dort). Abschnitte Studium, bestandene Module, Berufserfahrung, Kenntnisse, Sprachen;
 * leere eigene Abschnitte fehlen. Lange Listen brechen über Seiten um.
 */
public final class LebenslaufPdf {

    /** Eine Zeile mit Text links und Angabe rechts (Modul und Note, Job und Zeitraum). */
    public record Zeile(String links, String rechts) { }

    /**
     * @param name     „Dein Name“ des Profils; leer = keine Zeile
     * @param schnitt  Durchschnitt als Text („1,7“); null = noch keine Note
     */
    public record Inhalt(String name, String hochschule, String studium, int semester, String schnitt, List<Zeile> module, List<Zeile> jobs,
                         String kenntnisse, String sprachen) { }

    private static final float SEITE_H = PDRectangle.A4.getHeight();
    private static final float RAND = 56;
    private static final float BREITE = PDRectangle.A4.getWidth() - 2 * RAND;
    private static final float RECHTS_BREITE = 140;
    private static final float UNTEN = 56;

    private LebenslaufPdf() {
    }

    public static byte[] erzeugen(Inhalt i) throws IOException {
        try (PDDocument dokument = new PDDocument(); ByteArrayOutputStream aus = new ByteArrayOutputStream()) {
            dokument.getDocumentInformation().setTitle(KarriereText.PDF_TITEL);
            Schreiber s = new Schreiber(dokument);
            s.text(KarriereText.PDF_TITEL, s.fett, 20, 28);
            if (i.name() != null && !i.name().isBlank()) {
                s.text(i.name(), s.normal, 12, 18);
            }
            s.ueberschrift(KarriereText.PDF_STUDIUM);
            s.zeile(i.studium(), KarriereText.semester(i.semester()));
            if (i.hochschule() != null && !i.hochschule().isBlank()) {
                s.zeile(i.hochschule(), "");
            }
            if (i.schnitt() != null) {
                s.zeile(KarriereText.schnitt(i.schnitt()), "");
            }
            s.ueberschrift(KarriereText.PDF_MODULE);
            if (i.module().isEmpty()) {
                s.zeile(KarriereText.PDF_KEINE_MODULE, "");
            }
            for (Zeile z : i.module()) {
                s.zeile(z.links(), z.rechts());
            }
            s.ueberschrift(KarriereText.PDF_ARBEIT);
            if (i.jobs().isEmpty()) {
                s.zeile(KarriereText.PDF_KEINE_JOBS, "");
            }
            for (Zeile z : i.jobs()) {
                s.zeile(z.links(), z.rechts());
            }
            s.abschnitt(KarriereText.KENNTNISSE, i.kenntnisse());
            s.abschnitt(KarriereText.SPRACHEN, i.sprachen());
            s.inhalt.close();
            dokument.save(aus);
            return aus.toByteArray();
        }
    }

    private static final class Schreiber {
        private final PDDocument dokument;
        private final PDFont normal = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
        private final PDFont fett = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
        private PDPageContentStream inhalt;
        private float y;

        Schreiber(PDDocument dokument) throws IOException {
            this.dokument = dokument;
            neueSeite();
        }

        private void neueSeite() throws IOException {
            if (inhalt != null) {
                inhalt.close();
            }
            PDPage seite = new PDPage(PDRectangle.A4);
            dokument.addPage(seite);
            inhalt = new PDPageContentStream(dokument, seite);
            y = SEITE_H - RAND;
        }

        private void platz(float hoehe) throws IOException {
            if (y - hoehe < UNTEN) {
                neueSeite();
            }
        }

        private void schreiben(String t, PDFont f, float groesse, float x) throws IOException {
            inhalt.beginText();
            inhalt.setFont(f, groesse);
            inhalt.newLineAtOffset(x, y);
            inhalt.showText(ArbeitsstundenPdf.reinText(t, f));
            inhalt.endText();
        }

        void text(String t, PDFont f, float groesse, float abstand) throws IOException {
            platz(abstand);
            y -= abstand;
            schreiben(t, f, groesse, RAND);
        }

        void ueberschrift(String t) throws IOException {
            platz(40);
            y -= 26;
            schreiben(t, fett, 13, RAND);
            y -= 5;
            inhalt.setLineWidth(0.7f);
            inhalt.moveTo(RAND, y);
            inhalt.lineTo(RAND + BREITE, y);
            inhalt.stroke();
        }

        /** Links umbrochen, rechts in der ersten Zeile rechtsbündig. */
        void zeile(String links, String rechts) throws IOException {
            List<String> teile = ArbeitsstundenPdf.umbrechenText(links, BREITE - RECHTS_BREITE - 8, normal, 10);
            for (int n = 0; n < teile.size(); n++) {
                text(teile.get(n), normal, 10, 14);
                if (n == 0 && !rechts.isEmpty()) {
                    schreiben(rechts, normal, 10, RAND + BREITE - ArbeitsstundenPdf.breiteText(rechts, normal, 10));
                }
            }
        }

        /** Ein eigener Abschnitt; leer = fehlt ganz. */
        void abschnitt(String titel, String t) throws IOException {
            if (t == null || t.isBlank()) {
                return;
            }
            ueberschrift(titel);
            for (String z : ArbeitsstundenPdf.umbrechenText(t, BREITE, normal, 10)) {
                text(z, normal, 10, 14);
            }
        }
    }
}
