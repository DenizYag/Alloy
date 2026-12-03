package de.studienplaner.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;

/** Zwischen-Export (Runde 16, B1): nur bei geändertem Stand, verdächtig getrennt benannt. Nur @TempDir und erfundene Inhalte. */
class ZwischenExportTest {

    private static final LocalDateTime JETZT = LocalDateTime.of(2026, 12, 3, 10, 0, 0);
    private static final DatenStand STAND = new DatenStand(1, 5, 2, Set.of(1L));

    @TempDir
    Path data;

    private final Consumer<Path> schreiber = datei -> {
        try {
            Files.writeString(datei, "-- erfundenes Skript");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    };

    private DatenPfad.Ort ort() {
        return new DatenPfad.Ort(data);
    }

    private long exporte() throws IOException {
        try (var s = Files.list(ort().sicherungsordner())) {
            return s.filter(p -> p.getFileName().toString().endsWith(".sql")).count();
        }
    }

    @Test
    void gleicherStandErzeugtKeinenNeuenExport() throws IOException {
        assertThat(DatenBeenden.zwischenExport(ort(), false, STAND, schreiber, JETZT)).isPresent();

        Optional<Path> zweiter = DatenBeenden.zwischenExport(ort(), false, STAND, schreiber, JETZT.plusHours(2));

        assertThat(zweiter).isEmpty();
        assertThat(exporte()).isEqualTo(1);
    }

    @Test
    void geaenderterStandErzeugtExportMitStandDatei() throws IOException {
        DatenBeenden.zwischenExport(ort(), false, STAND, schreiber, JETZT);
        DatenStand neu = new DatenStand(1, 6, 2, Set.of(1L));

        Optional<Path> zweiter = DatenBeenden.zwischenExport(ort(), false, neu, schreiber, JETZT.plusHours(2));

        assertThat(zweiter).isPresent();
        assertThat(exporte()).isEqualTo(2);
        assertThat(DatenStandDatei.lesenAus(DatenExport.standDatei(zweiter.get()))).contains(neu);
        assertThat(zweiter.get().getFileName().toString()).doesNotContain("verdaechtig");
    }

    @Test
    void verdaechtigerStandHeisstVerdaechtig() {
        DatenStandDatei.schreiben(ort(), new DatenStand(1, 50, 20, Set.of(1L))); // Höchststand weit über dem jetzigen

        Optional<Path> export = DatenBeenden.zwischenExport(ort(), false, STAND, schreiber, JETZT);

        assertThat(export).isPresent();
        assertThat(export.get().getFileName().toString()).endsWith("-verdaechtig.sql");
        assertThat(Files.exists(DatenExport.standDatei(export.get()))).isTrue();
    }
}
