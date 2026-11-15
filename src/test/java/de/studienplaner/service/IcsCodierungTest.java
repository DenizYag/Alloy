package de.studienplaner.service;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPOutputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * F5 (Block C2): Einlesen einer ICS-Datei in jeder Codierung. Gemessen zuerst mit der Stine-artigen Datei (CRLF, Umlaute in LOCATION und SUMMARY, 9 bis
 * 10 KB): UTF-8 ohne BOM und mit BOM, Mehrbyte-Zeichen an jedem Offset um 4096, 8192 und 16384 wurden schon vorher gelesen; rot waren Windows-1252, UTF-16
 * und ein einzelnes ungültiges Byte. Nur echte Binärdateien und Dateien ohne BEGIN:VCALENDAR sind ein Fehler.
 */
class IcsCodierungTest {

    private static final Charset WINDOWS_1252 = Charset.forName("windows-1252");

    @TempDir
    Path ordner;

    private Path datei(String name, byte[] inhalt) throws IOException {
        Path p = ordner.resolve(name);
        Files.write(p, inhalt);
        return p;
    }

    @Test
    void dieStineArtigeDateiHatDieGroesseDerEchtenUndWirdAlsUtf8Gelesen() throws IOException {
        byte[] b = IcsBeispiele.stineNovember().getBytes(StandardCharsets.UTF_8);
        assertThat(b.length).as("ungefähr wie die echte Datei (9119 Byte)").isBetween(9000, 10500);
        IcsDatei.Inhalt i = IcsDatei.einlesen(datei("487707455860478.ics", b));
        assertThat(i.text()).isEqualTo(IcsBeispiele.stineNovember());
        assertThat(i.codierung()).isEqualTo(IcsCodierung.Art.UTF8);
    }

    @Test
    void utf8MitBomWirdGelesenUndDasBomVerschwindet() throws IOException {
        IcsDatei.Inhalt i = IcsDatei.einlesen(datei("a.ics", IcsBeispiele.utf8MitBom(IcsBeispiele.stineNovember())));
        assertThat(i.text()).isEqualTo(IcsBeispiele.stineNovember());
        assertThat(i.codierung()).isEqualTo(IcsCodierung.Art.UTF8_BOM);
    }

    @Test
    void windows1252WirdErkanntUndGelesen() throws IOException {
        IcsDatei.Inhalt i = IcsDatei.einlesen(datei("a.ics", IcsBeispiele.stineNovember().getBytes(WINDOWS_1252)));
        assertThat(i.text()).isEqualTo(IcsBeispiele.stineNovember());
        assertThat(i.codierung()).isEqualTo(IcsCodierung.Art.WINDOWS_1252);
    }

    @Test
    void utf16LeUndBeMitBomWerdenGelesen() throws IOException {
        IcsDatei.Inhalt le = IcsDatei.einlesen(datei("le.ics", IcsBeispiele.utf16(IcsBeispiele.stineNovember(), true)));
        IcsDatei.Inhalt be = IcsDatei.einlesen(datei("be.ics", IcsBeispiele.utf16(IcsBeispiele.stineNovember(), false)));
        assertThat(le.text()).isEqualTo(IcsBeispiele.stineNovember());
        assertThat(be.text()).isEqualTo(IcsBeispiele.stineNovember());
        assertThat(le.codierung()).isEqualTo(IcsCodierung.Art.UTF16_LE);
        assertThat(be.codierung()).isEqualTo(IcsCodierung.Art.UTF16_BE);
    }

    @Test
    void einEinzelnesUngueltigesByteMachtDieGanzeDateiZuWindows1252() throws IOException {
        byte[] b = IcsBeispiele.stineNovember().getBytes(StandardCharsets.UTF_8);
        int stelle = IcsBeispiele.stineNovember().indexOf("SUMMARY:Probeseminar") + 8;
        byte[] kaputt = new byte[b.length + 1];
        int bytePos = IcsBeispiele.stineNovember().substring(0, stelle).getBytes(StandardCharsets.UTF_8).length;
        System.arraycopy(b, 0, kaputt, 0, bytePos);
        kaputt[bytePos] = (byte) 0xE9; // "é" in Windows-1252, allein ungültiges UTF-8
        System.arraycopy(b, bytePos, kaputt, bytePos + 1, b.length - bytePos);
        IcsDatei.Inhalt i = IcsDatei.einlesen(datei("a.ics", kaputt));
        assertThat(i.codierung()).isEqualTo(IcsCodierung.Art.WINDOWS_1252);
        assertThat(i.text()).contains("SUMMARY:éProbeseminar").as("die anderen Umlaute werden zu zwei Zeichen, nie ein Abbruch").contains("BEGIN:VCALENDAR");
    }

