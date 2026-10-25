package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Modulbereich;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Wertung;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Position der Bereiche mit Datenbank: Vergabe beim Anlegen, Verschieben im Service, Import in Konto-Reihenfolge, Reparatur beim Start. */
@DataJpaTest
@Import({ImportService.class, ModulService.class, FehlversuchService.class, StudiengangService.class, ModulbereichService.class,
        EinstellungService.class})
class BereichsPositionDatenbankTest {

    @Autowired
    private ModulbereichService modulbereichService;
    @Autowired
    private StudiengangService studiengangService;
    @Autowired
    private ImportService importService;

    private Long profil() {
        return studiengangService.profilAnlegen("Test", Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER, null).getId();
    }

    private Long anlegen(Long profil, String name) {
        return modulbereichService.modulbereichAnlegen(profil, name, 12, false, null, null, 0, Wertung.NORMAL, null).getId();
    }

    private List<String> namen(Long profil) {
        return modulbereichService.modulbereicheVon(profil).stream().map(Modulbereich::getName).toList();
    }

    @Test
    void neueBereicheStehenAmEndeNichtAlphabetisch() {
        Long p = profil();
        anlegen(p, "Zeta");
        anlegen(p, "Alpha");
        anlegen(p, "Mitte");

        assertThat(namen(p)).containsExactly("Zeta", "Alpha", "Mitte");
        assertThat(modulbereichService.modulbereicheVon(p)).extracting(Modulbereich::getPosition).containsExactly(1, 2, 3);
    }

    @Test
    void positionSetzenVerschiebtDieAnderenNachOhneDoppelteUndLuecken() {
        Long p = profil();
        Long a = anlegen(p, "A");
        anlegen(p, "B");
        Long c = anlegen(p, "C");
        Long d = anlegen(p, "D");

        modulbereichService.positionSetzen(d, 2);
        assertThat(namen(p)).containsExactly("A", "D", "B", "C");
        modulbereichService.positionSetzen(a, 4);
        assertThat(namen(p)).containsExactly("D", "B", "C", "A");
        modulbereichService.positionSetzen(c, 1);
        assertThat(namen(p)).containsExactly("C", "D", "B", "A");
        modulbereichService.positionSetzen(c, Integer.MAX_VALUE);
        assertThat(namen(p)).containsExactly("D", "B", "A", "C");
        assertThat(modulbereichService.modulbereicheVon(p)).extracting(Modulbereich::getPosition).containsExactly(1, 2, 3, 4);
    }

    @Test
    void einAnderesProfilBleibtUnberuehrt() {
        Long p = profil();
        Long q = profil();
        Long a = anlegen(p, "A");
        anlegen(p, "B");
        anlegen(q, "X");
        anlegen(q, "Y");

        modulbereichService.positionSetzen(a, 2);

        assertThat(namen(q)).containsExactly("X", "Y");
    }

    @Test
    void derImportSetztDiePositionInDerReihenfolgeDesPaketsUndNichtZugeordnetBleibtZuletzt() {
        ImportPaket paket = ImportVorschau.erstellen(ImportVorschauTest.konto(), ImportVorschauTest.handbuch()).paket(new ImportAuswahl());
        Long id = importService.importieren(paket, ImportServiceTest.eingabe(paket, "Import")).profilId();

        List<String> erwartet = paket.bereiche().stream().map(ImportPaket.Bereich::name).toList();
        assertThat(namen(id)).containsExactlyElementsOf(erwartet);
        // Reihenfolge des Kontos, "Freier Wahlbereich" vor dem Abschlussmodul, "Nicht zugeordnet" ganz hinten
        assertThat(namen(id).get(0)).isEqualTo("Wirtschaftsinformatik Pflichtmodule");
        assertThat(namen(id).get(namen(id).size() - 1)).isEqualTo("Nicht zugeordnet");
        assertThat(modulbereichService.modulbereicheVon(id)).extracting(Modulbereich::getPosition)
                .containsExactly(1, 2, 3, 4, 5);
    }

    @Test
    void beimErgaenzenKommenNeueBereicheVorNichtZugeordnetVorhandeneBehaltenIhrePosition() {
        Long id = profil();
        anlegen(id, "Eigener Bereich");
        Long nz = anlegen(id, "Nicht zugeordnet");
        ImportPaket paket = ImportVorschau.erstellen(ImportVorschauTest.konto(), ImportVorschauTest.handbuch()).paket(new ImportAuswahl());

        importService.importieren(paket, ImportZiel.bestehend(id, ImportZiel.Modus.ERGAENZEN));

        List<String> namen = namen(id);
        assertThat(namen.get(0)).isEqualTo("Eigener Bereich");
        assertThat(namen.get(namen.size() - 1)).isEqualTo("Nicht zugeordnet");
        assertThat(namen.subList(1, 5)).containsExactly("Wirtschaftsinformatik Pflichtmodule", "Wahlpflichtbereich", "Freier Wahlbereich",
                "Abschlussmodul");
        assertThat(modulbereichService.modulbereicheVon(id).stream().filter(b -> b.getId().equals(nz)).findFirst().orElseThrow()
                .getPosition()).isEqualTo(namen.size());
    }

    @Test
    void dieReparaturVergibtPositionenNurAnBereicheOhnePositionAlphabetischHinterDenVorhandenen() {
        JdbcTemplate jdbc = new JdbcTemplate(new DriverManagerDataSource("jdbc:h2:mem:positionen;DB_CLOSE_DELAY=-1", "sa", ""));
        jdbc.execute("CREATE TABLE modulbereich (id INT PRIMARY KEY, studiengang_id INT NOT NULL, name VARCHAR(100) NOT NULL, position INT)");
        jdbc.update("INSERT INTO modulbereich VALUES (1, 1, 'Zeta', NULL)");
        jdbc.update("INSERT INTO modulbereich VALUES (2, 1, 'Ärzte', NULL)");
        jdbc.update("INSERT INTO modulbereich VALUES (3, 1, 'Alpha', NULL)");
        jdbc.update("INSERT INTO modulbereich VALUES (4, 2, 'Fest', 7)");
        jdbc.update("INSERT INTO modulbereich VALUES (5, 2, 'Neu', NULL)");

        assertThat(new BereichsPositionReparatur(jdbc.getDataSource()).fuellen()).isEqualTo(4);

        assertThat(jdbc.queryForList("SELECT name FROM modulbereich WHERE studiengang_id = 1 ORDER BY position", String.class))
                .containsExactly("Alpha", "Ärzte", "Zeta");
        assertThat(jdbc.queryForObject("SELECT position FROM modulbereich WHERE id = 4", Integer.class)).isEqualTo(7);
        assertThat(jdbc.queryForObject("SELECT position FROM modulbereich WHERE id = 5", Integer.class)).isEqualTo(8);
        // einmalig: ein zweiter Lauf tut nichts
        assertThat(new BereichsPositionReparatur(jdbc.getDataSource()).fuellen()).isZero();
    }
}
