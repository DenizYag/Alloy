package de.studienplaner.service;

import de.studienplaner.service.ArbeitsstundenSummen.Abschnitt;
import de.studienplaner.service.ArbeitsstundenSummen.Monat;
import de.studienplaner.service.ArbeitsstundenSummen.Summe;
import de.studienplaner.service.ArbeitsstundenSummen.Woche;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Erzeugt das PDF "Arbeitsstunden" (rein, ohne JavaFX und Spring): A4 hoch, schlicht, nur Grautöne, Schrift Helvetica (Standard-14,
 * nicht eingebettet; ä ö ü ß – gehen, nicht darstellbare Zeichen werden zu "?"). Lange Tabellen brechen über Seiten um, der Tabellenkopf
 * wiederholt sich, unten steht "Seite x von y". Die Zahlen kommen fertig aus {@link ArbeitsstundenSummen}. Kein Stundensatz, kein Geld.
 */
public final class ArbeitsstundenPdf {

    /**
     * @param jobText    Anzeige im Kopf: Name des Jobs oder "Alle Jobs"
     * @param alleJobs   true: ein Abschnitt je Job und am Ende eine Gesamtsumme
     * @param name       nur gesetzt, wenn "Name anzeigen" an ist; leer oder null = keine Zeile
     * @param wegzeit    Wegzeit-Spalte und -Summen
     * @param unterschrift Feld für Ort, Datum und Unterschrift am Ende
     */
    public record Kopf(LocalDate von, LocalDate bis, String jobText, boolean alleJobs, LocalDate erstellt, String name,
                       boolean wegzeit, boolean unterschrift) {
    }

    // A4 hoch in Punkt
    private static final float SEITE_B = PDRectangle.A4.getWidth();
    private static final float SEITE_H = PDRectangle.A4.getHeight();
    private static final float RAND = 48;
    private static final float OBEN = 56;
    private static final float UNTEN = 56;
    private static final float SCHRIFT = 9;
    private static final float ZEILE = 11;
    private static final float POLSTER = 3;

    /** Spaltenbreiten in Punkt (Summe 499): Datum, Wochentag, Beginn, Ende, Dauer, Job, Wegzeit. */
    static final float[] MIT_WEG = {64, 66, 44, 44, 58, 167, 56};
    static final float[] OHNE_WEG = {64, 66, 44, 44, 58, 223};

    private ArbeitsstundenPdf() {
    }

    /** @throws IllegalArgumentException wenn es keine Einsätze gibt (der Dialog verhindert das vorher) */
    public static byte[] erzeugen(Kopf kopf, List<ArbeitsstundenEinsatz> einsaetze) throws IOException {
        if (einsaetze.isEmpty()) {
            throw new IllegalArgumentException(ArbeitsstundenText.KEINE_EINSAETZE);
        }
        List<Abschnitt> abschnitte = ArbeitsstundenSummen.gruppieren(einsaetze, kopf.alleJobs());
        try (PDDocument dokument = new PDDocument(); ByteArrayOutputStream aus = new ByteArrayOutputStream()) {
            dokument.getDocumentInformation().setTitle(ArbeitsstundenText.TITEL);
            Schreiber s = new Schreiber(dokument, kopf.wegzeit());
            s.kopf(kopf);
            for (Abschnitt a : abschnitte) {
                s.abschnitt(a, kopf.alleJobs());
            }
            if (kopf.alleJobs()) {
                s.gesamt(ArbeitsstundenText.GESAMT_ALLE_JOBS, ArbeitsstundenSummen.gesamt(abschnitte));
            }
            if (einsaetze.stream().anyMatch(ArbeitsstundenEinsatz::ohneUhrzeit)) {
                s.fussnote();
            }
            if (kopf.unterschrift()) {
                s.unterschrift();
            }
            s.fertig();
            dokument.save(aus);
            return aus.toByteArray();
        }
    }

