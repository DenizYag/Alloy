package de.studienplaner.ui;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.KalenderArt;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Studiengang;
import de.studienplaner.service.EinstellungService;
import de.studienplaner.service.EntwurfService;
import de.studienplaner.service.FehlversuchService;
import de.studienplaner.service.JobService;
import de.studienplaner.service.KalenderEingabe;
import de.studienplaner.service.KalenderService;
import de.studienplaner.service.KlausurService;
import de.studienplaner.service.LernHeuteText;
import de.studienplaner.service.LernplanService;
import de.studienplaner.service.MaterialplanService;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.ModulbereichService;
import de.studienplaner.service.NachholenService;
import de.studienplaner.service.PlanerService;
import de.studienplaner.service.StatistikService;
import de.studienplaner.service.StudiengangService;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Labeled;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableView;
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
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Nachbesserung 5 (Oberfläche mit Datenbank, Uhr 09.11.2026 16:00): N2 das Fenster "Überfälliges nachholen" mit "Nachholen ab", der Grundzeile und dem Schalter
 * "Tageslimit heute überschreiten", N3 die Bezeichnung "Jedes Semester" in der Tabelle Module, N6 der Profilzähler wird nach dem Beispielprofil neu gezählt.
 */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({MaterialplanService.class, NachholenService.class, LernplanService.class, EntwurfService.class, KalenderService.class, JobService.class, ModulService.class,
        FehlversuchService.class, StudiengangService.class, KlausurService.class, PlanerService.class, StatistikService.class, ModulbereichService.class,
        EinstellungService.class, Nachbesserung5UiTest.Uhr.class})
