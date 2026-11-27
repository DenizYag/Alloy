package de.studienplaner.ui;

import de.studienplaner.model.ArbeitStatus;
import de.studienplaner.service.BeispielProfil;
import de.studienplaner.service.EinstellungService;
import de.studienplaner.service.JobFilter;
import de.studienplaner.service.JobService;
import de.studienplaner.service.KalenderService;
import de.studienplaner.service.LebenService;
import de.studienplaner.service.LernplanService;
import de.studienplaner.service.LifestyleService;
import de.studienplaner.service.LohnAbgleich;
import de.studienplaner.service.MaterialplanService;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.ModulbereichService;
import de.studienplaner.service.StatusDaten;
import de.studienplaner.service.StudiengangService;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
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
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import static de.studienplaner.ui.ImportAblaufTest.imFx;
import static org.assertj.core.api.Assertions.assertThat;

/** Lohneingang in der Arbeit-Statistik und Budgets in den Finanzen, mit dem Beispielprofil (heute 21.11.2026) und erfundenen Werten. */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({BeispielProfil.class, LebenService.class, LifestyleService.class, MaterialplanService.class, LernplanService.class,
        KalenderService.class, JobService.class, ModulService.class, StudiengangService.class, EinstellungService.class,
        ModulbereichService.class, de.studienplaner.service.WunschService.class, de.studienplaner.service.KlausurService.class,
        de.studienplaner.service.FehlversuchService.class, de.studienplaner.service.NachholenService.class,
        de.studienplaner.service.EntwurfService.class, de.studienplaner.service.StatistikService.class,
        de.studienplaner.service.SemesterplanService.class, LohnBudgetUiTest.Uhr.class})
@Tag("ui")
class LohnBudgetUiTest {

    static {
        try {
            Platform.startup(() -> { });
            Platform.setImplicitExit(false);
        } catch (IllegalStateException schonGestartet) {
            // Toolkit läuft schon (anderer UI-Test)
        }
    }

    private static final YearMonth SEPTEMBER = YearMonth.of(2026, 9);

    @TestConfiguration
    static class Uhr {
        @Bean
        @Primary
        Clock feste() {
            return Clock.fixed(Instant.parse("2026-11-21T10:00:00Z"), ZoneId.of("UTC"));
        }
    }

    @Autowired
    private BeispielProfil beispiel;
    @Autowired
    private LebenService leben;
    @Autowired
    private LifestyleService lifestyle;
    @Autowired
    private JobService jobs;

    private static List<Node> alle(Parent p) {
        List<Node> liste = new ArrayList<>();
        for (Node n : p.getChildrenUnmodifiable()) {
            liste.add(n);
            if (n instanceof Parent kind) {
                liste.addAll(alle(kind));
            }
        }
        return liste;
    }

    private static List<String> texte(Parent p) {
        return alle(p).stream().filter(n -> n instanceof Label).map(n -> ((Label) n).getText()).toList();
    }

