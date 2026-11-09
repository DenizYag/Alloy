package de.studienplaner.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/** B1 B: Sperre gegen einen zweiten Start, auch zwischen zwei echten Prozessen. Nur @TempDir. */
class DatenSperreTest {

    @TempDir
    Path data;

    @AfterEach
    void freigeben() {
        DatenSperre.freigeben();
    }

    /** Der "zweite Start" als eigener Prozess: meldet nur, ob er die Sperre bekommen hat. */
    public static final class Fremd {
        public static void main(String[] args) {
            DatenSperre.Ergebnis e = DatenSperre.belegen(Path.of(args[0]), 4711);
            System.out.println("erhalten=" + e.erhalten() + " nummer=" + e.andereNummer().orElse(-1L));
        }
    }

    private String fremderStart() throws Exception {
        String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        Process p = new ProcessBuilder(java, "-cp", System.getProperty("java.class.path"), Fremd.class.getName(), data.toString())
                .redirectErrorStream(true).start();
        String ausgabe = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        p.waitFor();
        return ausgabe;
    }

    @Test
    void ersterStartBekommtDieSperreDerZweiteInDerselbenJvmNicht() throws Exception {
        assertThat(DatenSperre.belegen(data, 1234).erhalten()).isTrue();
        assertThat(Files.readString(data.resolve(DatenSperre.NUMMERDATEI))).isEqualTo("1234");

        DatenSperre.Ergebnis zweiter = DatenSperre.belegen(data, 5678);

        assertThat(zweiter.erhalten()).isFalse();
        assertThat(zweiter.andereNummer()).isEqualTo(Optional.of(1234L));
        assertThat(Files.readString(data.resolve(DatenSperre.NUMMERDATEI))).as("der Zweite überschreibt nichts").isEqualTo("1234");
    }

    @Test
    void nachDemFreigebenDarfEinNeuerStartOeffnen() {
        assertThat(DatenSperre.belegen(data, 1).erhalten()).isTrue();
        DatenSperre.freigeben();

        assertThat(DatenSperre.belegen(data, 2).erhalten()).isTrue();
    }

    @Test
    void einEchterZweiterProzessBekommtDieSperreNichtUndNenntDieNummer() throws Exception {
        DatenSperre.belegen(data, 1234);

        assertThat(fremderStart()).contains("erhalten=false").contains("nummer=1234");
    }

    @Test
    void ohneLaufendeAppBekommtEinFremderProzessDieSperre() throws Exception {
        assertThat(fremderStart()).contains("erhalten=true");
    }

    @Test
    void dieMeldungNenntDieNummerUndDenWeg() {
        assertThat(DatenSicherungText.laeuftSchon(Optional.of(99L))).contains("läuft schon").contains("Prozess 99").contains("starte dann neu");
        assertThat(DatenSicherungText.laeuftSchon(Optional.empty())).doesNotContain("Prozess");
    }
}
