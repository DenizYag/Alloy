package de.studienplaner.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;

/** Kopf einer H2-Datei: echte, selbst erzeugte Test-Datenbank in @TempDir (erfundene Zeilen), dazu selbst gebaute Köpfe. */
class DatenKopfTest {

    @TempDir
    Path tmp;

    private Path echteDatenbank(int runden, boolean mitCheckpoint) throws SQLException {
        String url = DatenPfad.jdbcUrl(tmp.resolve("db"));
        try (Connection c = DriverManager.getConnection(url, "sa", ""); Statement s = c.createStatement()) {
            s.execute("CREATE TABLE T(ID INT PRIMARY KEY, TXT VARCHAR(200))");
            for (int i = 0; i < runden; i++) {
                s.execute("INSERT INTO T VALUES(" + i + ", 'erfunden " + i + "')");
                if (mitCheckpoint && i % 3 == 0) {
                    s.execute("CHECKPOINT SYNC");
                }
            }
        }
        return tmp.resolve("db").resolve(DatenPfad.DB_NAME + ".mv.db");
    }

    @Test
    void einNormalGeschlossenesH2IstNieZurueckgesetztUndDerKopfIstLesbar() throws SQLException {
        for (int runden : new int[] {1, 5, 40}) {
            for (boolean checkpoint : new boolean[] {false, true}) {
                Path datei = echteDatenbank(runden, checkpoint);
                var kopf = DatenKopf.lesen(datei);
                assertThat(kopf).as("Kopf lesbar bei %s Runden", runden).isPresent();
                assertThat(kopf.get().version()).isGreaterThanOrEqualTo(kopf.get().chunk());
                assertThat(DatenKopf.zurueckgesetzt(datei)).isFalse();
                deleteDb();
            }
        }
    }

    private void deleteDb() {
        try (var s = Files.walk(tmp.resolve("db"))) {
            s.sorted(java.util.Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
        } catch (IOException ignorieren) {
            // Test-Ordner, wird ohnehin gelöscht
        }
    }

    @Test
    void dieEigenePruefsummeGleichtDerVonH2() {
        Random zufall = new Random(3);
        for (int laenge : new int[] {0, 1, 2, 3, 77, 78, 1435, 1436, 1437, 4000}) {
            byte[] bytes = new byte[laenge];
            zufall.nextBytes(bytes);
            assertThat(DatenKopf.fletcher32(bytes)).isEqualTo(org.h2.mvstore.DataUtils.getFletcher32(bytes, 0, laenge));
        }
    }

    private static byte[] kopfZeile(String ohnePruefsumme) {
        int summe = DatenKopf.fletcher32(ohnePruefsumme.getBytes(StandardCharsets.ISO_8859_1));
        byte[] block = new byte[4096];
        byte[] zeile = (ohnePruefsumme + ",fletcher:" + Integer.toHexString(summe) + "\n").getBytes(StandardCharsets.ISO_8859_1);
        System.arraycopy(zeile, 0, block, 0, zeile.length);
        return block;
    }

    private Path datei(byte[] block0, byte[] block1) throws IOException {
        byte[] alles = new byte[8192 + 100];
        System.arraycopy(block0, 0, alles, 0, 4096);
        System.arraycopy(block1, 0, alles, 4096, 4096);
        return Files.write(tmp.resolve("kopf-test.mv.db"), alles);
    }

    @Test
    void versionKleinerAlsChunkIstEinRueckfall() throws IOException {
        byte[] kopf = kopfZeile("H:2,block:2,blockSize:1000,chunk:1b,created:19a,format:1,version:19");

        Path datei = datei(kopf, kopf);

        assertThat(DatenKopf.lesen(datei)).hasValueSatisfying(k -> assertThat(k.chunk()).isEqualTo(27));
        assertThat(DatenKopf.zurueckgesetzt(datei)).isTrue();
    }

    @Test
    void gleicheOderGroessereVersionIstKeinRueckfall() throws IOException {
        assertThat(DatenKopf.zurueckgesetzt(datei(kopfZeile("H:2,chunk:5,version:5"), kopfZeile("H:2,chunk:5,version:5")))).isFalse();
        assertThat(DatenKopf.zurueckgesetzt(datei(kopfZeile("H:2,chunk:5,version:9"), kopfZeile("H:2,chunk:5,version:9")))).isFalse();
    }

    @Test
    void esZaehltDerGueltigeKopfMitDerHoeherenVersion() throws IOException {
        // Block 0 ist alt (version < chunk), Block 1 neuer und stimmig: kein Rückfall.
        assertThat(DatenKopf.zurueckgesetzt(datei(kopfZeile("H:2,chunk:9,version:4"), kopfZeile("H:2,chunk:9,version:a")))).isFalse();
    }

    @Test
    void einKopfMitFalscherPruefsummeZaehltNicht() throws IOException {
        byte[] kaputt = kopfZeile("H:2,chunk:9,version:4");
        kaputt[10] ^= 1; // ein Bit gekippt
        Path datei = datei(kaputt, kaputt);

        assertThat(DatenKopf.lesen(datei)).isEmpty();
        assertThat(DatenKopf.zurueckgesetzt(datei)).isFalse();
    }

    @Test
    void fehlendeKurzeOderFremdeDateienGebenLeerUndWerfenNicht() throws IOException {
        assertThat(DatenKopf.lesen(tmp.resolve("gibt-es-nicht.mv.db"))).isEmpty();
        assertThat(DatenKopf.lesen(Files.write(tmp.resolve("kurz.mv.db"), new byte[10]))).isEmpty();
        byte[] zufall = new byte[9000];
        new Random(1).nextBytes(zufall);
        assertThat(DatenKopf.lesen(Files.write(tmp.resolve("zufall.mv.db"), zufall))).isEmpty();
        assertThat(DatenKopf.zurueckgesetzt(Files.createDirectory(tmp.resolve("ordner.mv.db")))).isFalse();
    }

    @Test
    void lesenVeraendertDieDateiNicht() throws IOException {
        byte[] kopf = kopfZeile("H:2,chunk:3,version:3");
        Path datei = datei(kopf, kopf);
        byte[] vorher = Files.readAllBytes(datei);
        long zeit = Files.getLastModifiedTime(datei).toMillis();

        DatenKopf.lesen(datei);

        assertThat(Files.readAllBytes(datei)).isEqualTo(vorher);
        assertThat(Files.getLastModifiedTime(datei).toMillis()).isEqualTo(zeit);
    }
}
