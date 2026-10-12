package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Studiengang;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Testet den StudiengangService zusammen mit einer echten Datenbank im Arbeitsspeicher.
 * <p>
 * {@code @DataJpaTest} lädt nur Repositories, keine Services. Mit {@code @Import}
 * nehmen wir den StudiengangService zusätzlich dazu. Die Datei unter data/ bleibt unberührt.
 */
@DataJpaTest
@Import(StudiengangService.class)
class StudiengangServiceTest {

    @Autowired
    private StudiengangService service;

    @Test
    void gueltigesProfilWirdGespeichertUndGefunden() {
        Studiengang gespeichert = service.profilAnlegen(
                "Informatik", Abschluss.BACHELOR, 3, 180, 6, 60, 4);

        // Nach dem Speichern hat der Studiengang eine id aus der Datenbank.
        assertThat(gespeichert.getId()).isNotNull();

        List<Studiengang> profile = service.alleProfile();
        assertThat(profile).hasSize(1);
        Studiengang geladen = profile.get(0);
        assertThat(geladen.getName()).isEqualTo("Informatik");
        assertThat(geladen.getAbschluss()).isEqualTo(Abschluss.BACHELOR);
        assertThat(geladen.getErreichteCp()).isEqualTo(60);
        assertThat(geladen.getStandardFehlversuche()).isEqualTo(4);
    }

    @Test
    void erreichteCpGroesserAlsGesamtCpWirdAbgelehnt() {
        assertThatThrownBy(() -> service.profilAnlegen(
                "Informatik", Abschluss.BACHELOR, 3, 180, 6, 200, 4))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("nicht größer sein als die Gesamt-CP");

        // Nichts darf gespeichert worden sein.
        assertThat(service.alleProfile()).isEmpty();
    }

    @Test
    void leererNameWirdAbgelehnt() {
        // Nur Leerzeichen zählen auch als leer (isBlank).
        assertThatThrownBy(() -> service.profilAnlegen(
                "   ", Abschluss.MASTER, 1, 120, 4, 0, 3))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Namen");
    }
}
