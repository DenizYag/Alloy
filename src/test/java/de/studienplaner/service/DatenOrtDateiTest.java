package de.studienplaner.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Die Einstellungsdatei neben dem Programm ({@link DatenOrtDatei}) und die Reihenfolge, in der {@link DatenPfad#bestimme} den Ort findet:
 * Schalter vor Datei vor pom.xml-Ordner vor "neben dem Programm"; der Sicherungsordner ebenso, sonst {@code <Datenordner>/sicherung}.
 * Nur Ordner unter {@code @TempDir}, erfundene Namen.
 */
class DatenOrtDateiTest {

    @TempDir
    Path temp;

    // ---------- Datei lesen und schreiben ----------

    @Test
    void einFehlendeDateiLiestSichAlsLeer() {
        assertThat(DatenOrtDatei.lesen(temp.resolve("gibt-es-nicht.properties"))).isEqualTo(DatenOrtDatei.Einstellung.LEER);
    }

    @Test
    void schreibenUndLesenKommenGleichZurueckUndAndereSchluesselBleiben() throws IOException {
        Path datei = temp.resolve("studienplaner.properties");
        Files.writeString(datei, "fremd=bleibt\n");
        Path daten = temp.resolve("Daten Ordner");
        Path sicherung = temp.resolve("Sicherung");
        Map<String, String> aenderungen = new LinkedHashMap<>();
        aenderungen.put(DatenOrtDatei.DATENORDNER, daten.toString());
        aenderungen.put(DatenOrtDatei.SICHERUNGSORDNER, sicherung.toString());
        aenderungen.put(DatenOrtDatei.KOPIEREN, "ja");
        assertThat(DatenOrtDatei.setzen(datei, aenderungen)).isTrue();

        DatenOrtDatei.Einstellung e = DatenOrtDatei.lesen(datei);
        assertThat(e.datenordner()).contains(daten);
        assertThat(e.sicherungsordner()).contains(sicherung);
        assertThat(e.kopieren()).isTrue();
        assertThat(e.datenordnerNeu().vorhanden()).isFalse();
        assertThat(Files.readString(datei)).contains("fremd=bleibt");
        assertThat(Files.exists(temp.resolve("studienplaner.properties.tmp"))).as("keine halbe Datei bleibt").isFalse();
    }

    @Test
    void einSchluesselLaesstSichEntfernenUndEinWunschKannStandardSein() {
        Path datei = temp.resolve("studienplaner.properties");
        DatenOrtDatei.setzen(datei, DatenOrtDatei.DATENORDNER_NEU, temp.resolve("Neu").toString());
        DatenOrtDatei.setzen(datei, DatenOrtDatei.SICHERUNGSORDNER_NEU, DatenOrtDatei.STANDARD);
        DatenOrtDatei.Einstellung e = DatenOrtDatei.lesen(datei);
        assertThat(e.datenordnerNeu().ordner()).contains(temp.resolve("Neu"));
        assertThat(e.sicherungsordnerNeu().standard()).isTrue();

        DatenOrtDatei.setzen(datei, DatenOrtDatei.DATENORDNER_NEU, null);
        assertThat(DatenOrtDatei.lesen(datei).datenordnerNeu().vorhanden()).isFalse();
        assertThat(DatenOrtDatei.lesen(datei).sicherungsordnerNeu().standard()).isTrue();
    }

    @Test
    void einUnlesbarerInhaltIstKeinWert() throws IOException {
        Path datei = temp.resolve("studienplaner.properties");
        Files.writeString(datei, "datenordner=\nsicherungsordner=   \nkein gleichheitszeichen\n");
        DatenOrtDatei.Einstellung e = DatenOrtDatei.lesen(datei);
        assertThat(e.datenordner()).isEmpty();
        assertThat(e.sicherungsordner()).isEmpty();
    }

    // ---------- Reihenfolge in DatenPfad ----------

    /** Ein Entwicklungsordner mit pom.xml und target/classes; die Einstellungsdatei liegt neben der pom.xml. */
    private Path entwicklung() throws IOException {
        Path projekt = temp.resolve("projekt");
        Files.createDirectories(projekt.resolve("target/classes"));
        Files.writeString(projekt.resolve("pom.xml"), "<project/>");
        return projekt;
    }

    @Test
    void ohneSchalterUndDateiGiltDerPomOrdnerSonstNebenDemProgramm() throws IOException {
        Path projekt = entwicklung();
        DatenPfad.Ort ort = DatenPfad.bestimme(projekt.resolve("target/classes"), null, null);
        assertThat(ort.datenordner()).isEqualTo(projekt.toAbsolutePath().resolve("data"));
        assertThat(ort.sicherungsordner()).isEqualTo(projekt.toAbsolutePath().resolve("data").resolve("sicherung"));
        assertThat(ort.sicherungStandard()).isTrue();

        Path installiert = temp.resolve("Programm");
        Files.createDirectories(installiert);
        assertThat(DatenPfad.bestimme(installiert, null, null).datenordner()).isEqualTo(installiert.toAbsolutePath().resolve("data"));
    }

    @Test
    void dieDateiGiltVorDemPomOrdnerUndLiegtNebenDerPomXml() throws IOException {
        Path projekt = entwicklung();
        Path daten = temp.resolve("Meine Daten");
        Path sicherung = temp.resolve("Meine Sicherung");
        DatenOrtDatei.setzen(projekt.resolve(DatenPfad.EINSTELLUNGSDATEI), Map.of(DatenOrtDatei.DATENORDNER, daten.toString(),
                DatenOrtDatei.SICHERUNGSORDNER, sicherung.toString()));
        DatenPfad.Ort ort = DatenPfad.bestimme(projekt.resolve("target/classes"), null, null);
        assertThat(ort.datenordner()).isEqualTo(daten.toAbsolutePath());
        assertThat(ort.sicherungsordner()).isEqualTo(sicherung.toAbsolutePath());
        assertThat(ort.sicherungStandard()).isFalse();
    }

    @Test
    void derSchalterGiltVorDerDateiUndDannWirdDieDateiNichtGelesen() throws IOException {
        Path projekt = entwicklung();
        DatenOrtDatei.setzen(projekt.resolve(DatenPfad.EINSTELLUNGSDATEI), Map.of(DatenOrtDatei.DATENORDNER, temp.resolve("Datei").toString(),
                DatenOrtDatei.SICHERUNGSORDNER, temp.resolve("DateiSicherung").toString()));
        Path schalter = temp.resolve("Schalter");
        DatenPfad.Ort ort = DatenPfad.bestimme(projekt.resolve("target/classes"), schalter.toString(), null);
        assertThat(ort.datenordner()).isEqualTo(schalter.toAbsolutePath());
        assertThat(ort.sicherungsordner()).as("mit dem Schalter gilt die Datei gar nicht").isEqualTo(schalter.toAbsolutePath().resolve("sicherung"));

        Path schalterSicherung = temp.resolve("SchalterSicherung");
        assertThat(DatenPfad.bestimme(projekt.resolve("target/classes"), schalter.toString(), schalterSicherung.toString()).sicherungsordner())
                .isEqualTo(schalterSicherung.toAbsolutePath());
    }

    @Test
    void derSicherungsordnerSchalterGiltVorDerDatei() throws IOException {
        Path projekt = entwicklung();
        DatenOrtDatei.setzen(projekt.resolve(DatenPfad.EINSTELLUNGSDATEI), Map.of(DatenOrtDatei.SICHERUNGSORDNER, temp.resolve("Datei").toString()));
        DatenPfad.Ort mitDatei = DatenPfad.bestimme(projekt.resolve("target/classes"), null, null);
        assertThat(mitDatei.datenordner()).as("nur der Sicherungsordner steht in der Datei").isEqualTo(projekt.toAbsolutePath().resolve("data"));
        assertThat(mitDatei.sicherungsordner()).isEqualTo(temp.resolve("Datei").toAbsolutePath());
        Path schalter = temp.resolve("Schalter");
        assertThat(DatenPfad.bestimme(projekt.resolve("target/classes"), null, schalter.toString()).sicherungsordner())
                .isEqualTo(schalter.toAbsolutePath());
    }

    @Test
    void einRelativerPfadInDerDateiGiltAbDemProgrammordner() throws IOException {
        Path projekt = entwicklung();
        DatenOrtDatei.setzen(projekt.resolve(DatenPfad.EINSTELLUNGSDATEI), Map.of(DatenOrtDatei.DATENORDNER, "../anderswo"));
        assertThat(DatenPfad.bestimme(projekt.resolve("target/classes"), null, null).datenordner())
                .isEqualTo(projekt.resolve("../anderswo").toAbsolutePath().normalize());
    }

    @Test
    void derOrtOhneSicherungsordnerGleichtDemAlten() {
        Path daten = temp.resolve("Daten");
        assertThat(new DatenPfad.Ort(daten)).isEqualTo(new DatenPfad.Ort(daten, daten.resolve("sicherung")));
    }
}
