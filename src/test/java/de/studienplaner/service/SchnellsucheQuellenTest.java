package de.studienplaner.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

import java.util.EnumSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** B4 (Runde 16): Karteikarten, Ziele, Bewerbungen, Wünsche und Verträge sind über Strg + K zu finden, solange ihr Bereich an ist. */
@DataJpaTest
@Import({BeispielProfil.class, EffizienzService.class, ProduktivService.class, LebenService.class, MaterialplanService.class, NachholenService.class,
        LernplanService.class, KalenderService.class, JobService.class, ModulService.class, FehlversuchService.class, StudiengangService.class,
        KlausurService.class, EinstellungService.class, ModulbereichService.class, KarteikartenService.class, ZieleService.class,
        KarriereService.class, WunschService.class, LernTimerService.class})
class SchnellsucheQuellenTest {

    private static final Set<Schnellsuche.Art> NEU = EnumSet.of(Schnellsuche.Art.KARTE, Schnellsuche.Art.ZIEL, Schnellsuche.Art.BEWERBUNG,
            Schnellsuche.Art.WUNSCH, Schnellsuche.Art.VERTRAG);

    @Autowired
    private BeispielProfil beispiel;
    @Autowired
    private EffizienzService dienst;

    private Long profil;

    @BeforeEach
    void vorbereiten() {
        AppBereiche.ausSetzen(Set.of());
        profil = beispiel.anlegenMitFinanzen().profilId();
    }

    @AfterEach
    void aufraeumen() {
        AppBereiche.ausSetzen(Set.of());
    }

    @Test
    void jedeNeueArtWirdGefundenUndFehltBeiAusgeschaltetemBereich() {
        var alle = dienst.suchEintraege(profil);
        for (Schnellsuche.Art art : NEU) {
            var eintrag = alle.stream().filter(e -> e.art() == art).findFirst();
            assertThat(eintrag).as(art.name()).isPresent();
            assertThat(Schnellsuche.suche(alle, eintrag.get().titel())).as(art.name()).anyMatch(e -> e.art() == art);
        }
        AppBereiche.ausSetzen(Set.of("LEBEN", "KARRIERE", "ZIELE", "PLANUNG"));
        assertThat(dienst.suchEintraege(profil)).noneMatch(e -> NEU.contains(e.art()));
    }
}
