package de.studienplaner.service;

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
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Block G über dieselben Dienst-Methoden wie die Oberfläche, mit dem Beispielprofil (erfundene Daten), Heute Fr 13.11.2026 10:00:
 * To-dos (fällig in der Heute-Box), Notizen mit Suche, Lern-Timer mit offener Sache und „Fertig“, „Lernzeit“ mit Modul, Absturz-Wiederherstellung,
 * Profil löschen nimmt To-dos und Notizen mit.
 */
@DataJpaTest
@Import({BeispielProfil.class, ProduktivService.class, LernTimerService.class, MaterialplanService.class, NachholenService.class, LernplanService.class,
        KalenderService.class, JobService.class, ModulService.class, FehlversuchService.class, StudiengangService.class, KlausurService.class,
        EinstellungService.class, ModulbereichService.class, ProduktivServiceTest.Uhr.class})
class ProduktivServiceTest {

    @TestConfiguration
    static class Uhr {
        @Bean
        @Primary
        Clock feste() {
            return Clock.fixed(Instant.parse("2026-11-13T10:00:00Z"), ZoneId.of("UTC"));
        }
    }

    private static final LocalDate HEUTE = LocalDate.of(2026, 11, 13);

    @Autowired
    private BeispielProfil beispiel;
    @Autowired
    private ProduktivService dienst;
    @Autowired
    private LernTimerService timer;
    @Autowired
    private KalenderService kalender;
    @Autowired
    private ModulService module;
    @Autowired
    private StudiengangService profile;

    private Long profil;

    @BeforeEach
    void vorbereiten() {
        profil = beispiel.anlegen().profilId();
    }

    @Test
    void modulFilterZeigtOffeneJeModulUndDasZuletztBearbeiteteZuerst() {
        Long a = dienst.todoSpeichern(profil, null, "Beispiel A eins", null, 7L);
        dienst.todoSpeichern(profil, null, "Beispiel B", null, 8L);
        dienst.todoSpeichern(profil, null, "Beispiel A zwei", null, 7L);
        dienst.todoErledigt(a, true);
        assertThat(dienst.moduleNachLetzterAenderung(profil)).startsWith(7L, 8L);
        assertThat(ProduktivService.offeneJeModul(dienst.todos(profil))).containsEntry(7L, 1).containsEntry(8L, 1);
    }

    @Test
    void faelligeUndUeberfaelligeToDosStehenInDerHeuteBox() {
        Long heute = dienst.todoSpeichern(profil, null, "Blatt abgeben", HEUTE, null);
        Long alt = dienst.todoSpeichern(profil, null, "Buch zurückgeben", HEUTE.minusDays(2), null);
        dienst.todoSpeichern(profil, null, "Später", HEUTE.plusDays(3), null);
        dienst.todoSpeichern(profil, null, "Ohne Datum", null, null);
        assertThat(dienst.faellige(profil)).extracting(ProduktivService.ToDoZeile::id).containsExactly(alt, heute);
        dienst.todoErledigt(alt, true);
        assertThat(dienst.faellige(profil)).extracting(ProduktivService.ToDoZeile::id).containsExactly(heute);
        assertThat(dienst.todos(profil).get(dienst.todos(profil).size() - 1).erledigt()).as("Erledigte stehen unten").isTrue();
        assertThatThrownBy(() -> dienst.todoSpeichern(profil, null, "  ", null, null)).hasMessage(ProduktivText.TODO_TEXT_FEHLT);
    }

    @Test
    void todoFilterUndUeberblick() {
        java.time.LocalDate t = java.time.LocalDate.of(2026, 11, 13);
        java.util.List<ProduktivService.ToDoZeile> l = java.util.List.of(
                new ProduktivService.ToDoZeile(1L, "Beispiel eins", false, t.minusDays(1), 7L, true, false),
                new ProduktivService.ToDoZeile(2L, "Beispiel zwei", false, t, null, false, true),
                new ProduktivService.ToDoZeile(3L, "Beispiel drei", true, null, 7L, false, false));
        assertThat(ProduktivService.ToDoZahlen.aus(l)).isEqualTo(new ProduktivService.ToDoZahlen(2, 1, 1, 1));
        assertThat(ProduktivService.gefiltert(l, 0, null)).hasSize(3);
        assertThat(ProduktivService.gefiltert(l, 1, null)).extracting(ProduktivService.ToDoZeile::id).containsExactly(1L, 2L);
        assertThat(ProduktivService.gefiltert(l, 2, 7L)).extracting(ProduktivService.ToDoZeile::id).containsExactly(3L);
    }

    @Test
    void notizenSuchenInTitelUndText() {
        dienst.notizSpeichern(profil, null, "Klausur Tipps", "Formelsammlung mitnehmen", null);
        dienst.notizSpeichern(profil, null, "Einkauf", "Brot", null);
        assertThat(dienst.notizen(profil, "formel")).extracting(ProduktivService.NotizZeile::titel).containsExactly("Klausur Tipps");
        assertThat(dienst.notizen(profil, "klausur mitnehmen")).hasSize(1);
        assertThat(dienst.notizen(profil, "")).hasSize(2);
        assertThat(ProduktivService.passt("A", null, "b")).isFalse();
    }

