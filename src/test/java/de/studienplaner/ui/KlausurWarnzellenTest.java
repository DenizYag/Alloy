package de.studienplaner.ui;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Modul;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Studiengang;
import de.studienplaner.model.Versuchsergebnis;
import de.studienplaner.repository.ModulRepository;
import de.studienplaner.service.KlausurGruppen;
import de.studienplaner.service.KlausurService;
import de.studienplaner.service.KlausurTerminPlan;
import de.studienplaner.service.ModulEingabe;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.StudiengangService;
import de.studienplaner.service.VoraussetzungenEingabe;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.TableCell;
import javafx.scene.layout.StackPane;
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
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Klausurübersicht (1280 x 820, gerendert): Bei jeder Warnart wird genau die Zelle markiert (orange, Pseudoklasse {@code warnfeld}), in der das
 * Problem liegt. Je Warnart ein Fall mit erfundenen Daten. Fester Tag: 10.02.2027 (Wintersemester 2026/27, heutiges Semester 3).
 */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({ModulService.class, de.studienplaner.service.FehlversuchService.class, StudiengangService.class, KlausurService.class,
        de.studienplaner.service.PlanerService.class, de.studienplaner.service.StatistikService.class,
        de.studienplaner.service.ModulbereichService.class, de.studienplaner.service.EinstellungService.class,
        KlausurWarnzellenTest.FesteUhr.class})
