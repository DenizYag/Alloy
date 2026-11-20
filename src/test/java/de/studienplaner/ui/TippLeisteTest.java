package de.studienplaner.ui;

import de.studienplaner.model.Studiengang;
import de.studienplaner.service.LeistenListe;
import de.studienplaner.service.Navigationsziel;
import de.studienplaner.service.TippAuswahl;
import de.studienplaner.service.TippText;
import de.studienplaner.service.TippText.Tipp;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Tooltip;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.StackPane;
import javafx.scene.text.Text;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BooleanSupplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/** Die Diashow der Tipps in der Leiste, gerendert mit echtem CSS: sichtbar, nie abgeschnitten, Link-Wörter, Pause, ausschaltbar. */
@org.junit.jupiter.api.Tag("ui")
class TippLeisteTest {
    // Block G/H: Diese Prüfungen gelten dem Register von Block E (drei Gruppen); die Gruppen von G und H prüfen AppBereicheTest und
    // ProduktivLebenUiTest. Gleiche Prüfungen, nur das Register ist festgelegt.
    static final java.util.List<de.studienplaner.service.AppBereich> REGISTER_E = java.util.List.of(de.studienplaner.service.AppBereiche.STUDIUM, de.studienplaner.service.AppBereiche.KALENDER_FEST,
            de.studienplaner.service.AppBereiche.LERNEN, de.studienplaner.service.AppBereiche.ARBEIT);
    private AutoCloseable registerE;

    @org.junit.jupiter.api.BeforeEach
    void registerVonBlockE() {
        registerE = de.studienplaner.service.AppBereiche.fuerTest(REGISTER_E);
    }

    @org.junit.jupiter.api.AfterEach
    void registerZurueckE() throws Exception {
        registerE.close();
    }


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

    private static final Tipp MIT_LINK = Tipp.aus("Siehe die [Prognose|PROGNOSE] und das [Profilmenü|PROFILMENUE] jetzt.", null);
    private static final Tipp OHNE_LINK = Tipp.aus("Ein Tipp ohne Link.", null);
    private static final Tipp KURZ = Tipp.aus("Kurz.", null);
    private static final Tipp RIESIG = Tipp.aus("Sehr lang ".repeat(40) + "Ende.", null);

    private static TippAuswahl nur(Tipp... tipps) {
        return new TippAuswahl(List.of(tipps), new Random(1), () -> 0);
    }

    private static Scene aufbauen(Navigationsleiste leiste, double breite) {
        BorderPane wurzel = new BorderPane();
        wurzel.setTop(leiste);
        Scene szene = new Scene(new StackPane(wurzel, leiste.overlay()), breite, 400);
        szene.getStylesheets().add(TippLeisteTest.class.getResource("/studienplaner.css").toExternalForm());
        return szene;
    }

    private static void layout(Scene szene) {
        for (int i = 0; i < 3; i++) {
            szene.getRoot().applyCss();
            szene.getRoot().layout();
        }
    }

    private static Navigationsleiste leiste(List<Navigationsziel> gewaehlt, TippAuswahl auswahl, BooleanSupplier an) {
        Navigationsleiste leiste = new Navigationsleiste(gewaehlt::add, () -> { }, () -> { }, () -> { });
        leiste.tippAuswahlSetzen(auswahl);
        leiste.tippsAnSetzen(an);
        return leiste;
    }

    private static Navigationsleiste fertig(Scene[] szene, TippAuswahl auswahl, double breite, Navigationsziel ziel, List<Navigationsziel> gewaehlt) {
        Navigationsleiste leiste = leiste(gewaehlt, auswahl, () -> true);
        szene[0] = aufbauen(leiste, breite);
        leiste.anzeigen(new Studiengang("Mein Profil", 180, 6), ziel);
        layout(szene[0]);
        return leiste;
    }

    private static void klick(Node knoten) {
        javafx.event.Event.fireEvent(knoten, new MouseEvent(MouseEvent.MOUSE_CLICKED, 1, 1, 1, 1, MouseButton.PRIMARY, 1, false,
                false, false, false, true, false, false, true, false, false, null));
    }

    private static void maus(Node knoten, javafx.event.EventType<MouseEvent> art) {
        javafx.event.Event.fireEvent(knoten, new MouseEvent(art, 1, 1, 1, 1, MouseButton.NONE, 0, false, false, false, false, false,
                false, false, false, false, false, null));
    }

    private static String tooltipVon(Node knoten) {
        Object eigenschaften = knoten.getProperties().get("javafx.scene.control.Tooltip");
        return eigenschaften instanceof Tooltip t ? t.getText() : null;
    }

