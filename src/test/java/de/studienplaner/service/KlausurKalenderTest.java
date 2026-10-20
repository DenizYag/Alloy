package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.KalenderArt;
import de.studienplaner.model.KalenderTyp;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Versuchsergebnis;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Testet, dass Klausuren aus den Versuchen automatisch im Kalender erscheinen (4b-4), mit fester Uhr.
 */
@DataJpaTest
@Import({KalenderService.class, KlausurService.class, ModulService.class, FehlversuchService.class,
        StudiengangService.class, KlausurKalenderTest.FesteUhr.class})
class KlausurKalenderTest {

    private static final LocalDate TAG = LocalDate.of(2027, 3, 1);

    @TestConfiguration
    static class FesteUhr {
        @Bean
        @Primary
        Clock festeUhr() {
            return Clock.fixed(Instant.parse("2027-02-10T12:00:00Z"), ZoneId.of("UTC"));
        }
    }

    @Autowired
    private KalenderService kalender;

    @Autowired
    private KlausurService klausurService;

    @Autowired
    private ModulService modulService;

    @Autowired
    private StudiengangService studiengangService;

    @Autowired
    private TestEntityManager entityManager;

    private Long profilId;

    @BeforeEach
    void vorbereiten() {
        profilId = studiengangService.profilAnlegen("Informatik", Abschluss.BACHELOR, 1, 180, 6, 0, 4,
                Semesterlage.WINTER).getId();
    }

    private Long geplanterVersuch(Long profil, String name) {
        Long modulId = modulService.modulAnlegen(profil, name, 6, null, null, Semesterlage.BEIDE, false, null).id();
        modulService.einplanen(modulId, 1);
        entityManager.flush();
        return modulService.versuche(modulId).get(0).id();
    }

    private List<KalenderTermin> klausuren(LocalDate von, LocalDate bis) {
        return kalender.termineImZeitraum(profilId, von, bis).stream().filter(KalenderTermin::istKlausur).toList();
    }

    @Test
    void mitUhrzeitGenauEinmalAmTagMit120Minuten() {
        Long versuch = geplanterVersuch(profilId, "Mathe");
        klausurService.terminSetzen(versuch, TAG, LocalTime.of(9, 0), "Hörsaal 1");

        List<KalenderTermin> woche = klausuren(TAG.minusDays(3), TAG.plusDays(3));
        assertThat(woche).hasSize(1);
        KalenderTermin t = woche.get(0);
        assertThat(t.start()).isEqualTo(LocalDateTime.of(TAG, LocalTime.of(9, 0)));
        assertThat(t.ende()).isEqualTo(t.start().plusMinutes(KalenderService.KLAUSUR_DAUER_MINUTEN));
        assertThat(KalenderService.KLAUSUR_DAUER_MINUTEN).isEqualTo(120);
        assertThat(t.typ()).isEqualTo(KalenderTyp.FESTER_TERMIN);
        assertThat(t.art()).isEqualTo(KalenderArt.KLAUSUR);
        assertThat(t.modulName()).isEqualTo("Mathe");
        assertThat(t.ort()).isEqualTo("Hörsaal 1");
        assertThat(t.klausur().terminText()).isEqualTo("1. Termin");
        // Einzeltag-Abfrage liefert sie ebenfalls genau einmal.
        assertThat(klausuren(TAG, TAG)).hasSize(1);
    }

    @Test
    void mitMitternachtAlsEchterUhrzeitIstSieNichtGanztaegig() {
        Long versuch = geplanterVersuch(profilId, "Mathe");
        klausurService.terminSetzen(versuch, TAG, LocalTime.MIDNIGHT, null);
        KalenderTermin t = klausuren(TAG, TAG).get(0);
        assertThat(t.ganztaegig()).isFalse();
        assertThat(t.ende()).isEqualTo(t.start().plusMinutes(120));
    }

    @Test
    void ohneUhrzeitIstSieGanztaegig() {
        Long versuch = geplanterVersuch(profilId, "Mathe");
        klausurService.terminSetzen(versuch, TAG, null, null);
        KalenderTermin t = klausuren(TAG, TAG).get(0);
        assertThat(t.ganztaegig()).isTrue();
        assertThat(t.typ()).isEqualTo(KalenderTyp.EINMALIGE_FRIST);
        // Ein Einzel-Teil ohne Uhrzeit, kein Marker im Zeitraster.
        assertThat(AufgabenTeile.teile(t)).hasSize(1);
        assertThat(AufgabenTeile.teile(t).get(0).typ()).isEqualTo(AufgabenTeile.Typ.EINZEL);
        assertThat(TagesLayout.tagesLayout(TAG, List.of(t))).isEmpty();
    }

    @Test
    void ohneDatumErscheintKeineKlausur() {
        geplanterVersuch(profilId, "Mathe");
        assertThat(klausuren(LocalDate.of(2000, 1, 1), LocalDate.of(2100, 12, 31))).isEmpty();
    }

