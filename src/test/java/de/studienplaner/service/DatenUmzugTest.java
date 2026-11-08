package de.studienplaner.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Der vorgemerkte Wechsel von Datenordner und Sicherungsordner beim Start ({@link DatenUmzug}) und die Prüfung des gewählten Ordners
 * ({@link DatenOrdnerPruefung}). Es wird nie verschoben oder gelöscht, eine Datenbank im Ziel wird nie überschrieben; scheitert etwas, gilt
 * weiter der bisherige Ordner. Nur Ordner unter {@code @TempDir}; die "Datenbank" ist eine Datei mit erfundenem Inhalt (für die Zahl der
 * Profile eine kleine H2-Datei im Temp-Ordner).
 */
class DatenUmzugTest {

    @TempDir
    Path temp;

    private Path datei() {
        return temp.resolve("Programm").resolve(DatenPfad.EINSTELLUNGSDATEI);
    }

    /** Ein bisheriger Ort mit "Datenbank" und Stand-Dateien. */
    private DatenPfad.Ort alterOrt() throws IOException {
        Path daten = temp.resolve("alt");
        Files.createDirectories(daten.resolve("sicherung"));
        Files.writeString(daten.resolve("studienplaner.mv.db"), "Inhalt der alten Datenbank".repeat(100));
        Files.writeString(daten.resolve("sicherung").resolve("stand.txt"), "stand eins");
        Files.writeString(daten.resolve("sicherung").resolve("letzter-stand.txt"), "stand zwei");
        Files.writeString(daten.resolve("sicherung").resolve("studienplaner-2026-01-01_10-00-00.mv.db"), "alte Sicherung");
        return new DatenPfad.Ort(daten);
    }

    private Path neuerOrdner(String name) throws IOException {
        return Files.createDirectories(temp.resolve(name));
    }

    private void wunsch(Path datenNeu, boolean kopieren) {
        DatenOrtDatei.setzen(datei(), Map.of(DatenOrtDatei.DATENORDNER_NEU, datenNeu.toString(), DatenOrtDatei.KOPIEREN, kopieren ? "ja" : "nein"));
    }

    // ---------- Datenordner ----------

    @Test
    void ohneWunschAendertSichNichts() throws IOException {
        DatenPfad.Ort alt = alterOrt();
        DatenUmzug.Ergebnis e = DatenUmzug.ausfuehren(datei(), alt, temp.resolve("standard"));
        assertThat(e.ort()).isEqualTo(alt);
        assertThat(e.hinweise()).isEmpty();
    }

    @Test
    void kopierenLegtEineKopieAnLaesstDasOriginalUndNimmtDieStandDateienMit() throws IOException {
        DatenPfad.Ort alt = alterOrt();
        Path neu = neuerOrdner("neu");
        wunsch(neu, true);

        DatenUmzug.Ergebnis e = DatenUmzug.ausfuehren(datei(), alt, temp.resolve("standard"));

        assertThat(e.ort().datenordner()).isEqualTo(neu.toAbsolutePath());
        assertThat(e.ort().sicherungStandard()).isTrue();
        assertThat(Files.readAllBytes(neu.resolve("studienplaner.mv.db"))).isEqualTo(Files.readAllBytes(alt.dbDatei()));
        assertThat(Files.exists(alt.dbDatei())).as("das Original bleibt").isTrue();
        assertThat(Files.exists(alt.sicherungsordner().resolve("studienplaner-2026-01-01_10-00-00.mv.db"))).as("alte Sicherungen bleiben").isTrue();
        assertThat(Files.readString(neu.resolve("sicherung").resolve("stand.txt"))).isEqualTo("stand eins");
        assertThat(Files.readString(neu.resolve("sicherung").resolve("letzter-stand.txt"))).isEqualTo("stand zwei");
        assertThat(Files.exists(neu.resolve("studienplaner.mv.db.tmp"))).isFalse();
        assertThat(e.hinweise()).hasSize(1);
        DatenOrtDatei.Einstellung datei = DatenOrtDatei.lesen(datei());
        assertThat(datei.datenordner()).contains(neu.toAbsolutePath());
        assertThat(datei.datenordnerNeu().vorhanden()).as("der Wunsch ist erledigt").isFalse();
        assertThat(datei.kopieren()).isFalse();
    }

