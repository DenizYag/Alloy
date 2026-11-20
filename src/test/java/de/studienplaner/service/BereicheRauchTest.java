package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.repository.EntwurfRepository;
import de.studienplaner.repository.JobRepository;
import de.studienplaner.repository.KalendereintragRepository;
import de.studienplaner.repository.LernplanRepository;
import de.studienplaner.repository.ModulRepository;
import de.studienplaner.repository.VersuchRepository;
import org.junit.jupiter.api.AfterEach;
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
import java.time.ZoneId;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Rauchtests Block E mit dem Beispielprofil (erfundene Daten) über dieselben Einstiege wie die Oberfläche: EinstellungService speichert,
 * das Fenster setzt das Register, Leiste, Kacheln, Tipps und der Wechselweg fragen es. Daten bleiben bei jedem Umschalten unverändert.
 */
@DataJpaTest
@Import({BeispielProfil.class, MaterialplanService.class, NachholenService.class, LernplanService.class, KalenderService.class, JobService.class,
        ModulService.class, FehlversuchService.class, StudiengangService.class, KlausurService.class, EinstellungService.class,
        ModulbereichService.class, EntwurfService.class, BereicheRauchTest.Uhr.class})
class BereicheRauchTest {
    // Block G/H: Diese Prüfungen gelten dem Register von Block E (drei Gruppen); die Gruppen von G und H prüfen AppBereicheTest und
    // ProduktivLebenUiTest. Gleiche Prüfungen, nur das Register ist festgelegt.
    static final java.util.List<AppBereich> REGISTER_E = java.util.List.of(AppBereiche.STUDIUM, AppBereiche.KALENDER_FEST,
            AppBereiche.LERNEN, AppBereiche.ARBEIT);
    private AutoCloseable registerE;

    @org.junit.jupiter.api.BeforeEach
    void registerVonBlockE() {
        registerE = AppBereiche.fuerTest(REGISTER_E);
    }

    @org.junit.jupiter.api.AfterEach
    void registerZurueckE() throws Exception {
        registerE.close();
    }


    @TestConfiguration
    static class Uhr {
        @Bean
        @Primary
        Clock feste() {
            return Clock.fixed(Instant.parse("2026-11-12T12:00:00Z"), ZoneId.of("UTC"));
        }
    }

    @Autowired
    BeispielProfil beispiel;
    @Autowired
    EinstellungService einstellungen;
    @Autowired
    StudiengangService studiengangService;
    @Autowired
    LernplanService lernplan;
    @Autowired
    EntwurfService entwuerfe;
    @Autowired
    ModulRepository module;
    @Autowired
    VersuchRepository versuche;
    @Autowired
    KalendereintragRepository kalender;
    @Autowired
    JobRepository jobs;
    @Autowired
    LernplanRepository plaene;
    @Autowired
    EntwurfRepository entwurfZeilen;

    @AfterEach
    void allesAn() {
        AppBereiche.ausSetzen(Set.of());
    }

    /** Was das Fenster beim Öffnen des Profils und nach jedem Schalter tut. */
    private void profilOeffnen(Long id) {
        AppBereiche.ausSetzen(einstellungen.bereicheAus(id));
    }

    private List<Long> datenstand() {
        return List.of(module.count(), versuche.count(), kalender.count(), jobs.count(), plaene.count(), entwurfZeilen.count());
    }

    private long arbeitBelegt(Long id) {
        return lernplan.platzkontext(id, LocalDate.of(2026, 10, 1), LocalDate.of(2027, 3, 31)).belegt().stream()
                .filter(LernplanAnalyse.Belegt::arbeit).count();
    }