    /** Hypothese (a): Ein Mehrbyte-Zeichen an jeder Stelle um die Puffergrenzen 4096, 8192 und 16384 (2-, 3- und 4-Byte-Folgen). */
    @Test
    void mehrbyteZeichenAnAllenPuffergrenzenWerdenGelesen() throws IOException {
        for (String zeichen : new String[] {"ä", "€", "😀"}) {
            int laenge = zeichen.getBytes(StandardCharsets.UTF_8).length;
            for (int grenze : new int[] {4096, 8192, 16384}) {
                for (int versatz = -laenge - 1; versatz <= laenge + 1; versatz++) {
                    String kopf = "BEGIN:VCALENDAR\r\nPRODID:" + IcsBeispiele.STINE_PRODID + "\r\nX-FUELLUNG:";
                    int fuell = grenze + versatz - kopf.getBytes(StandardCharsets.UTF_8).length;
                    String text = kopf + "a".repeat(fuell) + zeichen + "\r\nEND:VCALENDAR\r\n";
                    IcsDatei.Inhalt i = IcsDatei.einlesen(datei("g" + grenze + "_" + versatz + ".ics", text.getBytes(StandardCharsets.UTF_8)));
                    assertThat(i.text()).as(zeichen + " an Byte " + (grenze + versatz)).isEqualTo(text);
                    assertThat(i.codierung()).isEqualTo(IcsCodierung.Art.UTF8);
                }
            }
        }
    }

    @Test
    void leereDateiUndBinaerdateiSindFehlerMitVerstaendlichemGrund() throws IOException {
        assertThatThrownBy(() -> IcsDatei.einlesen(datei("leer.ics", new byte[0]))).isInstanceOf(ImportFehler.class).hasMessage(IcsText.LEER);
        byte[] binaer = {0x50, 0x4B, 0x03, 0x04, 0x00, 0x00, 0x08, 0x00, 0x00, 0x00, 0x42, 0x45};
        // Block C3: die Vorgabe nennt bei ZIP jetzt die Ursache (vorher die allgemeine Meldung BINAER)
        assertThatThrownBy(() -> IcsDatei.einlesen(datei("zip.ics", binaer))).isInstanceOf(ImportFehler.class).hasMessage(IcsText.ARCHIV_ZIP);
        assertThatThrownBy(() -> IcsDatei.einlesen(datei("text.ics", "Hallo Welt".getBytes(StandardCharsets.UTF_8))))
                .isInstanceOf(ImportFehler.class).hasMessage(IcsText.KEIN_KALENDER);
    }

    @Test
    void dieCodierungRegelnDirekt() {
        assertThat(IcsCodierung.dekodieren(new byte[] {(byte) 0x81, (byte) 0x8D, (byte) 0x8F, (byte) 0x90, (byte) 0x9D}).text())
                .as("in Windows-1252 nicht definierte Bytes wie ISO-8859-1").isEqualTo("\u0081\u008D\u008F\u0090\u009D");
        assertThat(IcsCodierung.dekodieren("Grüße".getBytes(WINDOWS_1252)).art()).isEqualTo(IcsCodierung.Art.WINDOWS_1252);
        assertThat(IcsCodierung.dekodieren("Grüße".getBytes(StandardCharsets.UTF_8)).art()).isEqualTo(IcsCodierung.Art.UTF8);
        assertThat(IcsCodierung.dekodieren("a\0b".getBytes(StandardCharsets.UTF_8)).art()).isEqualTo(IcsCodierung.Art.BINAER);
    }

    // ---------- Block C3: die echte Stine-Datei war UTF-16 LE ohne BOM (18182 Byte, 9091 NUL an ungeraden Stellen) ----------

