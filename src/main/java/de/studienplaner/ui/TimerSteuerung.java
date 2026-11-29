package de.studienplaner.ui;

import de.studienplaner.service.LernTimer;
import de.studienplaner.service.LernTimerService;
import de.studienplaner.service.Pomodoro;
import de.studienplaner.service.ProduktivText;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.util.Duration;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Der EINE Zustand des Lern-Timers der App: Die {@link TimerKarte} zeigt ihn. Jede Änderung
 * speichert der {@link LernTimerService} sofort (Absturzschutz); die Anzeige tickt jede Sekunde, aber nur, solange der Timer läuft.
 */
final class TimerSteuerung {

    private final LernTimerService dienst;
    private final List<Runnable> beobachter = new ArrayList<>();
    private final Timeline takt = new Timeline(new KeyFrame(Duration.seconds(1), e -> ticken()));
    private LernTimer timer;
    /** Nach dem Stopp: die gezählten Minuten und der Zeitpunkt, bis die Frage beantwortet ist; null = keine Frage offen. */
    private Integer gestoppt;
    private LocalDateTime stoppZeit;
    private int sekunden;
    /** Runde 14 (B6): Pomodoro an (null = aus), Runden, nach denen schon Pause war, und das Ende der laufenden Pause (null = keine). */
    private de.studienplaner.service.Pomodoro pomodoro;
    private int pausenGemacht;
    private Long pauseBis;

    TimerSteuerung(LernTimerService dienst) {
        this.dienst = dienst;
        takt.setCycleCount(Timeline.INDEFINITE);
        this.timer = dienst.nachStart().orElse(null); // P3: nach einem Absturz nur bis zum letzten Sichern
        taktAnpassen();
    }

    /** Jede Sekunde die Anzeige, jede Minute den Stand sichern (P3: nach einem Absturz zählt höchstens die letzte Minute nicht). */
    private void ticken() {
        if (++sekunden % 60 == 0 && timer != null && timer.laeuft()) {
            try {
                timer = dienst.sichern(timer);
            } catch (RuntimeException spaeter) {
                // nächster Versuch in einer Minute; die Anzeige läuft weiter
            }
        }
        pomodoroWechsel();
        melden();
    }

    LernTimerService dienst() {
        return dienst;
    }

    void beobachten(Runnable r) {
        if (!beobachter.contains(r)) {
            beobachter.add(r);
        }
    }

    int beobachterFuerTest() {
        return beobachter.size();
    }

    void nichtMehrBeobachten(Runnable r) {
        beobachter.remove(r);
    }

    private void melden() {
        new ArrayList<>(beobachter).forEach(Runnable::run);
    }

    /**
     * Runde 14 (B6): Ist eine Fokusrunde fertig, pausiert der Timer (die Pause zählt nicht, der Stand ist gesichert) und die Pause beginnt;
     * ist die Pause vorbei, läuft er von selbst weiter. Beide Wechsel mit Meldung.
     */
    private void pomodoroWechsel() {
        if (pomodoro == null || timer == null || gestoppt != null) {
            return;
        }
        long jetzt = dienst.jetztMillis();
        try {
            if (timer.laeuft() && pomodoro.pauseFaellig(millis(), pausenGemacht)) {
                pausenGemacht = pomodoro.fertigeRunden(millis());
                timer = dienst.pausieren(timer);
                long dauer = pomodoro.pauseMillis(pausenGemacht);
                pauseBis = jetzt + dauer;
                Statusband.zeigen(MeldungBox.Typ.HINWEIS, ProduktivText.pauseBeginnt(dauer, pausenGemacht % pomodoro.runden() == 0));
            } else if (pauseBis != null && jetzt >= pauseBis) {
                pauseBis = null;
                timer = dienst.fortsetzen(timer);
                Statusband.zeigen(MeldungBox.Typ.HINWEIS, ProduktivText.fokusBeginnt(pomodoro.fokusMin()));
            }
        } catch (RuntimeException spaeter) {
            // nächster Versuch beim nächsten Takt
        }
        taktAnpassen();
    }