    @Test
    void derTippStehtInDerFreienFlaecheMitVorsatzUndTooltipUndWirdNieAbgeschnitten() throws Exception {
        imFx(() -> {
            Scene[] szene = new Scene[1];
            Navigationsleiste leiste = fertig(szene, nur(MIT_LINK), 1280, Navigationsziel.MODULE, new ArrayList<>());

            var fluss = leiste.tippFuerTest().flussFuerTest();
            assertThat(leiste.tippFuerTest().textFuerTest()).isEqualTo("Tipp: Siehe die Prognose und das Profilmenü jetzt.");
            assertThat(fluss.isVisible()).isTrue();
            assertThat(fluss.getStyleClass()).contains("nav-tipp");
            assertThat(fluss.getWidth()).isGreaterThanOrEqualTo(fluss.prefWidth(-1) - 1);
            double rechtsVonGruppen = leiste.knopf(LeistenListe.ARBEIT).localToScene(leiste.knopf(LeistenListe.ARBEIT).getBoundsInLocal()).getMaxX();
            double linksVomProfil = leiste.knopf(LeistenListe.PROFIL).localToScene(leiste.knopf(LeistenListe.PROFIL).getBoundsInLocal()).getMinX();
            var grenzen = fluss.localToScene(fluss.getBoundsInLocal());
            assertThat(grenzen.getMinX()).isGreaterThanOrEqualTo(rechtsVonGruppen);
            assertThat(grenzen.getMaxX()).isLessThanOrEqualTo(linksVomProfil);
            // Tipp-Anzeige ohne Tooltip: weder am Fluss noch an einem Wort
            assertThat(tooltipVon(fluss)).isNull();
            fluss.getChildren().forEach(k -> assertThat(tooltipVon(k)).isNull());
        });
    }

    @Test
    void nurDieLinkWoerterSindLinksDerRestIstNormalerText() throws Exception {
        imFx(() -> {
            Scene[] szene = new Scene[1];
            Navigationsleiste leiste = fertig(szene, nur(MIT_LINK), 1280, Navigationsziel.MODULE, new ArrayList<>());
            TippAnzeige anzeige = leiste.tippFuerTest();

            assertThat(anzeige.wortFuerTest("Prognose").getStyleClass()).contains("nav-tipp-text", "nav-tipp-link");
            assertThat(anzeige.wortFuerTest("Profilmenü").getStyleClass()).contains("nav-tipp-link");
            assertThat(anzeige.wortFuerTest("Tipp: ").getStyleClass()).contains("nav-tipp-text").doesNotContain("nav-tipp-link");
            assertThat(anzeige.wortFuerTest(" und das ").getStyleClass()).doesNotContain("nav-tipp-link");
            // der Text-Knoten nimmt Farbe und Größe aus dem CSS (Link blau, Rest grau), nichts davon per setStyle
            Text link = anzeige.wortFuerTest("Prognose");
            Text rest = anzeige.wortFuerTest(" und das ");
            assertThat(link.getFill()).isNotEqualTo(rest.getFill());
            assertThat(link.getFont().getSize()).isEqualTo(12);
            assertThat(link.getStyle()).isEmpty();
        });
    }

    @Test
    void einKlickAufEinLinkWortGehtUeberDenWechselwegDerRestIstNichtKlickbar() throws Exception {
        imFx(() -> {
            List<Navigationsziel> gewaehlt = new ArrayList<>();
            Scene[] szene = new Scene[1];
            Navigationsleiste leiste = fertig(szene, nur(MIT_LINK), 1280, Navigationsziel.MODULE, gewaehlt);

            klick(leiste.tippFuerTest().wortFuerTest(" und das "));
            klick(leiste.tippFuerTest().wortFuerTest("Tipp: "));
            assertThat(gewaehlt).isEmpty();
            klick(leiste.tippFuerTest().wortFuerTest("Prognose"));
            assertThat(gewaehlt).containsExactly(Navigationsziel.PROGNOSE);
        });
    }

    @Test
    void dasWortProfilmenueOeffnetDieProfilListeUndHaeltSieOffen() throws Exception {
        imFx(() -> {
            Scene[] szene = new Scene[1];
            List<Navigationsziel> gewaehlt = new ArrayList<>();
            Navigationsleiste leiste = fertig(szene, nur(MIT_LINK), 1280, Navigationsziel.MODULE, gewaehlt);

            assertThat(leiste.offeneListe()).isNull();
            klick(leiste.tippFuerTest().wortFuerTest("Profilmenü"));
            assertThat(leiste.offeneListe()).isEqualTo(LeistenListe.PROFIL);
            assertThat(gewaehlt).isEmpty();
            // ein zweiter Klick auf das Wort schließt sie nicht (sie ist schon offen)
            klick(leiste.tippFuerTest().wortFuerTest("Profilmenü"));
            assertThat(leiste.offeneListe()).isEqualTo(LeistenListe.PROFIL);
        });
    }