@Tag("ui")
class Nachbesserung5UiTest {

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
            return Clock.fixed(Instant.parse("2026-11-09T16:00:00Z"), ZoneId.of("UTC"));
        }
    }

    private static final LocalDate HEUTE = LocalDate.of(2026, 11, 9);

    @Autowired
    private NachholenService nachholen;
    @Autowired
    private KalenderService kalender;
    @Autowired
    private ModulService modulService;
    @Autowired
    private ModulbereichService modulbereichService;
    @Autowired
    private KlausurService klausurService;
    @Autowired
    private StatistikService statistikService;
    @Autowired
    private StudiengangService studiengangService;
    @Autowired
    private EinstellungService einstellungService;

    @AfterEach
    void aufraeumen() {
        OptionenAnsicht.frage = Formularbausteine::bestaetigen;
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
        return ergebnis.get(120, TimeUnit.SECONDS);
    }

    private static List<String> texte(Node wurzel) {
        List<Node> alle = new ArrayList<>();
        sammeln(wurzel, alle);
        return alle.stream().filter(n -> n instanceof Labeled).map(n -> ((Labeled) n).getText()).filter(t -> t != null && !t.isBlank()).toList();
    }

    private static void sammeln(Node knoten, List<Node> liste) {
        liste.add(knoten);
        if (knoten instanceof Parent p) {
            p.getChildrenUnmodifiable().forEach(k -> sammeln(k, liste));
        }
    }

    private void einheit(Long profil, Long modul, String titel, LocalDate tag, LocalTime von, LocalTime bis) {
        kalender.eintragAnlegen(profil, new KalenderEingabe(KalenderArt.LERNEINHEIT, titel, modul, null, null, Set.of(tag.getDayOfWeek()), von, bis, tag, tag, null, null, null, null,
                null, null), true);
    }

    // ---------------------------------------------------------------- N2

    @Test
    void n2_dasFensterBietetNachholenAbZeigtDenGrundUndDenSchalterMitWarnung() throws Exception {
        Studiengang p = studiengangService.profilAnlegen("Beispielfach Xi", Abschluss.BACHELOR, 3, 180, 6, 0, 4, Semesterlage.WINTER);
        Long alpha = modulService.modulAnlegen(p.getId(), "Beispielmodul Alpha", 6, 3, null, Semesterlage.BEIDE, false, null).id();
        Long beta = modulService.modulAnlegen(p.getId(), "Beispielmodul Beta", 6, 3, null, Semesterlage.BEIDE, false, null).id();
        modulService.einplanen(alpha, 3, 1, LocalDate.of(2027, 2, 10), LocalTime.of(9, 0), "H1");
        modulService.einplanen(beta, 3, 1, LocalDate.of(2027, 2, 10), LocalTime.of(14, 0), "H2");
        einheit(p.getId(), alpha, "Beispielwiederholung Eins", HEUTE, LocalTime.of(9, 0), LocalTime.of(11, 30));
        einheit(p.getId(), alpha, "Beispielwiederholung Zwei", HEUTE, LocalTime.of(12, 30), LocalTime.of(15, 0));
        einheit(p.getId(), beta, "Beispielwiederholung Beta", HEUTE.minusDays(1), LocalTime.of(9, 0), LocalTime.of(10, 30));

        fx(() -> {
            NachholenDialog dialog = NachholenDialog.zeigen(null, nachholen, p.getId(), () -> { });
            try {
                assertThat(dialog.abWahlFuerTest().getItems()).containsExactly(NachholenService.Ab.values());
                assertThat(dialog.abWahlFuerTest().getValue()).as("Standard: Heute").isEqualTo(NachholenService.Ab.HEUTE);
                assertThat(dialog.limitFuerTest().isSelected()).as("Standard: aus").isFalse();
                assertThat(texte(dialog.wurzelFuerTest())).contains(LernHeuteText.AB_TITEL, LernHeuteText.LIMIT_SCHALTER);
                assertThat(dialog.grundFuerTest()).isEqualTo("⚠ Heute ist kein Platz mehr: Tageslimit erreicht.");
                assertThat(dialog.zeilenFuerTest().get(0).neu().datum()).isAfter(HEUTE);

                dialog.limitFuerTest().fire(); // Tageslimit heute überschreiten: An
                assertThat(dialog.zeilenFuerTest().get(0).neu().datum()).as("jetzt heute").isEqualTo(HEUTE);
                assertThat(dialog.zeilenFuerTest().get(0).limitUeberschritten()).isTrue();
                assertThat(dialog.limitWarnungFuerTest()).isEqualTo("⚠ 1 Einheit liegt über dem Tageslimit." /* Lauf Regeln-Anzeigen: gilt für jede Wahl */);
                assertThat(dialog.grundFuerTest()).as("alles liegt heute").isEmpty();

                dialog.abWahlFuerTest().setValue(NachholenService.Ab.MORGEN);
                assertThat(dialog.limitFuerTest().isSelected()).as("Lauf Regeln-Anzeigen: der Schalter bleibt an, er gilt für jede Wahl").isTrue();
                assertThat(dialog.zeilenFuerTest().get(0).neu().datum()).isAfterOrEqualTo(HEUTE.plusDays(1));
                assertThat(dialog.grundFuerTest()).isEmpty();
                assertThat(dialog.limitWarnungFuerTest()).isEmpty();

                dialog.abWahlFuerTest().setValue(NachholenService.Ab.IN_1_WOCHE);
                assertThat(dialog.zeilenFuerTest().get(0).neu().datum()).isAfterOrEqualTo(HEUTE.plusDays(7));
                assertThat(SeitenPruefung.gekuerzt(dialog.wurzelFuerTest())).as("kein … im Fenster").isEmpty();
            } finally {
                dialog.fensterFuerTest().close();
            }
            return null;
        });
    }

    // ---------------------------------------------------------------- N3

    @Test
    void n3_dieSpalteAngebotenUndDieSeiteNennenJedesSemesterNieBeideSemester() throws Exception {
        Studiengang p = studiengangService.profilAnlegen("Beispielfach Omega", Abschluss.BACHELOR, 3, 180, 6, 0, 4, Semesterlage.WINTER);
        modulService.modulAnlegen(p.getId(), "Beispielmodul Jedes", 6, 1, null, Semesterlage.BEIDE, false, null);
        modulService.modulAnlegen(p.getId(), "Beispielmodul Winter", 6, 1, null, Semesterlage.WINTER, false, null);
        modulService.modulAnlegen(p.getId(), "Beispielmodul Sommer", 6, 1, null, Semesterlage.SOMMER, false, null);

        fx(() -> {
            ModulAnsicht ansicht = new ModulAnsicht(modulService, klausurService, modulbereichService, statistikService, p);
            SeitenPruefung.pruefe("Module", ansicht);
            TableView<?> tabelle = ansicht.tabelleFuerTest();
            List<String> zellen = new ArrayList<>();
            for (Node n : tabelle.lookupAll(".table-cell")) {
                if (n instanceof TableCell<?, ?> z && z.getTableColumn() != null && "Angeboten".equals(z.getTableColumn().getText()) && !z.isEmpty()) {
                    zellen.add(z.getText());
                }
            }
            assertThat(zellen).containsExactlyInAnyOrder("Jedes Semester", "Nur WiSe", "Nur SoSe");
            assertThat(texte(ansicht)).as("nirgends mehr \"Beide Semester\"").noneMatch(t -> t.contains("Beide Semester"));
            return null;
        });
    }

    // ---------------------------------------------------------------- N6

    private static final class Aktion implements OptionenAnsicht.BeispielAktion {
        Optional<Long> vorhanden = Optional.empty();
        Optional<String> fehler = Optional.empty();

        @Override
        public Optional<Long> vorhanden() {
            return vorhanden;
        }

        @Override
        public Optional<String> anlegen() {
            return fehler;
        }

        @Override
        public Optional<String> loeschen() {
            return fehler;
        }
    }

    @Test
    void n6_nachAnlegenUndLoeschenZaehltDerProfilZaehlerNeuNachEinemFehlerNicht() throws Exception {
        Studiengang p = studiengangService.profilAnlegen("Beispielfach Psi", Abschluss.BACHELOR, 3, 180, 6, 0, 4, Semesterlage.WINTER);
        fx(() -> {
            AtomicInteger gezaehlt = new AtomicInteger();
            Aktion aktion = new Aktion();
            OptionenAnsicht ansicht = new OptionenAnsicht(einstellungService, p.getId());
            ansicht.beispielSetzen(aktion, gezaehlt::incrementAndGet);
            new StackPane(ansicht, Sprechblase.installieren());
            OptionenAnsicht.frage = (titel, text, ja) -> true;

            ansicht.beispielAnlegenFuerTest().fire();
            assertThat(gezaehlt.get()).as("nach dem Anlegen").isEqualTo(1);

            aktion.vorhanden = Optional.of(p.getId() + 1000);
            ansicht.beispielLoeschenFuerTest().fire();
            assertThat(gezaehlt.get()).as("nach dem Löschen").isEqualTo(2);

            aktion.fehler = Optional.of("Die Sicherung ist nicht gelungen. Es wurde nichts geändert.");
            ansicht.beispielAnlegenFuerTest().fire();
            assertThat(gezaehlt.get()).as("nach einem Fehler ändert sich nichts, also zählt auch nichts neu").isEqualTo(2);
            return null;
        });
    }

    @Test
    void n6_derZaehlerZaehltDasBeispielprofilMitWieDieProfilliste() {
        studiengangService.profilAnlegen("Beispielfach Chi", Abschluss.BACHELOR, 3, 180, 6, 0, 4, Semesterlage.WINTER);
        studiengangService.profilAnlegen("Beispielfach Phi", Abschluss.BACHELOR, 3, 180, 6, 0, 4, Semesterlage.WINTER);
        int vorher = studiengangService.alleProfile().size();

        studiengangService.profilAnlegen(new de.studienplaner.service.ProfilEingabe("Beispielstudium Informatik", Abschluss.BACHELOR, 3, 180, 6, 0, 4, Semesterlage.WINTER,
                de.studienplaner.service.BeispielProfil.NUTZER, de.studienplaner.service.BeispielProfil.HOCHSCHULE, null, null, null, null));

        assertThat(studiengangService.alleProfile()).as("Zähler = Liste: das Beispielprofil zählt mit").hasSize(vorher + 1);
    }
}
