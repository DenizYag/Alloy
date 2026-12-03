package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.BewerbungStatus;
import de.studienplaner.model.Semesterlage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Bewerbungen speichern, Status wechseln, löschen, Frist für den nächsten Schritt und Bewerbungsziel (Beispieldaten, feste Uhr). */
@DataJpaTest
@Import({KarriereService.class, StatistikService.class, EinstellungService.class, StudiengangService.class, ModulService.class,
        FehlversuchService.class, KarriereServiceTest.Uhr.class})
class KarriereServiceTest {

    @TestConfiguration
    static class Uhr {
        @Bean
        @Primary
        Clock festeUhr() {
            return Clock.fixed(Instant.parse("2027-03-10T12:00:00Z"), ZoneId.of("UTC"));
        }
    }

    private static final LocalDate HEUTE = LocalDate.of(2027, 3, 10);

    @Autowired
    private KarriereService service;
    @Autowired
    private StudiengangService studiengangService;

    private Long profilId;

    @BeforeEach
    void vorbereiten() {
        profilId = studiengangService.profilAnlegen("Informatik", Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER).getId();
    }

    private static BewerbungZeile neu(String firma, BewerbungStatus status, LocalDate frist) {
        return new BewerbungZeile(null, firma, "Werkstudent", status, null, null, frist, null, null, null, null);
    }

    @Test
    void neuerStatusGiltAbHeuteUndBeworbenAmWirdGesetzt() {
        Long id = service.speichern(profilId, neu("Acme", BewerbungStatus.BEWORBEN, null));

        BewerbungZeile z = service.bewerbungen(profilId).get(0);
        assertThat(z.id()).isEqualTo(id);
        assertThat(z.statusSeit()).isEqualTo(HEUTE);
        assertThat(z.beworbenAm()).isEqualTo(HEUTE);
    }

    @Test
    void statusWechselUndLoeschen() {
        Long id = service.speichern(profilId, neu("Acme", BewerbungStatus.MERKLISTE, null));

        service.statusSetzen(id, BewerbungStatus.GESPRAECH);
        assertThat(service.bewerbungen(profilId).get(0).status()).isEqualTo(BewerbungStatus.GESPRAECH);
        assertThat(service.stand(profilId).tageSeitAntwort()).isZero();

        service.loeschen(id);
        assertThat(service.bewerbungen(profilId)).isEmpty();
    }

    @Test
    void pflichtUndGrenzenWerfenDenSatzFuerDieBlase() {
        assertThatThrownBy(() -> service.speichern(profilId, neu("  ", BewerbungStatus.MERKLISTE, null)))
                .hasMessage(KarriereText.FIRMA_FEHLT);
        assertThatThrownBy(() -> service.speichern(profilId, new BewerbungZeile(null, "Acme", null, BewerbungStatus.MERKLISTE, null, null,
                null, null, LocalTime.of(9, 0), null, null))).hasMessage(KarriereText.UHRZEIT_OHNE_DATUM);
    }

    @Test
    void dringendeFristFuerNaechstenSchritt() {
        service.speichern(profilId, neu("Fern", BewerbungStatus.MERKLISTE, HEUTE.plusDays(10)));
        assertThat(service.dringendeFrist(profilId)).isEmpty();

        service.speichern(profilId, neu("Bald", BewerbungStatus.MERKLISTE, HEUTE.plusDays(2)));
        assertThat(service.dringendeFrist(profilId)).map(BewerbungZeile::firma).contains("Bald");
    }

    @Test
    void bewerbungszielWirdGespeichertGezaehltUndEntfernt() {
        assertThat(service.fortschritt(profilId)).isEmpty();
        service.speichern(profilId, neu("Acme", BewerbungStatus.BEWORBEN, null));
        service.speichern(profilId, neu("Merk", BewerbungStatus.MERKLISTE, null));

        service.zielSetzen(profilId, new KarriereRegeln.Ziel(5, KarriereRegeln.Zeitraum.WOCHE));

        KarriereRegeln.Fortschritt f = service.fortschritt(profilId).orElseThrow();
        assertThat(f.ziel()).isEqualTo(new KarriereRegeln.Ziel(5, KarriereRegeln.Zeitraum.WOCHE));
        assertThat(f.gezaehlt()).isEqualTo(1);

        service.zielSetzen(profilId, null);
        assertThat(service.ziel(profilId)).isEmpty();
    }
}