    @Test
    void reichtDerPlatzNichtWirdDerTippAusgeblendetStattGekuerzt() throws Exception {
        imFx(() -> {
            Scene[] szene = new Scene[1];
            Navigationsleiste leiste = fertig(szene, nur(MIT_LINK), 420, Navigationsziel.MODULE, new ArrayList<>());

            assertThat(leiste.tippFuerTest().flussFuerTest().isVisible()).as("zu schmal: ausgeblendet, nie mit Auslassungspunkten").isFalse();
            assertThat(leiste.tippFuerTest().textFuerTest()).doesNotContain("…");
        });
    }

    @Test
    void einZuBreiterTippWirdUebersprungenDerNaechsteDerPasstKommt() throws Exception {
        imFx(() -> {
            Scene[] szene = new Scene[1];
            Navigationsleiste leiste = fertig(szene, nur(RIESIG, KURZ), 1280, Navigationsziel.MODULE, new ArrayList<>());

            for (int i = 0; i < 6; i++) {
                assertThat(leiste.tippFuerTest().textFuerTest()).isEqualTo("Tipp: Kurz.");
                assertThat(leiste.tippFuerTest().flussFuerTest().isVisible()).isTrue();
                leiste.taktFuerTest();
                layout(szene[0]);
            }
        });
    }

    @Test
    void passtKeinerBleibtDieFlaecheLeer() throws Exception {
        imFx(() -> {
            Scene[] szene = new Scene[1];
            Navigationsleiste leiste = fertig(szene, nur(RIESIG), 1280, Navigationsziel.MODULE, new ArrayList<>());

            assertThat(leiste.tippFuerTest().textFuerTest()).isEmpty();
            assertThat(leiste.tippFuerTest().flussFuerTest().isVisible()).isFalse();
        });
    }

    @Test
    void dieDiashowWechseltMitDemTaktUndPausiertSolangeDieMausDarueberSteht() throws Exception {
        imFx(() -> {
            Scene[] szene = new Scene[1];
            Navigationsleiste leiste = fertig(szene, nur(OHNE_LINK, KURZ), 1280, Navigationsziel.MODULE, new ArrayList<>());
            String erster = leiste.tippFuerTest().textFuerTest();

            leiste.taktFuerTest();
            String zweiter = leiste.tippFuerTest().textFuerTest();
            assertThat(zweiter).isNotEqualTo(erster).startsWith("Tipp: ");

            // Maus darüber: der Takt wechselt nichts mehr
            maus(leiste.tippFuerTest().flussFuerTest(), MouseEvent.MOUSE_ENTERED);
            leiste.taktFuerTest();
            leiste.taktFuerTest();
            assertThat(leiste.tippFuerTest().textFuerTest()).isEqualTo(zweiter);

            // Maus weg: es geht weiter
            maus(leiste.tippFuerTest().flussFuerTest(), MouseEvent.MOUSE_EXITED);
            leiste.taktFuerTest();
            assertThat(leiste.tippFuerTest().textFuerTest()).isNotEqualTo(zweiter);
        });
    }

    @Test
    void dieAnzeigedauerIstSechsSekundenUndDasUeberblendenZweihundertMillisekunden() throws Exception {
        assertThat(TippAuswahl.ANZEIGE_MS).isEqualTo(6_000);
        String quelle = java.nio.file.Files.readString(java.nio.file.Path.of("src/main/java/de/studienplaner/ui/TippAnzeige.java"));
        assertThat(quelle).contains("Duration.millis(200)").doesNotContain("setStyle");
    }

    @Test
    void aufDemMenueStehtNurDasProfilUndDerTippLinksDaneben() throws Exception {
        imFx(() -> {
            Scene[] szene = new Scene[1];
            Navigationsleiste leiste = fertig(szene, nur(OHNE_LINK), 1280, Navigationsziel.MENUE, new ArrayList<>());

            var fluss = leiste.tippFuerTest().flussFuerTest();
            assertThat(fluss.isVisible()).isTrue();
            double linksVomProfil = leiste.knopf(LeistenListe.PROFIL).localToScene(leiste.knopf(LeistenListe.PROFIL).getBoundsInLocal()).getMinX();
            assertThat(fluss.localToScene(fluss.getBoundsInLocal()).getMaxX()).isLessThanOrEqualTo(linksVomProfil);
        });
    }