    /** Pomodoro an (mit den Zeiten des Profils) oder aus (null); die Runden folgen aus der schon gezählten Zeit, fertige Runden bekommen keine Pause mehr. */
    void pomodoroSetzen(Pomodoro p) {
        pomodoro = p;
        pausenGemacht = p == null ? 0 : p.fertigeRunden(millis());
        if (pauseBis != null) {
            pauseBis = null; // eine laufende Pause endet; der Timer bleibt pausiert, „Weiter“ setzt fort
        }
        taktAnpassen();
        melden();
    }

    Optional<Pomodoro> pomodoro() {
        return Optional.ofNullable(pomodoro);
    }

    /** Restzeit der Pomodoro-Pause; null = keine Pause. */
    Long pauseRestMillis() {
        return pauseBis == null ? null : Math.max(0, pauseBis - dienst.jetztMillis());
    }

    private void taktAnpassen() {
        if (timer != null && (timer.laeuft() || pauseBis != null)) {
            takt.play();
        } else {
            takt.stop();
        }
    }

    Optional<LernTimer> timer() {
        return Optional.ofNullable(timer);
    }

    long millis() {
        return timer == null ? 0 : timer.millis(dienst.jetztMillis());
    }

    boolean frageOffen() {
        return gestoppt != null;
    }

    int gestopptMinuten() {
        return gestoppt == null ? 0 : gestoppt;
    }

    void starten(Long profilId, Long modulId, de.studienplaner.service.LernTimerService.OffeneSache sache) {
        timer = dienst.starten(profilId, modulId, sache);
        gestoppt = null;
        pauseBis = null;
        pausenGemacht = 0;
        taktAnpassen();
        melden();
    }

    void pausieren() {
        if (timer != null) {
            timer = dienst.pausieren(timer);
            pauseBis = null;
            taktAnpassen();
            melden();
        }
    }

    void fortsetzen() {
        if (timer != null) {
            timer = dienst.fortsetzen(timer);
            pauseBis = null; // „Weiter“ in der Pause beendet sie früher
            taktAnpassen();
            melden();
        }
    }

    /** Stopp: hält die Zeit an und stellt die Frage „xx:xx gelernt für <Modul>. Speichern?“. */
    void stoppen() {
        if (timer == null) {
            return;
        }
        timer = dienst.pausieren(timer);
        pauseBis = null;
        gestoppt = timer.minuten(dienst.jetztMillis());
        stoppZeit = dienst.jetzt();
        taktAnpassen();
        melden();
    }

    /** Nach dem Stopp oder einem Absturz: speichern (mit „Fertig“ oder Stand) und den Timer beenden. */
    int speichern(boolean fertig, String stand) {
        if (timer == null) {
            return 0;
        }
        int minuten = gestoppt != null ? gestoppt : timer.minuten(dienst.jetztMillis());
        LocalDateTime ende = stoppZeit != null ? stoppZeit : dienst.jetzt();
        dienst.speichern(timer, ende, minuten, fertig, stand);
        timer = null;
        gestoppt = null;
        stoppZeit = null;
        pauseBis = null;
        taktAnpassen();
        melden();
        return minuten;
    }

    /**
     * Antwort „Speichern“ auf die Frage nach einem Absturz. P3: Scheitert es (Profil oder Modul gelöscht), wird der Stand verworfen,
     * sonst fragt jeder Start erneut.
     *
     * @return false, wenn nicht gespeichert werden konnte
     */
    boolean nachAbsturzSpeichern() {
        try {
            stoppen();
            speichern(false, null);
            return true;
        } catch (RuntimeException nichtMehrDa) {
            verwerfen();
            return false;
        }
    }

    void verwerfen() {
        dienst.verwerfen();
        timer = null;
        gestoppt = null;
        stoppZeit = null;
        pauseBis = null;
        taktAnpassen();
        melden();
    }

    /** Nach einem Absturz: der gespeicherte Timer ist da, aber noch keine Frage gestellt. */
    boolean liefNoch() {
        return timer != null && gestoppt == null;
    }

    /** Für Tests: ein Takt ohne zu warten. */
    void tickenFuerTest() {
        pomodoroWechsel();
        melden();
    }

    boolean taktLaeuftFuerTest() {
        return takt.getStatus() == javafx.animation.Animation.Status.RUNNING;
    }
}
