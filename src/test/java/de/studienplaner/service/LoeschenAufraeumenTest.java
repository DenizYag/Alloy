package de.studienplaner.service;

import de.studienplaner.model.ImportRegel;
import de.studienplaner.model.Karteikarte;
import de.studienplaner.model.Ziel;
import de.studienplaner.model.ZielArt;
import de.studienplaner.repository.ImportRegelRepository;
import de.studienplaner.repository.KarteikarteRepository;
import de.studienplaner.repository.MaterialplanRepository;
import de.studienplaner.repository.ZielRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Nach dem Löschen eines Moduls oder Profils hält keine Tabelle einen toten Verweis (Beispielprofil, Weg wie in der Oberfläche). */
@DataJpaTest
@Import({BeispielProfil.class, KarteikartenService.class, ZieleService.class, ProduktivService.class, LernTimerService.class, MaterialplanService.class,
        NachholenService.class, LernplanService.class, KalenderService.class, JobService.class, ModulService.class, FehlversuchService.class,
        StudiengangService.class, KlausurService.class, EinstellungService.class, ModulbereichService.class, ProduktivServiceTest.Uhr.class})
class LoeschenAufraeumenTest {

    @Autowired private BeispielProfil beispiel;
    @Autowired private ModulService modulService;
    @Autowired private StudiengangService studiengangService;
    @Autowired private MaterialplanRepository materialplaene;
    @Autowired private KarteikarteRepository karten;
    @Autowired private ZielRepository ziele;
    @Autowired private ImportRegelRepository regeln;
    @Autowired private TestEntityManager em;
    @Autowired private JdbcTemplate jdbc;

    /** Ein Modul mit Materialplan, dazu eine Karte, ein Modul-Ziel und eine Import-Regel auf dieses Modul. */
    private record Lage(Long profil, Long modul, Long karte, Long ziel) {}

    private Lage anlegen() {
        Long profil = beispiel.anlegen().profilId();
        Long modul = materialplaene.findByStudiengangId(profil).get(0).getModulId();
        Karteikarte k = new Karteikarte(profil);
        k.setModulId(modul);
        k.setVorderseite("Frage");
        k.setRueckseite("Antwort");
        Ziel z = new Ziel(profil);
        z.setTitel("Modul schaffen");
        z.setArt(ZielArt.MODUL);
        z.setModulId(modul);
        Long karte = karten.save(k).getId();
        Long ziel = ziele.save(z).getId();
        regeln.save(new ImportRegel(profil, "ics", "VORLESUNG", "schluessel", modul));
        em.flush();
        return new Lage(profil, modul, karte, ziel);
    }

    private List<String> tabellenMit(String spalte) {
        return jdbc.queryForList("SELECT TABLE_NAME FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA = 'PUBLIC' AND COLUMN_NAME = ?",
                String.class, spalte);
    }

    @Test
    void modulLoeschenRaeumtMaterialplanUndRegelAufUndLoestKarteUndZiel() {
        Lage l = anlegen();

        modulService.modulLoeschen(l.modul());
        em.flush();
        em.clear();

        assertThat(materialplaene.findByModulId(l.modul())).isEmpty();
        assertThat(karten.findById(l.karte()).orElseThrow().getModulId()).isNull();
        assertThat(ziele.findById(l.ziel()).orElseThrow().getModulId()).isNull();
        assertThat(regeln.findByStudiengangId(l.profil())).noneMatch(r -> l.modul().equals(r.getModulId()));
    }

    @Test
    void nachModulLoeschenHaeltKeineSpalteDieModulId() {
        Lage l = anlegen();

        modulService.modulLoeschen(l.modul());
        em.flush();
        em.clear();

        for (String tabelle : tabellenMit("MODUL_ID")) {
            Integer anzahl = jdbc.queryForObject("SELECT COUNT(*) FROM " + tabelle + " WHERE MODUL_ID = ?", Integer.class, l.modul());
            assertThat(anzahl).as(tabelle).isZero();
        }
    }

    @Test
    void nachProfilLoeschenHaeltKeineTabelleDasProfil() {
        Lage l = anlegen();

        studiengangService.profilLoeschen(l.profil());
        em.flush();
        em.clear();

        for (String tabelle : tabellenMit("STUDIENGANG_ID")) {
            Integer anzahl = jdbc.queryForObject("SELECT COUNT(*) FROM " + tabelle + " WHERE STUDIENGANG_ID = ?", Integer.class, l.profil());
            assertThat(anzahl).as(tabelle).isZero();
        }
    }
}