    @Test
    void ausgeschaltetGibtEsKeinenTippUndEinschaltenBringtIhnZurueck() throws Exception {
        imFx(() -> {
            AtomicBoolean an = new AtomicBoolean(false);
            Navigationsleiste leiste = leiste(new ArrayList<>(), nur(MIT_LINK), an::get);
            Scene szene = aufbauen(leiste, 1280);
            leiste.anzeigen(new Studiengang("Mein Profil", 180, 6), Navigationsziel.MODULE);
            layout(szene);
            assertThat(leiste.tippFuerTest().textFuerTest()).isEmpty();
            assertThat(leiste.tippFuerTest().flussFuerTest().isVisible()).isFalse();

            an.set(true);
            leiste.tippsAktualisieren();
            layout(szene);
            assertThat(leiste.tippFuerTest().textFuerTest()).startsWith("Tipp: ");
            assertThat(leiste.tippFuerTest().flussFuerTest().isVisible()).isTrue();

            an.set(false);
            leiste.tippsAktualisieren();
            layout(szene);
            assertThat(leiste.tippFuerTest().flussFuerTest().isVisible()).isFalse();
        });
    }

    @Test
    void derTippIstNichtInDerTabReihenfolgeUndDieLeistenknoepfeBleiben() throws Exception {
        imFx(() -> {
            Scene[] szene = new Scene[1];
            Navigationsleiste leiste = fertig(szene, nur(MIT_LINK), 1280, Navigationsziel.MODULE, new ArrayList<>());

            assertThat(leiste.tippFuerTest().flussFuerTest().isFocusTraversable()).isFalse();
            leiste.tippFuerTest().flussFuerTest().getChildren().forEach(k -> assertThat(k.isFocusTraversable()).isFalse());
            List<String> fokussierbar = leiste.lookupAll(".button").stream().filter(Node::isFocusTraversable)
                    .map(n -> ((Button) n).getText()).toList();
            assertThat(fokussierbar).containsExactly("Menü", "Studium", "Planung", "Arbeit", fokussierbar.get(fokussierbar.size() - 1));
        });
    }

    @Test
    void dieEchtenTippsPassenAufJederSeiteZurLeiste() throws Exception {
        imFx(() -> {
            Navigationsleiste leiste = new Navigationsleiste(k -> { }, () -> { }, () -> { }, () -> { });
            leiste.tippAuswahlSetzen(new TippAuswahl(TippText.ALLE, new Random(7), () -> 0));
            Scene szene = aufbauen(leiste, 1280);
            for (Navigationsziel ziel : Navigationsziel.values()) {
                if (ziel.istGebaut()) {
                    leiste.anzeigen(new Studiengang("Mein Profil", 180, 6), ziel);
                    layout(szene);
                    assertThat(leiste.tippFuerTest().textFuerTest()).startsWith("Tipp: ").doesNotContain("…");
                    // zuerst ein Tipp zu dieser Seite
                    String text = leiste.tippFuerTest().textFuerTest().substring("Tipp: ".length());
                    assertThat(TippText.ALLE.stream().filter(t -> t.text().equals(text)).findFirst().orElseThrow().seite()).isEqualTo(ziel);
                    // und die Diashow läuft durch alle ohne Fehler
                    for (int i = 0; i < 10; i++) {
                        leiste.taktFuerTest();
                        layout(szene);
                        assertThat(leiste.tippFuerTest().flussFuerTest().isVisible()).isTrue();
                    }
                }
            }
        });
    }

    @Test
    void auchBeiVerschmaelertemFensterBleibtKeinZuBreiterTippStehen() throws Exception {
        imFx(() -> {
            Navigationsleiste leiste = new Navigationsleiste(k -> { }, () -> { }, () -> { }, () -> { });
            leiste.tippAuswahlSetzen(new TippAuswahl(TippText.ALLE, new Random(3), new AtomicLong()::get));
            Scene szene = aufbauen(leiste, 700);
            leiste.anzeigen(new Studiengang("Mein Profil", 180, 6), Navigationsziel.MODULE);
            layout(szene);
            for (int i = 0; i < 20; i++) {
                leiste.taktFuerTest();
                layout(szene);
                var fluss = leiste.tippFuerTest().flussFuerTest();
                if (!leiste.tippFuerTest().textFuerTest().isEmpty()) {
                    assertThat(fluss.isVisible()).isTrue();
                    assertThat(fluss.localToScene(fluss.getBoundsInLocal()).getMaxX()).isLessThanOrEqualTo(
                            leiste.knopf(LeistenListe.PROFIL).localToScene(leiste.knopf(LeistenListe.PROFIL).getBoundsInLocal()).getMinX());
                }
            }
        });
    }
}
