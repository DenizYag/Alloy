package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.KalenderArt;
import de.studienplaner.model.Semesterlage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Erledigt-Haken pro Vorkommen im KalenderService (mit Test-Datenbank). Der 12.10.2026 ist ein Montag; jetzt ist
 * Donnerstag, der 15.10.2026, 12:00 Uhr (UTC).
 */
@DataJpaTest
@Import({KalenderService.class, ModulService.class, FehlversuchService.class, StudiengangService.class,
        KalenderServiceTest.Uhr.class})
class ErledigtServiceTest {

    private static final LocalDate MO = LocalDate.of(2026, 10, 12);

    @Autowired
    private KalenderServiceTest.VeraenderlicheUhr uhr;
    @Autowired
    private KalenderService service;
    @Autowired
    private StudiengangService studiengangService;

    private Long profilId;

    @BeforeEach
    void vorbereiten() {
        uhr.setzen("2026-10-15T12:00:00Z");
        profilId = studiengangService.profilAnlegen("Informatik", Abschluss.BACHELOR, 1, 180, 6, 0, 4,
                Semesterlage.WINTER).getId();
    }

    /** Wöchentliches Übungsblatt: verfügbar Montag 08:00, Frist Sonntag 23:59, ab 12.10. ohne Ende. */
    private KalenderEingabe blatt(String titel, LocalTime verfuegbarUhr) {
        return new KalenderEingabe(KalenderArt.UEBUNGSBLATT, titel, null, null, null, null, null, null, MO, null,
                DayOfWeek.MONDAY, verfuegbarUhr, DayOfWeek.SUNDAY, LocalTime.of(23, 59), null, null);
    }

    private KalenderEingabe hausarbeit(LocalDate faellig) {
        return new KalenderEingabe(KalenderArt.HAUSARBEIT, "Hausarbeit", null, null, null, null, null, null, null,
                null, null, null, null, null, faellig, LocalTime.of(23, 59));
    }

    private KalenderTermin vorkommen(Long eintragId, LocalDate montag) {
        return service.termineImZeitraum(profilId, montag, montag.plusDays(6)).stream()
                .filter(t -> t.eintragId().equals(eintragId) && t.start().toLocalDate().equals(montag))
                .findFirst().orElseThrow();
    }

    @Test
    void nurDasEineVorkommenDerSerieWirdAbgehakt() {
        Long id = service.eintragAnlegen(profilId, blatt("Blatt", LocalTime.of(8, 0))).id();
        LocalDateTime ersterBeginn = MO.atTime(8, 0);

        service.erledigtSetzen(id, ersterBeginn, true);

        assertThat(vorkommen(id, MO).abgehakt()).isTrue();
        assertThat(vorkommen(id, MO.plusWeeks(1)).abgehakt()).isFalse();
        assertThat(service.erledigteVorkommen(id)).containsExactly(ersterBeginn);
    }

    @Test
    void umschaltenIstIdempotent() {
        Long id = service.eintragAnlegen(profilId, hausarbeit(LocalDate.of(2026, 11, 2))).id();
        LocalDateTime beginn = LocalDate.of(2026, 11, 2).atTime(23, 59);

        service.erledigtSetzen(id, beginn, true);
        service.erledigtSetzen(id, beginn, true); // nochmal: bleibt erledigt, keine zweite Zeile
        assertThat(service.erledigteVorkommen(id)).hasSize(1);

        service.erledigtSetzen(id, beginn, false);
        service.erledigtSetzen(id, beginn, false); // nochmal: bleibt offen, kein Fehler
        assertThat(service.erledigteVorkommen(id)).isEmpty();
    }

    @Test
    void festeTermineUndUnbekannteVorkommenWerdenAbgelehnt() {
        Long fest = service.eintragAnlegen(profilId, new KalenderEingabe(KalenderArt.UEBUNG, "Übung", null, null, null,
                Set.of(DayOfWeek.TUESDAY), LocalTime.of(15, 0), LocalTime.of(17, 0), MO, null, null, null, null, null,
                null, null)).id();
        assertThatThrownBy(() -> service.erledigtSetzen(fest, MO.plusDays(1).atTime(15, 0), true))
                .hasMessage("Nur Aufgaben, Fristen und Lerneinheiten lassen sich abhaken.");

        Long frist = service.eintragAnlegen(profilId, hausarbeit(LocalDate.of(2026, 11, 2))).id();
        assertThatThrownBy(() -> service.erledigtSetzen(frist, LocalDate.of(2026, 11, 3).atTime(23, 59), true))
                .hasMessage("Dieses Vorkommen gibt es nicht.");
    }

