package de.studienplaner.ui;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Pruefungsform;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Studiengang;
import de.studienplaner.model.Versuchsergebnis;
import de.studienplaner.service.EinstellungService;
import de.studienplaner.service.FehlversuchService;
import de.studienplaner.service.GeplantRegel;
import de.studienplaner.service.GeplantText;
import de.studienplaner.service.KlausurService;
import de.studienplaner.service.KlausurTerminImportService;
import de.studienplaner.service.KlausurTerminParser;
import de.studienplaner.service.KlausurTerminPlan;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.ModulbereichService;
import de.studienplaner.service.OptionenText;
import de.studienplaner.service.PlanerService;
import de.studienplaner.service.StatistikService;
import de.studienplaner.service.StudiengangService;
import de.studienplaner.service.VersuchZeile;
import javafx.application.Platform;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ScrollBar;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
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
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Fixes Runde 3: Regel "ein geplanter Versuch je Modul", konkrete Gründe bei gesperrtem Übernehmen, Namen der Importe, Formular
 * "Versuch einplanen" nicht höher durch das Feld "Art". Feste Uhr: 10.02.2027 (WiSe 26/27, Prüfungsphase 15.01. bis 31.03.2027).
 */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({KlausurTerminImportService.class, KlausurService.class, ModulService.class, FehlversuchService.class, StudiengangService.class,
        ModulbereichService.class, StatistikService.class, PlanerService.class, EinstellungService.class,
        KlausurTerminImportRunde3Test.FesteUhr.class})
@org.junit.jupiter.api.Tag("ui")
class KlausurTerminImportRunde3Test {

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

    private static final LocalDate T15 = LocalDate.of(2027, 2, 15);
    private static final LocalDate T22 = LocalDate.of(2027, 2, 22);

    @Autowired
    private KlausurTerminImportService dienst;
    @Autowired
    private StudiengangService studiengangService;
    @Autowired
    private KlausurService klausurService;
    @Autowired
    private ModulService modulService;
    @Autowired
    private EinstellungService einstellungService;
    @Autowired
    private PlanerService planerService;
    @Autowired
    private StatistikService statistikService;

    private Studiengang profil(String name, int versuche) {
        return studiengangService.profilAnlegen(name, Abschluss.BACHELOR, 1, 180, 6, 0, versuche, Semesterlage.WINTER);
    }

