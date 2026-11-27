package de.studienplaner.ui;

import de.studienplaner.model.Studiengang;
import de.studienplaner.service.BeispielProfil;
import de.studienplaner.service.EinstellungService;
import de.studienplaner.service.EntwurfService;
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
import de.studienplaner.service.PlanerService;
import de.studienplaner.service.StatistikService;
import de.studienplaner.service.StudiengangService;
import de.studienplaner.service.TagesZeilen;
import jakarta.persistence.EntityManagerFactory;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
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
import java.time.ZoneId;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

/**
 * Runde 13 (P5 Leistung): zählbare Ursachen mit dem Beispielprofil (erfundene Daten). Gezählt werden SQL-Abfragen (Hibernate-Statistik) je Einstieg
 * der Oberfläche bzw. des Dienstes; die Grenzen liegen unter dem Stand vor P5 (N+1, mehrfaches Laden) und fangen Rückschritte.
 */
@DataJpaTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({BeispielProfil.class, MaterialplanService.class, NachholenService.class, LernplanService.class, KalenderService.class, JobService.class,
        ModulService.class, FehlversuchService.class, StudiengangService.class, KlausurService.class, EinstellungService.class, ModulbereichService.class,
        PlanerService.class, StatistikService.class, EntwurfService.class, LebenService.class, LeistungP5Test.Uhr.class})