    @Test
    void imKalenderServiceIstDasAbgehakteVorkommenMarkiertAndereNicht() {
        Long id = service.eintragAnlegen(profilId, hausarbeit(LocalDate.of(2026, 10, 15))).id();
        service.erledigtSetzen(id, LocalDate.of(2026, 10, 15).atTime(23, 59), true);

        List<KalenderTermin> heute = service.termineAmTag(profilId, LocalDate.of(2026, 10, 15));
        assertThat(heute).hasSize(1);
        assertThat(heute.get(0).abgehakt()).isTrue();
        // erledigt: keine Dringlichkeit
        assertThat(FristDringlichkeit.von(heute.get(0), service.jetzt())).isNull();
    }

    @Test
    void loeschenEinesEintragsLoeschtSeineMarkierungenMit() {
        Long id = service.eintragAnlegen(profilId, blatt("Blatt", LocalTime.of(8, 0))).id();
        service.erledigtSetzen(id, MO.atTime(8, 0), true);
        service.erledigtSetzen(id, MO.plusWeeks(1).atTime(8, 0), true);

        service.eintragLoeschen(id);

        assertThat(service.erledigteVorkommen(id)).isEmpty();
    }

    @Test
    void aendertSichDerBeginnWerdenDieMarkierungenVerworfen() {
        Long id = service.eintragAnlegen(profilId, blatt("Blatt", LocalTime.of(8, 0))).id();
        service.erledigtSetzen(id, MO.atTime(8, 0), true);

        // Verfügbar-ab-Uhrzeit ändert sich: Die Vorkommen beginnen jetzt um 10:00. Das alte Vorkommen (08:00) gibt es
        // nicht mehr; die Markierung wird nie auf das neue mitgenommen, es ist wieder offen.
        service.eintragAendern(id, blatt("Blatt", LocalTime.of(10, 0)));

        assertThat(service.erledigteVorkommen(id)).isEmpty();
        assertThat(vorkommen(id, MO).abgehakt()).isFalse();
    }

    @Test
    void aendertSichNurDerTitelBleibenDieMarkierungenErhalten() {
        Long id = service.eintragAnlegen(profilId, blatt("Blatt", LocalTime.of(8, 0))).id();
        service.erledigtSetzen(id, MO.atTime(8, 0), true);

        service.eintragAendern(id, blatt("Blatt neu benannt", LocalTime.of(8, 0)));

        assertThat(service.erledigteVorkommen(id)).containsExactly(MO.atTime(8, 0));
        assertThat(vorkommen(id, MO).abgehakt()).isTrue();
    }

    @Test
    void aendertSichNurDasEnddatumBleibenErledigteVorkommenErhalten() {
        Long id = service.eintragAnlegen(profilId, blatt("Blatt", LocalTime.of(8, 0))).id();
        service.erledigtSetzen(id, MO.atTime(8, 0), true);
        service.erledigtSetzen(id, MO.plusWeeks(3).atTime(8, 0), true);

        // Die Serie endet jetzt nach der zweiten Woche: das Vorkommen der vierten Woche gibt es nicht mehr.
        KalenderEingabe bisZweiteWoche = new KalenderEingabe(KalenderArt.UEBUNGSBLATT, "Blatt", null, null, null, null,
                null, null, MO, MO.plusWeeks(1).plusDays(6), DayOfWeek.MONDAY, LocalTime.of(8, 0), DayOfWeek.SUNDAY,
                LocalTime.of(23, 59), null, null);
        service.eintragAendern(id, bisZweiteWoche);

        assertThat(service.erledigteVorkommen(id)).containsExactly(MO.atTime(8, 0));
    }
}
