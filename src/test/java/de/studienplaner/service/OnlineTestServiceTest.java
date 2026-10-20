package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.KalenderArt;
import de.studienplaner.model.KalenderTyp;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Die Art Online-Test verhält sich in jedem Punkt wie das Übungsblatt (Aufgabe mit Zeitfenster und Frist): anlegen,
 * Modul-Regeln, Ort, Erledigt-Haken, Dringlichkeit, Serien-Ausnahmen, Anstehend und Heute. Jetzt ist Donnerstag, der
 * 15.10.2026, 12:00 Uhr (UTC); der 19.10.2026 ist ein Montag.
 */
@DataJpaTest
@Import({KalenderService.class, ModulService.class, FehlversuchService.class, StudiengangService.class,
        KalenderServiceTest.Uhr.class})
class OnlineTestServiceTest {

    private static final LocalDate MO = LocalDate.of(2026, 10, 19);
    private static final List<KalenderArt> AUFGABEN = List.of(KalenderArt.UEBUNGSBLATT, KalenderArt.ONLINE_TEST);

    @Autowired
    private KalenderServiceTest.VeraenderlicheUhr uhr;
    @Autowired
    private KalenderService service;
    @Autowired
    private ModulService modulService;
    @Autowired
    private StudiengangService studiengangService;

    private Long profilId;

    @BeforeEach
    void vorbereiten() {
        uhr.setzen("2026-10-15T12:00:00Z");
        profilId = studiengangService.profilAnlegen("Informatik", Abschluss.BACHELOR, 1, 180, 6, 0, 4,
                Semesterlage.WINTER).getId();
    }

    /** Wöchentlich: verfügbar Montag 08:00, Frist Sonntag 23:59, vom 19.10. bis 9.11. */
    private KalenderEingabe woechentlich(KalenderArt art, Long modulId, String ort) {
        return new KalenderEingabe(art, "Test", modulId, null, ort, null, null, null, MO, LocalDate.of(2026, 11, 9),
                DayOfWeek.MONDAY, LocalTime.of(8, 0), DayOfWeek.SUNDAY, LocalTime.of(23, 59), null, null);
    }

    /** Einmalig: verfügbar ab 19.10. 08:00, Frist 25.10. 23:59. */
    private KalenderEingabe einmalig(KalenderArt art) {
        return new KalenderEingabe(art, "Test", null, null, null, null, null, null, null, null, null,
                LocalTime.of(8, 0), null, null, LocalDate.of(2026, 10, 25), LocalTime.of(23, 59), MO);
    }

    @Test
    void onlineTestWirdWieEinUebungsblattAngelegtWoechentlichUndEinmalig() {
        for (KalenderArt art : AUFGABEN) {
            EintragZeile woechentlich = service.eintragAnlegen(profilId, woechentlich(art, null, null));
            EintragZeile einmal = service.eintragAnlegen(profilId, einmalig(art));

            assertThat(woechentlich.artName()).isEqualTo(art.getAnzeigename());
            assertThat(woechentlich.typName()).isEqualTo(KalenderTyp.WOECHENTLICHE_AUFGABE.getAnzeigename());
            assertThat(woechentlich.fristText()).isEqualTo("So 23:59");
            assertThat(einmal.typName()).isEqualTo(KalenderTyp.EINMALIGE_FRIST.getAnzeigename());
            assertThat(einmal.fristText()).isEqualTo("25.10.2026");
        }
    }

    @Test
    void onlineTestUndUebungsblattHabenDieselbenTermine() {
        Long blatt = service.eintragAnlegen(profilId, woechentlich(KalenderArt.UEBUNGSBLATT, null, null)).id();
        Long test = service.eintragAnlegen(profilId, woechentlich(KalenderArt.ONLINE_TEST, null, null)).id();

        List<KalenderTermin> termine = service.termineImZeitraum(profilId, MO, MO.plusDays(30));
        List<LocalDateTime> startBlatt = termine.stream().filter(t -> t.eintragId().equals(blatt))
                .map(KalenderTermin::start).toList();
        List<LocalDateTime> startTest = termine.stream().filter(t -> t.eintragId().equals(test))
                .map(KalenderTermin::start).toList();
        assertThat(startTest).isNotEmpty().isEqualTo(startBlatt);
        assertThat(termine.stream().filter(t -> t.eintragId().equals(test))).allSatisfy(t -> {
            assertThat(t.art()).isEqualTo(KalenderArt.ONLINE_TEST);
            assertThat(t.hatErledigtHaken()).isTrue();
            assertThat(t.hatFrist()).isTrue();
        });
    }