    /**
     * Schreibt die Datei sicher: erst in eine Nebendatei, dann an den Zielort. Schlägt es fehl (Datei geöffnet, schreibgeschützt,
     * kein Platz), bleibt eine vorhandene Zieldatei unberührt; die Meldung enthält nie einen Pfad.
     */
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
            throw new IOException(ArbeitsstundenText.NICHT_GESPEICHERT);
        }
    }

    // ---------- Layout ----------

    private static final class Schreiber {
        private final PDDocument dokument;
        private final boolean weg;
        private final float[] breiten;
        private final PDFont normal = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
        private final PDFont fett = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
        private final List<PDPage> seiten = new ArrayList<>();
        private PDPageContentStream inhalt;
        private float y;
        private boolean tabelleOffen;

        Schreiber(PDDocument dokument, boolean weg) {
            this.dokument = dokument;
            this.weg = weg;
            this.breiten = weg ? MIT_WEG : OHNE_WEG;
        }

        // ----- Seiten -----

        private void neueSeite() throws IOException {
            if (inhalt != null) {
                inhalt.close();
            }
            PDPage seite = new PDPage(PDRectangle.A4);
            dokument.addPage(seite);
            seiten.add(seite);
            inhalt = new PDPageContentStream(dokument, seite);
            y = SEITE_H - OBEN;
            if (tabelleOffen) {
                tabellenKopf();
            }
        }

        private void platz(float hoehe) throws IOException {
            if (y - hoehe < UNTEN) {
                neueSeite();
            }
        }

        void fertig() throws IOException {
            inhalt.close();
            int gesamt = seiten.size();
            for (int i = 0; i < gesamt; i++) {
                try (PDPageContentStream fuss = new PDPageContentStream(dokument, seiten.get(i),
                        PDPageContentStream.AppendMode.APPEND, true, true)) {
                    String text = ArbeitsstundenText.seite(i + 1, gesamt);
                    float breite = breite(text, normal, 8);
                    fuss.setNonStrokingColor(0.35f);
                    fuss.beginText();
                    fuss.setFont(normal, 8);
                    fuss.newLineAtOffset((SEITE_B - breite) / 2, 30);
                    fuss.showText(rein(text));
                    fuss.endText();
                }
            }
        }

        // ----- Bausteine -----

        void kopf(Kopf k) throws IOException {
            neueSeite();
            text(ArbeitsstundenText.TITEL, fett, 18, RAND, y - 18);
            y -= 34;
            kopfZeile(ArbeitsstundenText.zeile(ArbeitsstundenText.ZEITRAUM, ArbeitsstundenText.zeitraum(k.von(), k.bis())));
            kopfZeile(ArbeitsstundenText.zeile(ArbeitsstundenText.JOB, k.jobText()));
            kopfZeile(ArbeitsstundenText.erstellt(k.erstellt()));
            if (k.name() != null && !k.name().isBlank()) {
                kopfZeile(ArbeitsstundenText.zeile(ArbeitsstundenText.NAME_ZEILE, k.name().strip()));
            }
            y -= 10;
            tabelleOffen = true;
            tabellenKopf();
        }

        private void kopfZeile(String text) throws IOException {
            text(text, normal, 10, RAND, y - 10);
            y -= 15;
        }

        private void tabellenKopf() throws IOException {
            float h = ZEILE + 2 * POLSTER + 2;
            grau(RAND, y - h, SEITE_B - 2 * RAND, h, 0.88f);
            String[] titel = {ArbeitsstundenText.SPALTE_DATUM, ArbeitsstundenText.SPALTE_TAG, ArbeitsstundenText.SPALTE_BEGINN,
                    ArbeitsstundenText.SPALTE_ENDE, ArbeitsstundenText.SPALTE_DAUER, ArbeitsstundenText.SPALTE_JOB,
                    ArbeitsstundenText.SPALTE_WEG};
            float x = RAND;
            for (int i = 0; i < breiten.length; i++) {
                zelle(titel[i], fett, x + (i == 5 ? 6 : 0), breiten[i], y - POLSTER - 1 - 8, i == 4 || i == 6);
                x += breiten[i];
            }
            y -= h;
        }

        void abschnitt(Abschnitt a, boolean mitKopf) throws IOException {
            if (mitKopf) {
                platz(4 * ZEILE + 3 * POLSTER + 40);
                y -= 10;
                text(ArbeitsstundenText.zeile(ArbeitsstundenText.JOB, a.job()), fett, 11, RAND, y - 11);
                y -= 18;
            }
            for (Monat m : a.monate()) {
                for (Woche w : m.wochen()) {
                    for (ArbeitsstundenEinsatz e : w.einsaetze()) {
                        einsatz(e);
                    }
                    summenZeile(ArbeitsstundenText.woche(w.kalenderwoche(), w.von(), w.bis()), w.summe(), false);
                }
                summenZeile(ArbeitsstundenText.monatSumme(m.monat()), m.summe(), true);
            }
            gesamt(a.job() == null ? ArbeitsstundenText.GESAMT : ArbeitsstundenText.gesamtVon(a.job()), a.summe());
        }

        private void einsatz(ArbeitsstundenEinsatz e) throws IOException {
            List<String> jobZeilen = umbrechen(e.job(), breiten[5] - 12, normal, SCHRIFT);
            float h = jobZeilen.size() * ZEILE + 2 * POLSTER;
            platz(h);
            float basis = y - POLSTER - 8;
            float x = RAND;
            String dauer = ArbeitsstundenText.stunden(e.minuten()) + (e.ohneUhrzeit() ? " *" : "");
            String[] zellen = {ArbeitsstundenText.datum(e.datum()), ArbeitsstundenText.wochentag(e.datum()),
                    ArbeitsstundenText.uhrzeit(e.beginn()), ArbeitsstundenText.ende(e.beginn(), e.ende()), dauer};
            for (int i = 0; i < zellen.length; i++) {
                zelle(zellen[i], normal, x, breiten[i], basis, i == 4);
                x += breiten[i];
            }
            for (int i = 0; i < jobZeilen.size(); i++) {
                text(jobZeilen.get(i), normal, SCHRIFT, x + 9, basis - i * ZEILE);
            }
            x += breiten[5];
            if (weg) {
                zelle(ArbeitsstundenText.stunden(e.wegMinuten()), normal, x, breiten[6], basis, true);
            }
            linie(y - h, 0.85f);
            y -= h;
        }

        private void summenZeile(String bezeichnung, Summe s, boolean monat) throws IOException {
            float h = ZEILE + 2 * POLSTER;
            platz(h);
            grau(RAND, y - h, SEITE_B - 2 * RAND, h, monat ? 0.88f : 0.95f);
            PDFont f = monat ? fett : normal;
            float basis = y - POLSTER - 8;
            text(bezeichnung, f, SCHRIFT, RAND + 3, basis);
            float x = RAND + breiten[0] + breiten[1] + breiten[2] + breiten[3];
            zelle(ArbeitsstundenText.stunden(s.minuten()), f, x, breiten[4], basis, true);
            if (weg) {
                zelle(ArbeitsstundenText.stunden(s.wegMinuten()), f, x + breiten[4] + breiten[5], breiten[6], basis, true);
            }
            y -= h;
        }

        /** Der Block mit den Endsummen: ohne Wegzeit eine Zeile, mit Wegzeit drei (Arbeitszeit, Wegzeit, Gesamt mit Wegzeit). */
        void gesamt(String titel, Summe s) throws IOException {
            int zeilen = weg ? 3 : 1;
            platz(ZEILE + 2 * POLSTER + 14 + zeilen * (ZEILE + 2 * POLSTER));
            y -= 8;
            text(titel, fett, 10, RAND + 3, y - 10);
            y -= 16;
            if (weg) {
                wertZeile(ArbeitsstundenText.ARBEITSZEIT_OHNE_WEG, s.minuten(), false);
                wertZeile(ArbeitsstundenText.WEGZEIT_GESAMT, s.wegMinuten(), false);
                wertZeile(ArbeitsstundenText.GESAMT_MIT_WEG, s.mitWeg(), true);
            } else {
                wertZeile(ArbeitsstundenText.ARBEITSZEIT, s.minuten(), true);
            }
            y -= 6;
        }

        private void wertZeile(String bezeichnung, int minuten, boolean hervor) throws IOException {
            float h = ZEILE + 2 * POLSTER;
            grau(RAND, y - h, breiten[0] + breiten[1] + breiten[2] + breiten[3] + breiten[4], h, hervor ? 0.88f : 0.95f);
            PDFont f = hervor ? fett : normal;
            float basis = y - POLSTER - 8;
            text(bezeichnung, f, SCHRIFT, RAND + 3, basis);
            zelle(ArbeitsstundenText.stunden(minuten), f, RAND + breiten[0] + breiten[1] + breiten[2] + breiten[3], breiten[4], basis, true);
            y -= h;
        }

        void fussnote() throws IOException {
            platz(24);
            y -= 8;
            text(ArbeitsstundenText.FUSSNOTE, normal, 8, RAND, y - 8);
            y -= 14;
        }

        void unterschrift() throws IOException {
            tabelleOffen = false;
            platz(110);
            y -= 56;
            float rechts = SEITE_B - RAND;
            linie(RAND, RAND + 200, y);
            linie(rechts - 200, rechts, y);
            text(ArbeitsstundenText.ORT_DATUM, normal, 8, RAND, y - 11);
            text(ArbeitsstundenText.UNTERSCHRIFT_FELD, normal, 8, rechts - 200, y - 11);
            y -= 20;
        }

        // ----- Zeichnen -----

        private void zelle(String t, PDFont f, float x, float breite, float basis, boolean rechtsbuendig) throws IOException {
            if (rechtsbuendig) {
                text(t, f, SCHRIFT, x + breite - 3 - breite(t, f, SCHRIFT), basis);
            } else {
                text(t, f, SCHRIFT, x + 3, basis);
            }
        }

        private void text(String t, PDFont f, float groesse, float x, float basis) throws IOException {
            inhalt.setNonStrokingColor(0f);
            inhalt.beginText();
            inhalt.setFont(f, groesse);
            inhalt.newLineAtOffset(x, basis);
            inhalt.showText(rein(t));
            inhalt.endText();
        }

        private void grau(float x, float unten, float b, float h, float grau) throws IOException {
            inhalt.setNonStrokingColor(grau);
            inhalt.addRect(x, unten, b, h);
            inhalt.fill();
        }

        private void linie(float yLinie, float grau) throws IOException {
            inhalt.setStrokingColor(grau);
            inhalt.setLineWidth(0.5f);
            inhalt.moveTo(RAND, yLinie);
            inhalt.lineTo(SEITE_B - RAND, yLinie);
            inhalt.stroke();
        }

        private void linie(float von, float bis, float yLinie) throws IOException {
            inhalt.setStrokingColor(0.3f);
            inhalt.setLineWidth(0.7f);
            inhalt.moveTo(von, yLinie);
            inhalt.lineTo(bis, yLinie);
            inhalt.stroke();
        }

        // ----- Text -----

        private float breite(String t, PDFont f, float groesse) throws IOException {
            return breiteText(t, f, groesse);
        }

        private String rein(String t) {
            return reinText(t, normal);
        }

        private List<String> umbrechen(String t, float breite, PDFont f, float groesse) throws IOException {
            return umbrechenText(t, breite, f, groesse);
        }
    }

    // ---------- Text (Runde 15: auch für den Lebenslauf, LebenslaufPdf) ----------

    static float breiteText(String t, PDFont f, float groesse) throws IOException {
        return f.getStringWidth(reinText(t, f)) / 1000f * groesse;
    }

    /** Nur Zeichen, die Helvetica (WinAnsi) kennt; alles andere wird "?", Steuerzeichen werden Leerzeichen. */
    static String reinText(String t, PDFont f) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < t.length(); ) {
            int cp = t.codePointAt(i);
            i += Character.charCount(cp);
            if (cp < 32) {
                b.append(' ');
                continue;
            }
            String zeichen = new String(Character.toChars(cp));
            try {
                f.encode(zeichen);
                b.append(zeichen);
            } catch (IOException | IllegalArgumentException e) {
                b.append('?');
            }
        }
        return b.toString();
    }

    /** Bricht an Leerzeichen um; ein zu langes Wort wird zeichenweise getrennt. Mindestens eine Zeile. */
    static List<String> umbrechenText(String t, float breite, PDFont f, float groesse) throws IOException {
        List<String> zeilen = new ArrayList<>();
        StringBuilder aktuell = new StringBuilder();
        for (String wort : reinText(t, f).strip().split("\\s+")) {
            String versuch = aktuell.length() == 0 ? wort : aktuell + " " + wort;
            if (breiteText(versuch, f, groesse) <= breite) {
                aktuell = new StringBuilder(versuch);
                continue;
            }
            if (aktuell.length() > 0) {
                zeilen.add(aktuell.toString());
                aktuell = new StringBuilder();
            }
            String rest = wort;
            while (breiteText(rest, f, groesse) > breite && rest.length() > 1) {
                int n = rest.length() - 1;
                while (n > 1 && breiteText(rest.substring(0, n), f, groesse) > breite) {
                    n--;
                }
                zeilen.add(rest.substring(0, n));
                rest = rest.substring(n);
            }
            aktuell = new StringBuilder(rest);
        }
        zeilen.add(aktuell.toString());
        return zeilen;
    }
}
