package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.KalenderArt;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.repository.KalendereintragRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Geplante Bearbeitungszeit am Übungsblatt: speichern, lesen, prüfen, Serie, Altbestand. */
@DataJpaTest
@Import({KalenderService.class, ModulService.class, FehlversuchService.class, StudiengangService.class})
class BearbeitungszeitServiceTest {

    private static final LocalDate MO = LocalDate.of(2026, 10, 19);

    @Autowired
    private KalenderService service;
    @Autowired
    private StudiengangService studiengangService;
    @Autowired
    private KalendereintragRepository repository;

    private Long profilId;

    @BeforeEach
    void vorbereiten() {
        profilId = studiengangService.profilAnlegen("Informatik", Abschluss.BACHELOR, 1, 180, 6, 0, 4,
                Semesterlage.WINTER).getId();
    }

    private static KalenderEingabe blatt(KalenderArt art, Integer dauer) {
        return new KalenderEingabe(art, "Blatt", null, null, null, null, null, null, MO, null, DayOfWeek.MONDAY,
                LocalTime.of(8, 0), DayOfWeek.SUNDAY, LocalTime.of(23, 59), null, null, null, dauer);
    }

    @Test
    void dauerWirdGespeichertUndGelesen() {
        EintragZeile zeile = service.eintragAnlegen(profilId, blatt(KalenderArt.UEBUNGSBLATT, 90));

        assertThat(zeile.eingabe().dauerMinuten()).isEqualTo(90);
        assertThat(repository.findById(zeile.id()).orElseThrow().getDauerMinuten()).isEqualTo(90);
    }

    @Test
    void ohneDauerBleibtSieLeerUndWirdNichtErgaenzt() {
        EintragZeile zeile = service.eintragAnlegen(profilId, blatt(KalenderArt.UEBUNGSBLATT, null));

        assertThat(zeile.eingabe().dauerMinuten()).isNull();
        assertThat(repository.findById(zeile.id()).orElseThrow().getDauerMinuten()).isNull();
        // Altbestand (ohne Dauer) bleibt beim Ändern anderer Felder leer.
        EintragZeile geaendert = service.eintragAendern(zeile.id(), zeile.eingabe());
        assertThat(geaendert.eingabe().dauerMinuten()).isNull();
    }

    @Test
    void dauerLaesstSichAendernUndLeeren() {
        EintragZeile zeile = service.eintragAnlegen(profilId, blatt(KalenderArt.UEBUNGSBLATT, 60));

        assertThat(service.eintragAendern(zeile.id(), zeile.eingabe().mitDauer(120)).eingabe().dauerMinuten())
                .isEqualTo(120);
        assertThat(service.eintragAendern(zeile.id(), zeile.eingabe().mitDauer(null)).eingabe().dauerMinuten())
                .isNull();
    }

    @Test
    void nurDreissigBisVierhundertachtzigMinutenSindGueltig() {
        assertThatThrownBy(() -> service.eintragAnlegen(profilId, blatt(KalenderArt.UEBUNGSBLATT, 29)))
                .isInstanceOf(IllegalArgumentException.class).hasMessage(Bearbeitungszeit.FEHLER);
        assertThatThrownBy(() -> service.eintragAnlegen(profilId, blatt(KalenderArt.UEBUNGSBLATT, 481)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(service.eintragAnlegen(profilId, blatt(KalenderArt.UEBUNGSBLATT, 30)).eingabe().dauerMinuten())
                .isEqualTo(30);
        assertThat(service.eintragAnlegen(profilId, blatt(KalenderArt.UEBUNGSBLATT, 480)).eingabe().dauerMinuten())
                .isEqualTo(480);
    }

    @Test
    void andereArtenLehnenEineDauerAb() {
        assertThatThrownBy(() -> service.eintragAnlegen(profilId, blatt(KalenderArt.ONLINE_TEST, 60)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void artWechselLoeschtDieDauer() {
        EintragZeile zeile = service.eintragAnlegen(profilId, blatt(KalenderArt.UEBUNGSBLATT, 90));

        EintragZeile test = service.eintragAendern(zeile.id(), blatt(KalenderArt.ONLINE_TEST, null));

        assertThat(test.eingabe().dauerMinuten()).isNull();
        assertThat(repository.findById(zeile.id()).orElseThrow().getDauerMinuten()).isNull();
    }

    @Test
    void ausnahmeEinesTagesLaesstDieDauerDerSerieUnberuehrt() {
        EintragZeile zeile = service.eintragAnlegen(profilId, blatt(KalenderArt.UEBUNGSBLATT, 150));

        service.abweichungSetzen(zeile.id(), MO, new VorkommenZusammenbau.Werte("Anderer Titel", LocalTime.of(9, 0),
                LocalTime.of(20, 0), null, null));

        assertThat(repository.findById(zeile.id()).orElseThrow().getDauerMinuten()).isEqualTo(150);
    }

    @Test
    void festerTerminHatKeineDauer() {
        KalenderEingabe fester = new KalenderEingabe(KalenderArt.UEBUNG, "Übung", null, null, null,
                java.util.Set.of(DayOfWeek.MONDAY), LocalTime.of(10, 0), LocalTime.of(12, 0), MO, null, null, null,
                null, null, null, null);

        assertThat(service.eintragAnlegen(profilId, fester).eingabe().dauerMinuten()).isNull();
        assertThatThrownBy(() -> service.eintragAnlegen(profilId, fester.mitDauer(60)))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
