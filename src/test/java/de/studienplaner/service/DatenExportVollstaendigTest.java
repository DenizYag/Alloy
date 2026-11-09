package de.studienplaner.service;

import de.studienplaner.model.Modul;
import de.studienplaner.model.Studiengang;
import de.studienplaner.model.Versuch;
import de.studienplaner.repository.StudiengangRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * B1 C, Vorbedingung: Der SQL-Export mit dem echten Schema ist vollständig. Erfundene Profile, Module und Versuche werden gespeichert, mit
 * {@code SCRIPT TO} exportiert, in eine NEUE Datenbank gespielt und dort gezählt: Die Zahlen und Profilnummern müssen genau stimmen.
 */
@DataJpaTest
@Import(DatenStandService.class)
class DatenExportVollstaendigTest {

    @Autowired
    private StudiengangRepository studiengaenge;
    @Autowired
    private DatenStandService standService;
    @Autowired
    private JdbcTemplate jdbc;

    @TempDir
    Path temp;

    @Test
    void derExportLaesstSichVollstaendigInEineNeueDatenbankSpielen() {
        DatenStand davor = standService.aktuell(); // die gemeinsame Test-Datenbank kann schon Zeilen anderer Tests enthalten
        FehlversuchService fachlogik = new FehlversuchService();
        for (int p = 1; p <= 3; p++) {
            Studiengang profil = new Studiengang("Beispielprofil " + p, 180, 6);
            for (int m = 1; m <= 4 * p; m++) {
                Modul modul = fachlogik.erstelleModul(profil, "Beispielmodul " + p + "-" + m, 6, 1, null);
                for (int v = 1; v <= m % 3 + 1; v++) {
                    modul.addVersuch(new Versuch(v));
                }
            }
            studiengaenge.saveAndFlush(profil);
        }
        DatenStand vorher = standService.aktuell();
        assertThat(vorher.profile() - davor.profile()).isEqualTo(3);
        assertThat(vorher.module() - davor.module()).isEqualTo(24);
        assertThat(vorher.versuche()).isPositive();

        Path skript = temp.resolve("export.sql");
        jdbc.execute(DatenExport.skriptBefehl(skript));

        assertThat(DatenZaehler.ausExport(skript)).contains(vorher);
    }

    @Test
    void einAbgeschnittenerExportGiltNichtAlsVollstaendig() throws Exception {
        Studiengang profil = new Studiengang("Beispielprofil", 180, 6);
        new FehlversuchService().erstelleModul(profil, "Beispielmodul", 6, 1, null);
        studiengaenge.saveAndFlush(profil);
        Path skript = temp.resolve("export.sql");
        jdbc.execute(DatenExport.skriptBefehl(skript));
        String text = java.nio.file.Files.readString(skript);
        java.nio.file.Files.writeString(temp.resolve("halb.sql"), text.substring(0, text.length() / 2));

        assertThat(DatenZaehler.ausExport(temp.resolve("halb.sql"))).isNotEqualTo(java.util.Optional.of(standService.aktuell()));
    }
}