    @Test
    void statistikZeigtDenEingangLautKontoUndDerLinkMarkiertAlsErhalten() throws Exception {
        Long p = beispiel.anlegenMitFinanzen().profilId();
        Long gehalt = jobs.jobsListe(p).stream().filter(j -> j.name().equals("Beispielhilfskraft")).findFirst().orElseThrow().id();
        List<LohnAbgleich.Eingang> eingaenge = leben.lohnEingaenge(p, SEPTEMBER, JobFilter.ALLE);
        List<LohnAbgleich.Eingang> geklickt = new ArrayList<>();
        imFx(() -> {
            VBox box = TrackerStatistikFelder.monat(jobs.monatsStatistik(p, SEPTEMBER, JobFilter.ALLE), JobFilter.ALLE, null,
                    jobs.kontoGruppen(p, SEPTEMBER, JobFilter.ALLE), eingaenge, geklickt::add);
            assertThat(texte(box)).contains("Eingang laut Konto (Beispielhilfskraft): 01.10. · 1.200,00 €", "Abweichung zum Soll: −185,60 €");
            Label abweichung = (Label) alle(box).stream().filter(n -> n instanceof Label l && l.getText().startsWith("Abweichung")).findFirst()
                    .orElseThrow();
            assertThat(abweichung.getStyleClass()).as("Minus: gedämpftes Rot, dazu das Zeichen").contains("leben-minus");
            Hyperlink link = (Hyperlink) alle(box).stream().filter(n -> n instanceof Hyperlink h && h.getText().equals(LohnAbgleich.ALS_ERHALTEN))
                    .findFirst().orElseThrow();
            link.fire();
            assertThat(geklickt).singleElement().satisfies(e -> assertThat(e.jobId()).isEqualTo(gehalt));
            // ohne Finanzen (leere Liste) steht nichts davon da: dieselbe Statistik wie bisher
            VBox ohne = TrackerStatistikFelder.monat(jobs.monatsStatistik(p, SEPTEMBER, JobFilter.ALLE), JobFilter.ALLE, null,
                    jobs.kontoGruppen(p, SEPTEMBER, JobFilter.ALLE));
            assertThat(texte(ohne)).noneMatch(t -> t != null && t.startsWith("Eingang laut Konto"));
            javafx.scene.Scene szene = new javafx.scene.Scene(box, 318, 2000);
            szene.getStylesheets().add(LohnBudgetUiTest.class.getResource("/studienplaner.css").toExternalForm());
            box.applyCss();
            box.layout();
            assertThat(box.prefHeight(318)).as("Statistik bleibt ohne Bildlauf (wie UiAufbauTest)").isLessThanOrEqualTo(620);
        });
        // der Link der Ansicht nimmt den Weg des Menüs: danach ist September erhalten, mit dem Buchungsdatum
        jobs.monatsStatusMitDatenSetzen(gehalt, SEPTEMBER, ArbeitStatus.ERHALTEN, new StatusDaten(null, null, eingaenge.get(0).datum()));
        assertThat(jobs.monatsDaten(gehalt, SEPTEMBER).erhaltenAm()).isEqualTo(LocalDate.of(2026, 10, 1));
        imFx(() -> {
            VBox box = TrackerStatistikFelder.monat(jobs.monatsStatistik(p, SEPTEMBER, JobFilter.ALLE), JobFilter.ALLE, null,
                    jobs.kontoGruppen(p, SEPTEMBER, JobFilter.ALLE), leben.lohnEingaenge(p, SEPTEMBER, JobFilter.ALLE), e -> { });
            assertThat(alle(box)).as("schon erhalten: kein Link mehr").noneMatch(n -> n instanceof Hyperlink h
                    && h.getText().equals(LohnAbgleich.ALS_ERHALTEN));
            new TermineAnsicht(jobs, p, () -> { }).eingaengeSetzen((m, f) -> leben.lohnEingaenge(p, m, f));
        });
    }

    @Test
    void budgetFensterSpeichertUndDieFinanzseiteZeigtDenStandMitWarnzeichen() throws Exception {
        Long p = beispiel.anlegenMitFinanzen().profilId();
        imFx(() -> {
            BudgetFenster f = BudgetFenster.fuerTest(leben, p, () -> { });
            assertThat(f.hatAenderungen()).isFalse();
            assertThat(f.fehlerFuerTest()).isNull();
            f.feldFuerTest("Essen").setText("viel");
            assertThat(f.fehlerFuerTest()).as("Speichern gesperrt, solange ein Betrag unlesbar ist").isNotNull();
            f.feldFuerTest("Essen").setText("0");
            assertThat(f.fehlerFuerTest()).isNotNull();
            f.feldFuerTest("Essen").setText("60");
            f.feldFuerTest("Miete").setText("600,00");
            assertThat(f.fehlerFuerTest()).isNull();
            assertThat(f.hatAenderungen()).isTrue();
            assertThat(f.speichern()).isTrue();
        });
        assertThat(leben.budgets(p)).containsEntry("Essen", new java.math.BigDecimal("60.00"));
        imFx(() -> {
            FinanzAnsicht seite = new FinanzAnsicht(leben, p);
            assertThat(texte(seite.budgetZeileFuerTest())).contains("⚠ Essen: 64,30 € von 60,00 € (4,30 € drüber)", "Miete: 520,00 € von 600,00 €");
            Label essen = (Label) seite.budgetZeileFuerTest().getChildren().stream()
                    .filter(n -> n instanceof Label l && l.getText().contains("Essen")).findFirst().orElseThrow();
            assertThat(essen.getStyleClass()).contains("leben-minus");
            assertThat(BudgetFenster.fuerTest(leben, p, () -> { }).feldFuerTest("Essen").getText()).isEqualTo("60,00");
        });
        // November (laufender Monat): noch nichts überschritten, kein Satz in der Übersicht
        assertThat(lifestyle.budgetHinweise(p)).isEmpty();
    }
}
