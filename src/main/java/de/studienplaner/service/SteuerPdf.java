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
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Runde 8: Die Liste zum Übertragen in die Steuererklärung als PDF (wie bei den Arbeitsstunden): Kopf mit Jahr und dem Hinweis „Schätzung,
 * keine Steuerberatung“, je Zeile wo es hingehört und der Betrag, darunter die Hinweise. Enthält keine Namen und keine Buchungstexte.
 * Schreiben über {@link ArbeitsstundenPdf#schreiben} (sicher, ohne Pfad in der Meldung).
 */
public final class SteuerPdf {

    private static final float RAND = 48;
    private static final float BREITE = PDRectangle.A4.getWidth() - 2 * RAND;

    private SteuerPdf() {
    }

    public static String dateiname(int jahr) {
        return Sprache.englisch() ? "Taxes-" + jahr + "-List.pdf" : "Steuern-" + jahr + "-Liste.pdf";
    }

    public static byte[] erzeugen(int jahr, SteuerRechnung.Ergebnis e, LocalDate erstellt) throws IOException {
        PDFont normal = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
        PDFont fett = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
        List<String[]> zeilen = new ArrayList<>(); // [Schrift (n/f), Text links, Text rechts]
        zeilen.add(new String[] {"t", Sprache.englisch() ? "Taxes " + jahr + ": list to copy over" : "Steuern " + jahr + ": Liste zum Übertragen", ""});
        zeilen.add(new String[] {"n", Sprache.englisch()
                ? "Estimate, not tax advice. Created on " + DateTimeFormatter.ofPattern("dd.MM.yyyy").format(erstellt) + "."
                : "Schätzung, keine Steuerberatung. Erstellt am " + DateTimeFormatter.ofPattern("dd.MM.yyyy").format(erstellt) + ".", ""});
        zeilen.add(new String[] {"n", "", ""});
        zeilen.add(new String[] {"f", Sprache.t("Wo in der Steuererklärung", "Where in the tax return"), Sprache.t("Betrag oder Angabe", "Amount or entry")});
        for (SteuerRechnung.Uebertrag u : e.liste()) {
            zeilen.add(new String[] {"n", u.wo(), u.wert()});
        }
        zeilen.add(new String[] {"n", "", ""});
        zeilen.add(new String[] {"f", Sprache.t("Über die Pauschbeträge hinaus: ", "Beyond the flat-rate allowances: ") + SteuerRechnung.euro(e.mehrAbzug()),
                e.erstattung().map(x -> Sprache.t("Erstattung etwa ", "Refund about ") + SteuerRechnung.euro(x)).orElse("")});
        if (!e.hinweise().isEmpty()) {
            zeilen.add(new String[] {"n", "", ""});
            zeilen.add(new String[] {"f", Sprache.t("Hinweise", "Notes"), ""});
            e.hinweise().forEach(h -> zeilen.add(new String[] {"n", "• " + h, ""}));
        }
        try (PDDocument dok = new PDDocument(); ByteArrayOutputStream aus = new ByteArrayOutputStream()) {
            dok.getDocumentInformation().setTitle(Sprache.t("Steuern ", "Taxes ") + jahr);
            PDPage seite = null;
            PDPageContentStream inhalt = null;
            float y = 0;
            for (String[] z : zeilen) {
                PDFont schrift = "n".equals(z[0]) ? normal : fett;
                float groesse = "t".equals(z[0]) ? 16 : 10;
                List<String> umbruch = umbrechen(rein(z[1], normal), schrift, groesse, z[2].isEmpty() ? BREITE : BREITE - 150);
                float hoehe = umbruch.size() * (groesse + 4) + 2;
                if (inhalt == null || y - hoehe < 56) {
                    if (inhalt != null) {
                        inhalt.close();
                    }
                    seite = new PDPage(PDRectangle.A4);
                    dok.addPage(seite);
                    inhalt = new PDPageContentStream(dok, seite);
                    y = PDRectangle.A4.getHeight() - 56;
                }
                for (int i = 0; i < umbruch.size(); i++) {
                    schreiben(inhalt, schrift, groesse, RAND, y - groesse, umbruch.get(i));
                    if (i == 0 && !z[2].isEmpty()) {
                        String rechts = rein(z[2], normal);
                        schreiben(inhalt, schrift, groesse, RAND + BREITE - schrift.getStringWidth(rechts) / 1000 * groesse, y - groesse, rechts);
                    }
                    y -= groesse + 4;
                }
                y -= 2;
            }
            if (inhalt != null) {
                inhalt.close();
            }
            dok.save(aus);
            return aus.toByteArray();
        }
    }

    private static void schreiben(PDPageContentStream s, PDFont schrift, float groesse, float x, float y, String text) throws IOException {
        s.beginText();
        s.setFont(schrift, groesse);
        s.newLineAtOffset(x, y);
        s.showText(text);
        s.endText();
    }

    private static List<String> umbrechen(String text, PDFont schrift, float groesse, float breite) throws IOException {
        List<String> zeilen = new ArrayList<>();
        StringBuilder zeile = new StringBuilder();
        for (String wort : text.split(" ")) {
            String probe = zeile.isEmpty() ? wort : zeile + " " + wort;
            if (!zeile.isEmpty() && schrift.getStringWidth(probe) / 1000 * groesse > breite) {
                zeilen.add(zeile.toString());
                zeile = new StringBuilder(wort);
            } else {
                zeile = new StringBuilder(probe);
            }
        }
        zeilen.add(zeile.toString());
        return zeilen;
    }

    /** Nur Zeichen, die die Standardschrift kennt (sonst „?“). */
    private static String rein(String t, PDFont schrift) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < t.length(); ) {
            int cp = t.codePointAt(i);
            i += Character.charCount(cp);
            String z = cp < 32 ? " " : new String(Character.toChars(cp));
            try {
                schrift.encode(z);
                b.append(z);
            } catch (IOException | IllegalArgumentException unbekannt) {
                b.append(cp == '›' ? ">" : cp == '−' ? "-" : "?");
            }
        }
        return b.toString();
    }
}
