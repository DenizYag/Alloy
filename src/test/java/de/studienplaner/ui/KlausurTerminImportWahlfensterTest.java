package de.studienplaner.ui;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Studiengang;
import de.studienplaner.service.EinstellungService;
import de.studienplaner.service.FehlversuchService;
import de.studienplaner.service.KlausurService;
import de.studienplaner.service.KlausurTerminImportService;
import de.studienplaner.service.KlausurTerminText;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.ModulbereichService;
import de.studienplaner.service.PlanerService;
import de.studienplaner.service.StatistikService;
import de.studienplaner.service.StudiengangService;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollBar;
import javafx.stage.Stage;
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
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Fixes (Oberfläche): Semester-Auswahl im Klausur-Termin-Import, Datumswähler öffnet im ersten erlaubten Monat ohne Wert, Knopf und
 * Beschriftung im Klausur-Planer. Feste Uhr: 10.02.2027 (WiSe 26/27, Prüfungsphase 15.01. bis 31.03.2027).
 */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({KlausurTerminImportService.class, KlausurService.class, ModulService.class, FehlversuchService.class, StudiengangService.class,
        ModulbereichService.class, StatistikService.class, PlanerService.class, EinstellungService.class,
        KlausurTerminImportWahlfensterTest.FesteUhr.class})
@org.junit.jupiter.api.Tag("ui")
class KlausurTerminImportWahlfensterTest {

    private static final boolean TOOLKIT = toolkitStarten();

