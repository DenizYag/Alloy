package de.studienplaner.ui;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Pruefungsform;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.repository.ModulRepository;
import de.studienplaner.service.FehlversuchService;
import de.studienplaner.service.KlausurService;
import de.studienplaner.service.KlausurTerminImportService;
import de.studienplaner.service.KlausurTerminPlan;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.ModulbereichService;
import de.studienplaner.service.PlanerService;
import de.studienplaner.service.StatistikService;
import de.studienplaner.service.StudiengangService;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.control.ScrollBar;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableView;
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

/** Die Vorschau des Klausur-Termin-Imports im Fenster 1280 x 820: rote Fehlerzellen, gesperrtes Übernehmen, kein Scroller. */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({KlausurTerminImportService.class, KlausurService.class, ModulService.class, FehlversuchService.class, StudiengangService.class,
        ModulbereichService.class, StatistikService.class, PlanerService.class, KlausurTerminImportAnsichtTest.FesteUhr.class})
@org.junit.jupiter.api.Tag("ui")
class KlausurTerminImportAnsichtTest {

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

    private static final String TEXT = """
            Meine Prüfungen
            Prüfungen von Erika Beispiel
            WiSe 26/27
            12-1<TAB>
            Statistik
            (Stat Statistik)
            Klausur<TAB>Mo, 15. Feb. 2027 09:00-10:30<TAB>
            12-2<TAB>
            Unbekanntes Fach
            (Unb Unbekanntes Fach)
            Klausur<TAB>Di, 16. Feb. 2027 10:00-11:30<TAB>
            12-3<TAB>
            Seminar
            (Sem Seminar)
            Referat<TAB>k.Terminbuchung<TAB>Ausgewählt
            """.replace("<TAB>", "	");

    @Autowired
    private KlausurTerminImportService dienst;
    @Autowired
    private StudiengangService studiengangService;
    @Autowired
    private ModulRepository modulRepository;
    @Autowired
    private KlausurService klausurService;
    @Autowired
    private ModulService modulService;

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

    @Test
    void dieVorschauUmrandetFehlerzellenRotSperrtUebernehmenUndScrolltNichtWaagerecht() throws Exception {
        Long profil = studiengangService.profilAnlegen("Informatik", Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER).getId();
        Long statistik = dienst.modulAnlegen(profil, "Statistik", "Stat", 6);
        var modul = modulRepository.findById(statistik).orElseThrow();
        modul.setPruefungsform(Pruefungsform.MUENDLICH); // Art weicht ab
        modulRepository.save(modul);
        imFx(() -> {
            KlausurTerminImportAnsicht ansicht = new KlausurTerminImportAnsicht(dienst, profil, () -> { });
            ansicht.textSetzen(TEXT);
            ansicht.weiter();
            SeitenPruefung.pruefe("Klausur-Termin-Import", ansicht);
            TableView<KlausurTerminPlan.Zeile> tabelle = ansicht.tabelle();
            assertThat(tabelle.getItems()).hasSize(3);

            var statistikZeile = ansicht.ergebnisse().get(0);
            assertThat(statistikZeile.artAbweichung()).isTrue();
            assertThat(ansicht.ergebnisse().get(1).modulFehler()).isNotNull();
            assertThat(ansicht.ergebnisse().get(2).sperre()).isNull(); // Termin ohne Datum ist wählbar (hier fehlt nur das Modul)
            assertThat(ansicht.ergebnisse().get(2).modulFehler()).isNotNull();

            // Rote Zellen: Modul der unbekannten Zeile, Art der abweichenden Zeile; sonst keine
            assertThat(zelle(tabelle, "Modul", 1).getStyleClass()).contains("fehlerfeld");
            assertThat(zelle(tabelle, "Modul", 0).getStyleClass()).doesNotContain("fehlerfeld");
            assertThat(zelle(tabelle, "Art", 0).getStyleClass()).contains("fehlerfeld");
            assertThat(zelle(tabelle, "Art", 1).getStyleClass()).doesNotContain("fehlerfeld");
            assertThat(zelle(tabelle, "Art", 0).getTooltip()).isNotNull();

            // Der Fehlerrand ist wirklich gezeichnet (dezent, 1 px), in der Farbe des Tokens aus der CSS-Datei, mit mindestens 3 : 1 zum weißen Grund
            Color rand = (Color) zelle(tabelle, "Modul", 1).getBorder().getStrokes().get(0).getTopStroke();
            assertThat(rand).isEqualTo(Color.web(FehlerRandOptikTest.token("-fehler-rand")));
            assertThat(zelle(tabelle, "Modul", 1).getBorder().getStrokes().get(0).getWidths().getTop()).isEqualTo(1);
            // Runde 10 (Anforderung geändert): Grund ist dunkel; Rand gegen Tabellenfläche und Fehler-Feldgrund statt Weiß
            for (String grund : List.of("-token-flaeche", "-fx-control-inner-background-alt", "-fehler-feld-grund")) {
                assertThat(KontrastHilfe.kontrast(FehlerRandOptikTest.token("-fehler-rand"), Tokenfarbe.hex(grund))).as("Rand auf " + grund)
                        .isGreaterThanOrEqualTo(3.0);
            }

            // Übernehmen ist gesperrt, solange die gewählte Zeile mit dem unbekannten Modul den Fehler hat; der Grund steht im Fuß
            assertThat(FehlerkonzeptHilfe.grau(ansicht.fuss().weiter().knopf())).isTrue();
            assertThat(ansicht.fuss().weiter().knopf().getStyleClass()).doesNotContain("hauptknopf");

            // Kein waagerechter Scroller in der Tabelle bei 1280 x 820
            boolean waagerecht = tabelle.lookupAll(".scroll-bar").stream().anyMatch(n -> n instanceof ScrollBar sb
                    && sb.getOrientation() == javafx.geometry.Orientation.HORIZONTAL && sb.isVisible() && sb.getWidth() > 0);
            assertThat(waagerecht).as("kein waagerechter Scroller").isFalse();
            TabellenBild.speichern(ansicht.getScene().getRoot(), "klausur-termin-import-1280");
        });
    }

