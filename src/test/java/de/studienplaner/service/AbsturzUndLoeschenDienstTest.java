package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Kalendereintrag;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.ToDo;
import de.studienplaner.repository.KalendereintragRepository;
import de.studienplaner.repository.LernplanModulRepository;
import de.studienplaner.repository.ToDoRepository;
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
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Prüfung über die Dienst-Methoden der Oberfläche (erfundene Daten, heute 25.01.2027 12:00): Lern-Timer nach Absturz, Modul löschen räumt auf. */
@DataJpaTest
@Import({LernTimerService.class, LernplanService.class, KalenderService.class, KlausurService.class, ModulService.class, FehlversuchService.class,
        StudiengangService.class, EinstellungService.class, ModulbereichService.class, AbsturzUndLoeschenDienstTest.Uhr.class})
class AbsturzUndLoeschenDienstTest {

    private static final Instant JETZT = Instant.parse("2027-01-25T12:00:00Z");
    private static final long MIN = 60_000;

    @TestConfiguration
    static class Uhr {
        @Bean
        @Primary
        Clock feste() {
            return Clock.fixed(JETZT, ZoneId.of("UTC"));
        }
    }

    @Autowired
    private LernTimerService timer;
    @Autowired
    private EinstellungService einstellungen;
    @Autowired
    private LernplanService lernplan;
    @Autowired
    private KalenderService kalender;
    @Autowired
    private ModulService module;
    @Autowired
    private StudiengangService profile;
    @Autowired
    private KalendereintragRepository kalenderRepository;
    @Autowired
    private LernplanModulRepository lernplanModulRepository;
    @Autowired
    private ToDoRepository todos;
    @Autowired
    private de.studienplaner.repository.NotizRepository notizen;

    private Long profil;
    private Long mathe;
    private Long planId;

    @BeforeEach
    void vorbereiten() {
        profil = profile.profilAnlegen("Beispielstudium", Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER).getId();
        mathe = modul("Beispielmathe", LocalDate.of(2027, 3, 10));
        modul("Beispielinfo", LocalDate.of(2027, 3, 12));
        LernplanEntwurf e = lernplan.neuerEntwurf(profil);
        e.setName("Beispielplan");
        e.setZielStufe(Lernstufe.ROOKIE);
        planId = lernplan.speichern(profil, e, null).id();
    }

    private Long modul(String name, LocalDate pruefung) {
        Long id = module.modulAnlegen(profil, name, 6, 1, null, Semesterlage.BEIDE, false, null).id();
        module.einplanen(id, 1, 1, pruefung, LocalTime.of(9, 0), "H1");
        return id;
    }

    /** Nach einem Absturz zählt nur die Zeit bis zum letzten Sichern; die Zeit, in der die App zu war, zählt nicht. */
    @Test
    void nachAbsturzZaehltNurBisZumLetztenSichern() {
        long jetzt = JETZT.toEpochMilli();
        // gestartet vor 25 Minuten und eben gesichert
        timer.sichern(LernTimer.starten(profil, mathe, null, null, jetzt - 25 * MIN));
        assertThat(timer.nachStart()).hasValueSatisfying(t -> assertThat(t.minuten(jetzt)).isEqualTo(25));

        // zuletzt vor 5 Stunden gesichert (10 Minuten gezählt), dann abgestürzt: die 5 Stunden zählen nicht
        einstellungen.datenSetzen(null, LernTimerService.SCHLUESSEL, new LernTimer(profil, mathe, null, null, jetzt - 300 * MIN, 10 * MIN).alsText());
        LernTimer wieder = timer.nachStart().orElseThrow();
        assertThat(wieder.minuten(jetzt)).isEqualTo(10);
        assertThat(wieder.laeuft()).as("nach dem Absturz pausiert").isFalse();
    }

    /** Modul löschen löscht offene Lerneinheiten und die Plan-Zeile, löst den To-do-Verweis; erledigte Einheiten bleiben ohne Modul. */
    @Test
    void modulLoeschenRaeumtOffeneLerneinheitenPlanUndToDoAuf() {
        List<Kalendereintrag> einheiten = kalenderRepository.findByLernplanId(planId).stream()
                .filter(e -> e.getModul() != null && e.getModul().getId().equals(mathe)).toList();
        assertThat(einheiten).hasSizeGreaterThan(1);
        Kalendereintrag erledigt = einheiten.get(0);
        kalender.erledigtSetzen(erledigt.getId(), LocalDateTime.of(erledigt.getStartdatum(), erledigt.getBeginn()), true);
        ToDo todo = new ToDo(profil);
        todo.setText("Beispielaufgabe");
        todo.setModulId(mathe);
        Long todoId = todos.save(todo).getId();
        int vorher = kalenderRepository.findByLernplanId(planId).size();

        assertThat(module.offeneLerneinheitenAnzahl(mathe)).as("für die Rückfrage").isEqualTo(einheiten.size() - 1);
        module.modulLoeschen(mathe);
        kalenderRepository.flush();

        List<Kalendereintrag> danach = kalenderRepository.findByLernplanId(planId);
        assertThat(danach).hasSize(vorher - (einheiten.size() - 1));
        assertThat(danach.stream().filter(e -> e.getModul() == null).map(Kalendereintrag::getId)).as("nur die erledigte bleibt, ohne Modul")
                .containsExactly(erledigt.getId());
        assertThat(lernplanModulRepository.findByModulId(mathe)).isEmpty();
        assertThat(todos.findById(todoId).orElseThrow().getModulId()).isNull();
    }

    /** Modul löschen löst auch den Verweis einer Notiz (wie beim To-do); die Notiz selbst bleibt. */
    @Test
    void modulLoeschenLoestDenNotizVerweis() {
        de.studienplaner.model.Notiz notiz = new de.studienplaner.model.Notiz(profil);
        notiz.setTitel("Beispielnotiz");
        notiz.setText("Erfundener Text");
        notiz.setModulId(mathe);
        Long notizId = notizen.save(notiz).getId();

        module.modulLoeschen(mathe);
        notizen.flush();

        assertThat(notizen.findById(notizId).orElseThrow().getModulId()).isNull();
        assertThat(notizen.findById(notizId).orElseThrow().getTitel()).isEqualTo("Beispielnotiz");
    }
}
