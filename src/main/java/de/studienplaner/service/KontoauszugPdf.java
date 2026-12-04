package de.studienplaner.service;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException;
import org.apache.pdfbox.text.PDFTextStripper;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Liest Kontoauszüge als PDF, wie Sparkassen und viele Banken sie ausgeben (der Text der PDF wird nur gelesen, nie gespeichert oder geloggt).
 * Eine Buchung ist eine Zeile, die mit einem Datum beginnt und mit einem Betrag endet („03.11.2026 Lastschrift -12,34“, auch „12,34 S“ bzw.
 * „12,34 H“ oder „12,34-“); die Zeilen darunter (höchstens drei) sind Name und Verwendungszweck. Kontostand, Übertrag und Seitenfuß werden
 * übersprungen. Ein Schutz nur gegen Bearbeiten stört nicht; braucht die Datei ein Passwort zum Öffnen, gibt es eine klare Meldung.
 */
public final class KontoauszugPdf {

    /** Datum (Leerzeichen zwischen Ziffern, wie sie manche PDF beim Textauszug einfügt), Text, Betrag am Ende mit Vorzeichen oder S/H. */
    private static final Pattern BUCHUNG = Pattern.compile(
            "^\\s*(\\d\\s?\\d)\\.\\s?(\\d\\s?\\d)\\.\\s?(\\d{2,4})\\s+(?:\\d{1,2}\\.\\d{1,2}\\.(?:\\d{2,4})?\\s+)?(.*?)\\s+([+-]?\\s?[\\d.]+,\\d{2})\\s*([SH-])?\\s*$");
    private static final List<String> ENDE = List.of("übertrag", "uebertrag", "ubertrag", "kontostand", "saldo", "neuer kontostand", "alter kontostand", "seite ",
            "kontoauszug", "summe", "bic", "iban", "blz", "rechnungsabschluss", "datum ");
    private static final int FOLGEZEILEN = 3;

    private KontoauszugPdf() {
    }

    /** Liest die PDF (Bytes) und gibt die Buchungen wie beim CSV-Import zurück. */
    public static KontoauszugLeser.Ergebnis lesen(byte[] pdf) {
        try (PDDocument d = Loader.loadPDF(pdf, "")) {
            PDFTextStripper s = new PDFTextStripper();
            s.setSortByPosition(true);
            return ausText(s.getText(d));
        } catch (InvalidPasswordException passwort) {
            throw new IllegalArgumentException(Sprache.t("Die PDF braucht ein Passwort zum Öffnen. Speichere sie im Online-Banking ohne Passwort.",
                    "The PDF needs a password to open. Save it without a password in your online banking."));
        } catch (IOException kaputt) {
            throw new IllegalArgumentException(Sprache.t("Die Datei ist keine lesbare PDF.", "The file is not a readable PDF."));
        }
    }

    /** Die Buchungen aus dem Text einer PDF (rein, für Tests ohne PDF). */
    public static KontoauszugLeser.Ergebnis ausText(String text) {
        List<KontoauszugLeser.Buchung> liste = new ArrayList<>();
        int uebersprungen = 0;
        LocalDate datum = null;
        BigDecimal betrag = null;
        StringBuilder zweck = new StringBuilder();
        int folge = 0;
        StringBuilder vorspann = new StringBuilder(); // Runde 12: dort steht die IBAN des eigenen Kontos
        for (String roh : text.split("\\R")) {
            String zeile = roh.replace(' ', ' ').strip();
            Matcher m = BUCHUNG.matcher(zeile);
            String klein = zeile.toLowerCase(Locale.GERMAN);
            boolean ende = ENDE.stream().anyMatch(klein::startsWith);
            if (liste.isEmpty() && datum == null && !(m.matches() && !ende)) {
                vorspann.append(' ').append(zeile);
            }
            if (m.matches() && !ende) {
                if (datum != null) {
                    liste.add(buchung(datum, betrag, zweck));
                }
                datum = datum(m.group(1), m.group(2), m.group(3));
                betrag = betrag(m.group(5), m.group(6));
                zweck = new StringBuilder(m.group(4).strip());
                folge = 0;
                if (datum == null || betrag == null) {
                    uebersprungen++;
                    datum = null;
                }
                continue;
            }
            if (ende || zeile.isEmpty()) {
                if (datum != null) {
                    liste.add(buchung(datum, betrag, zweck));
                    datum = null;
                }
                continue;
            }
            if (datum != null && folge < FOLGEZEILEN) {
                zweck.append(' ').append(zeile);
                folge++;
            }
        }
        if (datum != null) {
            liste.add(buchung(datum, betrag, zweck));
        }
        return new KontoauszugLeser.Ergebnis(liste, uebersprungen, Umbuchungen.teilImText(vorspann.toString()).orElse(null));
    }

    private static KontoauszugLeser.Buchung buchung(LocalDate datum, BigDecimal betrag, StringBuilder zweck) {
        String t = zweck.toString().replaceAll("\\s+", " ").strip();
        return new KontoauszugLeser.Buchung(datum, betrag, t.isEmpty() ? "Buchung" : t);
    }

    private static LocalDate datum(String tag, String monat, String jahr) {
        try {
            int j = Integer.parseInt(jahr);
            return LocalDate.of(j < 100 ? 2000 + j : j, Integer.parseInt(monat.replace(" ", "")), Integer.parseInt(tag.replace(" ", "")));
        } catch (RuntimeException unmoeglich) {
            return null;
        }
    }

    /** „-12,34“, „12,34 S“ (Soll = Ausgabe), „12,34 H“ (Haben), „12,34-“. */
    private static BigDecimal betrag(String zahl, String zeichen) {
        BigDecimal b = KontoauszugLeser.zahl(zahl.replace(" ", ""));
        if (b == null || b.signum() == 0) {
            return null;
        }
        return "S".equals(zeichen) || "-".equals(zeichen) ? b.abs().negate() : "H".equals(zeichen) ? b.abs() : b;
    }
}
