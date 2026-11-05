package de.studienplaner.service;

import de.studienplaner.service.DatenPfad.Ort;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.Properties;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;

/** Einbau der Datensicherung in den Start: eigene Properties und @TempDir, erfundene Bytes; weder System-Eigenschaften noch die echte Datei. */
class DatenStartTest {

    private static final LocalDateTime JETZT = LocalDateTime.of(2026, 11, 5, 1, 6, 30);

    @TempDir
    Path data;

    private void quelle() throws IOException {
        byte[] inhalt = new byte[200 * 1024];
        new Random(7).nextBytes(inhalt);
        Files.write(data.resolve("studienplaner.mv.db"), inhalt);
    }

    @Test
    void setztDieUrlUndSichertDanach() throws IOException {
        quelle();
        Properties eigenschaften = new Properties();

        DatenStart.Ergebnis e = DatenStart.vorbereiten(new Ort(data), JETZT, eigenschaften);

        assertThat(eigenschaften.getProperty(DatenStart.URL_EIGENSCHAFT)).isEqualTo(new Ort(data).jdbcUrl());
        assertThat(data.resolve("sicherung").resolve("studienplaner-2026-11-05_01-06-30.mv.db")).exists();
        assertThat(e.warnung()).isEmpty();
        assertThat(e.ort()).contains(new Ort(data));
    }

    @Test
    void bereitsGesetzteUrlBleibt() throws IOException {
        quelle();
        Properties eigenschaften = new Properties();
        eigenschaften.setProperty(DatenStart.URL_EIGENSCHAFT, "eigene-url");

        DatenStart.vorbereiten(new Ort(data), JETZT, eigenschaften);

        assertThat(eigenschaften.getProperty(DatenStart.URL_EIGENSCHAFT)).isEqualTo("eigene-url");
        assertThat(data.resolve("sicherung")).isNotEmptyDirectory();
    }

    @Test
    void ersteInstallationOhneDatenbankGibtKeineWarnung() {
        DatenStart.Ergebnis e = DatenStart.vorbereiten(new Ort(data), JETZT, new Properties());

        assertThat(e.warnung()).isEmpty();
        assertThat(data.resolve("sicherung")).doesNotExist();
    }

    @Test
    void kopierfehlerGibtWarnungUndWirftNicht() throws IOException {
        // Die "Datenbank" ist ein Ordner: Das Kopieren geht nicht.
        Files.createDirectory(data.resolve("studienplaner.mv.db"));
        Properties eigenschaften = new Properties();

        DatenStart.Ergebnis e = DatenStart.vorbereiten(new Ort(data), JETZT, eigenschaften);

        assertThat(e.warnung()).contains(DatenSicherungText.KOPIERFEHLER);
        assertThat(eigenschaften.getProperty(DatenStart.URL_EIGENSCHAFT)).isNotNull(); // der Start geht weiter
    }

    @Test
    void semikolonImPfadGibtWarnungUndKeineUrl() throws IOException {
        Path seltsam = Files.createDirectory(data.resolve("a;b"));
        Properties eigenschaften = new Properties();

        DatenStart.Ergebnis e = DatenStart.vorbereiten(new Ort(seltsam), JETZT, eigenschaften);

        assertThat(e.warnung()).contains(DatenSicherungText.KOPIERFEHLER);
        assertThat(eigenschaften.getProperty(DatenStart.URL_EIGENSCHAFT)).isNull(); // Rückfall: application.properties
    }

    @Test
    void letzteSicherungKommtAusDemDateinamen() throws IOException {
        quelle();
        assertThat(DatenSicherung.letzte(data)).isEmpty();

        DatenStart.vorbereiten(new Ort(data), JETZT, new Properties());

        assertThat(DatenSicherung.letzte(data)).isEqualTo(Optional.of(JETZT));
        assertThat(DatenSicherungText.letzteZeile(DatenSicherung.letzte(data))).isEqualTo("Letzte Sicherung: 05.11.2026, 01:06 Uhr");
        assertThat(DatenSicherungText.letzteZeile(Optional.empty())).isEqualTo(DatenSicherungText.KEINE_SICHERUNG);
    }
}
