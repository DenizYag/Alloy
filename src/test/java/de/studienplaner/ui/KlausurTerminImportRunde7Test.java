package de.studienplaner.ui;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Studiengang;
import de.studienplaner.service.EinstellungService;
import de.studienplaner.service.FehlversuchService;
import de.studienplaner.service.KlausurService;
import de.studienplaner.service.KlausurTerminImportService;
import de.studienplaner.service.KlausurTerminImportService.ModulWahl;
import de.studienplaner.service.KlausurTerminPlan;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.ModulbereichService;
import de.studienplaner.service.PlanerService;
import de.studienplaner.service.StatistikService;
import de.studienplaner.service.StudiengangService;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TableCell;
import javafx.scene.paint.Color;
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
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Fixes Runde 7: Das Semester aus dem Text ist schon in Stufe 1 gewählt (alle Schreibweisen, Zuordnung über das Kalenderhalbjahr), das aktuelle
 * Semester ist nur markiert; ein unbekanntes Modul steht als grauer, nicht wählbarer Eintrag im Dropdown. Feste Uhr: 10.02.2027 (WiSe 26/27),
 * das aktuelle Fachsemester ist 3, also ist 1 = WiSe 25/26 und 2 = SoSe 26. Alle Daten sind erfunden.
 */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({KlausurTerminImportService.class, KlausurService.class, ModulService.class, FehlversuchService.class, StudiengangService.class,
        ModulbereichService.class, StatistikService.class, PlanerService.class, EinstellungService.class,
        KlausurTerminImportRunde7Test.FesteUhr.class})
@org.junit.jupiter.api.Tag("ui")
class KlausurTerminImportRunde7Test {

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

