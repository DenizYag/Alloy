package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.repository.EinstellungRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Bereiche pro Profil: Standard an, Speichern je Profil, Sperren, Zurücksetzen lässt sie stehen, Löschen des Profils räumt auf. */
@DataJpaTest
@Import({EinstellungService.class, StudiengangService.class})
class EinstellungBereicheTest {

    @Autowired
    private EinstellungService service;
    @Autowired
    private StudiengangService studiengangService;
    @Autowired
    private EinstellungRepository repository;

    private Long profilA;
    private Long profilB;

    @BeforeEach
    void vorbereiten() {
        profilA = studiengangService.profilAnlegen("Informatik", Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER).getId();
        profilB = studiengangService.profilAnlegen("Mathematik", Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER).getId();
    }

    @Test
    void ohneZeileSindAlleBereicheAn() {
        assertThat(service.bereicheAus(profilA)).isEmpty();
        assertThat(service.bereicheAus(null)).isEmpty();
        assertThat(repository.findByStudiengangId(profilA)).isEmpty();
    }

    @Test
    void ausUndWiederAnJeProfilGetrennt() {
        assertThat(service.bereichSetzen(profilA, "ARBEIT", false)).containsExactly("ARBEIT");
        assertThat(service.bereicheAus(profilA)).containsExactly("ARBEIT");
        assertThat(service.bereicheAus(profilB)).isEmpty();
        service.bereichSetzen(profilA, "ARBEIT", true);
        assertThat(service.bereicheAus(profilA)).isEmpty();
        // eine Zeile je Profil und Bereich
        assertThat(repository.findByStudiengangId(profilA)).hasSize(1);
    }

    @Test
    void gesperrteSchalterWerdenAbgelehnt() {
        // Runde 10 (Anforderung geändert): Lernen gibt es nicht mehr als Schalter (aufgegangen in Planung, das nichts braucht)
        service.bereichSetzen(profilA, "STUDIUM", false);
        assertThatThrownBy(() -> service.bereichSetzen(profilA, "LERNEN", true)).hasMessage("Diesen Bereich gibt es nicht.");
        assertThatThrownBy(() -> service.bereichSetzen(profilA, "KALENDER", false)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.bereichSetzen(profilA, "GIBT_ES_NICHT", false)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.bereichSetzen(null, "ARBEIT", false)).isInstanceOf(IllegalArgumentException.class);
        assertThat(service.bereicheAus(profilA)).containsExactly("STUDIUM");
    }

    @Test
    void derLetzteBereichBleibtAn() {
        // Runde 10 (Anforderung geändert): Planung ersetzt Lernen und Produktivität
        service.bereichSetzen(profilA, "PLANUNG", false);
        service.bereichSetzen(profilA, "LEBEN", false);
        service.bereichSetzen(profilA, "ARBEIT", false);
        service.bereichSetzen(profilA, "KARRIERE", false); // Runde 15: neue Bereiche
        service.bereichSetzen(profilA, "ZIELE", false);
        assertThatThrownBy(() -> service.bereichSetzen(profilA, "STUDIUM", false)).hasMessage(BereichText.LETZTER);
        assertThat(service.bereicheAus(profilA)).containsExactlyInAnyOrder("ARBEIT", "PLANUNG", "LEBEN", "KARRIERE", "ZIELE");
    }

    @Test
    void zuruecksetzenLaesstDieBereicheStehen() {
        service.bereichSetzen(profilA, "ARBEIT", false);
        service.setzen(profilA, Option.EINHEITSDAUER, 90);
        service.zuruecksetzen(profilA);
        assertThat(service.wert(profilA, Option.EINHEITSDAUER)).isEqualTo(Option.EINHEITSDAUER.getStandard());
        assertThat(service.bereicheAus(profilA)).containsExactly("ARBEIT");
    }
}
