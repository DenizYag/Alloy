package de.studienplaner.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** Format und Datei von stand.txt; alles in @TempDir mit erfundenen Zahlen. */
class DatenStandDateiTest {

    private static final DatenStand STAND = new DatenStand(2, 56, 9, Set.of(4L, 1L));

    @TempDir
    Path data;

    @Test
    void textRundlauf() {
        assertThat(STAND.alsText()).isEqualTo("profile=2\nmodule=56\nversuche=9\nids=1,4\n");
        assertThat(DatenStand.lesen(STAND.alsText())).contains(STAND);
        DatenStand leer = new DatenStand(0, 0, 0, Set.of());
        assertThat(DatenStand.lesen(leer.alsText())).contains(leer);
    }

    @Test
    void kaputterTextKeineAusnahme() {
        for (String text : new String[]{"", "Quatsch", "profile=abc\nmodule=1\nversuche=1\nids=1", "profile=1\nmodule=1",
                "profile=-1\nmodule=1\nversuche=1\nids=", "profile=1\nmodule=1\nversuche=1\nids=1,x", "=\n=\n"}) {
            assertThat(DatenStand.lesen(text)).as(text).isEmpty();
        }
    }

    @Test
    void schreibenUndLesenInSicherungsordner() {
        assertThat(DatenStandDatei.schreiben(data, STAND)).isTrue();

        assertThat(DatenStandDatei.datei(data)).isEqualTo(data.resolve("sicherung").resolve("stand.txt")).exists();
        assertThat(data.resolve("sicherung").resolve("stand.txt.tmp")).doesNotExist();
        assertThat(DatenStandDatei.lesen(data)).contains(STAND);
    }

    @Test
    void ueberschreibtAltenStand() {
        DatenStandDatei.schreiben(data, STAND);
        DatenStand neu = new DatenStand(1, 5, 1, Set.of(4L));

        DatenStandDatei.schreiben(data, neu);

        assertThat(DatenStandDatei.lesen(data)).contains(neu);
    }

    @Test
    void ohneDateiOderKaputtLeerOhneAusnahme() throws IOException {
        assertThat(DatenStandDatei.lesen(data)).isEqualTo(Optional.empty());

        Files.createDirectories(data.resolve("sicherung"));
        Files.writeString(DatenStandDatei.datei(data), "kaputt");
        assertThat(DatenStandDatei.lesen(data)).isEmpty();
        Files.write(DatenStandDatei.datei(data), new byte[]{(byte) 0xC3, 0x28}); // ungültiges UTF-8
        assertThat(DatenStandDatei.lesen(data)).isEmpty();
    }

    @Test
    void schreibfehlerWirftNicht() throws IOException {
        Path blockiert = data.resolve("datei");
        Files.writeString(blockiert, "x"); // ein Ordner kann hier nicht angelegt werden

        assertThat(DatenStandDatei.schreiben(blockiert, STAND)).isFalse();
    }

    @Test
    void winzigeQuelle() throws IOException {
        assertThat(DatenSicherung.quelleWinzig(data)).isFalse(); // erste Installation: keine Datenbank
        Path db = data.resolve(DatenPfad.DB_NAME + ".mv.db");
        Files.write(db, new byte[(int) DatenSicherung.WINZIG_GRENZE - 1]);
        assertThat(DatenSicherung.quelleWinzig(data)).isTrue();
        Files.write(db, new byte[(int) DatenSicherung.WINZIG_GRENZE]);
        assertThat(DatenSicherung.quelleWinzig(data)).isFalse();
    }

    @Test
    void startMeldetWinzigeQuelle() throws IOException {
        Files.write(data.resolve(DatenPfad.DB_NAME + ".mv.db"), new byte[10]);

        DatenStart.Ergebnis e = DatenStart.vorbereiten(new DatenPfad.Ort(data), java.time.LocalDateTime.of(2026, 11, 5, 10, 0),
                new java.util.Properties());

        assertThat(e.winzig()).isTrue();
    }
}
