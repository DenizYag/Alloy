package de.studienplaner.service;

import de.studienplaner.service.DatenSicherung.Ergebnis;
import de.studienplaner.service.DatenSicherung.Status;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Random;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/** Datensicherung mit Temp-Ordnern und erfundenen Bytes; die echte Datei unter data wird nie berührt. */
class DatenSicherungTest {

    private static final LocalDateTime JETZT = LocalDateTime.of(2026, 11, 5, 1, 6, 30);

    @TempDir
    Path data;

    private Path sicherung() {
        return data.resolve("sicherung");
    }

    private void quelle(int bytes) throws IOException {
        byte[] inhalt = new byte[bytes];
        new Random(42).nextBytes(inhalt);
        Files.write(data.resolve("studienplaner.mv.db"), inhalt);
    }

    private List<String> namen() throws IOException {
        if (!Files.isDirectory(sicherung())) {
            return List.of();
        }
        try (Stream<Path> s = Files.list(sicherung())) {
            return s.map(p -> p.getFileName().toString()).sorted().toList();
        }
    }

    private void datei(String name) throws IOException {
        Files.createDirectories(sicherung());
        Files.writeString(sicherung().resolve(name), "x");
    }

    private static String normal(String zeit) {
        return "studienplaner-" + zeit + ".mv.db";
    }

    @Test
    void kopieHatNamenGleichenInhaltUndKeinTmp() throws IOException {
        quelle(200 * 1024);

        Ergebnis e = DatenSicherung.sichern(data, JETZT);

        assertThat(e.status()).isEqualTo(Status.ERSTELLT);
        assertThat(e.datei().getFileName().toString()).isEqualTo("studienplaner-2026-11-05_01-06-30.mv.db");
        assertThat(Files.readAllBytes(e.datei())).isEqualTo(Files.readAllBytes(data.resolve("studienplaner.mv.db")));
        assertThat(namen()).containsExactly("studienplaner-2026-11-05_01-06-30.mv.db");
    }

    @Test
    void fehlendeQuelleIstStillKeinOrdnerKeineMeldung() {
        Ergebnis e = DatenSicherung.sichern(data, JETZT);

        assertThat(e.status()).isEqualTo(Status.KEINE_QUELLE);
        assertThat(Files.exists(sicherung())).isFalse();
        assertThat(DatenSicherungText.meldung(e)).isEmpty();
    }

    @Test
    void unterHundertKilobyteIstWinzigGenauHundertIstNormal() throws IOException {
        quelle(100 * 1024 - 1);
        assertThat(DatenSicherung.sichern(data, JETZT).datei().getFileName().toString()).endsWith("-winzig.mv.db");

        quelle(100 * 1024);
        Ergebnis normal = DatenSicherung.sichern(data, JETZT.plusSeconds(1));
        assertThat(normal.status()).isEqualTo(Status.ERSTELLT);
        assertThat(normal.datei().getFileName().toString()).isEqualTo("studienplaner-2026-11-05_01-06-31.mv.db");
    }

    @Test
    void mindestabstandZehnMinutenJeGroessenklasse() throws IOException {
        quelle(200 * 1024);
        assertThat(DatenSicherung.sichern(data, JETZT).status()).isEqualTo(Status.ERSTELLT);

        assertThat(DatenSicherung.sichern(data, JETZT.plusMinutes(9).plusSeconds(59)).status()).isEqualTo(Status.UEBERSPRUNGEN);
        assertThat(namen()).hasSize(1);
        assertThat(DatenSicherung.sichern(data, JETZT.plusMinutes(10)).status()).isEqualTo(Status.ERSTELLT);
        assertThat(namen()).hasSize(2);

        // eine winzige Datei kurz danach ist eine andere Klasse und wird gesichert
        quelle(1024);
        Ergebnis winzig = DatenSicherung.sichern(data, JETZT.plusMinutes(11));
        assertThat(winzig.status()).isEqualTo(Status.ERSTELLT);
        assertThat(DatenSicherung.sichern(data, JETZT.plusMinutes(12)).status()).isEqualTo(Status.UEBERSPRUNGEN);
    }