    private Long modul(Studiengang p, String name) {
        return dienst.modulAnlegen(p.getId(), name, name.substring(0, 3).toUpperCase(), 6);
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

    // ---------- 1. Regel "ein geplanter Versuch je Modul" ----------

    @Test
    void einSpaeterTerminSetztDenAltenAufNichtBestandenNurNachBestaetigung() {
        Studiengang p = profil("Regel A", 4);
        Long m = modul(p, "Alpha");
        modulService.einplanen(m, 1, 1, T15, null, null);

        assertThatThrownBy(() -> modulService.einplanen(m, 1, 2, T22, null, null))
                .isInstanceOf(GeplantRegel.Bestaetigung.class)
                .hasMessage("Der 1. Termin (15.02.2027) wird auf Nicht bestanden gesetzt. Das zählt als Fehlversuch (1 von 4 verbraucht).");
        List<VersuchZeile> unveraendert = modulService.versuche(m);
        assertThat(unveraendert).as("ohne Bestätigung ändert sich nichts").hasSize(1);
        assertThat(unveraendert.get(0).ergebnis()).isEqualTo(Versuchsergebnis.GEPLANT);

        modulService.einplanen(m, 1, 2, T22, null, null, true);
        List<VersuchZeile> versuche = modulService.versuche(m);
        assertThat(versuche).hasSize(2);
        assertThat(versuche).extracting(VersuchZeile::ergebnis).containsExactlyInAnyOrder(Versuchsergebnis.NICHT_BESTANDEN, Versuchsergebnis.GEPLANT);
        assertThat(versuche.stream().filter(v -> v.ergebnis() == Versuchsergebnis.GEPLANT).findFirst().orElseThrow().datum()).isEqualTo(T22);
    }

    @Test
    void einFruehererTerminVerschiebtDenGeplantenEintragOhneFehlversuch() {
        Studiengang p = profil("Regel B", 4);
        Long m = modul(p, "Beta");
        modulService.einplanen(m, 1, 1, T22, null, null);

        modulService.einplanen(m, 1, 2, T15, java.time.LocalTime.of(9, 0), "Raum 1"); // ohne Rückfrage
        List<VersuchZeile> versuche = modulService.versuche(m);
        assertThat(versuche).as("derselbe Versuch, kein neuer").hasSize(1);
        assertThat(versuche.get(0).datum()).isEqualTo(T15);
        assertThat(versuche.get(0).uhrzeit()).isEqualTo(java.time.LocalTime.of(9, 0));
        assertThat(versuche.get(0).ergebnis()).isEqualTo(Versuchsergebnis.GEPLANT);
    }

    @Test
    void dieRegelGiltAuchBeimAendernDesDatumsUndBeiBestandenenModulenSperrtWeiterDieBestehendeRegel() {
        Studiengang p = profil("Regel C", 4);
        Long m = modul(p, "Gamma");
        modulService.einplanen(m, 1, 1, T15, null, null);
        modulService.einplanen(m, 1, 2); // 2. Termin ohne Datum
        Long zweiter = modulService.versuche(m).stream().filter(v -> v.terminNr() == 2).findFirst().orElseThrow().id();

        assertThatThrownBy(() -> klausurService.terminSetzen(zweiter, T22, null, null)).isInstanceOf(GeplantRegel.Bestaetigung.class);
        assertThat(modulService.versuche(m)).extracting(VersuchZeile::ergebnis).containsOnly(Versuchsergebnis.GEPLANT);
        klausurService.terminSetzen(zweiter, T22, null, null, true);
        assertThat(modulService.versuche(m)).extracting(VersuchZeile::ergebnis)
                .containsExactlyInAnyOrder(Versuchsergebnis.NICHT_BESTANDEN, Versuchsergebnis.GEPLANT);

        // bestanden: die Sperre der bestehenden Regel bleibt
        Long b = modul(p, "Bestanden");
        modulService.einplanen(b, 1);
        modulService.ergebnisAendern(modulService.versuche(b).get(0).id(), Versuchsergebnis.BESTANDEN, 2.0);
        assertThatThrownBy(() -> modulService.einplanen(b, 1, 2, T22, null, null, true)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void dieVierVersucheRegelBleibtNachDemDurchfallenErhalten() {
        Studiengang p = profil("Regel D", 2);
        Long m = modul(p, "Delta");
        modulService.einplanen(m, 1, 1, T15, null, null);
        modulService.einplanen(m, 1, 2, T22, null, null, true); // Versuch 1 fällt durch, Versuch 2 geplant
        // ein weiterer späterer Termin würde den zweiten Versuch durchfallen lassen: 2 von 2 Versuchen wären verbraucht
        assertThatThrownBy(() -> modulService.einplanen(m, 2, 1, LocalDate.of(2027, 8, 2), null, null, true))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("aufgebraucht");
        assertThat(modulService.versuche(m)).as("nichts geändert").extracting(VersuchZeile::ergebnis)
                .containsExactlyInAnyOrder(Versuchsergebnis.NICHT_BESTANDEN, Versuchsergebnis.GEPLANT);
    }

    @Test
    void zweiGeplanteTermineImBestandZeigenWarnungUndKnopfOhneAutomatischeAenderung() {
        Studiengang p = profil("Regel E", 4);
        Long m = modul(p, "Epsilon");
        modulService.einplanen(m, 1, 1);
        modulService.einplanen(m, 1, 2);
        var ids = modulService.versuche(m);
        Long erster = ids.stream().filter(v -> v.terminNr() == 1).findFirst().orElseThrow().id();
        Long zweiter = ids.stream().filter(v -> v.terminNr() == 2).findFirst().orElseThrow().id();
        klausurService.terminSetzen(erster, T22, null, null); // 1. Termin später als der 2.
        klausurService.terminSetzen(zweiter, T15, null, null);

        VersuchZeile z2 = modulService.versuche(m).stream().filter(v -> v.terminNr() == 2).findFirst().orElseThrow();
        assertThat(z2.warnungen()).contains("Der 2. Termin ist noch geplant, obwohl ein späterer Termin eingetragen ist");
        assertThat(modulService.versuche(m)).as("nichts wird automatisch geändert").extracting(VersuchZeile::ergebnis)
                .containsOnly(Versuchsergebnis.GEPLANT);
        var folge = modulService.fruehererTermin(zweiter);
        assertThat(folge.text()).isEqualTo("Der 2. Termin (15.02.2027) wird auf Nicht bestanden gesetzt. Das zählt als Fehlversuch (1 von 4 verbraucht).");
        modulService.fruehereAbschliessen(zweiter);
        assertThat(modulService.versuche(m).stream().filter(v -> v.terminNr() == 2).findFirst().orElseThrow().ergebnis())
                .isEqualTo(Versuchsergebnis.NICHT_BESTANDEN);
    }

    @Test
    void imImportFragtEinFensterMitAllenFaellenUndOhneBestaetigungBleibtAlles() {
        Studiengang p = profil("Import Regel", 4);
        Long m = modul(p, "Zeta");
        modulService.einplanen(m, 1, 1, T15, null, null);
        String text = String.join("\n", "9-1\t", "Zeta", "(ZET Zeta)", "Klausur\tMo, 22. Feb. 2027 09:00-10:30\t");
        var zeilen = new ArrayList<KlausurTerminPlan.Zeile>();
        for (var pr : KlausurTerminParser.lesen(text).zeilen()) {
            zeilen.add(new KlausurTerminPlan.Zeile(pr, KlausurTerminImportService.modulFinden(dienst.module(p.getId()), pr)));
        }
        var ergebnisse = KlausurTerminPlan.pruefen(zeilen, dienst.stand(p.getId()), dienst.regeln(p.getId()));
        assertThat(ergebnisse.get(0).warnText()).isEqualTo(
                "Der 1. Termin (15.02.2027) wird auf Nicht bestanden gesetzt. Das zählt als Fehlversuch (1 von 4 verbraucht).");
        assertThatThrownBy(() -> dienst.uebernehmen(p.getId(), zeilen, ergebnisse, false, false)).isInstanceOf(GeplantRegel.Bestaetigung.class);
        assertThat(modulService.versuche(m)).hasSize(1);
        dienst.uebernehmen(p.getId(), zeilen, ergebnisse, false, true);
        assertThat(modulService.versuche(m)).hasSize(2);

        // früher als der geplante Termin: derselbe Versuch bekommt das neue Datum
        Long n = modul(p, "Eta");
        modulService.einplanen(n, 1, 1, T22, null, null);
        String frueh = String.join("\n", "9-2\t", "Eta", "(ETA Eta)", "Klausur\tMo, 15. Feb. 2027 09:00-10:30\t");
        var z2 = new ArrayList<KlausurTerminPlan.Zeile>();
        for (var pr : KlausurTerminParser.lesen(frueh).zeilen()) {
            z2.add(new KlausurTerminPlan.Zeile(pr, KlausurTerminImportService.modulFinden(dienst.module(p.getId()), pr)));
        }
        var e2 = KlausurTerminPlan.pruefen(z2, dienst.stand(p.getId()), dienst.regeln(p.getId()));
        assertThat(e2.get(0).verschiebt()).isTrue();
        assertThat(e2.get(0).hinweis()).isEqualTo(GeplantText.VERSCHIEBT);
        dienst.uebernehmen(p.getId(), z2, e2, false);
        assertThat(modulService.versuche(n)).hasSize(1);
        assertThat(modulService.versuche(n).get(0).datum()).isEqualTo(T15);
    }

    @Test
    void dasVersuchFormularFragtGleichUndZeigtDenKnopfFuerDenFruehenTermin() throws Exception {
        Studiengang p = profil("Formular Regel", 4);
        Long m = modul(p, "Theta");
        modulService.einplanen(m, 1, 1, T15, null, null);
        modulService.einplanen(m, 1, 2);
        Long zweiter = modulService.versuche(m).stream().filter(v -> v.terminNr() == 2).findFirst().orElseThrow().id();
        Long erster = modulService.versuche(m).stream().filter(v -> v.terminNr() == 1).findFirst().orElseThrow().id();
        var vorher = FehlversuchFrage.dialog;
        try {
            List<String[]> fragen = new ArrayList<>();
            boolean[] antwort = {false};
            FehlversuchFrage.dialog = t -> {
                fragen.add(t);
                return antwort[0];
            };
            imFx(() -> {
                VersuchFormular f = new VersuchFormular(modulService, klausurService, p, VersuchFormular.Layout.SEITENPANEL, text -> { },
                        () -> { }, v -> { });
                f.bearbeiten(zweiter);
                f.datumSetzenFuerTest("22.02.2027");
                assertThat(f.speichern()).as("Abbrechen: nichts gespeichert").isFalse();
            });
            assertThat(fragen).hasSize(1);
            assertThat(fragen.get(0)[0]).isEqualTo("Fehlversuch eintragen?"); // Runde 13c: Titel ist die Frage
            assertThat(fragen.get(0)[1]).isEqualTo("Der 1. Termin (15.02.2027) wird auf Nicht bestanden gesetzt. Das zählt als Fehlversuch (1 von 4 verbraucht).");
            assertThat(modulService.versuche(m)).extracting(VersuchZeile::ergebnis).containsOnly(Versuchsergebnis.GEPLANT);
            antwort[0] = true;
            imFx(() -> {
                VersuchFormular f = new VersuchFormular(modulService, klausurService, p, VersuchFormular.Layout.SEITENPANEL, text -> { },
                        () -> { }, v -> { });
                f.bearbeiten(zweiter);
                f.datumSetzenFuerTest("22.02.2027");
                assertThat(f.speichern()).isTrue();
            });
            assertThat(modulService.versuche(m).stream().filter(v -> v.id().equals(erster)).findFirst().orElseThrow().ergebnis())
                    .isEqualTo(Versuchsergebnis.NICHT_BESTANDEN);

            // Bestand mit zwei geplanten Terminen: ⚠-Text und Knopf im Formular
            Long n = modul(p, "Iota");
            modulService.einplanen(n, 1, 1);
            modulService.einplanen(n, 1, 2);
            Long e1 = modulService.versuche(n).stream().filter(v -> v.terminNr() == 1).findFirst().orElseThrow().id();
            Long e2 = modulService.versuche(n).stream().filter(v -> v.terminNr() == 2).findFirst().orElseThrow().id();
            klausurService.terminSetzen(e1, T22, null, null);
            klausurService.terminSetzen(e2, T15, null, null);
            fragen.clear();
            antwort[0] = false;
            imFx(() -> {
                VersuchFormular f = new VersuchFormular(modulService, klausurService, p, VersuchFormular.Layout.SEITENPANEL, text -> { },
                        () -> { }, v -> { });
                f.bearbeiten(e2);
                assertThat(f.fruehererBereichFuerTest().isVisible()).isTrue();
                assertThat(f.fruehererKnopfFuerTest().getText()).isEqualTo("Früheren Termin auf Nicht bestanden setzen");
                f.fruehererKnopfFuerTest().fire(); // Abbrechen
            });
            assertThat(fragen.get(0)[1]).startsWith("Der 2. Termin (15.02.2027) wird auf Nicht bestanden gesetzt.");
            assertThat(modulService.versuche(n)).extracting(VersuchZeile::ergebnis).containsOnly(Versuchsergebnis.GEPLANT);
            antwort[0] = true;
            imFx(() -> {
                VersuchFormular f = new VersuchFormular(modulService, klausurService, p, VersuchFormular.Layout.SEITENPANEL, text -> { },
                        () -> { }, v -> { });
                f.bearbeiten(e2);
                f.fruehererKnopfFuerTest().fire();
            });
            assertThat(modulService.versuche(n).stream().filter(v -> v.id().equals(e2)).findFirst().orElseThrow().ergebnis())
                    .isEqualTo(Versuchsergebnis.NICHT_BESTANDEN);
        } finally {
            FehlversuchFrage.dialog = vorher;
        }
    }

    // ---------- 2. Grund bei gesperrtem Übernehmen ----------

    @Test
    void jedeSperreNenntZeileUndUrsacheMaximalDreiPlusRest() throws Exception {
        Studiengang p = profil("Gruende", 4);
        modul(p, "Kappa");
        String text = String.join("\n",
                "9-1\t", "Kappa", "(KAP Kappa)", "Klausur\tMo, 15. Feb. 2027 09:00\t",
                "9-2\t", "Unbekannt Eins", "(UN1 Unbekannt Eins)", "Klausur\tMo, 15. Feb. 2027 09:00\t",
                "9-3\t", "Unbekannt Zwei", "(UN2 Unbekannt Zwei)", "Klausur\tMo, 15. Feb. 2027 09:00\t",
                "9-4\t", "Unbekannt Drei", "(UN3 Unbekannt Drei)", "Klausur\tMo, 15. Feb. 2027 09:00\t",
                "9-5\t", "Unbekannt Vier", "(UN4 Unbekannt Vier)", "Klausur\tMo, 15. Feb. 2027 09:00\t");
        List<KlausurTerminPlan.Zeile> zeilen = new ArrayList<>();
        for (var pr : KlausurTerminParser.lesen(text).zeilen()) {
            zeilen.add(new KlausurTerminPlan.Zeile(pr, KlausurTerminImportService.modulFinden(dienst.module(p.getId()), pr)));
        }
        var ergebnisse = KlausurTerminPlan.pruefen(zeilen, dienst.stand(p.getId()), dienst.regeln(p.getId()));
        assertThat(KlausurTerminPlan.sperrGruende(zeilen, ergebnisse)).containsExactly(KlausurTerminPlan.keinModul("UN1"), KlausurTerminPlan.keinModul("UN2"),
                KlausurTerminPlan.keinModul("UN3"), "und 1 weiterer");
        zeilen.get(3).gewaehlt = false;
        zeilen.get(4).gewaehlt = false;
        ergebnisse = KlausurTerminPlan.pruefen(zeilen, dienst.stand(p.getId()), dienst.regeln(p.getId()));
        assertThat(KlausurTerminPlan.sperrGruende(zeilen, ergebnisse)).containsExactly(KlausurTerminPlan.keinModul("UN1"), KlausurTerminPlan.keinModul("UN2"));
        zeilen.forEach(z -> z.gewaehlt = false);
        ergebnisse = KlausurTerminPlan.pruefen(zeilen, dienst.stand(p.getId()), dienst.regeln(p.getId()));
        assertThat(KlausurTerminPlan.sperrGruende(zeilen, ergebnisse)).containsExactly(KlausurTerminPlan.KEINE_ZEILE);

        // In der Oberfläche steht der Grund rot unter den Knöpfen; ein gesperrter Knopf hat nie keinen Grund
        KlausurTerminImportAnsicht[] ansicht = new KlausurTerminImportAnsicht[1];
        imFx(() -> {
            ansicht[0] = new KlausurTerminImportAnsicht(dienst, p.getId(), () -> { });
            ansicht[0].textSetzen(text);
            ansicht[0].weiter();
            assertThat(FehlerkonzeptHilfe.grau(ansicht[0].fuss().weiter().knopf())).isTrue();
            var gruende = List.of(ansicht[0].fuss().weiter().grund());
            assertThat(gruende).anySatisfy(g -> assertThat(g).startsWith(KlausurTerminPlan.keinModul("UN1")).endsWith("und 1 weiterer"));
            // Der Klick auf den grauen Knopf zeigt den Grund (ohne Blasenebene im Statusband) und geht nicht weiter
            ansicht[0].fuss().weiter().knopf().fire();
            assertThat(Statusband.letzterText()).startsWith(KlausurTerminPlan.keinModul("UN1")).endsWith("und 1 weiterer");
        });
    }

    // ---------- 3. Namen der Importe ----------

    @Test
    void dieOptionenNennenBeideImporteMitPassenderBeschreibung() throws Exception {
        Studiengang p = profil("Optionen Namen", 4);
        assertThat(OptionenText.STINE_KNOPF).isEqualTo("Module-Import (Stine)");
        assertThat(OptionenText.STINE_TITEL).isEqualTo("Module-Import (Stine)");
        assertThat(OptionenText.STINE_ERKLAERUNG).contains("Modulhandbuch").contains("Leistungskonto");
        assertThat(de.studienplaner.service.KlausurTerminText.OPTIONEN_ERKLAERUNG).contains("Prüfungstermine").contains("Meine Prüfungen");
        imFx(() -> {
            OptionenAnsicht ansicht = new OptionenAnsicht(einstellungService, p.getId(), () -> { });
            ansicht.klausurImportOeffnerSetzen(() -> { });
            SeitenPruefung.pruefe("Optionen", ansicht);
            // F1 (Block C2): der Name steht als Titel der Karte, der Knopf heißt "Öffnen"
            var titel = ansicht.lookupAll(".label").stream().map(n -> ((javafx.scene.control.Label) n).getText()).toList();
            assertThat(titel).contains("Module-Import (Stine)", "Klausur-Termin-Import (Stine)");
            assertThat(ansicht.importKnopf("Klausur-Termin-Import (Stine)")).isNotNull();
        });
        // der alte Name steht nirgends mehr in den Texten
        for (String datei : List.of("OptionenText", "EntwurfText", "TippText", "KlausurTerminText", "ImportText")) {
            String quelle = java.nio.file.Files.readString(java.nio.file.Path.of("src/main/java/de/studienplaner/service/" + datei + ".java"));
            assertThat(quelle).as(datei).doesNotContain("\"Stine-Import\"").doesNotContain("Aus Stine importieren");
        }
    }

    // ---------- 4. Klausur-Planer: Formular nicht höher durch "Art" ----------

    @Test
    void dasFormularVersuchEinplanenWirdDurchArtNichtHoeherUndDieTabelleHatAchtZeilen() throws Exception {
        Studiengang p = profil("Planer Mass", 4);
        for (int i = 0; i < 14; i++) {
            modulService.einplanen(dienst.modulAnlegen(p.getId(), "Modul " + i, "M" + i, 6), 1);
        }
        imFx(() -> {
            PlanerSeite planer = new PlanerSeite(modulService, klausurService, statistikService, studiengangService, planerService, p,
                    x -> { }, 1);
            planer.importOeffnerSetzen(() -> { });
            SeitenPruefung.pruefe("Klausur-Planer", planer);
            var scroll = (javafx.scene.control.ScrollPane) planer.getScene().getRoot().lookupAll(".seiten-scroll").stream().findFirst().orElseThrow();
            boolean seitenBalken = scroll.lookupAll(".scroll-bar").stream().anyMatch(n -> n instanceof ScrollBar b
                    && b.getOrientation() == javafx.geometry.Orientation.VERTICAL && b.isVisible() && b.getParent() == scroll);
            assertThat(seitenBalken).as("die Seite scrollt nicht als Ganzes").isFalse();

            @SuppressWarnings("unchecked")
            TableView<de.studienplaner.service.PlanerZeile> tabelle = (TableView<de.studienplaner.service.PlanerZeile>) planer.lookupAll(".table-view")
                    .stream().filter(n -> n instanceof TableView<?> t && !t.getItems().isEmpty()
                            && t.getItems().get(0) instanceof de.studienplaner.service.PlanerZeile).findFirst().orElseThrow();
            var zeile = tabelle.lookupAll(".table-row-cell").stream().map(n -> (TableRow<?>) n).filter(r -> !r.isEmpty()).findFirst().orElseThrow();
            double kopf = tabelle.lookup(".column-header-background") == null ? 28 : tabelle.lookup(".column-header-background").getBoundsInLocal().getHeight();
            double sichtbar = (tabelle.getHeight() - kopf) / zeile.getHeight();
            System.out.println("MASS4 Tabelle " + tabelle.getHeight() + " Zeile " + zeile.getHeight() + " sichtbare Zeilen " + sichtbar
                    + " Seite min " + planer.minHeight(1280) + " Viewport " + scroll.getViewportBounds().getHeight());
            assertThat(sichtbar).as("mindestens 8 sichtbare Zeilen, bevor die Tabelle scrollt").isGreaterThanOrEqualTo(8);

            // Das Feld "Art" macht das Formular nicht höher: Ohne die Art-Zelle ist es gleich hoch
            @SuppressWarnings("unchecked")
            ComboBox<Pruefungsform> art = (ComboBox<Pruefungsform>) planer.lookupAll(".combo-box").stream()
                    .filter(n -> n instanceof ComboBox<?> c && !c.getItems().isEmpty() && c.getItems().get(0) == Pruefungsform.KLAUSUR)
                    .findFirst().orElseThrow();
            var formular = art.getParent();
            while (formular != null && !(formular instanceof VersuchFormular)) {
                formular = formular.getParent();
            }
            assertThat(formular).isNotNull();
            double mit = ((VersuchFormular) formular).getHeight();
            javafx.scene.Node zelle = art.getParent(); // die Zeile mit Beschriftung und Auswahl
            zelle.setVisible(false);
            zelle.setManaged(false);
            planer.getScene().getRoot().applyCss();
            ((javafx.scene.layout.Region) planer.getScene().getRoot()).layout();
            double ohne = ((VersuchFormular) formular).getHeight();
            System.out.println("MASS4 Formular mit Art " + mit + " ohne Art " + ohne);
            assertThat(mit).as("Art in der Zeile von Ergebnis: das Formular wird nicht höher").isLessThanOrEqualTo(ohne + 1);
        });
    }
}