@Tag("ui")
class KlausurWarnzellenTest {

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
            return Clock.fixed(Instant.parse("2027-02-10T12:00:00Z"), ZoneId.of("UTC"));
        }
    }

    @Autowired
    private StudiengangService studiengangService;
    @Autowired
    private ModulService modulService;
    @Autowired
    private KlausurService klausurService;
    @Autowired
    private ModulRepository modulRepository;
    @Autowired
    private org.springframework.transaction.PlatformTransactionManager transaktionen;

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

    private static final LocalDate IN_S3 = LocalDate.of(2027, 3, 1);
    private static final LocalDate VORBEI_IN_S3 = LocalDate.of(2027, 2, 1);

    private Long modul(Studiengang p, String name) {
        return modulService.modulAnlegen(p.getId(), name, 6, null, null, Semesterlage.BEIDE, false, null).id();
    }

    private Long einplanen(Long modulId, int semester, int termin) {
        modulService.einplanen(modulId, semester, termin);
        return modulService.versuche(modulId).stream().filter(v -> v.semester() != null && v.semester() == semester && v.terminNr() == termin)
                .findFirst().orElseThrow().id();
    }

    /** Baut das Profil (heute Semester 3) mit dem Fall und gibt die Spalten zurück, deren Zelle in der Zeile des Falls markiert ist. */
    private List<String> markiert(Function<Studiengang, Long> fall, int zeilenSemester) throws Exception {
        Studiengang p = studiengangService.profilAnlegen("Beispielfach Omega", Abschluss.BACHELOR, 3, 180, 6, 0, 4, Semesterlage.WINTER);
        fall.apply(p);
        return fx(() -> {
            KlausurAnsicht ansicht = new KlausurAnsicht(klausurService, modulService, p);
            StackPane huelle = new StackPane(ansicht);
            Scene szene = new Scene(huelle, SeitenPruefung.BREITE, SeitenPruefung.HOEHE);
            szene.getStylesheets().add(KlausurWarnzellenTest.class.getResource("/studienplaner.css").toExternalForm());
            for (int i = 0; i < 4; i++) {
                huelle.applyCss();
                huelle.layout();
            }
            TreeSet<String> spalten = new TreeSet<>();
            int zeilen = 0;
            for (Node n : ansicht.lookupAll(".table-cell")) {
                TableCell<?, ?> zelle = (TableCell<?, ?>) n;
                if (zelle.getTableRow() == null || !(zelle.getTableRow().getItem() instanceof KlausurGruppen.Eintrag e) || e.istKopf()
                        || e.zeile().semester() == null || e.zeile().semester() != zeilenSemester) {
                    continue;
                }
                zeilen++;
                if (zelle.getPseudoClassStates().contains(Formularbausteine.WARNFELD)) {
                    spalten.add(Formularbausteine.spaltenTitel(zelle.getTableColumn()));
                }
            }
            assertThat(zeilen).as("die Zeile des Falls ist gerendert").isPositive();
            return new ArrayList<>(spalten);
        });
    }

    @Test
    void jedeWarnartMarkiertGenauDieZelleInDerDasProblemLiegt() throws Exception {
        List<String> ist = new ArrayList<>();

        // 1. Semester vorbei, aber es fehlt das Ergebnis -> Ergebnis
        ist.add("Semester vorbei: " + markiert(p -> einplanen(modul(p, "A1"), 1, 1), 1));
        // 2. Ergebnis eingetragen, Semester hat noch nicht begonnen: steht in der Klausurübersicht nicht als Warnung
        ist.add("Ergebnis vor Semester: " + markiert(p -> {
            Long v = einplanen(modul(p, "A2"), 4, 1);
            modulService.ergebnisAendern(v, Versuchsergebnis.NICHT_BESTANDEN, null);
            return v;
        }, 4));
        // 3. Voraussetzung fehlt -> Modul
        ist.add("Voraussetzung fehlt: " + markiert(p -> {
            Long basis = modul(p, "Basis");
            Long folge = modul(p, "A3");
            Long v = einplanen(folge, 3, 1); // erst einplanen, dann die Voraussetzung eintragen (sonst lässt die App das Einplanen nicht zu)
            modulService.modulAendern(folge, new ModulEingabe("A3", 6, 1, null, Semesterlage.BEIDE, false, null, null, null, null, null,
                    new VoraussetzungenEingabe(List.of(List.of(basis)), null)));
            return v;
        }, 3));
        // 4. Geplant, aber ein späteres Semester hat schon ein Ergebnis -> Ergebnis
        ist.add("Später Ergebnis: " + markiert(p -> {
            Long m = modul(p, "A4");
            Long v = einplanen(m, 3, 1);
            Long spaeter = einplanen(m, 4, 1);
            // Altdaten: Die App ordnet den früheren Versuch beim Eintragen neu, hier bleibt er geplant (direkt in der Datenbank gesetzt).
            new TransactionTemplate(transaktionen).executeWithoutResult(s -> modulRepository.findById(m).orElseThrow().getVersuche()
                    .stream().filter(x -> x.getId().equals(spaeter)).findFirst().orElseThrow()
                    .setErgebnis(Versuchsergebnis.NICHT_BESTANDEN));
            return v;
        }, 3));
        // 5. Das Modul ist schon bestanden, der Versuch ist nicht nötig -> Versuch
        ist.add("Schon bestanden: " + markiert(p -> {
            Long m = modul(p, "A5");
            Long fruehe = einplanen(m, 2, 1);
            Long v = einplanen(m, 3, 1);
            // Altdaten: Die App löscht den späteren geplanten Versuch beim Bestehen, hier bleibt er stehen (direkt in der Datenbank gesetzt).
            new TransactionTemplate(transaktionen).executeWithoutResult(s -> {
                de.studienplaner.model.Versuch alt = modulRepository.findById(m).orElseThrow().getVersuche().stream()
                        .filter(x -> x.getId().equals(fruehe)).findFirst().orElseThrow();
                alt.setErgebnis(Versuchsergebnis.BESTANDEN);
                alt.setNote(2.0);
            });
            return v;
        }, 3));
        // 6. Alle Versuche verbraucht -> Versuch (Altdaten: das Modul erlaubt nur einen Versuch, der erste ist durchgefallen)
        ist.add("Versuche verbraucht: " + markiert(p -> {
            Long m = modul(p, "A6");
            modulService.ergebnisAendern(einplanen(m, 1, 1), Versuchsergebnis.NICHT_BESTANDEN, null);
            Long v = einplanen(m, 3, 1);
            Modul entity = modulRepository.findById(m).orElseThrow();
            entity.setMaxVersuche(1);
            modulRepository.save(entity);
            return v;
        }, 3));
        // 7. Termin vorbei, kein Ergebnis -> Ergebnis
        ist.add("Termin vorbei: " + markiert(p -> {
            Long v = einplanen(modul(p, "A7"), 3, 1);
            klausurService.terminSetzen(v, VORBEI_IN_S3, LocalTime.of(9, 0), null);
            return v;
        }, 3));
        // 8. Noch geplant, aber ein anderer geplanter Termin liegt früher -> Termin
        ist.add("Früherer Termin: " + markiert(p -> {
            Long m = modul(p, "A8");
            Long t1 = einplanen(m, 3, 1);
            Long t2 = einplanen(m, 3, 2);
            klausurService.terminSetzen(t1, IN_S3, LocalTime.of(9, 0), null);
            klausurService.terminSetzen(t2, IN_S3.minusDays(10), LocalTime.of(9, 0), null);
            return t2;
        }, 3));
        // 9. Termin noch nicht eingetragen (Hinweis aus dem Import) -> Datum
        ist.add("Termin selbst beantragen: " + markiert(p -> {
            Long m = modul(p, "A9");
            Long v = einplanen(m, 3, 1);
            modulService.kommentarAendern(m, v, KlausurTerminPlan.OHNE_TERMIN);
            return v;
        }, 3));
        // 10. Datum nicht in der Prüfungsphase des Semesters -> Datum
        ist.add("Datum außerhalb der Phase: " + markiert(p -> {
            Long m = modul(p, "A10");
            Long v = einplanen(m, 3, 1);
            klausurService.terminSetzen(v, IN_S3, LocalTime.of(9, 0), null);
            modulService.planungVerschieben(m, 3, 4);
            return v;
        }, 4));
        // 11. Keine Uhrzeit: keine Warnung mehr (A2-B3)
        ist.add("Keine Uhrzeit: " + markiert(p -> {
            Long v = einplanen(modul(p, "A11"), 3, 1);
            klausurService.terminSetzen(v, IN_S3, null, null);
            return v;
        }, 3));

        assertThat(String.join("\n", ist)).isEqualTo(String.join("\n",
                "Semester vorbei: [Ergebnis]",
                "Ergebnis vor Semester: []",
                "Voraussetzung fehlt: [Modul]",
                "Später Ergebnis: [Ergebnis]",
                "Schon bestanden: [Versuch]",
                "Versuche verbraucht: [Versuch]",
                "Termin vorbei: [Ergebnis]",
                "Früherer Termin: [Termin]",
                "Termin selbst beantragen: [Datum]",
                "Datum außerhalb der Phase: [Datum]",
                "Keine Uhrzeit: []"));
    }
}