    @Test
    void ohneKopieWechseltDerOrdnerAberDieDatenbankWirdNichtBewegt() throws IOException {
        DatenPfad.Ort alt = alterOrt();
        Path neu = neuerOrdner("neu");
        wunsch(neu, false);
        DatenUmzug.Ergebnis e = DatenUmzug.ausfuehren(datei(), alt, temp.resolve("standard"));
        assertThat(e.ort().datenordner()).isEqualTo(neu.toAbsolutePath());
        assertThat(Files.exists(neu.resolve("studienplaner.mv.db"))).as("leer starten").isFalse();
        assertThat(Files.exists(neu.resolve("sicherung").resolve("stand.txt"))).as("ohne Kopie keine fremde Stand-Datei").isFalse();
        assertThat(Files.exists(alt.dbDatei())).isTrue();
    }

    @Test
    void eineDatenbankImZielWirdNieUeberschriebenSondernVerwendet() throws IOException {
        DatenPfad.Ort alt = alterOrt();
        Path neu = neuerOrdner("neu");
        Files.writeString(neu.resolve("studienplaner.mv.db"), "andere Datenbank");
        wunsch(neu, true);
        DatenUmzug.Ergebnis e = DatenUmzug.ausfuehren(datei(), alt, temp.resolve("standard"));
        assertThat(e.ort().datenordner()).isEqualTo(neu.toAbsolutePath());
        assertThat(Files.readString(neu.resolve("studienplaner.mv.db"))).isEqualTo("andere Datenbank");
    }

    @Test
    void einFehlenderZielordnerLaesstDenBisherigenOrdnerUndBehaeltDenWunsch() throws IOException {
        DatenPfad.Ort alt = alterOrt();
        wunsch(temp.resolve("gibt-es-nicht"), true);
        DatenUmzug.Ergebnis e = DatenUmzug.ausfuehren(datei(), alt, temp.resolve("standard"));
        assertThat(e.ort()).isEqualTo(alt);
        assertThat(e.hinweise()).singleElement().asString().contains("ging nicht").contains(DatenOrtText.NICHT_DA);
        assertThat(DatenOrtDatei.lesen(datei()).datenordnerNeu().vorhanden()).as("nächster Versuch").isTrue();
        assertThat(Files.exists(alt.dbDatei())).isTrue();
    }

    @Test
    void einZielImAltenOrdnerWirdAbgelehnt() throws IOException {
        DatenPfad.Ort alt = alterOrt();
        Path innen = Files.createDirectories(alt.datenordner().resolve("unterordner"));
        wunsch(innen, true);
        DatenUmzug.Ergebnis e = DatenUmzug.ausfuehren(datei(), alt, temp.resolve("standard"));
        assertThat(e.ort()).isEqualTo(alt);
        assertThat(e.hinweise()).singleElement().asString().contains(DatenOrtText.IM_ALTEN_ORDNER);
    }

    @Test
    void einWunschDenGleichenOrdnerWirdStillErledigt() throws IOException {
        DatenPfad.Ort alt = alterOrt();
        wunsch(alt.datenordner(), true);
        DatenUmzug.Ergebnis e = DatenUmzug.ausfuehren(datei(), alt, temp.resolve("standard"));
        assertThat(e.ort()).isEqualTo(alt);
        assertThat(e.hinweise()).isEmpty();
        assertThat(DatenOrtDatei.lesen(datei()).datenordnerNeu().vorhanden()).isFalse();
    }

