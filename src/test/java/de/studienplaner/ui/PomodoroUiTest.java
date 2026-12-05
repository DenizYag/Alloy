package de.studienplaner.ui;

import de.studienplaner.service.BeispielProfil;
import de.studienplaner.service.EinstellungService;
import de.studienplaner.service.EntwurfService;
import de.studienplaner.service.FehlversuchService;
import de.studienplaner.service.JobService;
import de.studienplaner.service.KalenderService;
import de.studienplaner.service.KlausurService;
import de.studienplaner.service.LernTimerService;
import de.studienplaner.service.LernplanService;
import de.studienplaner.service.MaterialplanService;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.ModulbereichService;
import de.studienplaner.service.NachholenService;
import de.studienplaner.service.Pomodoro;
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

import static de.studienplaner.ui.ImportAblaufTest.imFx;
import static org.assertj.core.api.Assertions.assertThat;

/** Pomodoro im Lern-Timer (Beispielprofil, Uhr zum Stellen): Pause von selbst, Pause zählt nicht, Weiter von selbst, Tagesziel. */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({BeispielProfil.class, LernTimerService.class, MaterialplanService.class, NachholenService.class, LernplanService.class, EntwurfService.class,
        KalenderService.class, JobService.class, ModulService.class, FehlversuchService.class, StudiengangService.class, KlausurService.class,
        EinstellungService.class, ModulbereichService.class, PomodoroUiTest.Uhr.class})
@Tag("ui")
class PomodoroUiTest {

    static {
        try {
            Platform.startup(() -> { });
            Platform.setImplicitExit(false);
        } catch (IllegalStateException schonGestartet) {
            // Toolkit läuft schon
        }
    }

    @TestConfiguration
    static class Uhr {
        @Bean
        @Primary
        Clock bewegliche() {
            return new AbsturzUndLoeschenUiTest.BeweglicheUhr();
        }
    }

    @Autowired
    private BeispielProfil beispiel;
    @Autowired
    private LernTimerService timerDienst;

    @Test
    void nachDerFokusrundeKommtDiePauseSieZaehltNichtUndDanachGehtEsVonSelbstWeiter() throws Exception {
        AbsturzUndLoeschenUiTest.BeweglicheUhr.jetzt = Instant.parse("2026-11-20T10:00:00Z");
        Long p = beispiel.anlegen().profilId();
        Long modul = timerDienst.lernModule(p).get(0).id();
        imFx(() -> {
            TimerSteuerung t = new TimerSteuerung(timerDienst);
            t.starten(p, modul, null);
            t.pomodoroSetzen(new Pomodoro(25, 5, 15));

            AbsturzUndLoeschenUiTest.BeweglicheUhr.jetzt = Instant.parse("2026-11-20T10:25:00Z");
            t.tickenFuerTest();
            assertThat(t.timer().orElseThrow().laeuft()).as("Pause: der Timer steht").isFalse();
            assertThat(t.pauseRestMillis()).isEqualTo(5 * 60_000L);
            assertThat(Statusband.letzterText()).startsWith("Pause: 5 min");
            assertThat(timerDienst.timer().orElseThrow().laeuft()).as("gesichert: nach einem Absturz zählt die Pause nicht").isFalse();

            AbsturzUndLoeschenUiTest.BeweglicheUhr.jetzt = Instant.parse("2026-11-20T10:30:00Z");
            t.tickenFuerTest();
            assertThat(t.timer().orElseThrow().laeuft()).as("nach der Pause von selbst weiter").isTrue();
            assertThat(t.pauseRestMillis()).isNull();

            AbsturzUndLoeschenUiTest.BeweglicheUhr.jetzt = Instant.parse("2026-11-20T10:40:00Z");
            t.stoppen();
            assertThat(t.gestopptMinuten()).as("25 + 10 Minuten Fokus, die 5 Minuten Pause zählen nicht").isEqualTo(35);
            int vorher = timerDienst.heuteGelerntMinuten(p);
            t.speichern(false, null);
            assertThat(timerDienst.heuteGelerntMinuten(p)).isEqualTo(vorher + 35);
        });
    }

    /** Zahnrad neben dem Schalter stellt Fokus, Pausen, Runden und Tagesziel ein; Aufgabe und freie Lernzeit starten ohne Modulwahl. */
    @Test
    void zahnradStelltDieZeitenEinUndOhneModulwahlStartetDerTimer() throws Exception {
        AbsturzUndLoeschenUiTest.BeweglicheUhr.jetzt = Instant.parse("2026-11-20T09:00:00Z");
        Long p = beispiel.anlegen().profilId();
        imFx(() -> {
            TimerSteuerung t = new TimerSteuerung(timerDienst);
            TimerKarte karte = new TimerKarte(t, () -> p);
            assertThat(karte.zahnradFuerTest().getStyleClass()).contains("symbol-knopf");
            assertThat(karte.zahnradFuerTest().getTooltip()).isNotNull();
            TimerEinstellungen e = new TimerEinstellungen(timerDienst, p);
            assertThat(e.auswahlFuerTest()).containsOnlyKeys(LernTimerService.TIMER_OPTIONEN);
            e.auswahlFuerTest().get(de.studienplaner.service.Option.POMODORO_FOKUS).setValue(50);
            e.auswahlFuerTest().get(de.studienplaner.service.Option.POMODORO_RUNDEN).setValue(3);
            e.auswahlFuerTest().get(de.studienplaner.service.Option.LERN_TAGESZIEL).setValue(180);
            e.speichern();
            assertThat(timerDienst.pomodoro(p)).isEqualTo(new Pomodoro(50, 5, 15, 3));
            assertThat(timerDienst.tageszielMinuten(p)).isEqualTo(180);

            // eine Aufgabe (sie bringt ihr Modul mit) und freie Lernzeit ohne Modul starten
            for (LernTimerService.OffeneSache sache : java.util.List.of(karte.sacheFuerTest().getItems().get(0),
                    karte.sacheFuerTest().getItems().get(karte.sacheFuerTest().getItems().size() - 1))) {
                karte.sacheFuerTest().setValue(sache);
                karte.startenFuerTest();
                assertThat(t.timer()).as("startet: " + sache.titel()).isPresent();
                t.verwerfen();
            }
            karte.abmelden();
        });
    }

    @Test
    void dieKarteZeigtPhaseUndTagesziel() throws Exception {
        AbsturzUndLoeschenUiTest.BeweglicheUhr.jetzt = Instant.parse("2026-11-20T09:00:00Z");
        Long p = beispiel.anlegen().profilId();
        Long modul = timerDienst.lernModule(p).get(0).id();
        imFx(() -> {
            TimerSteuerung t = new TimerSteuerung(timerDienst);
            TimerKarte karte = new TimerKarte(t, () -> p);
            karte.pomodoroFuerTest().fire();
            assertThat(t.pomodoro()).as("der Schalter schaltet Pomodoro ein").isPresent();
            t.starten(p, modul, null);
            AbsturzUndLoeschenUiTest.BeweglicheUhr.jetzt = Instant.parse("2026-11-20T09:10:00Z");
            t.tickenFuerTest();
            assertThat(karte.phaseFuerTest().getText()).isEqualTo("Fokus · Runde 1 von 4 · noch 15:00");
            assertThat(karte.tageszielFuerTest().getText()).endsWith("von 120 min heute");
            t.verwerfen();
            karte.abmelden();
        });
    }
}
