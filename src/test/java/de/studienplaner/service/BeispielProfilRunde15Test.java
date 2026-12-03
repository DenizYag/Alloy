package de.studienplaner.service;

import de.studienplaner.model.BewerbungStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Runde 15: Das Beispielprofil zeigt Karriere, Ziele und Gewohnheiten, Karteikarten, Lernzeit, Notizen und ein Sparziel (heute 13.11.2026). */
@DataJpaTest
@Import({BeispielProfil.class, LebenService.class, KarriereService.class, StatistikService.class, ZieleService.class, KarteikartenService.class,
        ProduktivService.class, LernTimerService.class, MaterialplanService.class, NachholenService.class, LernplanService.class, KalenderService.class,
        JobService.class, ModulService.class, FehlversuchService.class, StudiengangService.class, KlausurService.class, EinstellungService.class,
        ModulbereichService.class, JahresrueckblickService.class, MotivationService.class, ProduktivServiceTest.Uhr.class})
class BeispielProfilRunde15Test {

    private static final LocalDate HEUTE = LocalDate.of(2026, 11, 13);

    @Autowired
    private BeispielProfil beispiel;
    @Autowired
    private KarriereService karriere;
    @Autowired
    private ZieleService ziele;
    @Autowired
    private KarteikartenService karten;
    @Autowired
    private ProduktivService produktiv;
    @Autowired
    private LebenService leben;
    @Autowired
    private LernTimerService timer;
    @Autowired
    private ModulService module;
    @Autowired
    private JahresrueckblickService jahr;

    @Test
    void dieNeuenDatenSindNachDemAnlegenDa() {
        Long pid = beispiel.anlegenMitFinanzen().profilId();

        List<BewerbungZeile> b = karriere.bewerbungen(pid);
        assertThat(b).extracting(BewerbungZeile::status).containsExactlyInAnyOrder(BewerbungStatus.MERKLISTE, BewerbungStatus.MERKLISTE,
                BewerbungStatus.BEWORBEN, BewerbungStatus.GESPRAECH, BewerbungStatus.ZUSAGE, BewerbungStatus.ABSAGE);
        assertThat(karriere.dringendeFrist(pid)).get().extracting(BewerbungZeile::frist).isEqualTo(HEUTE.plusDays(2));
        assertThat(b.stream().filter(x -> x.status() == BewerbungStatus.GESPRAECH).findFirst().orElseThrow().gespraechDatum()).isAfter(HEUTE);

        assertThat(ziele.gewohnheiten(pid)).hasSize(3);
        assertThat(ziele.gewohnheiten(pid).stream().mapToInt(ZieleService.GewohnheitZeile::serie).max().orElse(0)).isGreaterThanOrEqualTo(5);
        assertThat(ziele.tageMitHaken(pid)).isGreaterThan(20);
        assertThat(ziele.reflexionen(pid)).hasSizeGreaterThanOrEqualTo(10);
        List<ZieleService.ZielZeile> z = ziele.ziele(pid, module.alleModule(pid));
        assertThat(z).hasSize(6);
        assertThat(z.stream().filter(x -> x.modulId() != null).count()).isEqualTo(1);
        assertThat(z).extracting(ZieleService.ZielZeile::art).contains(de.studienplaner.model.ZielArt.values());
        assertThat(ziele.gewohnheiten(pid).stream().filter(g -> g.proWoche() != null).count()).isEqualTo(1);
        assertThat(ziele.gewohnheiten(pid).stream().filter(g -> g.proWoche() == null && g.tage().size() == 7).count()).isEqualTo(1);
        assertThat(karriere.fortschritt(pid)).get().extracting(KarriereRegeln.Fortschritt::gezaehlt).isEqualTo(2);
        assertThat(timer.lernzeiten(pid, HEUTE.minusDays(120), HEUTE)).hasSizeGreaterThanOrEqualTo(40);
        assertThat(jahr.dieses(pid).lp()).isGreaterThan(0);
        assertThat(jahr.dieses(pid).schnitt()).isNotNull();
        assertThat(jahr.dieses(pid).lernMinuten()).isGreaterThan(0);
        assertThat(jahr.dieses(pid).arbeitMinuten()).isGreaterThan(0);

        assertThat(karten.karten(pid, null)).hasSize(10);
        assertThat(karten.karten(pid, null).stream().map(KarteikartenService.KarteZeile::fach).distinct().count()).isGreaterThan(2);
        assertThat(karten.anzahlFaellig(pid)).isBetween(1, 9);
        assertThat(timer.lernzeiten(pid, HEUTE.minusDays(30), HEUTE)).isNotEmpty();

        assertThat(produktiv.notizen(pid, null)).hasSize(3);
        assertThat(produktiv.notizen(pid, null).stream().filter(n -> n.modulId() != null).count()).isEqualTo(2);

        var plan = leben.plaene(pid, LebenService.SPARPLAN).stream().filter(p -> BeispielProfilText.SPARZIEL.equals(p.name())).findFirst().orElseThrow();
        assertThat(leben.sparziel(pid, plan.id())).isPresent();
        assertThat(leben.vertraege(pid)).isNotEmpty();
    }
}
