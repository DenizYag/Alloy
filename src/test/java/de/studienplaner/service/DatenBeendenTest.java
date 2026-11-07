package de.studienplaner.service;

import de.studienplaner.service.DatenPfad.Ort;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** Beenden-Ablauf, Sicherung "-sauber" und Rückfall-Warnung beim Start: nur @TempDir und erfundene Bytes, nie die echte Datei. */
class DatenBeendenTest {

    private static final LocalDateTime JETZT = LocalDateTime.of(2026, 11, 7, 18, 0, 0);
    private static final DatenStand STAND = new DatenStand(1, 5, 2, Set.of(1L));

    @TempDir
    Path data;

    private void datenbank(int kb) throws IOException {
        byte[] inhalt = new byte[kb * 1024];
        new Random(5).nextBytes(inhalt);
        Files.write(data.resolve("studienplaner.mv.db"), inhalt);
    }

    private long anzahl(String endung) throws IOException {
        try (var s = Files.list(data.resolve("sicherung"))) {
            return s.filter(p -> p.getFileName().toString().endsWith(endung)).count();
        }
    }

    @Test
    void ohneSpringKeinOrtUndKeineKopieUndKeinFehler() {
        List<String> schritte = new ArrayList<>();

        boolean sauber = DatenBeenden.beenden(Optional.empty(), false, () -> STAND, () -> schritte.add("checkpoint"),
                () -> schritte.add("zu"), JETZT);

        assertThat(sauber).isFalse();
        assertThat(schritte).containsExactly("checkpoint", "zu");
    }

    @Test
    void reihenfolgeStandCheckpointSchliessenKopie() throws IOException {
        datenbank(200);
        List<String> schritte = new ArrayList<>();

        boolean sauber = DatenBeenden.beenden(Optional.of(new Ort(data)), false, () -> {
            schritte.add("stand");
            return STAND;
        }, () -> schritte.add("checkpoint"), () -> {
            schritte.add("zu");
            assertThat(data.resolve("sicherung").resolve("studienplaner-2026-11-07_18-00-00-sauber.mv.db")).doesNotExist(); // Kopie erst NACH dem Schließen
        }, JETZT);

        assertThat(sauber).isTrue();
        assertThat(schritte).containsExactly("stand", "checkpoint", "zu");
        assertThat(data.resolve("sicherung").resolve("studienplaner-2026-11-07_18-00-00-sauber.mv.db")).exists().hasSize(200 * 1024);
        assertThat(data.resolve("sicherung").resolve("studienplaner-2026-11-07_18-00-00-sauber.stand")).exists(); // Begleitdatei
        assertThat(DatenStandDatei.lesenLetzter(data)).contains(STAND);
    }

    @Test
    void fehlerInCheckpointStandOderKopieBlockierenNie() throws IOException {
        datenbank(200);
        List<String> schritte = new ArrayList<>();

        boolean sauber = DatenBeenden.beenden(Optional.of(new Ort(data)), false, () -> {
            throw new IllegalStateException("kein Stand");
        }, () -> {
            throw new IllegalStateException("kein Checkpoint");
        }, () -> schritte.add("zu"), JETZT);

        assertThat(schritte).containsExactly("zu"); // geschlossen wird immer
        assertThat(sauber).isTrue();
    }

    @Test
    void scheitertDasSchliessenGibtEsKeineSauberKopie() throws IOException {
        datenbank(200);

        boolean sauber = DatenBeenden.beenden(Optional.of(new Ort(data)), false, () -> STAND, () -> { }, () -> {
            throw new IllegalStateException("zu geht nicht");
        }, JETZT);

        assertThat(sauber).isFalse();
        assertThat(data.resolve("sicherung")).isDirectoryNotContaining("glob:**-sauber*");
    }

    @Test
    void winzigBeimStartLaesstDenStandUnveraendertUndKopiertNichtAlsSauber() throws IOException {
        datenbank(10);
        boolean[] standAbgefragt = {false};

        boolean sauber = DatenBeenden.beenden(Optional.of(new Ort(data)), true, () -> {
            standAbgefragt[0] = true;
            return STAND;
        }, () -> { }, () -> { }, JETZT);

        assertThat(standAbgefragt[0]).isFalse();
        assertThat(sauber).isFalse(); // unter 100 KB: nicht als sauber gesichert
        assertThat(data.resolve("sicherung")).doesNotExist();
    }

    @Test
    void saubereSicherungenZaehlenGetrenntFuenfNeuesteUndVerdraengenNieAndere() throws IOException {
        datenbank(200);
        DatenSicherung.sichern(data, JETZT.minusDays(30)); // eine normale Sicherung
        for (int i = 0; i < 8; i++) {
            assertThat(DatenSicherung.sauberSichern(data, JETZT.plusMinutes(i)).status()).isEqualTo(DatenSicherung.Status.ERSTELLT);
        }

        assertThat(anzahl("-sauber.mv.db")).isEqualTo(DatenSicherung.SAUBER_BEHALTEN).isEqualTo(5);
        assertThat(anzahl("-sauber.stand")).isLessThanOrEqualTo(5);
        assertThat(DatenSicherung.neuesteSaubere(data).get().getFileName().toString()).isEqualTo("studienplaner-2026-11-07_18-07-00-sauber.mv.db");
        try (var s = Files.list(data.resolve("sicherung"))) {
            assertThat(s.filter(p -> p.getFileName().toString().matches("studienplaner-2026-10-08.*(?<!-sauber)\\.mv\\.db")).count()).isEqualTo(1); // die normale bleibt
        }
    }

