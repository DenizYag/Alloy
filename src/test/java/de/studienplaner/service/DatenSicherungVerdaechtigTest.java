package de.studienplaner.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Rotation (A4v-4): "-verdaechtig" über die Begleitdatei (ohne die Datenbank zu öffnen), getrennte Zählung, die größte Sicherung je Tag
 * bleibt. Nur @TempDir, erfundene Bytes.
 */
class DatenSicherungVerdaechtigTest {

    @TempDir
    Path data;

    private static final LocalDateTime JETZT = LocalDateTime.of(2026, 11, 7, 12, 0, 0);
    private static final int NORMAL = 120 * 1024; // über der Winzig-Grenze
    private static final DatenStand GUT = new DatenStand(5, 202, 77, Set.of(6L, 7L, 8L, 9L, 10L));
    private static final DatenStand VERLUST = new DatenStand(2, 8, 10, Set.of(6L, 7L));

    private Path sicherung() {
        return data.resolve("sicherung");
    }

    private void datenbank(int groesse) throws IOException {
        Files.write(data.resolve("studienplaner.mv.db"), new byte[groesse]);
    }

    private Path datei(String zeit, String zusatz, int groesse) throws IOException {
        Files.createDirectories(sicherung());
        Path p = sicherung().resolve("studienplaner-" + zeit + zusatz + ".mv.db");
        Files.write(p, new byte[groesse]);
        return p;
    }

    private List<String> namen() throws IOException {
        try (Stream<Path> s = Files.list(sicherung())) {
            return s.map(p -> p.getFileName().toString()).sorted().toList();
        }
    }

    private long anzahl(String endung) throws IOException {
        return namen().stream().filter(n -> n.endsWith(endung)).count();
    }

    // ---------- Begleitdatei und Namenszusatz ----------

    @Test
    void liegtDerStandBeimBeendenDeutlichUnterDemHoechststandHeisstDieSicherungVerdaechtig() throws IOException {
        datenbank(NORMAL);
        DatenStandDatei.schreiben(data, GUT);
        DatenStandDatei.beimBeenden(data, VERLUST); // Höchststand bleibt, der Stand beim Beenden wird notiert
        DatenSicherung.Ergebnis e = DatenSicherung.sichern(data, JETZT);
        assertThat(e.status()).isEqualTo(DatenSicherung.Status.ERSTELLT);
        assertThat(e.datei().getFileName().toString()).isEqualTo("studienplaner-2026-11-07_12-00-00-verdaechtig.mv.db");
        Path begleit = sicherung().resolve("studienplaner-2026-11-07_12-00-00-verdaechtig.stand");
        assertThat(DatenStandDatei.lesenAus(begleit)).contains(VERLUST);
    }

    @Test
    void einGuterStandBleibtNormalMitBegleitdatei() throws IOException {
        datenbank(NORMAL);
        DatenStandDatei.schreiben(data, GUT);
        DatenStandDatei.beimBeenden(data, GUT);
        DatenSicherung.Ergebnis e = DatenSicherung.sichern(data, JETZT);
        assertThat(e.datei().getFileName().toString()).isEqualTo("studienplaner-2026-11-07_12-00-00.mv.db");
        assertThat(DatenStandDatei.lesenAus(sicherung().resolve("studienplaner-2026-11-07_12-00-00.stand"))).contains(GUT);
    }

    @Test
    void ohneBegleitinformationIstDieSicherungNormalUndHatKeineBegleitdatei() throws IOException {
        datenbank(NORMAL);
        DatenStandDatei.schreiben(data, GUT); // aber kein letzter-stand.txt (erster Start nach dem Update)
        DatenSicherung.Ergebnis e = DatenSicherung.sichern(data, JETZT);
        assertThat(e.datei().getFileName().toString()).doesNotContain("verdaechtig");
        assertThat(anzahl(".stand")).isZero();
    }

    @Test
    void eineWinzigeDateiBleibtWinzigAuchWennDerStandVerdaechtigWaere() throws IOException {
        datenbank(1000);
        DatenStandDatei.schreiben(data, GUT);
        DatenStandDatei.beimBeenden(data, VERLUST);
        assertThat(DatenSicherung.sichern(data, JETZT).datei().getFileName().toString()).endsWith("-winzig.mv.db");
    }

    // ---------- getrennte Zählung ----------

