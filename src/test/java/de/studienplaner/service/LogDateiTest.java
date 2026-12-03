package de.studienplaner.service;

import de.studienplaner.service.DatenPfad.Ort;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;

class LogDateiTest {

    @TempDir
    Path data;

    @Test
    void setztLogDateiImDatenordner() {
        Properties p = new Properties();
        DatenStart.vorbereiten(new Ort(data), LocalDateTime.of(2026, 11, 5, 1, 6), p);
        assertThat(Path.of(p.getProperty(DatenStart.LOG_EIGENSCHAFT))).isEqualTo(data.resolve("logs").resolve("alloy.log"));
    }

    @Test
    void bereitsGesetzterWertBleibt() {
        Properties p = new Properties();
        p.setProperty(DatenStart.LOG_EIGENSCHAFT, "x.log");
        DatenStart.vorbereiten(new Ort(data), LocalDateTime.of(2026, 11, 5, 1, 6), p);
        assertThat(p.getProperty(DatenStart.LOG_EIGENSCHAFT)).isEqualTo("x.log");
    }
}