    @Test
    void stufeEinsZeigtDieAnleitungLaedtImHintergrundUndMeldetFehlerWieDerStineImport() throws Exception {
        Long profil = studiengangService.profilAnlegen("Wirtschaft", Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER).getId();
        KlausurTerminImportAnsicht[] ansicht = new KlausurTerminImportAnsicht[1];
        imFx(() -> {
            ansicht[0] = new KlausurTerminImportAnsicht(dienst, profil, () -> { });
            SeitenPruefung.pruefe("Klausur-Termin-Import Stufe 1", ansicht[0]);
            var texte = ansicht[0].lookupAll(".label").stream().map(n -> ((javafx.scene.control.Label) n).getText()).toList();
            assertThat(texte).contains(de.studienplaner.service.KlausurTerminText.ANLEITUNG);
            assertThat(de.studienplaner.service.KlausurTerminText.ANLEITUNG).startsWith("So findest du deine Prüfungstermine: Fahre in Stine oben")
                    .contains("„Prüfungen“ auf „Meine Prüfungen“").contains("Strg + A und Strg + C");
            assertThat(FehlerkonzeptHilfe.grau(ansicht[0].fuss().weiter().knopf())).isTrue();
            ansicht[0].textSetzen("Das ist kein Prüfungstext");
            assertThat(ansicht[0].zustandFuerTest().art()).isEqualTo(de.studienplaner.service.EinleseZustand.Art.LAEDT);
            TabellenBild.speichern(ansicht[0].getScene().getRoot(), "klausur-termin-import-stufe1");
        });
        warteAufArt(ansicht[0], de.studienplaner.service.EinleseZustand.Art.FEHLER);
        imFx(() -> {
            assertThat(ansicht[0].zustandFuerTest().text()).isEqualTo(de.studienplaner.service.KlausurTerminText.KEINE_PRUEFUNG);
            assertThat(FehlerkonzeptHilfe.grau(ansicht[0].fuss().weiter().knopf())).isTrue();
            ansicht[0].textSetzen(TEXT);
        });
        warteAufArt(ansicht[0], de.studienplaner.service.EinleseZustand.Art.FERTIG);
        imFx(() -> {
            assertThat(ansicht[0].zustandFuerTest().text()).isEqualTo("Meine Prüfungen gelesen: 3 Prüfungen, 1 ohne Termin.");
            assertThat(FehlerkonzeptHilfe.grau(ansicht[0].fuss().weiter().knopf())).isFalse();
        });
    }

    private static void warteAufArt(KlausurTerminImportAnsicht ansicht, de.studienplaner.service.EinleseZustand.Art art) throws Exception {
        long ende = System.currentTimeMillis() + 15_000;
        boolean[] ok = {false};
        while (!ok[0] && System.currentTimeMillis() < ende) {
            Thread.sleep(200);
            imFx(() -> {
                ansicht.karteFuerTest().aktualisieren();
                ok[0] = ansicht.zustandFuerTest().art() == art;
            });
        }
        assertThat(ok[0]).as("Karte zeigt " + art).isTrue();
    }

    @SuppressWarnings("unchecked")
    private static TableCell<?, ?> zelle(TableView<?> tabelle, String spalte, int zeile) {
        List<Node> alle = tabelle.lookupAll(".table-cell").stream().toList();
        return alle.stream().map(n -> (TableCell<?, ?>) n)
                .filter(z -> z.getTableColumn() != null && spalte.equals(z.getTableColumn().getText()) && z.getIndex() == zeile
                        && !z.isEmpty())
                .findFirst().orElseThrow(() -> new AssertionError("Zelle " + spalte + "/" + zeile));
    }
}