    @Test
    void zurueckZumStandardEntferntDenSchluesselUndKopiertAufWunsch() throws IOException {
        Path standard = temp.resolve("standard");
        Path benutzerdefiniert = neuerOrdner("benutzer");
        Files.writeString(benutzerdefiniert.resolve("studienplaner.mv.db"), "Daten".repeat(50));
        DatenOrtDatei.setzen(datei(), Map.of(DatenOrtDatei.DATENORDNER, benutzerdefiniert.toString(), DatenOrtDatei.DATENORDNER_NEU,
                DatenOrtDatei.STANDARD, DatenOrtDatei.KOPIEREN, "ja"));
        DatenUmzug.Ergebnis e = DatenUmzug.ausfuehren(datei(), new DatenPfad.Ort(benutzerdefiniert), standard);
        assertThat(e.ort().datenordner()).isEqualTo(standard.toAbsolutePath());
        assertThat(Files.exists(standard.resolve("studienplaner.mv.db"))).isTrue();
        assertThat(Files.exists(benutzerdefiniert.resolve("studienplaner.mv.db"))).as("nie gelöscht").isTrue();
        DatenOrtDatei.Einstellung datei = DatenOrtDatei.lesen(datei());
        assertThat(datei.datenordner()).as("zurück zum Standard: kein Eintrag mehr").isEmpty();
        assertThat(datei.datenordnerNeu().vorhanden()).isFalse();
    }

    // ---------- Sicherungsordner ----------

    @Test
    void derSicherungsordnerWechseltGetrenntVomDatenordnerUndNimmtDieStandDateienMit() throws IOException {
        DatenPfad.Ort alt = alterOrt();
        Path neueSicherung = neuerOrdner("Sicherungslaufwerk");
        DatenOrtDatei.setzen(datei(), DatenOrtDatei.SICHERUNGSORDNER_NEU, neueSicherung.toString());

        DatenUmzug.Ergebnis e = DatenUmzug.ausfuehren(datei(), alt, temp.resolve("standard"));

        assertThat(e.ort().datenordner()).isEqualTo(alt.datenordner());
        assertThat(e.ort().sicherungsordner()).isEqualTo(neueSicherung.toAbsolutePath());
        assertThat(Files.readString(neueSicherung.resolve("stand.txt"))).isEqualTo("stand eins");
        assertThat(Files.exists(alt.sicherungsordner().resolve("studienplaner-2026-01-01_10-00-00.mv.db"))).as("alte Sicherungen bleiben").isTrue();
        assertThat(DatenOrtDatei.lesen(datei()).sicherungsordner()).contains(neueSicherung.toAbsolutePath());
        assertThat(e.hinweise()).singleElement().asString().contains("Sicherungsordner");
    }

    @Test
    void zurueckZumStandardDerSicherungFolgtDemDatenordner() throws IOException {
        DatenPfad.Ort alt = new DatenPfad.Ort(alterOrt().datenordner(), neuerOrdner("Sonderordner"));
        DatenOrtDatei.setzen(datei(), Map.of(DatenOrtDatei.SICHERUNGSORDNER, alt.sicherungsordner().toString(),
                DatenOrtDatei.SICHERUNGSORDNER_NEU, DatenOrtDatei.STANDARD));
        DatenUmzug.Ergebnis e = DatenUmzug.ausfuehren(datei(), alt, temp.resolve("standard"));
        assertThat(e.ort().sicherungsordner()).isEqualTo(alt.datenordner().resolve("sicherung"));
        assertThat(DatenOrtDatei.lesen(datei()).sicherungsordner()).isEmpty();
    }

    // ---------- Sicherungen und Stand folgen dem Sicherungsordner ----------

    @Test
    void sicherungUndStandDateienLiegenImEigenenSicherungsordner() throws IOException {
        Path daten = neuerOrdner("daten");
        Files.writeString(daten.resolve("studienplaner.mv.db"), "x".repeat(5000));
        Path sicherung = neuerOrdner("andere-sicherung");
        DatenPfad.Ort ort = new DatenPfad.Ort(daten, sicherung);

        DatenSicherung.Ergebnis ergebnis = DatenSicherung.sichern(ort, java.time.LocalDateTime.of(2026, 11, 8, 12, 0));
        assertThat(ergebnis.status()).isEqualTo(DatenSicherung.Status.ERSTELLT);
        assertThat(ergebnis.datei().getParent()).isEqualTo(sicherung);
        assertThat(Files.exists(daten.resolve("sicherung"))).as("im Datenordner entsteht kein Sicherungsordner").isFalse();
        assertThat(DatenSicherung.letzte(ort)).isPresent();

        DatenStand stand = new DatenStand(2, 3, 4, java.util.Set.of(1L, 2L));
        assertThat(DatenStandDatei.schreiben(ort, stand)).isTrue();
        assertThat(Files.exists(sicherung.resolve(DatenStandDatei.NAME))).isTrue();
        assertThat(DatenStandDatei.lesen(ort)).contains(stand);
        assertThat(DatenStandDatei.lesen(daten)).as("mit dem Standard-Sicherungsordner gibt es nichts").isEmpty();
    }