    @Test
    void onlineTestKannEinemOffenenModulZugeordnetWerdenAberNichtEinemBestandenen() {
        Long offen = modulService.modulAnlegen(profilId, "SE1", 6, null, null, Semesterlage.BEIDE, false, null).id();
        Long bestanden = modulService.modulAnlegen(profilId, "Mathe", 6, null, null, Semesterlage.BEIDE, true, 2.0).id();

        EintragZeile zeile = service.eintragAnlegen(profilId, woechentlich(KalenderArt.ONLINE_TEST, offen, null));
        assertThat(zeile.modulName()).isEqualTo("SE1");
        assertThatThrownBy(() -> service.eintragAnlegen(profilId,
                woechentlich(KalenderArt.ONLINE_TEST, bestanden, null))).hasMessage("Dieses Modul ist bereits bestanden.");
    }

    @Test
    void onlineTestHatKeinenOrt() {
        assertThatThrownBy(() -> service.eintragAnlegen(profilId, woechentlich(KalenderArt.ONLINE_TEST, null, "Raum 1")))
                .hasMessage("Bei dieser Art gibt es keinen Ort.");
    }

    @Test
    void onlineTestDarfAndersAlsFolienEineFristHaben() {
        // Anders als Folien darf ein Online-Test eine Frist haben (und hat sie hier).
        EintragZeile zeile = service.eintragAnlegen(profilId, woechentlich(KalenderArt.ONLINE_TEST, null, null));
        assertThat(zeile.fristText()).isEqualTo("So 23:59");
    }

    private KalenderTermin einmaligerTermin(Long id) {
        return service.termineImZeitraum(profilId, MO, MO.plusDays(7)).stream()
                .filter(t -> t.eintragId().equals(id)).findFirst().orElseThrow();
    }

    @Test
    void erledigtGiltProVorkommenUndMachtDieDringlichkeitWeg() {
        Long id = service.eintragAnlegen(profilId, einmalig(KalenderArt.ONLINE_TEST)).id();
        KalenderTermin offen = einmaligerTermin(id);
        assertThat(offen.ende()).isEqualTo(LocalDate.of(2026, 10, 25).atTime(23, 59));
        // am Tag der Frist: Etikett FRIST HEUTE (wie beim Übungsblatt, kein eigenes Etikett)
        assertThat(FristDringlichkeit.von(offen, LocalDateTime.of(2026, 10, 25, 9, 0)).etikett())
                .isEqualTo("⚠ FRIST HEUTE");

        service.erledigtSetzen(id, offen.start(), true);

        KalenderTermin erledigt = einmaligerTermin(id);
        assertThat(erledigt.abgehakt()).isTrue();
        assertThat(FristDringlichkeit.von(erledigt, LocalDateTime.of(2026, 10, 25, 9, 0))).isNull();
    }

    @Test
    void ueberfaelligWennDieFristVorbeiUndNichtErledigtIst() {
        Long id = service.eintragAnlegen(profilId, einmalig(KalenderArt.ONLINE_TEST)).id();

        FristDringlichkeit.Frist spaeter = FristDringlichkeit.von(einmaligerTermin(id),
                LocalDateTime.of(2026, 10, 27, 10, 0));
        assertThat(spaeter.ueberfaellig()).isTrue();
        assertThat(spaeter.etikett()).isEqualTo("ÜBERFÄLLIG");
    }

    @Test
    void eineAusnahmeBetrifftNurEinenTagDerSerie() {
        Long id = service.eintragAnlegen(profilId, woechentlich(KalenderArt.ONLINE_TEST, null, null)).id();
        LocalDate zweiteWoche = MO.plusWeeks(1);

        service.abweichungSetzen(id, zweiteWoche, new VorkommenZusammenbau.Werte("Test 2", LocalTime.of(10, 0),
                LocalTime.of(20, 0), null, null));

        List<KalenderTermin> termine = service.termineImZeitraum(profilId, MO, MO.plusDays(20)).stream()
                .filter(t -> t.eintragId().equals(id)).toList();
        assertThat(termine).anySatisfy(t -> assertThat(t.titel()).isEqualTo("Test 2"));
        assertThat(termine.stream().filter(t -> t.titel().equals("Test"))).isNotEmpty();
        assertThat(service.istSerie(id)).isTrue();
    }

    @Test
    void onlineTestStehtInHeuteUndAnstehend() {
        service.eintragAnlegen(profilId, einmalig(KalenderArt.ONLINE_TEST));

        assertThat(service.tagesZeilen(profilId, LocalDate.of(2026, 10, 25)))
                .anySatisfy(z -> assertThat(z.art()).isEqualTo(KalenderArt.ONLINE_TEST));
        assertThat(service.anstehend(profilId, LocalDateTime.of(2026, 10, 15, 12, 0), 30, 20))
                .anySatisfy(z -> assertThat(z.art()).isEqualTo(KalenderArt.ONLINE_TEST));
    }

    @Test
    void eineBestehendeArtLaesstSichAufOnlineTestAendern() {
        Long id = service.eintragAnlegen(profilId, woechentlich(KalenderArt.UEBUNGSBLATT, null, null)).id();

        EintragZeile geaendert = service.eintragAendern(id, woechentlich(KalenderArt.ONLINE_TEST, null, null));

        assertThat(geaendert.art()).isEqualTo(KalenderArt.ONLINE_TEST);
    }
}
