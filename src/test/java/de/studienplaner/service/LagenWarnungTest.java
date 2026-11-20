package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Modul;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Studiengang;
import de.studienplaner.model.Versuch;
import de.studienplaner.repository.ModulRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Befund "Laden der Profile prüft die Versuche nicht": Beim Laden wird NUR GEMELDET, wie viele Module mit fester Lage nicht zur Lage des
 * 1. Fachsemesters passen ({@link LagenVerschiebung#unpassende}, {@link StudiengangService#moduleOhneLagenpassung}); verschoben oder geändert
 * wird nie etwas. Erfundene Daten, Speicher-Datenbank, fester Tag 15.10.2026 (Wintersemester 2026/27).
 */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({StudiengangService.class, ModulbereichService.class, FehlversuchService.class, ModulService.class, StatistikService.class,
        KlausurService.class, LagenWarnungTest.FesteUhr.class})
class LagenWarnungTest {

    private static final LocalDate HEUTE = LocalDate.of(2026, 10, 15);

    @TestConfiguration
    static class FesteUhr {
        @Bean
        @Primary
        Clock festeUhr() {
            return Clock.fixed(Instant.parse("2026-10-15T12:00:00Z"), ZoneId.of("UTC"));
        }
    }

    @Autowired
    private StudiengangService service;
    @Autowired
    private ModulService modulService;
    @Autowired
    private ModulbereichService bereichService;
    @Autowired
    private ModulRepository modulRepository;

    @AfterEach
    void aufraeumen() {
        service.alleProfile().forEach(p -> service.profilLoeschen(p.getId()));
    }

    private static Modul modul(String name, Semesterlage lage, Integer... semester) {
        Modul m = new Modul(name, 6, null);
        m.setSemesterTyp(lage);
        for (Integer s : semester) {
            m.addVersuch(new Versuch(s));
        }
        return m;
    }

    @Test
    void dieZaehlungNenntNurModuleMitFesterLageUndVersuchInEinemFalschenSemester() {
        // erstes Semester Winter: ungerade Semester sind Winter, gerade Sommer
        Modul sommerInWinter = modul("Beispielfach Alpha", Semesterlage.SOMMER, 3);
        Modul sommerPasst = modul("Beispielfach Beta", Semesterlage.SOMMER, 2, 4);
        Modul winterInSommer = modul("Beispielfach Gamma", Semesterlage.WINTER, 2, 4); // zwei falsche Versuche zählen als EIN Modul
        Modul beide = modul("Beispielfach Delta", Semesterlage.BEIDE, 1, 2);
        Modul ohneSemester = modul("Beispielfach Epsilon", Semesterlage.SOMMER, (Integer) null);
        assertThat(LagenVerschiebung.unpassende(List.of(sommerInWinter, sommerPasst, winterInSommer, beide, ohneSemester), Semesterlage.WINTER))
                .isEqualTo(2);
        assertThat(LagenVerschiebung.unpassende(List.of(sommerPasst, beide, ohneSemester), Semesterlage.WINTER)).isZero();
        assertThat(LagenVerschiebung.unpassende(List.of(), Semesterlage.WINTER)).isZero();
    }

    @Test
    void derTextNenntDieModuleUndWoManEsAendert() {
        // Runde 7: früher nur die Anzahl („1 Modul passt nicht zur Lage“); man fand die Stelle nicht
        String a = LagenText.modulMitLage("Beispielfach Alpha", Semesterlage.WINTER);
        assertThat(a).isEqualTo("„Beispielfach Alpha“ (nur WiSe)");
        // Runde 8 (Anforderung geändert): Profil steht immer davor, alle Module werden genannt (die Meldung ist ganz lesbar)
        assertThat(LagenText.moduleOhneLage("Beispielprofil", List.of(a))).isEqualTo(
                "Profil „Beispielprofil“: Im falschen Semester geplant: „Beispielfach Alpha“ (nur WiSe). Ändern unter Studium › Module (Versuch ✎).");
        String b = LagenText.modulMitLage("Beispielfach Beta", Semesterlage.SOMMER);
        assertThat(LagenText.moduleOhneLage("P", List.of(a, b, a, b))).contains("Beispielfach Beta").doesNotContain("weitere").doesNotContain("…");
    }

    @Test
    void ohneStudienbeginnGibtEsNichtsZuMelden() {
        Studiengang p = service.profilAnlegen("Lage ohne Beginn", Abschluss.BACHELOR, 3, 180, 6, 0, 4, Semesterlage.WINTER);
        assertThat(service.moduleOhneLagenpassung(p.getId())).isEmpty();
    }

    @Test
    void mitStudienbeginnWirdGezaehltUndDasLadenAendertWederVersuchNochLage() {
        Studiengang p = service.profilAnlegen("Lage mit Beginn", Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER);
        service.profilDetailsSetzen(p.getId(), null, "2026W", 0, null, null, HEUTE);
        Long bereich = bereichService.modulbereichAnlegen(p.getId(), "Pflicht", 12, true, null, null, 0).getId();
        Long modulId = modulService.modulAnlegen(p.getId(), "Beispielfach Zeta", 6, 1, bereich, Semesterlage.BEIDE, false, null).id();
        modulService.einplanen(modulId, 3);
        // Widerspruch von Hand erzeugt (die Regel beim Schreiben ließe ihn nicht zu): Das Modul gilt jetzt nur im Sommer, der Versuch liegt im Winter
        Modul m = modulRepository.findById(modulId).orElseThrow();
        m.setSemesterTyp(Semesterlage.SOMMER);
        modulRepository.save(m);

        assertThat(service.moduleOhneLagenpassung(p.getId())).hasSize(1);

        Studiengang geladen = service.alleProfile(HEUTE).stream().filter(s -> s.getId().equals(p.getId())).findFirst().orElseThrow();
        assertThat(geladen.getErsteSemesterLage()).as("das Laden ändert die Lage nicht").isEqualTo(Semesterlage.WINTER);
        assertThat(modulService.versuche(modulId)).as("das Laden verschiebt keinen Versuch").extracting(v -> v.semester()).containsExactly(3);
        assertThat(service.moduleOhneLagenpassung(p.getId())).as("wiederholbar, ohne Folgen").hasSize(1);
    }
}
