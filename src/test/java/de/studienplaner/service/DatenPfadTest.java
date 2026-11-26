package de.studienplaner.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Pfadbestimmung nur mit Temp-Ordnern; die echte Datei unter data wird nie berührt. */
class DatenPfadTest {

    @TempDir
    Path tmp;

    private Path projekt() throws IOException {
        Path projekt = Files.createDirectories(tmp.resolve("projekt"));
        Files.writeString(projekt.resolve("pom.xml"), "<project/>");
        return projekt;
    }

    @Test
    void pomGefundenDannLiegtDataImProjektordner() throws IOException {
        Path projekt = projekt();
        Path klassen = Files.createDirectories(projekt.resolve("target").resolve("classes"));

        DatenPfad.Ort ort = DatenPfad.bestimme(klassen, null);

        assertThat(ort.datenordner()).isEqualTo(projekt.resolve("data").toAbsolutePath().normalize());
        assertThat(ort.dbDatei()).isEqualTo(ort.datenordner().resolve("studienplaner.mv.db"));
        assertThat(ort.sicherungsordner()).isEqualTo(ort.datenordner().resolve("sicherung"));
    }

    @Test
    void auchEinJarOderEinNochNichtVorhandenerPfadFindetDiePom() throws IOException {
        Path projekt = projekt();
        Path jar = projekt.resolve("target").resolve("app.jar"); // gibt es nicht: wird als Datei gelesen, Ordner darüber zählt

        assertThat(DatenPfad.bestimme(jar, "  ").datenordner()).isEqualTo(projekt.resolve("data").toAbsolutePath().normalize());
    }

    @Test
    void derSchalterSchlaegtDenPomFund() throws IOException {
        Path klassen = Files.createDirectories(projekt().resolve("target").resolve("classes"));
        Path anders = tmp.resolve("anderer-ordner");

        DatenPfad.Ort ort = DatenPfad.bestimme(klassen, anders.toString());

        assertThat(ort.datenordner()).isEqualTo(anders.toAbsolutePath().normalize());
    }

    @Test
    void ohnePomLiegtDataNebenDemProgramm() throws IOException {
        Path lib = Files.createDirectories(tmp.resolve("programm").resolve("lib"));
        Path jar = Files.createFile(lib.resolve("app.jar"));

        assertThat(DatenPfad.bestimme(jar, null).datenordner()).isEqualTo(lib.resolve("data").toAbsolutePath().normalize());
        assertThat(DatenPfad.bestimme(lib, null).datenordner()).isEqualTo(lib.resolve("data").toAbsolutePath().normalize());
    }

    @Test
    void leerzeichenBleibenUndAlleStricheSindSchraegstriche() throws IOException {
        Path projekt = Files.createDirectories(tmp.resolve("mit Leerzeichen").resolve("projekt"));
        Files.writeString(projekt.resolve("pom.xml"), "<project/>");

        String url = DatenPfad.bestimme(projekt.resolve("target"), null).jdbcUrl();

        assertThat(url).startsWith(DatenPfad.URL_VORSATZ).endsWith("/projekt/data/" + DatenPfad.DB_NAME + DatenPfad.URL_OPTION)
                .contains("mit Leerzeichen").doesNotContain("\\");
        assertThat(Path.of(url.substring(DatenPfad.URL_VORSATZ.length(), url.indexOf(';'))).isAbsolute()).isTrue();
    }

    @Test
    void dieUrlHatGenauDieDreiOptionenUndSonstKeine() {
        String url = DatenPfad.jdbcUrl(tmp.resolve("daten"));

        // DB_CLOSE_ON_EXIT=FALSE (stop() schließt selbst), keine Verdichtung im Betrieb und beim Schließen (Schutz vor dem Rückfall auf alte Chunks)
        assertThat(DatenPfad.URL_OPTION).isEqualTo(";DB_CLOSE_ON_EXIT=FALSE;AUTO_COMPACT_FILL_RATE=0;MAX_COMPACT_TIME=0");
        assertThat(url).endsWith("/daten/" + DatenPfad.DB_NAME + ";DB_CLOSE_ON_EXIT=FALSE;AUTO_COMPACT_FILL_RATE=0;MAX_COMPACT_TIME=0");
        assertThat(url.chars().filter(z -> z == ';').count()).isEqualTo(3); // keine weitere Option
        assertThat(DatenPfad.ordnerAusUrl(url)).contains(tmp.resolve("daten").toAbsolutePath().normalize()); // die Option stört die Ordner-Anzeige nicht
    }

    @Test
    void backslashesWerdenZuSchraegstrichenUndEndstrichFaelltWeg() {
        assertThat(DatenPfad.schraegstriche("C:\\Users\\Name mit Leerzeichen\\data")).isEqualTo("C:/Users/Name mit Leerzeichen/data");
        assertThat(DatenPfad.schraegstriche("C:\\data\\")).isEqualTo("C:/data");
        assertThat(DatenPfad.schraegstriche("/")).isEqualTo("/");
    }

    @Test
    void einSemikolonImPfadWirdKlarAbgelehnt() {
        assertThatThrownBy(() -> DatenPfad.jdbcUrl(tmp.resolve("a;b"))).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Semikolon");
    }

    @Test
    void dieKlassenFassungLiestDenSchalterAusDenSystemeigenschaften() {
        String vorher = System.getProperty(DatenPfad.SCHALTER);
        try {
            System.setProperty(DatenPfad.SCHALTER, tmp.resolve("schalter-ordner").toString());
            assertThat(DatenPfad.bestimme(DatenPfadTest.class).datenordner()).isEqualTo(tmp.resolve("schalter-ordner").toAbsolutePath().normalize());
        } finally {
            if (vorher == null) {
                System.clearProperty(DatenPfad.SCHALTER);
            } else {
                System.setProperty(DatenPfad.SCHALTER, vorher);
            }
        }
    }

    /**
     * Runde 11 (Prüfung 26.11.): Aus der gepackten App (Alloy.exe, Spring-Boot-JAR) meldet Java den Ort als „nested:“-Adresse. Daraus wurde
     * „/data“ (C:\data) statt des Ordners neben dem Programm: die App zeigte keine Profile. Der Ort ist die JAR-Datei selbst.
     */
    @Test
    void ausDerGepacktenJarIstDerOrtDieJarDatei(@TempDir Path ordner) throws Exception {
        Path jar = Files.createDirectories(ordner.resolve("app")).resolve("studienplaner.jar");
        Files.writeString(ordner.resolve("pom.xml"), "<project/>");
        String datei = jar.toUri().getRawPath(); // "/C:/…/app/studienplaner.jar"
        assertThat(DatenPfad.ausQuelle(java.net.URI.create("nested:" + datei + "/!BOOT-INF/classes/!/"))).isEqualTo(jar);
        assertThat(DatenPfad.ausQuelle(java.net.URI.create("jar:file:" + datei + "!/BOOT-INF/classes!/"))).isEqualTo(jar);
        assertThat(DatenPfad.ausQuelle(ordner.toUri())).isEqualTo(ordner);
        // daraus der Datenordner wie beim Start aus IntelliJ: neben der pom.xml
        assertThat(DatenPfad.bestimme(DatenPfad.ausQuelle(java.net.URI.create("nested:" + datei + "/!BOOT-INF/classes/!/")), null)
                .datenordner()).isEqualTo(ordner.resolve("data").toAbsolutePath().normalize());
    }
}
