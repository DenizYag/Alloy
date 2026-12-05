package de.studienplaner.ui;

import de.studienplaner.model.Studiengang;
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
import de.studienplaner.service.StudiengangService;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.StackPane;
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
import java.util.concurrent.atomic.AtomicReference;

import static de.studienplaner.ui.ImportAblaufTest.imFx;
import static org.assertj.core.api.Assertions.assertThat;

/** Prüfung in der Oberfläche (Beispielprofil, erfundene Werte): Timer nach Absturz, Profil löschen, Karte „Heute“ über Mitternacht. */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({BeispielProfil.class, LernTimerService.class, MaterialplanService.class, NachholenService.class, LernplanService.class, EntwurfService.class,
        KalenderService.class, JobService.class, ModulService.class, FehlversuchService.class, StudiengangService.class, KlausurService.class,
        EinstellungService.class, ModulbereichService.class, AbsturzUndLoeschenUiTest.Uhr.class})
@Tag("ui")
class AbsturzUndLoeschenUiTest {

    static {
        try {
            Platform.startup(() -> { });
            Platform.setImplicitExit(false);
        } catch (IllegalStateException schonGestartet) {
            // Toolkit läuft schon
        }
    }

    /** Eine Uhr, die der Test stellen kann (UTC). */
    static final class BeweglicheUhr extends Clock {
        static volatile Instant jetzt = Instant.parse("2026-11-20T22:00:00Z");

        @Override
        public ZoneId getZone() {
            return ZoneId.of("UTC");
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return jetzt;
        }
    }

    @TestConfiguration
    static class Uhr {
        @Bean
        @Primary
        Clock bewegliche() {
            return new BeweglicheUhr();
        }
    }

    @Autowired
    private BeispielProfil beispiel;
    @Autowired
    private StudiengangService studiengaenge;
    @Autowired
    private EinstellungService einstellungen;
    @Autowired
    private LernTimerService timerDienst;
    @Autowired
    private ModulService module;
    @Autowired
    private KalenderService kalender;
    @Autowired
    private JobService jobs;

    private static <T extends Node> T knoten(Node wurzel, String auswahl, Class<T> art, java.util.function.Predicate<T> passt) {
        return wurzel.lookupAll(auswahl).stream().filter(art::isInstance).map(art::cast).filter(passt).findFirst().orElseThrow();
    }

    /** Scheitert das Speichern nach einem Absturz (Modul gelöscht), ist der Stand weg: der nächste Start fragt nicht erneut. */
    @Test
    void absturzSpeichernMitGeloeschtemModulVerwirftDenStand() throws Exception {
        BeweglicheUhr.jetzt = Instant.parse("2026-11-20T10:00:00Z");
        Long p = beispiel.anlegen().profilId();
        Long modul = timerDienst.lernModule(p).get(0).id();
        de.studienplaner.service.LernTimer gestartet = timerDienst.starten(p, modul, null);
        BeweglicheUhr.jetzt = Instant.parse("2026-11-20T10:30:00Z");
        timerDienst.pausieren(gestartet); // 30 Minuten gezählt
        module.modulLoeschen(modul);
        AtomicReference<Boolean> gespeichert = new AtomicReference<>();
        imFx(() -> {
            TimerSteuerung t = new TimerSteuerung(timerDienst);
            assertThat(t.liefNoch()).isTrue();
            gespeichert.set(t.nachAbsturzSpeichern());
            assertThat(t.timer()).isEmpty();
        });
        assertThat(gespeichert.get()).isFalse();
        assertThat(timerDienst.timer()).as("keine Frage beim nächsten Start").isEmpty();
    }

    /** Nach „Profil löschen“ gibt es keine offenen Änderungen mehr: die Profilauswahl fragt nicht nach einem gelöschten Profil. */
    @Test
    void nachDemLoeschenSindKeineAenderungenOffen() throws Exception {
        BeweglicheUhr.jetzt = Instant.parse("2026-11-20T10:00:00Z");
        Long p = beispiel.anlegen().profilId();
        AtomicReference<Boolean> offenBeimWechsel = new AtomicReference<>();
        imFx(() -> {
            Studiengang g = studiengaenge.alleProfile().stream().filter(x -> x.getId().equals(p)).findFirst().orElseThrow();
            AtomicReference<ProfilSeite> seite = new AtomicReference<>();
            ProfilSeite s = new ProfilSeite(studiengaenge, einstellungen, g, x -> { }, () -> { }, x -> true,
                    () -> offenBeimWechsel.set(seite.get().hatAenderungen()), m -> { });
            seite.set(s);
            new Scene(new StackPane(s), 1280, 820);
            knoten(s, ".text-field", TextField.class, f -> true).setText("Beispiel geändert");
            assertThat(s.hatAenderungen()).isTrue();
            knoten(s, ".knopf-loeschen", Button.class, b -> true).fire();
        });
        assertThat(offenBeimWechsel.get()).isFalse();
    }

    /** Die Karte „Heute“ holt den Tag bei jedem Neuzeichnen aus der Uhr (über Mitternacht). */
    @Test
    void heuteKarteFolgtDerUhrUeberMitternacht() throws Exception {
        BeweglicheUhr.jetzt = Instant.parse("2026-11-20T22:00:00Z");
        Long p = beispiel.anlegen().profilId();
        imFx(Fortschrittsmelder::zuruecksetzenFuerTest); // Anzeigen früherer Tests (geschlossener Kontext) abmelden
        imFx(() -> {
            TagesBox box = new TagesBox(kalender, p, tag -> { }, termin -> { }, new KachelSymbole(kalender, jobs));
            new Scene(new StackPane(box), 1280, 820);
            Label kopf = knoten(box, ".abschnittskopf-text", Label.class, l -> l.getText().startsWith("HEUTE"));
            assertThat(kopf.getText()).contains("20.11.2026");
            BeweglicheUhr.jetzt = Instant.parse("2026-11-21T09:00:00Z");
            Fortschrittsmelder.melden();
            assertThat(kopf.getText()).as("neu gezeichnet ohne Klick").startsWith("HEUTE").contains("21.11.2026");
            knoten(box, ".button", Button.class, b -> "›".equals(b.getText())).fire();
            knoten(box, ".button", Button.class, b -> "Heute".equals(b.getText())).fire();
            assertThat(kopf.getText()).startsWith("HEUTE").contains("21.11.2026");
        });
    }
}