    @Test
    void zehnNeuestePlusErsteDesTagesBisVierzehnTageZurueck() throws IOException {
        quelle(200 * 1024);
        datei(normal("2026-10-21_08-00-00")); // 15 Tage zurück: weg
        datei(normal("2026-10-22_08-00-00")); // genau 14 Tage zurück, erste des Tages: bleibt
        datei(normal("2026-10-22_09-00-00")); // nicht erste, nicht unter den Neuesten: weg
        for (int stunde = 10; stunde <= 19; stunde++) {
            datei(normal("2026-11-04_" + stunde + "-00-00"));
        }
        datei("notiz.txt");
        datei("studienplaner-alt.mv.db");
        datei("studienplaner-2026-10-01_06-00-00.mv.db.tmp");
        datei("studienplaner-2026-13-45_99-00-00.mv.db"); // sieht aus wie eine Sicherung, ist aber kein Datum

        Ergebnis e = DatenSicherung.sichern(data, JETZT);

        assertThat(e.geloescht()).isEqualTo(2);
        assertThat(namen()).doesNotContain(normal("2026-10-21_08-00-00"), normal("2026-10-22_09-00-00"))
                .contains(normal("2026-10-22_08-00-00"), normal("2026-11-04_10-00-00"), normal("2026-11-04_11-00-00"),
                        normal("2026-11-04_19-00-00"), normal("2026-11-05_01-06-30"))
                .contains("notiz.txt", "studienplaner-alt.mv.db", "studienplaner-2026-10-01_06-00-00.mv.db.tmp",
                        "studienplaner-2026-13-45_99-00-00.mv.db");
        assertThat(namen()).hasSize(12 + 4);
    }

    @Test
    void zwoelfAmSelbenTagBleibenAlsElfErhalten() throws IOException {
        quelle(200 * 1024);
        for (int stunde = 8; stunde <= 19; stunde++) {
            datei(normal("2026-11-04_" + String.format("%02d", stunde) + "-00-00"));
        }

        Ergebnis e = DatenSicherung.sichern(data, JETZT);

        // neue Sicherung plus 19 bis 11 Uhr (zusammen die 10 Neuesten) plus 08 Uhr (erste des Tages)
        assertThat(e.geloescht()).isEqualTo(2);
        assertThat(namen()).hasSize(11).contains(normal("2026-11-04_08-00-00"))
                .doesNotContain(normal("2026-11-04_09-00-00"), normal("2026-11-04_10-00-00"));
    }

    @Test
    void winzigeSindGetrenntGezaehltUndVerdraengenNieNormale() throws IOException {
        for (int i = 1; i <= 3; i++) {
            datei(normal("2026-11-0" + i + "_08-00-00"));
        }
        quelle(1024);
        for (int i = 0; i < 7; i++) {
            assertThat(DatenSicherung.sichern(data, JETZT.plusMinutes(11L * i)).status()).isEqualTo(Status.ERSTELLT);
        }

        List<String> namen = namen();
        assertThat(namen.stream().filter(n -> n.endsWith("-winzig.mv.db"))).hasSize(5);
        assertThat(namen.stream().filter(n -> !n.endsWith("-winzig.mv.db"))).hasSize(3);
        assertThat(namen).doesNotContain("studienplaner-2026-11-05_01-06-30-winzig.mv.db"); // die älteste winzige ist weg
    }

    @Test
    void ordnerGibtEsAlsDateiDannFehlerOhneWurfUndOhneTmp() throws IOException {
        quelle(200 * 1024);
        Files.writeString(sicherung(), "ich bin kein Ordner");

        Ergebnis e = DatenSicherung.sichern(data, JETZT);

        assertThat(e.status()).isEqualTo(Status.FEHLER);
        assertThat(e.grund()).isNotBlank();
        assertThat(DatenSicherungText.meldung(e)).contains(DatenSicherungText.KOPIERFEHLER);
        try (Stream<Path> s = Files.list(data)) {
            assertThat(s.map(p -> p.getFileName().toString())).noneMatch(n -> n.endsWith(".tmp"));
        }
    }

    @Test
    void istDieDatenbankEinOrdnerGibtEsFehlerStattWurf() throws IOException {
        Files.createDirectories(data.resolve("studienplaner.mv.db"));

        Ergebnis e = DatenSicherung.sichern(data, JETZT);

        assertThat(e.status()).isEqualTo(Status.FEHLER);
        assertThat(Files.exists(sicherung())).isFalse();
    }

    @Test
    void meldungNurBeiFehlerUndOhneAuslassungspunkte() {
        assertThat(DatenSicherungText.meldung(new Ergebnis(Status.ERSTELLT, null, null, 0))).isEmpty();
        assertThat(DatenSicherungText.meldung(new Ergebnis(Status.UEBERSPRUNGEN, null, null, 0))).isEmpty();
        assertThat(DatenSicherungText.KOPIERFEHLER).doesNotContain("…").doesNotContain("...");
    }
}