    private record Fassung(String name, byte[] bytes, IcsCodierung.Art art) {
    }

    private static byte[] verbinden(byte[] a, byte[] b) {
        byte[] c = new byte[a.length + b.length];
        System.arraycopy(a, 0, c, 0, a.length);
        System.arraycopy(b, 0, c, a.length, b.length);
        return c;
    }

    private static List<Fassung> gueltigeFassungen() {
        String t = IcsBeispiele.stineNovember();
        return List.of(
                new Fassung("utf16le-ohne-bom", t.getBytes(StandardCharsets.UTF_16LE), IcsCodierung.Art.UTF16_LE),
                new Fassung("utf16be-ohne-bom", t.getBytes(StandardCharsets.UTF_16BE), IcsCodierung.Art.UTF16_BE),
                new Fassung("utf16le-mit-bom", IcsBeispiele.utf16(t, true), IcsCodierung.Art.UTF16_LE),
                new Fassung("utf8-bom-leerzeile", IcsBeispiele.utf8MitBom("\r\n  \r\n" + t), IcsCodierung.Art.UTF8_BOM),
                new Fassung("utf8-feff-zeichen", (" \n﻿\r\n" + t).getBytes(StandardCharsets.UTF_8), IcsCodierung.Art.UTF8),
                new Fassung("windows-1252", t.getBytes(WINDOWS_1252), IcsCodierung.Art.WINDOWS_1252),
                new Fassung("utf32le-mit-bom", ("﻿" + t).getBytes(Charset.forName("UTF-32LE")), IcsCodierung.Art.UTF32_LE),
                new Fassung("utf32be-mit-bom", ("﻿" + t).getBytes(Charset.forName("UTF-32BE")), IcsCodierung.Art.UTF32_BE),
                new Fassung("nur-cr-ohne-endzeile", t.replace("\r\n", "\r").stripTrailing().getBytes(StandardCharsets.UTF_8), IcsCodierung.Art.UTF8));
    }

    @Test
    void alleGueltigenFassungenErgebenDasselbeErgebnis() throws IOException {
        for (Fassung f : gueltigeFassungen()) {
            IcsDatei.Inhalt i = IcsDatei.einlesen(datei(f.name() + ".ics", f.bytes()));
            assertThat(i.codierung()).as(f.name()).isEqualTo(f.art());
            assertThat(i.text()).as(f.name() + ": führender Leerraum und U+FEFF weg").startsWith("BEGIN:VCALENDAR");
            IcsParser.Ergebnis e = IcsParser.lesen(i.text(), IcsBeispiele.HEUTE);
            assertThat(e.erkannt()).as(f.name()).isEqualTo(33);
            assertThat(e.uebersprungenGesamt()).as(f.name()).isZero();
            assertThat(IcsVorschau.erkennen(e.merkmale())).as(f.name()).isEqualTo(IcsVorschau.Quelle.STINE);
        }
    }

    /** Sicher erkannte Unicode-Codierungen sind kein Hinweis; nur Windows-1252 (Umlaute evtl. falsch) bleibt einer. */
    @Test
    void utf16OhneBomIstInDerListeOkUndDerTooltipNenntDieCodierung() throws IOException {
        String t = IcsBeispiele.stineNovember();
        IcsDateiListe liste = new IcsDateiListe();
        Path p = datei("487707455860478.ics", t.getBytes(StandardCharsets.UTF_16LE));
        IcsDateiListe.Datei d = liste.hinzufuegen(p);
        IcsDatei.Inhalt i = IcsDatei.einlesen(p);
        liste.gelesen(d, i, IcsParser.lesen(i.text(), IcsBeispiele.HEUTE));
        assertThat(d.zustand()).isEqualTo(IcsDateiListe.Zustand.OK);
        assertThat(IcsDateiListe.grund(d)).contains(IcsText.codierung("UTF-16 LE"));
    }

    private static byte[] zip(String name, byte[] inhalt) throws IOException {
        ByteArrayOutputStream aus = new ByteArrayOutputStream();
        try (ZipOutputStream z = new ZipOutputStream(aus)) {
            z.putNextEntry(new ZipEntry(name));
            z.write(inhalt);
            z.closeEntry();
        }
        return aus.toByteArray();
    }

