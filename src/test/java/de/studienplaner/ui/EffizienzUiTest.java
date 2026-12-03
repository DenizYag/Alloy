package de.studienplaner.ui;

import de.studienplaner.service.AppBereiche;
import de.studienplaner.service.BeispielProfil;
import de.studienplaner.service.EffizienzService;
import de.studienplaner.service.EinstellungService;
import de.studienplaner.service.FehlversuchService;
import de.studienplaner.service.JobService;
import de.studienplaner.service.KalenderService;
import de.studienplaner.service.KlausurService;
import de.studienplaner.service.LebenService;
import de.studienplaner.service.LernplanService;
import de.studienplaner.service.MaterialplanService;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.ModulbereichService;
import de.studienplaner.service.NachholenService;
import de.studienplaner.service.Navigationsziel;
import de.studienplaner.service.ProduktivService;
import de.studienplaner.service.Schnellsuche;
import de.studienplaner.service.StudiengangService;
import javafx.application.Platform;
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
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static de.studienplaner.ui.ImportAblaufTest.imFx;
import static org.assertj.core.api.Assertions.assertThat;

/** Phase 2 (Gruppe C): Schnellsuche, Schnellerfassung und Monatsabschluss über die Einstiege der Oberfläche, mit dem Beispielprofil (heute 2.11.2026). */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({BeispielProfil.class, EffizienzService.class, ProduktivService.class, LebenService.class, MaterialplanService.class, NachholenService.class,
        LernplanService.class, KalenderService.class, JobService.class, ModulService.class, FehlversuchService.class, StudiengangService.class,
        KlausurService.class, EinstellungService.class, ModulbereichService.class,
        de.studienplaner.service.KarteikartenService.class, de.studienplaner.service.ZieleService.class,
        de.studienplaner.service.KarriereService.class, de.studienplaner.service.WunschService.class,
        de.studienplaner.service.LernTimerService.class, EffizienzUiTest.Uhr.class})
@Tag("ui")
class EffizienzUiTest {

    static {
        try {
            Platform.startup(() -> { });
            Platform.setImplicitExit(false);
        } catch (IllegalStateException schonGestartet) {
            // Toolkit läuft schon (anderer UI-Test)
        }
    }

    @TestConfiguration
    static class Uhr {
        @Bean
        @Primary
        Clock feste() {
            return Clock.fixed(Instant.parse("2026-11-02T10:00:00Z"), ZoneId.of("UTC"));
        }
    }

    @Autowired
    private BeispielProfil beispiel;
    @Autowired
    private EffizienzService dienst;
    @Autowired
    private ProduktivService produktiv;
    @Autowired
    private LebenService leben;
    @Autowired
    private JobService jobs;
    @Autowired
    private KalenderService kalender;

    @Test
    void sucheErfassungUndMonatsabschlussLaufenUeberDieVorhandenenWege() throws Exception {
        AppBereiche.ausSetzen(Set.of());
        Long profil = beispiel.vorhandenes().orElseGet(() -> beispiel.anlegenMitFinanzen().profilId());
        List<Object[]> gegangen = new ArrayList<>();
        imFx(() -> {
            // Strg + K: tippen, Enter führt über den Wechselweg hin
            SuchEbene suche = new SuchEbene((ziel, kontext) -> gegangen.add(new Object[] {ziel, kontext}));
            suche.oeffnen(dienst.suchEintraege(profil));
            assertThat(suche.offen()).isTrue();
            suche.suchenFuerTest("Beispielcaf");
            assertThat(suche.trefferFuerTest()).isNotEmpty().allMatch(t -> t.art() == Schnellsuche.Art.JOB || t.art() == Schnellsuche.Art.BUCHUNG
                    || t.art() == Schnellsuche.Art.TERMIN);
            suche.fireEvent(new javafx.scene.input.KeyEvent(javafx.scene.input.KeyEvent.KEY_PRESSED, "", "", javafx.scene.input.KeyCode.ESCAPE,
                    false, false, false, false));

            // Strg + N: ein To-do mit Vorbelegung heute über ProduktivService.todoSpeichern
            var v = dienst.vorbelegung(profil);
            assertThat(SchnellErfassungFenster.arten(v)).contains(SchnellErfassungFenster.Art.AUSGABE, SchnellErfassungFenster.Art.TODO,
                    SchnellErfassungFenster.Art.EINSATZ, SchnellErfassungFenster.Art.LERNEINHEIT);
            SchnellErfassungFenster f = SchnellErfassungFenster.fuerTest(new SchnellErfassungFenster.Dienste(leben, produktiv, jobs, kalender), profil, v,
                    () -> { });
            f.art.setValue(SchnellErfassungFenster.Art.TODO);
            assertThat(f.grund()).isNotNull();
            f.text.setText("Schnell erfasst");
            assertThat(f.grund()).isNull();
            assertThat(f.hatAenderungen()).isTrue();
            assertThat(f.speichern()).isTrue();
            assertThat(produktiv.todos(profil)).anyMatch(t -> t.text().equals("Schnell erfasst") && v.heute().equals(t.faellig()));

            // Einsatz: ohne Zeiten gesperrt, mit Zeiten über JobService.einsatzAnlegen
            SchnellErfassungFenster e = SchnellErfassungFenster.fuerTest(new SchnellErfassungFenster.Dienste(leben, produktiv, jobs, kalender), profil, v,
                    () -> { });
            e.art.setValue(SchnellErfassungFenster.Art.EINSATZ);
            assertThat(e.grund()).isNotNull();
            e.beginn.setText("10:00");
            e.ende.setText("12:00");
            assertThat(e.grund()).isNull();
            assertThat(e.speichern()).isTrue();

            // Monatsabschluss: der Dialog zeigt die Punkte des Oktobers
            MonatsabschlussDialog d = MonatsabschlussDialog.fuerTest(new MonatsabschlussDialog.Aktionen() {
                @Override
                public de.studienplaner.service.Monatsabschluss.Stand stand() {
                    return dienst.monatsabschluss(profil).orElseThrow();
                }

                @Override
                public void merken(String eintrag, boolean an) {
                    dienst.abschlussMerken(profil, stand().monat(), eintrag, an);
                }

                @Override
                public void gehen(Navigationsziel ziel) {
                    gegangen.add(new Object[] {ziel, null});
                }
            });
            assertThat(d.punkteFuerTest()).isEqualTo(dienst.monatsabschluss(profil).orElseThrow().punkte().size()).isPositive();
        });
        assertThat(jobs.termineImMonat(profil, java.time.YearMonth.of(2026, 11), de.studienplaner.service.JobFilter.ALLE))
                .anyMatch(z -> !z.monatsZeile() && java.time.LocalDate.of(2026, 11, 2).equals(z.datum()) && z.von() != null
                        && z.von().equals(java.time.LocalTime.of(10, 0)));
        AppBereiche.ausSetzen(Set.of());
    }
}