    @Test
    void klausurEinesAnderenProfilsErscheintNicht() {
        Long anderes = studiengangService.profilAnlegen("Physik", Abschluss.BACHELOR, 1, 180, 6, 0, 4,
                Semesterlage.WINTER).getId();
        Long versuch = geplanterVersuch(anderes, "Optik");
        klausurService.terminSetzen(versuch, TAG, LocalTime.of(9, 0), null);
        assertThat(klausuren(TAG, TAG)).isEmpty();
        assertThat(kalender.termineImZeitraum(anderes, TAG, TAG)).hasSize(1);
    }

    @Test
    void ergebnisAendertNurDieAnzeige() {
        Long versuch = geplanterVersuch(profilId, "Mathe");
        klausurService.terminSetzen(versuch, TAG, LocalTime.of(9, 0), null);
        KalenderTermin vorher = klausuren(TAG, TAG).get(0);
        assertThat(vorher.erledigt()).isFalse();
        assertThat(vorher.titel()).isEqualTo("Mathe");

        modulService.bestandenEintragen(versuch, 2.0, null);
        entityManager.flush();
        KalenderTermin nachher = klausuren(TAG, TAG).get(0);
        assertThat(nachher.start()).isEqualTo(vorher.start());
        assertThat(nachher.ende()).isEqualTo(vorher.ende());
        assertThat(nachher.erledigt()).isTrue();
        assertThat(nachher.klausur().ergebnis()).isEqualTo(Versuchsergebnis.BESTANDEN);
        assertThat(nachher.titel()).isEqualTo("✓ Mathe");
    }

    @Test
    void nichtBestandenZeigtKreuz() {
        Long versuch = geplanterVersuch(profilId, "Mathe");
        klausurService.terminSetzen(versuch, TAG, null, null);
        modulService.fehlversuchEintragen(versuch, null);
        entityManager.flush();
        KalenderTermin t = klausuren(TAG, TAG).get(0);
        assertThat(t.titel()).isEqualTo("✗ Mathe");
        assertThat(t.erledigt()).isTrue();
    }

    @Test
    void klausurAusserhalbDesZeitraumsErscheintNicht() {
        Long versuch = geplanterVersuch(profilId, "Mathe");
        klausurService.terminSetzen(versuch, TAG, LocalTime.of(9, 0), null);
        assertThat(klausuren(TAG.plusDays(1), TAG.plusDays(30))).isEmpty();
        assertThat(klausuren(TAG.minusDays(30), TAG.minusDays(1))).isEmpty();
    }

    @Test
    void zweiKlausurenAmSelbenTagErscheinenBeide() {
        Long a = geplanterVersuch(profilId, "Mathe");
        Long b = geplanterVersuch(profilId, "Physik");
        klausurService.terminSetzen(a, TAG, LocalTime.of(9, 0), null);
        klausurService.terminSetzen(b, TAG, null, null);
        List<KalenderTermin> tag = klausuren(TAG, TAG);
        assertThat(tag).hasSize(2);
        assertThat(tag).extracting(KalenderTermin::eintragId).doesNotHaveDuplicates();
    }

    @Test
    void datumAendernWirktSofortImKalender() {
        Long versuch = geplanterVersuch(profilId, "Mathe");
        klausurService.terminSetzen(versuch, TAG, LocalTime.of(9, 0), null);
        assertThat(klausuren(TAG, TAG)).hasSize(1);

        klausurService.terminSetzen(versuch, TAG.plusDays(5), LocalTime.of(9, 0), null);
        assertThat(klausuren(TAG, TAG)).isEmpty();
        assertThat(klausuren(TAG.plusDays(5), TAG.plusDays(5))).hasSize(1);

        klausurService.terminEntfernen(versuch);
        assertThat(klausuren(TAG, TAG.plusDays(10))).isEmpty();
    }

    @Test
    void zweiterTerminHatEigenenTextImTooltip() {
        Long modulId = modulService.modulAnlegen(profilId, "Mathe", 6, null, null, Semesterlage.BEIDE, false, null)
                .id();
        modulService.einplanen(modulId, 1, 2);
        entityManager.flush();
        Long versuch = modulService.versuche(modulId).get(0).id();
        klausurService.terminSetzen(versuch, TAG, LocalTime.of(9, 0), "A1");
        KalenderTermin t = klausuren(TAG, TAG).get(0);
        assertThat(t.klausur().terminText()).isEqualTo("2. Termin");
        assertThat(KalenderText.tooltip(t, null)).contains("Mathe", "2. Termin", "Versuch 1 von 4", "01.03.2027",
                "09:00–11:00", "A1");
    }

    @Test
    void klausurIstNichtWaehlbareArt() {
        assertThat(KalenderArt.KLAUSUR.isWaehlbar()).isFalse();
        assertThat(KalenderArt.VORLESUNG.isWaehlbar()).isTrue();
    }

    @Test
    void klausurTerminFuerInfofeldWirdFrischGelesen() {
        Long versuch = geplanterVersuch(profilId, "Mathe");
        klausurService.terminSetzen(versuch, TAG, null, null);
        assertThat(kalender.klausurTermin(profilId, versuch)).isPresent();
        klausurService.terminEntfernen(versuch);
        assertThat(kalender.klausurTermin(profilId, versuch)).isEmpty();
    }
}
