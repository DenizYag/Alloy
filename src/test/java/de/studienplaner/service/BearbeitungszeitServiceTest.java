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
    @Autowired
    private de.studienplaner.repository.EinsatzAbweichungRepository abweichungen;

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

    private static final LocalDate DI = MO.plusWeeks(1);

    @Test
    void ausnahmeGiltNurFuerDiesenTagUndLaesstSichLoeschen() {
        EintragZeile zeile = service.eintragAnlegen(profilId, blatt(KalenderArt.UEBUNGSBLATT, 60));

        service.dauerAusnahmeSetzen(zeile.id(), DI, 180);

        assertThat(service.wirksameDauer(zeile.id(), DI)).isEqualTo(180);
        assertThat(service.wirksameDauer(zeile.id(), MO)).isEqualTo(60);
        assertThat(service.dauerAusnahme(zeile.id(), DI)).isEqualTo(180);
        assertThat(service.dauerAusnahme(zeile.id(), MO)).isNull();
        service.dauerAusnahmeSetzen(zeile.id(), DI, null);
        assertThat(service.wirksameDauer(zeile.id(), DI)).isEqualTo(60);
        assertThat(abweichungen.findByEintragId(zeile.id())).isEmpty(); // die leere Ausnahme ist weg
    }

    @Test
    void ausnahmeHatGrenzenUndGiltNurBeimUebungsblatt() {
        EintragZeile zeile = service.eintragAnlegen(profilId, blatt(KalenderArt.UEBUNGSBLATT, null));
        assertThatThrownBy(() -> service.dauerAusnahmeSetzen(zeile.id(), DI, 29))
                .isInstanceOf(IllegalArgumentException.class).hasMessage(Bearbeitungszeit.FEHLER);
        assertThatThrownBy(() -> service.dauerAusnahmeSetzen(zeile.id(), DI, 481))
                .isInstanceOf(IllegalArgumentException.class);
        service.dauerAusnahmeSetzen(zeile.id(), DI, 30);
        service.dauerAusnahmeSetzen(zeile.id(), DI, 480);
        // Ohne Wert der Serie zählt die Ausnahme allein.
        assertThat(service.wirksameDauer(zeile.id(), DI)).isEqualTo(480);
        assertThat(service.wirksameDauer(zeile.id(), MO)).isNull();

        EintragZeile test = service.eintragAnlegen(profilId, blatt(KalenderArt.ONLINE_TEST, null));
        assertThatThrownBy(() -> service.dauerAusnahmeSetzen(test.id(), DI, 60))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.dauerAusnahmeSetzen(zeile.id(), MO.plusDays(1), 60)) // Dienstag: kein Vorkommen
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void serieAendernLaesstAusnahmeStehenSerieLoeschenEntferntSie() {
        EintragZeile zeile = service.eintragAnlegen(profilId, blatt(KalenderArt.UEBUNGSBLATT, 60));
        service.dauerAusnahmeSetzen(zeile.id(), DI, 180);

        service.eintragAendern(zeile.id(), zeile.eingabe().mitDauer(90));

        assertThat(service.wirksameDauer(zeile.id(), DI)).isEqualTo(180);
        assertThat(service.wirksameDauer(zeile.id(), MO)).isEqualTo(90);

        service.eintragLoeschen(zeile.id());
        assertThat(abweichungen.findByEintragId(zeile.id())).isEmpty();
    }

    @Test
    void artWechselEntferntDieAusnahmeDauer() {
        EintragZeile zeile = service.eintragAnlegen(profilId, blatt(KalenderArt.UEBUNGSBLATT, 60));
        service.dauerAusnahmeSetzen(zeile.id(), DI, 180);

        service.eintragAendern(zeile.id(), blatt(KalenderArt.ONLINE_TEST, null));

        assertThat(abweichungen.findByEintragId(zeile.id())).isEmpty();
    }

    @Test
    void ausnahmeDauerUeberlebtDasVerschieben() {
        EintragZeile zeile = service.eintragAnlegen(profilId, blatt(KalenderArt.UEBUNGSBLATT, 60));
        service.dauerAusnahmeSetzen(zeile.id(), DI, 120);

        service.vorkommenVerschieben(zeile.id(), DI, DI.plusDays(1));
        assertThat(service.dauerAusnahme(zeile.id(), DI)).isEqualTo(120);
        service.vorkommenVerschieben(zeile.id(), DI, DI);
        assertThat(service.dauerAusnahme(zeile.id(), DI)).isEqualTo(120);
    }

    @Test
    void einmaligesBlattHatKeineAusnahme() {
        KalenderEingabe einmalig = new KalenderEingabe(KalenderArt.UEBUNGSBLATT, "Blatt", null, null, null, null,
                null, null, null, null, null, LocalTime.of(8, 0), null, null, MO, LocalTime.of(23, 59), MO, 60);
        EintragZeile zeile = service.eintragAnlegen(profilId, einmalig);

        assertThatThrownBy(() -> service.dauerAusnahmeSetzen(zeile.id(), MO, 90))
                .isInstanceOf(IllegalArgumentException.class);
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