    @Test
    void timerMitOffenerSacheUndFertigHaktBeidesAb() {
        List<LernTimerService.OffeneSache> offen = timer.offeneSachen(profil);
        assertThat(offen).as("das Beispielprofil hat heute oder überfällig etwas offen").isNotEmpty();
        LernTimerService.OffeneSache sache = offen.stream().filter(s -> s.modulId() != null).findFirst().orElseThrow();
        LernTimer t = timer.starten(profil, null, sache);
        assertThat(timer.timer()).contains(t);
        int vorher = kalender.alleEintraege(profil).size();
        timer.speichern(t, LocalDateTime.of(HEUTE, java.time.LocalTime.of(11, 0)), 45, true, "Bis Seite 12");
        assertThat(kalender.alleEintraege(profil)).hasSize(vorher + 1);
        assertThat(timer.offeneSachen(profil)).noneMatch(s -> s.eintragId().equals(sache.eintragId()) && s.beginn().equals(sache.beginn()));
        assertThat(kalender.lernStand(sache.eintragId())).contains("Bis Seite 12");
        assertThat(timer.timer()).isEmpty();
    }

    /** Runde 15: jede offene Sache trägt ihr Modul (wie ihr Name zeigt) und startet ohne Modulwahl. */
    @Test
    void jedeOffeneSacheTraegtIhrModulUndStartet() {
        List<LernTimerService.OffeneSache> offen = timer.offeneSachen(profil);
        assertThat(offen).isNotEmpty();
        for (LernTimerService.OffeneSache sache : offen) {
            assertThat(sache.modulId()).as("Modul von " + sache.titel() + " (" + sache.modulName() + ")").isEqualTo(
                    sache.modulName() == null || sache.modulName().isBlank() ? null : module.alleModule(profil).stream()
                            .filter(m -> m.name().equals(sache.modulName())).map(ModulZeile::id).findFirst().orElse(-1L));
            timer.starten(profil, null, sache);
            timer.verwerfen();
        }
    }

    /**
     * Runde 15 (bewusst geändert: früher „Wähle ein Modul.“): freie Lernzeit und eine Aufgabe ohne Modul starten; gespeichert wird die Zeit als
     * „Lernzeit“ im Kalender und zählt im Tagesziel mit.
     */
    @Test
    void ohneModulStartetDerTimerUndDieZeitZaehltImTagesziel() {
        int vorherMinuten = timer.heuteGelerntMinuten(profil);
        int vorher = kalender.alleEintraege(profil).size();
        LernTimer frei = timer.starten(profil, null, null);
        timer.speichern(frei, LocalDateTime.of(HEUTE, java.time.LocalTime.of(9, 30)), 25, false, null);
        assertThat(kalender.alleEintraege(profil)).hasSize(vorher + 1);
        assertThat(timer.heuteGelerntMinuten(profil)).isEqualTo(vorherMinuten + 25);

        // wie BeispielProfil.aufgabe: verfügbar vor einer Woche, fällig gestern (überfällig), ohne Modul
        Long blatt = kalender.eintragAnlegen(profil, new KalenderEingabe(de.studienplaner.model.KalenderArt.UEBUNGSBLATT, "Beispielblatt ohne Modul",
                null, null, null, null, null, null, null, null, null, java.time.LocalTime.of(10, 0), null, null, HEUTE.minusDays(1),
                java.time.LocalTime.of(18, 0), HEUTE.minusDays(7)), false).id();
        LernTimerService.OffeneSache ohne = timer.offeneSachen(profil).stream().filter(s -> s.eintragId().equals(blatt)).findFirst().orElseThrow();
        assertThat(ohne.modulId()).isNull();
        LernTimer t = timer.starten(profil, null, ohne);
        timer.speichern(t, LocalDateTime.of(HEUTE, java.time.LocalTime.of(9, 55)), 20, true, null);
        assertThat(timer.offeneSachen(profil)).noneMatch(s -> s.eintragId().equals(blatt) && s.beginn().equals(ohne.beginn()));
    }

    @Test
    void lernzeitMitModulZaehltUndUeberlebtEinenAbsturz() {
        Long modul = timer.lernModule(profil).get(0).id();
        LernTimer t = timer.pausieren(timer.starten(profil, modul, null));
        // "Absturz": nur der gespeicherte Text bleibt; beim nächsten Start ist der Timer wieder da
        LernTimer wieder = timer.timer().orElseThrow();
        assertThat(wieder).isEqualTo(t);
        int vorher = kalender.alleEintraege(profil).size();
        timer.speichern(wieder, LocalDateTime.of(HEUTE, java.time.LocalTime.of(9, 0)), 30, false, null);
        assertThat(kalender.alleEintraege(profil)).hasSize(vorher + 1);
        assertThat(timer.modulName(profil, modul)).isNotBlank();
    }

    @Test
    void profilLoeschenNimmtToDosUndNotizenMit() {
        dienst.todoSpeichern(profil, null, "Weg damit", null, null);
        dienst.notizSpeichern(profil, null, "Weg", "", null);
        profile.profilLoeschen(profil);
        assertThat(dienst.todos(profil)).isEmpty();
        assertThat(dienst.notizen(profil, null)).isEmpty();
    }
}