    private static byte[] gzip(byte[] inhalt) throws IOException {
        ByteArrayOutputStream aus = new ByteArrayOutputStream();
        try (GZIPOutputStream g = new GZIPOutputStream(aus)) {
            g.write(inhalt);
        }
        return aus.toByteArray();
    }

    @Test
    void jedeFehlerursacheHatIhreMeldung() throws IOException {
        byte[] ics = IcsBeispiele.stineNovember().getBytes(StandardCharsets.UTF_8);
        String html = "<!DOCTYPE html>\r\n<html><head><title>Anmeldung</title></head><body>Bitte melde dich an.</body></html>\r\n";
        Map<String, Map.Entry<byte[], String>> faelle = new LinkedHashMap<>();
        faelle.put("html", Map.entry(html.getBytes(StandardCharsets.UTF_8), IcsText.WEBSEITE));
        faelle.put("html-leerzeile-bom", Map.entry(IcsBeispiele.utf8MitBom("\r\n" + html), IcsText.WEBSEITE));
        faelle.put("html-utf16", Map.entry(html.getBytes(StandardCharsets.UTF_16LE), IcsText.WEBSEITE));
        faelle.put("zip", Map.entry(zip("487707455860478.ics", ics), IcsText.ARCHIV_ZIP));
        faelle.put("gzip", Map.entry(gzip(ics), IcsText.ARCHIV_GZIP));
        faelle.put("leer", Map.entry(new byte[0], IcsText.LEER));
        faelle.put("nur-leerzeilen", Map.entry("\r\n \r\n\t".getBytes(StandardCharsets.UTF_8), IcsText.LEER));
        faelle.put("nur-bom", Map.entry(IcsBeispiele.utf8MitBom(""), IcsText.LEER));
        faelle.put("kurz", Map.entry("BEGIN".getBytes(StandardCharsets.UTF_8), IcsText.KEIN_KALENDER));
        faelle.put("binaer", Map.entry(new byte[] {1, 0, 7, 0, 0, 0, 9, (byte) 0xFF, 0, 3}, IcsText.KEIN_KALENDER));
        faelle.forEach((name, fall) -> assertThatThrownBy(() -> IcsDatei.einlesen(datei(name + ".ics", fall.getKey())))
                .as(name).isInstanceOf(ImportFehler.class).hasMessage(fall.getValue()));
    }

    @Test
    void utf16OhneBomBrauchtEinKlaresNulMuster() {
        String t = "BEGIN:VCALENDAR\r\nSUMMARY:Grüße €\r\nEND:VCALENDAR\r\n";
        assertThat(IcsCodierung.dekodieren(t.getBytes(StandardCharsets.UTF_16LE))).isEqualTo(new IcsCodierung.Ergebnis(t, IcsCodierung.Art.UTF16_LE));
        assertThat(IcsCodierung.dekodieren(t.getBytes(StandardCharsets.UTF_16BE))).isEqualTo(new IcsCodierung.Ergebnis(t, IcsCodierung.Art.UTF16_BE));
        assertThat(IcsCodierung.dekodieren(new byte[] {'a', 0, 'b', 0, 0, 'c'}).art()).as("NUL auf beiden Seiten").isEqualTo(IcsCodierung.Art.BINAER);
    }

    /** Rauchtest an der echten Stine-Datei (nur Zähler; übersprungen, wenn sie fehlt; nie ins Repository kopiert). */
    @Test
    void dieEchteStineDateiWirdGelesen() {
        Path echt = Path.of(System.getProperty("user.home"), "Downloads", "487707455860478.ics");
        Assumptions.assumeTrue(Files.isRegularFile(echt), "echte Stine-Datei fehlt");
        IcsDatei.Inhalt i = IcsDatei.einlesen(echt);
        IcsParser.Ergebnis e = IcsParser.lesen(i.text(), IcsBeispiele.HEUTE);
        assertThat(i.codierung()).isEqualTo(IcsCodierung.Art.UTF16_LE);
        assertThat(e.erkannt()).isEqualTo(33);
        assertThat(e.uebersprungenGesamt()).isZero();
        assertThat(IcsVorschau.erkennen(e.merkmale())).isEqualTo(IcsVorschau.Quelle.STINE);
    }
}