@Tag("ui")
class LeistungP5Test {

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
            return Clock.fixed(Instant.parse("2026-11-26T12:00:00Z"), ZoneId.of("UTC"));
        }
    }

    @Autowired
    private EntityManagerFactory emf;
    @Autowired
    private BeispielProfil beispiel;
    @Autowired
    private StudiengangService studiengangService;
    @Autowired
    private LernplanService lernplan;
    @Autowired
    private KalenderService kalender;
    @Autowired
    private JobService jobService;
    @Autowired
    private ModulService modulService;
    @Autowired
    private KlausurService klausurService;
    @Autowired
    private EinstellungService einstellungService;
    @Autowired
    private StatistikService statistikService;
    @Autowired
    private PlanerService planerService;
    @Autowired
    private LebenService leben;

    @AfterEach
    void aufraeumen() {
        studiengangService.alleProfile().forEach(p -> studiengangService.profilLoeschen(p.getId()));
    }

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

    /** Wie viele SQL-Anweisungen die Arbeit braucht. */
    private long abfragen(Callable<?> arbeit) throws Exception {
        Statistics st = emf.unwrap(SessionFactory.class).getStatistics();
        long vorher = st.getPrepareStatementCount();
        arbeit.call();
        return st.getPrepareStatementCount() - vorher;
    }

    private Studiengang profil(Long id) {
        return studiengangService.alleProfile().stream().filter(p -> p.getId().equals(id)).findFirst().orElseThrow();
    }

    /** Punkt 1: Pläne und bestandene Module im Plan laden die Einheiten, Markierungen und Plan-Module gesammelt statt je Eintrag. */
    @Test
    void lernplanLaedtGesammeltStattJeEintrag() throws Exception {
        Long id = beispiel.anlegen().profilId();
        long plaene = abfragen(() -> lernplan.plaene(id));
        long bestanden = abfragen(() -> lernplan.bestandeneImPlan(id));
        System.out.println("P5 Lernplan: plaene=" + plaene + ", bestandeneImPlan=" + bestanden);
        assertThat(plaene).as("Pläne").isLessThanOrEqualTo(GRENZE_PLAENE);
        assertThat(bestanden).as("bestandene Module im Plan").isLessThanOrEqualTo(GRENZE_BESTANDEN);
    }

    /** Punkt 5: Der Klausur-Planer liest Module und Statistik beim Laden nur einmal. */
    @Test
    void klausurPlanerLaedtModuleUndStatistikEinmal() throws Exception {
        Long id = beispiel.anlegen().profilId();
        Studiengang p = profil(id);
        long n = abfragen(() -> fx(() -> new PlanerSeite(modulService, klausurService, statistikService, studiengangService, planerService, p, x -> { })));
        System.out.println("P5 Planer: " + n);
        assertThat(n).isLessThanOrEqualTo(GRENZE_PLANER);
    }

    /** Punkt 4: Der Monat im Kalender (Raster, Tagesliste, Anstehend) lädt die Einträge einmal. */
    @Test
    void kalenderMonatLaedtEinmal() throws Exception {
        Long id = beispiel.anlegen().profilId();
        Studiengang p = profil(id);
        long n = abfragen(() -> fx(() -> new KalenderAnsicht(kalender, jobService, modulService, klausurService, einstellungService, p, () -> { })));
        System.out.println("P5 Kalender: " + n);
        assertThat(n).isLessThanOrEqualTo(GRENZE_KALENDER);
    }

    /** Punkt 8: Die Finanzseite liest die Buchungen beim Laden nicht mehrfach; das Jahresbrutto rechnet nicht je Job und Monat neu. */
    @Test
    void finanzenUndJahresbruttoLadenEinmal() throws Exception {
        Long id = beispiel.anlegenMitFinanzen().profilId();
        long finanzen = abfragen(() -> fx(() -> new FinanzAnsicht(leben, id)));
        long brutto = abfragen(() -> jobService.bruttoJahr(id, 2026));
        System.out.println("P5 Finanzen: " + finanzen + ", bruttoJahr=" + brutto);
        assertThat(finanzen).as("Finanzseite").isLessThanOrEqualTo(GRENZE_FINANZEN);
        assertThat(brutto).as("Jahresbrutto").isLessThanOrEqualTo(GRENZE_BRUTTO);
    }

    /** Punkt 2: Die Karte „Heute“ im Menü fragt die Überfällig-Liste je Aufbau und je Meldung genau einmal ab; der Knopf zählt dieselbe Liste. */
    @Test
    void karteHeuteRechnetUeberfaelligEinmalJeAufbauUndMeldung() throws Exception {
        Long id = beispiel.anlegen().profilId();
        AtomicInteger ueberfaellig = new AtomicInteger();
        AtomicInteger todos = new AtomicInteger();
        fx(() -> {
            TagesZeilen.TagesZeile eine = kalender.tagesZeilen(id, kalender.heute()).stream().findFirst().orElse(null);
            TagesBox box = new TagesBox(kalender, id, tag -> { }, termin -> { }, new KachelSymbole(kalender, jobService),
                    new TagesBox.Quellen(() -> {
                        todos.incrementAndGet();
                        return List.of();
                    }, x -> { }, () -> {
                        ueberfaellig.incrementAndGet();
                        return eine == null ? List.of() : List.of(eine);
                    }, () -> { }));
            Scene szene = new Scene(new StackPane(box), 1280, 820);
            assertThat(ueberfaellig.get()).as("Aufbau: einmal").isEqualTo(1);
            assertThat(todos.get()).as("Aufbau: einmal").isEqualTo(1);
            assertThat(box.nachholenKnopfFuerTest()).isNotNull();
            assertThat(box.nachholenKnopfFuerTest().isVisible()).as("der Knopf zählt die Liste").isEqualTo(eine != null);
            Fortschrittsmelder.melden();
            assertThat(ueberfaellig.get()).as("Meldung: einmal").isEqualTo(2);
            szene.setRoot(new StackPane());
            return null;
        });
    }

    /** Punkt 3: Nach dem Verlassen des Menüs und dem Löschen des Profils wirft eine Meldung nicht (die Boxen sind abgemeldet). */
    @Test
    void nachProfilLoeschenWirftDieMeldungNicht() throws Exception {
        Long id = beispiel.anlegen().profilId();
        NachholenService nachholen = null;
        Scene[] szene = new Scene[1];
        int vorher = fx(Fortschrittsmelder::angemeldetFuerTest);
        fx(() -> {
            SemesterBox semester = new SemesterBox(studiengangService, nachholen, id, () -> { }, () -> { }, x -> { });
            TagesBox heute = new TagesBox(kalender, id, tag -> { }, termin -> { }, new KachelSymbole(kalender, jobService));
            szene[0] = new Scene(new javafx.scene.layout.VBox(heute, semester), 1280, 820);
            assertThat(Fortschrittsmelder.angemeldetFuerTest()).isGreaterThan(vorher);
            szene[0].setRoot(new StackPane()); // das Menü wird verlassen (Profilwechsel: die Mitte wird ersetzt)
            return null;
        });
        studiengangService.profilLoeschen(id);
        fx(() -> {
            assertThatCode(Fortschrittsmelder::melden).doesNotThrowAnyException();
            assertThat(Fortschrittsmelder.angemeldetFuerTest()).isEqualTo(vorher);
            return null;
        });
    }

    // Grenzen (Beispielprofil, 26.11.2026): vor P5 gemessen Pläne 170, Planer 48, Kalender 64, Finanzen 8, Jahresbrutto 130 Abfragen;
    // nach P5 28, 32, 32, 6, 15. Bestandene im Plan: 7 (das Beispielprofil hat keine; die Grenze fängt nur Rückschritte).
    private static final long GRENZE_PLAENE = 40;
    private static final long GRENZE_BESTANDEN = 10;
    private static final long GRENZE_PLANER = 36;
    private static final long GRENZE_KALENDER = 40;
    private static final long GRENZE_FINANZEN = 6;
    private static final long GRENZE_BRUTTO = 20;
}
