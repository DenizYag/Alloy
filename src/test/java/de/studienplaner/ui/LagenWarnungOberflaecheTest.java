package de.studienplaner.ui;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Modul;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Studiengang;
import de.studienplaner.repository.ModulRepository;
import de.studienplaner.service.FehlversuchService;
import de.studienplaner.service.KlausurService;
import de.studienplaner.service.LagenText;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.ModulbereichService;
import de.studienplaner.service.StatistikService;
import de.studienplaner.service.StudiengangService;
import javafx.application.Platform;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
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
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Laden der Profile: Passen Versuche eines Profils mit Studienbeginn nicht zur Lage des 1. Fachsemesters, zeigt die Profilauswahl beim Laden
 * eine orange Warnung im Statusband (einmal je Start und Profil, solange die Zahl gleich bleibt); es wird nichts verschoben. Erfundene Daten,
 * Speicher-Datenbank, fester Tag 15.10.2026.
 */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({StudiengangService.class, ModulbereichService.class, FehlversuchService.class, ModulService.class, StatistikService.class,
        KlausurService.class, LagenWarnungOberflaecheTest.FesteUhr.class})
@Tag("ui")
class LagenWarnungOberflaecheTest {

    static {
        try {
            Platform.startup(() -> { });
            Platform.setImplicitExit(false);
        } catch (IllegalStateException schonGestartet) {
            // Toolkit läuft schon (anderer UI-Test)
        }
    }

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
    private StatistikService statistikService;
    @Autowired
    private ModulService modulService;
    @Autowired
    private ModulbereichService bereichService;
    @Autowired
    private ModulRepository modulRepository;

    private static <T> T fx(Callable<T> aufgabe) throws Exception {
        CompletableFuture<T> ergebnis = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                ergebnis.complete(aufgabe.call());
            } catch (Throwable fehler) {
                ergebnis.completeExceptionally(fehler);
            }
        });
        return ergebnis.get(60, TimeUnit.SECONDS);
    }

    @AfterEach
    void aufraeumen() {
        ProfilAuswahl.gewarntZuruecksetzen();
        service.alleProfile().forEach(p -> service.profilLoeschen(p.getId()));
    }

    @Test
    void dieProfilauswahlWarntBeimLadenEinmalUndVerschiebtNichts() throws Exception {
        ProfilAuswahl.gewarntZuruecksetzen();
        Studiengang p = service.profilAnlegen("Lage Oberflaeche", Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER);
        service.profilDetailsSetzen(p.getId(), null, "2026W", 0, null, null, LocalDate.of(2026, 10, 15));
        Long bereich = bereichService.modulbereichAnlegen(p.getId(), "Pflicht", 12, true, null, null, 0).getId();
        Long modulId = modulService.modulAnlegen(p.getId(), "Beispielfach Eta", 6, 1, bereich, Semesterlage.BEIDE, false, null).id();
        modulService.einplanen(modulId, 3);
        Modul m = modulRepository.findById(modulId).orElseThrow();
        m.setSemesterTyp(Semesterlage.SOMMER); // Widerspruch von Hand: nur Sommer, Versuch im Winter
        modulRepository.save(m);

        long vorher = fx(() -> Statusband.gezaehlt());
        fx(() -> new ProfilAuswahl(service, statistikService, () -> { }, profil -> { }, () -> { }));
        assertThat(fx(() -> Statusband.gezaehlt())).as("eine Warnung beim Laden").isEqualTo(vorher + 1);
        assertThat(fx(() -> Statusband.letzterTyp())).isEqualTo(MeldungBox.Typ.WARNUNG);
        assertThat(fx(() -> Statusband.letzterText())).isEqualTo(LagenText.moduleOhneLage("B.Sc. Lage Oberflaeche", java.util.List.of("„Beispielfach Eta“ (nur SoSe)")));

        fx(() -> new ProfilAuswahl(service, statistikService, () -> { }, profil -> { }, () -> { }));
        assertThat(fx(() -> Statusband.gezaehlt())).as("gleiche Zahl: nicht noch einmal").isEqualTo(vorher + 1);

        assertThat(modulService.versuche(modulId)).extracting(v -> v.semester()).as("nichts wurde verschoben").containsExactly(3);
        assertThat(service.alleProfile().get(0).getErsteSemesterLage()).isEqualTo(Semesterlage.WINTER);
    }

    @Test
    void ohneStudienbeginnOderOhneWiderspruchKommtKeineWarnung() throws Exception {
        ProfilAuswahl.gewarntZuruecksetzen();
        service.profilAnlegen("Lage ruhig", Abschluss.BACHELOR, 2, 180, 6, 0, 4, Semesterlage.WINTER);
        long vorher = fx(() -> Statusband.gezaehlt());
        fx(() -> new ProfilAuswahl(service, statistikService, () -> { }, profil -> { }, () -> { }));
        assertThat(fx(() -> Statusband.gezaehlt())).isEqualTo(vorher);
    }
}