    private static boolean toolkitStarten() {
        try {
            Platform.startup(() -> { });
            Platform.setImplicitExit(false);
            return true;
        } catch (IllegalStateException schonGestartet) {
            return true;
        } catch (Throwable keinToolkit) {
            return false;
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
    private KlausurTerminImportService dienst;
    @Autowired
    private StudiengangService studiengangService;
    @Autowired
    private KlausurService klausurService;
    @Autowired
    private ModulService modulService;
    @Autowired
    private StatistikService statistikService;
    @Autowired
    private PlanerService planerService;

    private Studiengang profil(String name) {
        return studiengangService.profilAnlegen(name, Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER);
    }

    private static void imFx(Runnable aktion) throws InterruptedException {
        assumeTrue(TOOLKIT, "Kein JavaFX-Toolkit");
        Throwable[] fehler = {null};
        CountDownLatch fertig = new CountDownLatch(1);
        Platform.runLater(() -> {
            try {
                aktion.run();
            } catch (Throwable t) {
                fehler[0] = t;
            } finally {
                fertig.countDown();
            }
        });
        assertThat(fertig.await(120, TimeUnit.SECONDS)).isTrue();
        if (fehler[0] != null) {
            throw new AssertionError(fehler[0]);
        }
    }


    private static String block(String semester) {
        return String.join("\n", semester == null ? "" : "Semester: " + semester, "99-1\t", "Statistik", "(Stat Statistik)",
                "Klausur\tMo, 15. Feb. 2027 09:00-10:30\t");
    }

    @Autowired
    private de.studienplaner.repository.ModulRepository modulRepository;

    // ---------- 1: zwei geplante Versuche auf Wunsch ----------

    @Test
    void beideGeplantLassenLaesstBeideGeplantUndDieWarnungVerschwindetMitDemErgebnis() {
        Studiengang p = profil("Zwei");
        Long m = dienst.modulAnlegen(p.getId(), "Statistik", "Stat", 6);
        modulService.einplanen(m, 1, 1, LocalDate.of(2027, 2, 15), null, null);
        // ohne Wahl: Rückfrage nötig, nichts geändert
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> modulService.einplanen(m, 1, 2, LocalDate.of(2027, 3, 15), null, null, false))
                .isInstanceOf(de.studienplaner.service.GeplantRegel.Bestaetigung.class);
        assertThat(modulService.versuche(m)).hasSize(1);
        modulService.einplanen(m, 1, 2, LocalDate.of(2027, 3, 15), null, null, de.studienplaner.service.GeplantRegel.Wahl.BEIDE_LASSEN);
        assertThat(modulService.versuche(m)).hasSize(2).allMatch(v -> v.ergebnis() == de.studienplaner.model.Versuchsergebnis.GEPLANT);
        assertThat(modulService.zweiGeplantText(m)).isEqualTo("Stat hat 2 geplante Versuche");
        modulService.ergebnisAendern(modulService.versuche(m).get(0).id(), de.studienplaner.model.Versuchsergebnis.NICHT_BESTANDEN, null);
        assertThat(modulService.zweiGeplantText(m)).as("nur noch ein Versuch geplant").isNull();
    }

    @Test
    void dasWahlfensterNenntDreiWegeUndGibtDieWahlZurueck() {
        var vorher = FehlversuchFrage.dreiWege;
        try {
            FehlversuchFrage.dreiWege = t -> de.studienplaner.service.GeplantRegel.Wahl.BEIDE_LASSEN;
            assertThat(FehlversuchFrage.fragen("Text")).isEqualTo(de.studienplaner.service.GeplantRegel.Wahl.BEIDE_LASSEN);
            FehlversuchFrage.dreiWege = t -> null;
            assertThat(FehlversuchFrage.fragen("Text")).as("Abbrechen").isNull();
        } finally {
            FehlversuchFrage.dreiWege = vorher;
        }
        assertThat(de.studienplaner.service.GeplantText.ALTEN_ABSCHLIESSEN).isEqualTo("Alten auf Nicht bestanden setzen");
        assertThat(de.studienplaner.service.GeplantText.BEIDE_LASSEN).isEqualTo("Beide geplant lassen");
        assertThat(de.studienplaner.service.GeplantText.ABBRECHEN).isEqualTo("Abbrechen");
    }

    // ---------- 4: Semester aus dem Text ----------

    @Test
    void dasSemesterAusDemTextIstGewaehltMitAnmerkungSonstGiltDasAktuelle() throws Exception {
        Studiengang p = profil("Semester Text");
        dienst.modulAnlegen(p.getId(), "Statistik", "Stat", 6);
        imFx(() -> {
            KlausurTerminImportAnsicht a = new KlausurTerminImportAnsicht(dienst, p.getId(), () -> { });
            a.textSetzen(block(dienst.kontext(p.getId(), 3).semesterName()));
            a.weiter();
            assertThat(a.semesterFuerTest()).isEqualTo(3);
            assertThat(a.semesterFeldFuerTest().getValue().nr()).isEqualTo(3);
            assertThat(a.semesterNotizSichtbarFuerTest()).isTrue();
            assertThat(a.lookupAll(".import-fehler")).as("kein roter Hinweis mehr").isEmpty();
            a.semesterSetzenFuerTest(2);
            assertThat(a.semesterNotizSichtbarFuerTest()).as("andere Wahl: keine Anmerkung").isFalse();
            assertThat(a.entwurfAlsText()).contains("\"zielSemester\":2");

            KlausurTerminImportAnsicht ohne = new KlausurTerminImportAnsicht(dienst, p.getId(), () -> { });
            ohne.textSetzen("99-1\t\nStatistik\n(Stat Statistik)\nReferat\tk.Terminbuchung\t"); // weder Beschriftung noch Datum
            ohne.weiter();
            assertThat(ohne.semesterFuerTest()).as("ohne Semester im Text gilt das aktuelle").isEqualTo(1);
            assertThat(ohne.semesterNotizSichtbarFuerTest()).isFalse();

            KlausurTerminImportAnsicht fremd = new KlausurTerminImportAnsicht(dienst, p.getId(), () -> { });
            fremd.textSetzen(block("SoSe 40"));
            fremd.weiter();
            assertThat(fremd.semesterFuerTest()).isEqualTo(1);
            assertThat(fremd.lookupAll(".import-warnung").stream().map(n -> ((Label) n).getText()))
                    .containsExactly("Die Beschriftung nennt SoSe 40, die Prüfdaten liegen in WiSe 26/27. Es gilt die Beschriftung (SoSe 40).",
                            "Semester SoSe 40 aus dem Text liegt nicht in deinem Studienverlauf. Wähle ein Semester.");
        });
    }

    // ---------- 5: Spalten der Vorschau ----------

    @Test
    void dieVorschauPasstInsFensterMitSichtbarerStatusUeberschriftUndOhneAuslassungspunkte() throws Exception {
        Studiengang p = profil("Spalten");
        Long m = dienst.modulAnlegen(p.getId(), "Statistik", "Stat", 6);
        var modul = modulRepository.findById(m).orElseThrow();
        modul.setPruefungsform(de.studienplaner.model.Pruefungsform.REFERAT_MUENDLICH);
        modulRepository.save(modul);
        imFx(() -> {
            KlausurTerminImportAnsicht a = new KlausurTerminImportAnsicht(dienst, p.getId(), () -> { });
            javafx.scene.Scene szene = new javafx.scene.Scene(a, 1280, 820);
            a.textSetzen(block(null));
            a.weiter();
            a.applyCss();
            a.layout();
            var tabelle = a.tabelle();
            double summe = tabelle.getColumns().stream().mapToDouble(c -> c.getWidth()).sum();
            System.out.println("MASS6 Spalten " + summe + " Tabelle " + tabelle.getWidth());
            assertThat(summe).as("Spalten gegen Tabellenbreite").isLessThanOrEqualTo(tabelle.getWidth());
            var status = tabelle.getColumns().stream().filter(c -> "Status".equals(c.getText())).findFirst().orElseThrow();
            var kopf = tabelle.lookupAll(".column-header").stream().filter(n -> n.lookupAll(".label").stream()
                    .anyMatch(l -> l instanceof Label la && "Status".equals(la.getText()))).findFirst().orElseThrow();
            var grenzen = kopf.localToScene(kopf.getBoundsInLocal());
            assertThat(grenzen.getMaxX()).as("die Überschrift Status liegt im Tabellenrand")
                    .isLessThanOrEqualTo(tabelle.localToScene(tabelle.getBoundsInLocal()).getMaxX());
            assertThat(status.getWidth()).as("Status bekommt den Rest").isGreaterThan(status.getMinWidth());
            var uhrzeit = tabelle.getColumns().stream().filter(c -> "Uhrzeit".equals(c.getText())).findFirst().orElseThrow();
            assertThat(uhrzeit.getWidth()).as("Uhrzeit schmaler als die früheren 80 px").isLessThan(80);
            for (var n : tabelle.lookupAll(".text")) {
                if (n instanceof javafx.scene.text.Text t) {
                    assertThat(t.getText()).as("keine Textkürzung in der Tabelle").doesNotContain("…");
                }
            }
            for (var form : de.studienplaner.model.Pruefungsform.values()) {
                assertThat(form.getKurzname().length()).isLessThanOrEqualTo(14);
                assertThat(form.getKurzname()).doesNotContain("…");
            }
            var art = tabelle.getColumns().stream().filter(c -> "Art".equals(c.getText())).findFirst().orElseThrow();
            assertThat(art.getWidth()).isGreaterThan(new javafx.scene.text.Text("Referat mündl. ✓").getLayoutBounds().getWidth() + 25);
            assertThat(szene).isNotNull();
        });
    }
}
