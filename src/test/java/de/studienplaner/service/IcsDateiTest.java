package de.studienplaner.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Dateien lesen: Endung, Größe VOR dem Einlesen, UTF-8 mit und ohne BOM (nur erfundene Inhalte, temporäre Ordner). */
class IcsDateiTest {

    @TempDir
    Path ordner;

    private static final String KALENDER = "BEGIN:VCALENDAR\r\nVERSION:2.0\r\nBEGIN:VEVENT\r\nSUMMARY:Übung Größe\r\nEND:VEVENT\r\nEND:VCALENDAR\r\n";

    @Test
    void eineNormaleDateiWirdGelesenAuchMitBom() throws IOException {
        Path ohne = Files.writeString(ordner.resolve("a.ics"), KALENDER);
        assertThat(IcsDatei.lesen(ohne)).contains("Übung Größe");
        byte[] bom = {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF};
        byte[] inhalt = KALENDER.getBytes(StandardCharsets.UTF_8);
        byte[] alles = new byte[bom.length + inhalt.length];
        System.arraycopy(bom, 0, alles, 0, 3);
        System.arraycopy(inhalt, 0, alles, 3, inhalt.length);
        Path mit = Files.write(ordner.resolve("b.ICS"), alles);
        assertThat(IcsDatei.lesen(mit)).startsWith("BEGIN:VCALENDAR");
    }

    @Test
    void falscheEndungFehlendeDateiUndKeinKalender() throws IOException {
        assertThatThrownBy(() -> IcsDatei.lesen(Files.writeString(ordner.resolve("a.txt"), KALENDER))).hasMessage(IcsText.FALSCHE_ENDUNG);
        assertThatThrownBy(() -> IcsDatei.lesen(ordner.resolve("gibtsnicht.ics"))).hasMessage(IcsText.DATEI_FEHLT);
        assertThatThrownBy(() -> IcsDatei.lesen(null)).hasMessage(IcsText.DATEI_FEHLT);
        assertThatThrownBy(() -> IcsDatei.lesen(Files.writeString(ordner.resolve("c.ics"), "Hallo Welt"))).hasMessage(IcsText.KEIN_KALENDER);
    }

    /** F5 (Block C2) ersetzt die alte Regel "ungültiges UTF-8 = Meldung": Die Datei gilt dann als Windows-1252 und wird gelesen. */
    @Test
    void ungueltigesUtf8WirdAlsWindows1252Gelesen() throws IOException {
        byte[] kaputt = (KALENDER + "SUMMARY:").getBytes(StandardCharsets.UTF_8);
        byte[] mit = new byte[kaputt.length + 2];
        System.arraycopy(kaputt, 0, mit, 0, kaputt.length);
        mit[kaputt.length] = (byte) 0xE4; // ein einzelnes Latin-1-ä
        mit[kaputt.length + 1] = 'x';
        Path datei = Files.write(ordner.resolve("d.ics"), mit);
        assertThat(IcsDatei.lesen(datei)).endsWith("SUMMARY:äx");
        assertThat(IcsDatei.einlesen(datei).codierung()).isEqualTo(IcsCodierung.Art.WINDOWS_1252);
    }

    @Test
    void eineZuGrosseDateiWirdVorDemLesenAbgelehnt() throws IOException {
        Path gross = ordner.resolve("e.ics");
        try (var kanal = java.nio.channels.FileChannel.open(gross, java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.WRITE)) {
            kanal.position(IcsDatei.MAX_BYTES); // dünn besetzt: genau 5 MB + 1 Byte
            kanal.write(java.nio.ByteBuffer.wrap(new byte[] {'x'}));
        }
        assertThat(Files.size(gross)).isEqualTo(IcsDatei.MAX_BYTES + 1);
        assertThatThrownBy(() -> IcsDatei.lesen(gross)).hasMessage(IcsText.ZU_GROSS);
    }
}
