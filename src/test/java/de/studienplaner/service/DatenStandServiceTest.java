package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Semesterlage;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

import static org.assertj.core.api.Assertions.assertThat;

/** Zähler auf der Speicher-Datenbank (@DataJpaTest), erfundene Profile. */
@DataJpaTest
@Import({StudiengangService.class, DatenStandService.class})
class DatenStandServiceTest {

    @Autowired
    private StudiengangService studiengangService;

    @Autowired
    private DatenStandService datenStandService;

    @Test
    void leereDatenbankZaehltNull() {
        assertThat(datenStandService.aktuell()).isEqualTo(new DatenStand(0, 0, 0, java.util.Set.of()));
    }

    @Test
    void zaehltProfileMitNummern() {
        Long a = studiengangService.profilAnlegen("Beispielkunde", Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER).getId();
        Long b = studiengangService.profilAnlegen("Beispielkunde Zwei", Abschluss.MASTER, 1, 120, 4, 0, 4, Semesterlage.SOMMER).getId();

        DatenStand stand = datenStandService.aktuell();

        assertThat(stand.profile()).isEqualTo(2);
        assertThat(stand.profilIds()).containsExactlyInAnyOrder(a, b);
        assertThat(stand.module()).isZero();
        assertThat(stand.versuche()).isZero();
    }
}