    @Test
    void einNormalerStartVerdraengtKeineSauberUndUmgekehrt() throws IOException {
        datenbank(200);
        for (int i = 0; i < 5; i++) {
            DatenSicherung.sauberSichern(data, JETZT.plusMinutes(i));
        }
        for (int i = 0; i < 12; i++) {
            DatenSicherung.sichern(data, JETZT.plusHours(1 + i)); // 12 normale Starts (Abstand > 10 Minuten)
        }

        assertThat(anzahl("-sauber.mv.db")).isEqualTo(5);
    }

    @Test
    void ohneDatenbankOderMitFremdemNamenPassiertNichts() throws IOException {
        assertThat(DatenSicherung.sauberSichern(data, JETZT).status()).isEqualTo(DatenSicherung.Status.KEINE_QUELLE);
        datenbank(200);
        Files.createDirectories(data.resolve("sicherung"));
        Files.writeString(data.resolve("sicherung").resolve("studienplaner-eigene-sauber.mv.db"), "fremd");

        DatenSicherung.sauberSichern(data, JETZT);

        assertThat(data.resolve("sicherung").resolve("studienplaner-eigene-sauber.mv.db")).exists(); // fremde Datei bleibt
        assertThat(DatenSicherung.neuesteSaubere(data.resolve("gibt-es-nicht"))).isEmpty();
    }

    // ---- Rückfall-Erkennung beim Start ----

    private void kopfDatei(String zeileOhneSumme) throws IOException {
        int summe = DatenKopf.fletcher32(zeileOhneSumme.getBytes(java.nio.charset.StandardCharsets.ISO_8859_1));
        byte[] alles = new byte[200 * 1024];
        byte[] zeile = (zeileOhneSumme + ",fletcher:" + Integer.toHexString(summe) + "\n").getBytes(java.nio.charset.StandardCharsets.ISO_8859_1);
        System.arraycopy(zeile, 0, alles, 0, zeile.length);
        System.arraycopy(zeile, 0, alles, 4096, zeile.length);
        Files.write(data.resolve("studienplaner.mv.db"), alles);
    }

    @Test
    void startMitZurueckgesetzterDateiWarntUndNenntDieNeuesteSauberSicherung() throws IOException {
        datenbank(200);
        DatenSicherung.sauberSichern(data, JETZT.minusDays(2));
        DatenSicherung.sauberSichern(data, JETZT.minusDays(1));
        kopfDatei("H:2,block:2,chunk:1b,format:1,version:19");
        byte[] vorher = Files.readAllBytes(data.resolve("studienplaner.mv.db"));

        DatenStart.Ergebnis e = DatenStart.vorbereiten(new Ort(data), JETZT, new java.util.Properties());

        assertThat(e.warnung()).hasValueSatisfying(w -> assertThat(w).contains("zurückgesetzt")
                .contains("studienplaner-2026-11-06_18-00-00-sauber.mv.db").doesNotContain("…"));
        assertThat(Files.readAllBytes(data.resolve("studienplaner.mv.db"))).isEqualTo(vorher); // Erkennung und Start verändern die Datei nicht
    }

    @Test
    void ohneSauberSicherungSagtDieWarnungDasUndWerfeNicht() throws IOException {
        kopfDatei("H:2,block:2,chunk:1b,format:1,version:19");

        DatenStart.Ergebnis e = DatenStart.vorbereiten(new Ort(data), JETZT, new java.util.Properties());

        assertThat(e.warnung()).hasValueSatisfying(w -> assertThat(w).contains("zurückgesetzt").contains("noch nicht"));
    }

    @Test
    void stimmigerKopfUnleserlicheDateiUndFehlendeDateiGebenKeineWarnung() throws IOException {
        kopfDatei("H:2,block:2,chunk:1b,format:1,version:1b");
        assertThat(DatenStart.vorbereiten(new Ort(data), JETZT, new java.util.Properties()).warnung()).isEmpty();

        datenbank(200); // zufällige Bytes: kein Kopf
        assertThat(DatenStart.vorbereiten(new Ort(data), JETZT.plusHours(1), new java.util.Properties()).warnung()).isEmpty();

        Files.delete(data.resolve("studienplaner.mv.db"));
        assertThat(DatenStart.vorbereiten(new Ort(data), JETZT.plusHours(2), new java.util.Properties()).warnung()).isEmpty();
    }

    @Test
    void rueckfallWarnungUndKopierfehlerStehenZusammen() throws IOException {
        kopfDatei("H:2,block:2,chunk:1b,format:1,version:19");
        Files.writeString(data.resolve("sicherung"), "kein Ordner"); // die Sicherung scheitert

        DatenStart.Ergebnis e = DatenStart.vorbereiten(new Ort(data), JETZT, new java.util.Properties());

        assertThat(e.warnung()).hasValueSatisfying(w -> assertThat(w).contains(DatenSicherungText.KOPIERFEHLER).contains("zurückgesetzt"));
    }
}