    private Studiengang profil(String name) {
        Studiengang p = studiengangService.profilAnlegen(name, Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER);
        studiengangService.aktuellesSemesterSetzen(p.getId(), 3);
        return p;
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

    private static String block(String semesterZeilen, String kuerzel) {
        return String.join("\n", semesterZeilen, "99-1\t", "Ganz Anderer Name", "(" + kuerzel + " Ganz Anderer Name)", "Klausur\tMo, 15. Feb. 2027 09:00-10:30\t");
    }

    private static String markiert(KlausurTerminImportAnsicht a) {
        var box = a.semesterFeldFuerTest();
        return box.getConverter().toString(box.getItems().stream().filter(w -> w.aktuell()).findFirst().orElseThrow());
    }

    // ---------- 1: Semester aus dem Text ----------

    @Test
    void jedeSchreibweiseWaehltSchonInStufeEinsDasPassendeSemester() throws Exception {
        Studiengang p = profil("Semester Formen");
        dienst.modulAnlegen(p.getId(), "Ein Modul", "EM", 6);
        String[][] formen = {{"WiSe 25/26", "1"}, {"WS 25/26", "1"}, {"Wintersemester 2025/26", "1"}, {"WiSe 2025/2026", "1"},
                {"SoSe 26", "2"}, {"SS 26", "2"}, {"SoSe 2026", "2"}, {"Sommersemester 2026", "2"}, {"WiSe 26/27", "3"}, {"SoSe 27", "4"}};
        imFx(() -> {
            for (String[] form : formen) {
                int erwartet = Integer.parseInt(form[1]);
                KlausurTerminImportAnsicht a = new KlausurTerminImportAnsicht(dienst, p.getId(), () -> { });
                a.textSetzen(block("Semester:\n" + form[0], "EM"));
                a.nurLesenFuerTest();
                assertThat(a.semesterFuerTest()).as("Stufe 1: " + form[0]).isEqualTo(erwartet);
                assertThat(a.semesterFeldFuerTest().getValue().nr()).as("Feld: " + form[0]).isEqualTo(erwartet);
                assertThat(a.semesterNotizSichtbarFuerTest()).as("Anmerkung: " + form[0]).isTrue();
                assertThat(a.semesterHinweiseFuerTest()).as("kein Hinweis zum Studienverlauf: " + form[0]).noneMatch(t -> t.contains("Studienverlauf"));
                a.weiter();
                assertThat(a.semesterFuerTest()).as("Vorschau: " + form[0]).isEqualTo(erwartet);
                assertThat(a.semesterFeldFuerTest().getValue().nr()).isEqualTo(erwartet);
                assertThat(a.semesterNotizSichtbarFuerTest()).isTrue();
            }
        });
    }

    @Test
    void dasAktuelleSemesterIstNurMarkiertNichtGewaehltWennDerTextEinAnderesNennt() throws Exception {
        Studiengang p = profil("Semester Marke");
        dienst.modulAnlegen(p.getId(), "Ein Modul", "EM", 6);
        imFx(() -> {
            KlausurTerminImportAnsicht a = new KlausurTerminImportAnsicht(dienst, p.getId(), () -> { });
            assertThat(a.semesterFuerTest()).as("vor dem Einfügen gilt das aktuelle").isEqualTo(3);
            a.textSetzen(block("Semester:\nWS 25/26", "EM"));
            a.nurLesenFuerTest();
            assertThat(markiert(a)).endsWith("(aktuell)");
            assertThat(a.semesterFeldFuerTest().getValue().aktuell()).isFalse();
            assertThat(a.semesterFeldFuerTest().getItems().stream().filter(w -> w.aktuell()).count()).isEqualTo(1);
            assertThat(a.semesterFeldFuerTest().getItems().stream().filter(w -> !w.aktuell())
                    .allMatch(w -> !a.semesterFeldFuerTest().getConverter().toString(w).contains("(aktuell)"))).isTrue();
            a.weiter();
            assertThat(a.semesterFuerTest()).isEqualTo(1);
        });
    }

    @Test
    void ohneSemesterImTextGiltDasAktuelleOhneAnmerkungUndEineEigeneWahlBleibt() throws Exception {
        Studiengang p = profil("Semester Ohne");
        dienst.modulAnlegen(p.getId(), "Ein Modul", "EM", 6);
        imFx(() -> {
            KlausurTerminImportAnsicht a = new KlausurTerminImportAnsicht(dienst, p.getId(), () -> { });
            // ohne Beschriftung und ohne Datum gibt es kein Textsemester (die Zeile ist "k.Terminbuchung")
            a.textSetzen("99-1\t\nGanz Anderer Name\n(EM Ganz Anderer Name)\nReferat\tk.Terminbuchung\t");
            a.nurLesenFuerTest();
            assertThat(a.semesterFuerTest()).isEqualTo(3);
            assertThat(a.semesterNotizSichtbarFuerTest()).isFalse();
            a.semesterSetzenFuerTest(2); // eigene Wahl in Stufe 1
            a.weiter();
            assertThat(a.semesterFuerTest()).as("die Vorschau überschreibt eine eigene Wahl nicht").isEqualTo(2);
            assertThat(a.semesterNotizSichtbarFuerTest()).isFalse();
        });
    }

    @Test
    void einSemesterAusserhalbDesStudienverlaufsZeigtDenOrangenHinweisUndLaesstDasAktuelleGewaehlt() throws Exception {
        Studiengang p = profil("Semester Fremd");
        dienst.modulAnlegen(p.getId(), "Ein Modul", "EM", 6);
        imFx(() -> {
            KlausurTerminImportAnsicht a = new KlausurTerminImportAnsicht(dienst, p.getId(), () -> { });
            a.textSetzen(block("Semester:\nSS 40", "EM"));
            a.nurLesenFuerTest();
            assertThat(a.semesterFuerTest()).isEqualTo(3);
            assertThat(a.semesterNotizSichtbarFuerTest()).isFalse();
            a.weiter();
            assertThat(a.semesterFuerTest()).isEqualTo(3);
            assertThat(a.semesterHinweiseFuerTest()).containsExactly(
                    "Die Beschriftung nennt SoSe 40, die Prüfdaten liegen in WiSe 26/27. Es gilt die Beschriftung (SoSe 40).",
                    "Semester SoSe 40 aus dem Text liegt nicht in deinem Studienverlauf. Wähle ein Semester.");
        });
    }

    @Test
    void derEntwurfSpeichertWahlUndHerkunft() throws Exception {
        Studiengang p = profil("Semester Entwurf");
        dienst.modulAnlegen(p.getId(), "Ein Modul", "EM", 6);
        imFx(() -> {
            KlausurTerminImportAnsicht a = new KlausurTerminImportAnsicht(dienst, p.getId(), () -> { });
            a.textSetzen(block("Semester:\nSS 26", "EM"));
            a.weiter();
            String daten = a.entwurfAlsText();
            assertThat(daten).contains("\"zielSemester\":2").contains("SoSe 26");
            KlausurTerminImportAnsicht neu = new KlausurTerminImportAnsicht(dienst, p.getId(), () -> { });
            neu.entwurfLaden(daten, 1);
            assertThat(neu.semesterFuerTest()).isEqualTo(2);
            assertThat(neu.semesterNotizSichtbarFuerTest()).as("Herkunft: aus dem Text").isTrue();
            neu.semesterSetzenFuerTest(3);
            assertThat(neu.semesterNotizSichtbarFuerTest()).isFalse();
        });
    }

    // ---------- 2: Modul nicht gefunden ----------

    @SuppressWarnings("unchecked")
    private static TableCell<?, ?> modulZelle(KlausurTerminImportAnsicht a) {
        return a.tabelle().lookupAll(".table-cell").stream().filter(n -> n instanceof TableCell<?, ?> c && c.getTableColumn() != null
                && "Modul".equals(c.getTableColumn().getText()) && c.getGraphic() instanceof ComboBox).map(n -> (TableCell<?, ?>) n)
                .findFirst().orElseThrow();
    }

    @SuppressWarnings("unchecked")
    private static ComboBox<ModulWahl> box(TableCell<?, ?> zelle) {
        return (ComboBox<ModulWahl>) zelle.getGraphic();
    }

    private static double kontrast(Color a, Color b) {
        double la = leuchtdichte(a);
        double lb = leuchtdichte(b);
        return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
    }

    private static double leuchtdichte(Color c) {
        double[] k = {c.getRed(), c.getGreen(), c.getBlue()};
        for (int i = 0; i < 3; i++) {
            k[i] = k[i] <= 0.03928 ? k[i] / 12.92 : Math.pow((k[i] + 0.055) / 1.055, 2.4);
        }
        return 0.2126 * k[0] + 0.7152 * k[1] + 0.0722 * k[2];
    }

    @Test
    void einUnbekanntesModulStehtGrauUndNichtWaehlbarImDropdownDieZelleIstRotUndDerGrundStehtDa() throws Exception {
        Studiengang p = profil("Modul Unbekannt");
        Long vorhanden = dienst.modulAnlegen(p.getId(), "Ein Modul", "EM", 6);
        KlausurTerminImportAnsicht[] ansicht = new KlausurTerminImportAnsicht[1];
        imFx(() -> {
            ansicht[0] = new KlausurTerminImportAnsicht(dienst, p.getId(), () -> { });
            Scene szene = new Scene(ansicht[0], 1280, 820);
            szene.getStylesheets().add(KlausurTerminImportRunde7Test.class.getResource("/studienplaner.css").toExternalForm());
            ansicht[0].textSetzen(block("", "UNBEK"));
            ansicht[0].weiter();
            ansicht[0].applyCss();
            ansicht[0].layout();
            TableCell<?, ?> zelle = modulZelle(ansicht[0]);
            ComboBox<ModulWahl> box = box(zelle);
            // erster Eintrag: das Kürzel aus dem Text, ohne Id, vorgewählt; danach die vorhandenen Module und "Neues Modul anlegen"
            assertThat(box.getItems().get(0).kurz()).isEqualTo("UNBEK");
            assertThat(box.getItems().get(0).id()).isNull();
            assertThat(box.getValue()).isSameAs(box.getItems().get(0));
            assertThat(box.getItems()).extracting(ModulWahl::kurz).containsExactly("UNBEK", "EM", "Neues Modul anlegen");
            // Zelle in der Liste: grau, kursiv (Klasse), deaktiviert; Kontrast mindestens 4,5 : 1 auf Weiß
            ListView<ModulWahl> liste = new ListView<>(box.getItems());
            ListCell<ModulWahl> listenZelle = box.getCellFactory().call(liste);
            listenZelle.updateListView(liste);
            listenZelle.updateIndex(0);
            assertThat(listenZelle.getText()).isEqualTo("UNBEK (nicht angelegt)");
            assertThat(listenZelle.isDisable()).isTrue();
            assertThat(listenZelle.getStyleClass()).contains("auswahl-platzhalter");
            ListCell<ModulWahl> zweite = box.getCellFactory().call(liste);
            zweite.updateListView(liste);
            zweite.updateIndex(1);
            assertThat(zweite.isDisable()).isFalse();
            assertThat(zweite.getStyleClass()).doesNotContain("auswahl-platzhalter");
            Scene hell = new Scene(new javafx.scene.layout.StackPane(listenZelle), 200, 40);
            hell.getStylesheets().add(KlausurTerminImportRunde7Test.class.getResource("/studienplaner.css").toExternalForm());
            listenZelle.applyCss();
            // Runde 10 (Anforderung geändert): dunkles Design; Grund ist die Platzhalter-Fläche (-token-hover) und die Liste (-token-flaeche) statt Weiß
            assertThat(kontrast((Color) listenZelle.getTextFill(), Tokenfarbe.von("-token-hover"))).as("Kontrast Platzhalter").isGreaterThanOrEqualTo(4.5);
            assertThat(kontrast((Color) listenZelle.getTextFill(), Tokenfarbe.von("-token-flaeche"))).as("Kontrast Platzhalter auf der Liste").isGreaterThanOrEqualTo(4.5);
            // Knopfzelle zeigt dasselbe grau, auch wenn die Auswahl zu ist
            assertThat(box.getButtonCell().getStyleClass()).contains("auswahl-platzhalter");
            // rot umrandet, ⚠ (Fehler vorhanden), Grund als Tooltip und unter "Übernehmen"
            String grund = KlausurTerminPlan.keinModul("UNBEK");
            assertThat(grund).isEqualTo("Modul UNBEK existiert nicht. Lege es mit 'Neues Modul anlegen' an oder wähle ein anderes Modul.");
            assertThat(FehlerZelle.hat(zelle)).isTrue();
            assertThat(box.getTooltip().getText()).isEqualTo(grund);
            assertThat(ansicht[0].ergebnisse().get(0).modulFehler()).isEqualTo(grund);
            assertThat(FehlerkonzeptHilfe.grau(ansicht[0].fuss().weiter().knopf())).isTrue();
            assertThat(ansicht[0].fuss().weiter().grund()).contains(grund);
            ansicht[0].fuss().weiter().knopf().fire(); // der Klick zeigt den Grund (ohne Blasenebene im Statusband)
            assertThat(Statusband.letzterText()).contains(grund);
            // Wahl eines vorhandenen Moduls: wie ein Klick im Dropdown
            box.setValue(box.getItems().get(1));
        });
        imFx(() -> {
            ansicht[0].applyCss();
            ansicht[0].layout();
            assertThat(ansicht[0].zeilenFuerTest().get(0).modulId).isEqualTo(vorhanden);
            TableCell<?, ?> zelle = modulZelle(ansicht[0]);
            assertThat(FehlerZelle.hat(zelle)).as("Fehler weg").isFalse();
            assertThat(ansicht[0].ergebnisse().get(0).modulFehler()).isNull();
            assertThat(box(zelle).getItems()).extracting(ModulWahl::kurz).containsExactly("EM", "Neues Modul anlegen");
            assertThat(box(zelle).getValue().kurz()).isEqualTo("EM");
            assertThat(String.valueOf(ansicht[0].fuss().weiter().grund())).doesNotContain("existiert nicht");
        });
    }

    @Test
    void nachDemAnlegenDesModulsIstDerFehlerWeg() throws Exception {
        Studiengang p = profil("Modul Anlegen");
        KlausurTerminImportAnsicht[] ansicht = new KlausurTerminImportAnsicht[1];
        imFx(() -> {
            ansicht[0] = new KlausurTerminImportAnsicht(dienst, p.getId(), () -> { });
            ansicht[0].textSetzen(block("", "NEU"));
            ansicht[0].weiter();
            assertThat(ansicht[0].ergebnisse().get(0).modulFehler()).isNotNull();
            // das Quick-Add legt das Modul mit Kürzel und Name aus dem Text an und trägt die Id in die Zeile ein
            Long id = dienst.modulAnlegen(p.getId(), "Ein Modul", "NEU", 6);
            ansicht[0].modulZugeordnetFuerTest(ansicht[0].zeilenFuerTest().get(0), id);
            assertThat(ansicht[0].ergebnisse().get(0).modulFehler()).isNull();
            List<String> gruende = KlausurTerminPlan.sperrGruende(ansicht[0].zeilenFuerTest(), ansicht[0].ergebnisse());
            assertThat(gruende).noneMatch(g -> g.contains("existiert nicht"));
        });
    }
}