    // ---------- Prüfung des gewählten Ordners ----------

    @Test
    void diePruefungNenntDenGrundKlarText() throws IOException {
        Path bisher = alterOrt().datenordner();
        assertThat(DatenOrdnerPruefung.pruefen(temp.resolve("nichts"), bisher).problem()).contains(DatenOrtText.NICHT_DA);
        Path datei = temp.resolve("eine-datei.txt");
        Files.writeString(datei, "x");
        assertThat(DatenOrdnerPruefung.pruefen(datei, bisher).problem()).contains(DatenOrtText.KEIN_ORDNER);
        assertThat(DatenOrdnerPruefung.pruefen(bisher, bisher).problem()).contains(DatenOrtText.GLEICHER_ORDNER);
        assertThat(DatenOrdnerPruefung.pruefen(bisher.getParent(), bisher).problem()).contains(DatenOrtText.IM_ALTEN_ORDNER);
        assertThat(DatenOrdnerPruefung.pruefen(neuerOrdner("a;b"), bisher).problem()).contains(DatenOrtText.SEMIKOLON);
        DatenOrdnerPruefung.Befund gut = DatenOrdnerPruefung.pruefen(neuerOrdner("gut"), bisher);
        assertThat(gut.brauchbar()).isTrue();
        assertThat(gut.datenbankVorhanden()).isFalse();
        assertThat(gut.profile()).isEmpty();
        assertThat(Files.list(temp.resolve("gut")).count()).as("die Probedatei ist wieder weg").isZero();
    }

    @Test
    void liegtDortSchonEineDatenbankKommtDieZahlDerProfileOhneSieZuAendern() throws IOException, SQLException {
        Path ordner = neuerOrdner("mit-datenbank");
        String url = DatenPfad.URL_VORSATZ + ordner.toString().replace('\\', '/') + "/studienplaner;DB_CLOSE_ON_EXIT=FALSE";
        try (Connection c = DriverManager.getConnection(url, "sa", ""); Statement s = c.createStatement()) {
            s.execute("CREATE TABLE STUDIENGANG (ID BIGINT PRIMARY KEY, NAME VARCHAR(50))");
            s.execute("INSERT INTO STUDIENGANG VALUES (1, 'Beispiel Alpha'), (2, 'Beispiel Beta')");
        }
        byte[] vorher = Files.readAllBytes(ordner.resolve("studienplaner.mv.db"));
        DatenOrdnerPruefung.Befund befund = DatenOrdnerPruefung.pruefen(ordner, alterOrt().datenordner());
        assertThat(befund.brauchbar()).isTrue();
        assertThat(befund.datenbankVorhanden()).isTrue();
        assertThat(befund.profile()).contains(2);
        assertThat(DatenOrtText.schonEineDatenbank(2)).contains("2 Profilen").contains("nichts überschrieben");
        assertThat(DatenOrtText.schonEineDatenbank(1)).contains("1 Profil");
        assertThat(Files.readAllBytes(ordner.resolve("studienplaner.mv.db"))).as("die Prüfung ändert nichts").isEqualTo(vorher);
    }

    @Test
    void eineUnlesbareDatenbankIstDaAberOhneProfilzahl() throws IOException {
        Path ordner = neuerOrdner("kaputt");
        Files.writeString(ordner.resolve("studienplaner.mv.db"), "keine H2-Datei");
        DatenOrdnerPruefung.Befund befund = DatenOrdnerPruefung.pruefen(ordner, alterOrt().datenordner());
        assertThat(befund.brauchbar()).isTrue();
        assertThat(befund.datenbankVorhanden()).isTrue();
        assertThat(befund.profile()).isEmpty();
        assertThat(DatenOrtText.schonEineDatenbank(null)).doesNotContain(" mit ");
    }
}