    @Test
    void allesAnArbeitAusStudiumAusProfilwechselUndWiederAn() {
        Long id = beispiel.anlegen().profilId();
        entwuerfe.speichern(id, EntwurfService.Art.LERNPLAN, 1, "Erfundener Entwurf", "{}");
        Long anderes = studiengangService.profilAnlegen("Erfundenes Fach", Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER).getId();
        List<Long> vorher = datenstand();
        long arbeitVorher = arbeitBelegt(id);
        assertThat(arbeitVorher).as("das Beispielprofil hat Arbeitseinsätze im Zeitraum").isPositive();

        // (a) alles an wie heute
        profilOeffnen(id);
        assertThat(NavigationsModell.gruppen()).containsExactly(NavigationsGruppe.STUDIUM, NavigationsGruppe.PLANUNG, NavigationsGruppe.ARBEIT);
        assertThat(AppBereiche.kacheln()).hasSize(9);
        assertThat(TippText.ALLE.stream().filter(AppBereiche::tippSichtbar)).hasSize(TippText.ALLE.size());

        // (b) Arbeit aus: Leiste, Kacheln, Tipps und Wege ohne Arbeit; der Verteiler meidet die Einsätze weiter
        einstellungen.bereichSetzen(id, "ARBEIT", false);
        profilOeffnen(id);
        assertThat(NavigationsModell.gruppen()).containsExactly(NavigationsGruppe.STUDIUM, NavigationsGruppe.PLANUNG);
        assertThat(AppBereiche.kacheln()).extracting(AppBereich.Kachel::titel).doesNotContain("Arbeit");
        assertThat(TippText.ALLE.stream().filter(AppBereiche::tippSichtbar).flatMap(t -> t.teile().stream()))
                .noneMatch(teil -> teil.ziel() != null && teil.ziel().istArbeitReiter());
        assertThat(NavigationsModell.wechselt(Navigationsziel.MENUE, Navigationsziel.ARBEIT_STUNDENKONTO)).isFalse();
        assertThat(arbeitBelegt(id)).isEqualTo(arbeitVorher);

        // (c) Studium aus (Arbeit wieder an): Lernen wirksam aus, Schalter gesperrt mit Grund
        einstellungen.bereichSetzen(id, "ARBEIT", true);
        einstellungen.bereichSetzen(id, "STUDIUM", false);
        profilOeffnen(id);
        assertThat(AppBereiche.an(AppBereiche.LERNEN)).isFalse();
        assertThat(AppBereiche.sperrgrund(AppBereiche.LERNEN, einstellungen.bereicheAus(id))).isPresent();
        assertThat(NavigationsModell.gruppen()).containsExactly(NavigationsGruppe.PLANUNG, NavigationsGruppe.ARBEIT);
        assertThat(NavigationsGruppe.PLANUNG.eintraege()).containsExactly(Navigationsziel.KALENDER);
        assertThat(AppBereiche.kacheln()).extracting(AppBereich.Kachel::titel).containsExactly("Kalender", "Arbeit");

        // (e) Profilwechsel: das andere Profil hat alles an, zurück gilt wieder der eigene Stand
        profilOeffnen(anderes);
        assertThat(NavigationsModell.gruppen()).hasSize(3);
        profilOeffnen(id);
        assertThat(NavigationsModell.gruppen()).hasSize(2);

        // (f) wieder an: alle Daten und Entwürfe unverändert da
        einstellungen.bereichSetzen(id, "STUDIUM", true);
        profilOeffnen(id);
        assertThat(NavigationsModell.gruppen()).hasSize(3);
        assertThat(AppBereiche.an(AppBereiche.LERNEN)).isTrue();
        assertThat(datenstand()).isEqualTo(vorher);
        assertThat(entwuerfe.liste(id, EntwurfService.Art.LERNPLAN)).hasSize(1);
    }

    /** (h) keine toten Links: bei jedem erlaubten Zustand zeigt kein sichtbarer Tipp und kein Listeneintrag auf eine unsichtbare Seite. */
    @Test
    void keineTotenLinksInTippsUndListen() {
        for (Set<String> aus : List.of(Set.<String>of(), Set.of("ARBEIT"), Set.of("LERNEN"), Set.of("STUDIUM"), Set.of("LERNEN", "ARBEIT"),
                Set.of("STUDIUM", "LERNEN"))) {
            AppBereiche.ausSetzen(aus);
            for (TippText.Tipp tipp : TippText.ALLE) {
                if (AppBereiche.tippSichtbar(tipp)) {
                    assertThat(tipp.teile()).as(aus + " " + tipp.id()).allMatch(t -> t.ziel() == null || AppBereiche.sichtbar(t.ziel()));
                }
            }
            for (NavigationsGruppe g : NavigationsModell.gruppen()) {
                assertThat(g.eintraege()).as(aus + " " + g.titel()).isNotEmpty().allMatch(AppBereiche::sichtbar);
            }
            assertThat(AppBereiche.kacheln()).as(aus.toString()).allMatch(k -> AppBereiche.sichtbar(k.ziel()));
        }
    }
}