    @Test
    void verdaechtigeSicherungenZaehlenGetrenntUndVerdraengenNieEineGute() throws IOException {
        // Zehn gute an zehn verschiedenen Tagen und sieben verdächtige.
        for (int tag = 1; tag <= 6; tag++) {
            datei("2026-11-0" + tag + "_08-00-00", "", NORMAL);
        }
        for (int tag = 28; tag <= 31; tag++) {
            datei("2026-10-" + tag + "_08-00-00", "", NORMAL);
        }
        for (int stunde = 1; stunde <= 7; stunde++) {
            datei("2026-11-07_0" + stunde + "-00-00", "-verdaechtig", NORMAL);
        }
        datenbank(NORMAL);
        DatenStandDatei.schreiben(data, GUT);
        DatenStandDatei.beimBeenden(data, VERLUST);
        DatenSicherung.sichern(data, JETZT); // die achte verdächtige
        assertThat(anzahl("-verdaechtig.mv.db")).isEqualTo(DatenSicherung.VERDAECHTIG_BEHALTEN);
        assertThat(namen()).as("die fünf neuesten verdächtigen").contains("studienplaner-2026-11-07_12-00-00-verdaechtig.mv.db",
                "studienplaner-2026-11-07_07-00-00-verdaechtig.mv.db", "studienplaner-2026-11-07_04-00-00-verdaechtig.mv.db")
                .doesNotContain("studienplaner-2026-11-07_01-00-00-verdaechtig.mv.db");
        assertThat(namen().stream().filter(n -> n.endsWith(".mv.db") && !n.contains("verdaechtig")).count())
                .as("alle zehn guten bleiben").isEqualTo(10);
    }

    @Test
    void eineNeueGuteSicherungZaehltDieVerdaechtigenNichtMit() throws IOException {
        for (int stunde = 1; stunde <= 5; stunde++) {
            datei("2026-11-07_0" + stunde + "-00-00", "-verdaechtig", NORMAL);
        }
        for (int stunde = 6; stunde <= 9; stunde++) {
            datei("2026-11-07_0" + stunde + "-00-00", "", NORMAL);
        }
        datenbank(NORMAL);
        DatenSicherung.sichern(data, JETZT);
        assertThat(anzahl("-verdaechtig.mv.db")).isEqualTo(5);
        assertThat(namen().stream().filter(n -> n.endsWith(".mv.db") && !n.contains("verdaechtig")).count()).isEqualTo(5);
    }

    // ---------- größte Sicherung je Tag ----------

    @Test
    void jeTagBleibenDieErsteUndDieGroessteAlleAnderenAusserhalbDerZehnNeuestenGehen() throws IOException {
        Path erste = datei("2026-11-03_00-10-00", "", NORMAL);
        Path groesste = datei("2026-11-03_08-00-00", "", 3 * NORMAL);
        Path mittlere = datei("2026-11-03_09-00-00", "", NORMAL);
        Files.writeString(sicherung().resolve("studienplaner-2026-11-03_09-00-00.stand"), "x");
        Files.writeString(sicherung().resolve("studienplaner-2026-11-03_08-00-00.stand"), "x");
        for (int stunde = 1; stunde <= 10; stunde++) { // zehn neuere, damit der 03.11. aus den zehn Neuesten fällt
            datei("2026-11-06_" + String.format("%02d", stunde) + "-00-00", "", NORMAL);
        }
        datenbank(NORMAL);
        DatenSicherung.sichern(data, JETZT);
        assertThat(erste).as("erste des Tages").exists();
        assertThat(groesste).as("größte des Tages").exists();
        assertThat(mittlere).as("weder erste noch größte").doesNotExist();
        assertThat(sicherung().resolve("studienplaner-2026-11-03_09-00-00.stand")).as("Begleitdatei geht mit").doesNotExist();
        assertThat(sicherung().resolve("studienplaner-2026-11-03_08-00-00.stand")).as("Begleitdatei der größten bleibt").exists();
    }

    @Test
    void beiGleicherGroesseBleibtNurDieFruehereAlsErsteUndGroessteDesTages() throws IOException {
        Path erste = datei("2026-11-03_00-10-00", "", NORMAL);
        Path spaeter = datei("2026-11-03_09-00-00", "", NORMAL);
        for (int stunde = 1; stunde <= 10; stunde++) {
            datei("2026-11-06_" + String.format("%02d", stunde) + "-00-00", "", NORMAL);
        }
        datenbank(NORMAL);
        DatenSicherung.sichern(data, JETZT);
        assertThat(erste).exists();
        assertThat(spaeter).doesNotExist();
    }

    @Test
    void sicherungenAelterAlsVierzehnTageZaehlenNichtMehrAlsTagesGroesste() throws IOException {
        Path alt = datei("2026-10-01_08-00-00", "", 3 * NORMAL);
        Path altKlein = datei("2026-10-01_09-00-00", "", NORMAL);
        for (int stunde = 1; stunde <= 10; stunde++) {
            datei("2026-11-06_" + String.format("%02d", stunde) + "-00-00", "", NORMAL);
        }
        datenbank(NORMAL);
        DatenSicherung.sichern(data, JETZT);
        assertThat(alt).doesNotExist();
        assertThat(altKlein).doesNotExist();
    }
}
