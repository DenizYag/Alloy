package de.studienplaner.ui;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.KalenderArt;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Studiengang;
import de.studienplaner.service.KalenderEingabe;
import de.studienplaner.service.KalenderService;
import de.studienplaner.service.KalenderTermin;
import de.studienplaner.service.LernHeuteText;
import de.studienplaner.service.LernplanEntwurf;
import de.studienplaner.service.LernplanService;
import de.studienplaner.service.Lernbilanz;
import de.studienplaner.service.Lernstufe;
import de.studienplaner.service.MaterialplanService;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.NachholenService;
import de.studienplaner.service.StudiengangService;
import de.studienplaner.service.TagesZeilen;
import de.studienplaner.service.AufgabenTeile;
import javafx.application.Platform;
import javafx.event.Event;
import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.Pane;
import javafx.scene.layout.VBox;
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
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Lernfortschritt live (Fix-Runde 2): Ein Haken in der Karte "Heute" oder im Kalender rechnet die Box "Lernfortschritt", den Reiter "Heute", die Spalte
 * "Bilanz" und "x von n" im Materialplan sofort neu, ohne Seitenwechsel. Dazu die Zählung von "Heute: x von y" (Lerneinheit und Übungsblatt), der Knopf
 * "Überfälliges nachholen" in der Karte und der Link "Nachholen ›" in der Box bei 1280 x 820. Simulierte Mausklicks, erfundene Daten, bewegliche Uhr.
 */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({NachholenService.class, LernplanService.class, KalenderService.class, de.studienplaner.service.KlausurService.class, ModulService.class,
        de.studienplaner.service.FehlversuchService.class, StudiengangService.class, de.studienplaner.service.EinstellungService.class,
        de.studienplaner.service.ModulbereichService.class, de.studienplaner.service.PlanerService.class, de.studienplaner.service.StatistikService.class,
        de.studienplaner.service.JobService.class, MaterialplanService.class, FortschrittLiveTest.Uhr.class})
@Tag("ui")
class FortschrittLiveTest {

    static {
        try {
            Platform.startup(() -> { });
            Platform.setImplicitExit(false);
        } catch (IllegalStateException schonGestartet) {
            // Toolkit läuft schon (anderer UI-Test)
        }
    }

    static final class BeweglicheUhr extends Clock {
        static volatile Instant jetzt = Instant.parse("2027-01-25T12:00:00Z");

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
    private NachholenService nachholen;
    @Autowired
    private LernplanService lernplan;
    @Autowired
    private KalenderService kalender;
    @Autowired
    private ModulService modulService;
    @Autowired
    private StudiengangService studiengangService;
    @Autowired
    private de.studienplaner.service.JobService jobService;
    @Autowired
    private de.studienplaner.service.KlausurService klausurService;
    @Autowired
    private MaterialplanService material;

    @AfterEach
    void aufraeumen() {
        BeweglicheUhr.jetzt = Instant.parse("2027-01-25T12:00:00Z");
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

    private Studiengang profilMitPlan() {
        Studiengang p = studiengangService.profilAnlegen("Beispielfach Mu", Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER);
        for (String name : new String[] {"Mathe", "Info"}) {
            Long id = modulService.modulAnlegen(p.getId(), name, 6, 1, null, Semesterlage.BEIDE, false, null).id();
            modulService.einplanen(id, 1, 1, LocalDate.of(2027, 3, "Mathe".equals(name) ? 10 : 12), LocalTime.of(9, 0), "H1");
        }
        LernplanEntwurf e = lernplan.neuerEntwurf(p.getId());
        e.setName("Mein Plan");
        e.setZielStufe(Lernstufe.ROOKIE);
        lernplan.speichern(p.getId(), e, null);
        return p;
    }

    /** Das Menü rechts wie in der App (Karte "Heute" über der Box "Lernfortschritt") und links der Reiter "Heute" des Lern-Planers. */
    private final class Aufbau {
        final KachelSymbole symboleKarte = new KachelSymbole(kalender, jobService);
        final KachelSymbole symboleKalender = new KachelSymbole(kalender, jobService); // der Kalender hat eigene Symbole
        final AtomicInteger nachholenAufrufe = new AtomicInteger();
        final TagesBox karte;
        final SemesterBox box; // Runde 13 (P4): die Box „Lernfortschritt“ ist jetzt der Lernplan-Teil der Box „Dieses Semester“
        final LernplanHeuteAnsicht reiter;
        final BorderPane wurzel = new BorderPane();
        final Scene szene;

        Aufbau(Long profilId) {
            Runnable oeffnen = nachholenAufrufe::incrementAndGet; // dieselbe Vorschau für Knopf und Link (hier gezählt statt geöffnet)
            karte = new TagesBox(kalender, profilId, tag -> { }, termin -> { }, symboleKarte);
            karte.nachholenSetzen(() -> nachholen.ueberfaellige(profilId).size(), oeffnen);
            box = new SemesterBox(studiengangService, nachholen, profilId, () -> { }, () -> { }, p -> { }); // Runde 13 (P4)
            reiter = new LernplanHeuteAnsicht(nachholen, profilId, () -> kalender.heute(), () -> null);
            symboleKalender.nachAenderung(() -> { });
            VBox rechts = new VBox(12, karte, box);
            VBox.setVgrow(karte, javafx.scene.layout.Priority.ALWAYS);
            rechts.setMinWidth(TagesBox.BREITE);
            rechts.setPrefWidth(TagesBox.BREITE);
            rechts.setMaxWidth(TagesBox.BREITE);
            wurzel.setCenter(reiter);
            wurzel.setRight(rechts);
            szene = new Scene(wurzel, 1280, 820);
            szene.getStylesheets().add(FortschrittLiveTest.class.getResource("/studienplaner.css").toExternalForm());
            layout();
        }

        void layout() {
            for (int i = 0; i < 3; i++) {
                wurzel.applyCss();
                wurzel.layout();
            }
        }

        /** Löst die Anzeigen aus der Szene (sie melden sich dabei ab). */
        void abbauen() {
            szene.setRoot(new Pane());
        }
    }

    private static List<ErledigtSymbol> kreise(Node wurzel) {
        List<ErledigtSymbol> liste = new ArrayList<>();
        for (Node n : wurzel.lookupAll("*")) {
            if (n instanceof ErledigtSymbol s) {
                liste.add(s);
            }
        }
        return liste;
    }

    private static void klick(Node knoten) {
        Event.fireEvent(knoten, new MouseEvent(MouseEvent.MOUSE_CLICKED, 1, 1, 1, 1, MouseButton.PRIMARY, 1, false, false, false, false, true, false, false,
                true, false, false, null));
    }

    private static String planText(SemesterBox box) {
        return box.texteFuerTest().stream().filter(t -> t.contains("% erledigt")).findFirst().orElseThrow();
    }

    private static String heuteText(SemesterBox box) {
        return box.texteFuerTest().stream().filter(t -> t.startsWith("Heute")).findFirst().orElseThrow();
    }

    private static int prozent(String planText) {
        return Integer.parseInt(planText.replaceAll("^.*?(\\d+) % erledigt.*$", "$1"));
    }

    // ---------- 1: sofort neu rechnen ----------

    @Test
    void einHakenInDerKarteHeuteRechnetBoxUndReiterSofortNeuOhneSeitenwechsel() throws Exception {
        Studiengang p = profilMitPlan();
        fx(() -> {
            Aufbau a = new Aufbau(p.getId());
            try {
                int geplant = nachholen.fortschritt(p.getId()).heuteGeplant();
                assertThat(geplant).as("heute liegen Lerneinheiten des Plans").isPositive();
                String vorher = planText(a.box);
                assertThat(heuteText(a.box)).isEqualTo("Heute: 0 von " + geplant + " Einheiten erledigt.");
                assertThat(prozent(vorher)).isZero();
                assertThat(a.reiter.fortschrittFuerTest()).contains(vorher);

                klick(kreise(a.karte).get(0));
                a.layout();

                assertThat(heuteText(a.box)).as("Heute: x von y").isEqualTo("Heute: 1 von " + geplant + " Einheiten erledigt.");
                assertThat(planText(a.box)).as("Prozent und Stunden").isNotEqualTo(vorher);
                assertThat(prozent(planText(a.box))).isPositive();
                assertThat(a.reiter.fortschrittFuerTest()).as("Reiter Heute im Lern-Planer").contains(planText(a.box));
                assertThat(SeitenPruefung.gekuerzt(a.wurzel)).as("nichts mit … gekürzt").isEmpty();

                klick(kreise(a.karte).get(0)); // wieder öffnen
                assertThat(heuteText(a.box)).isEqualTo("Heute: 0 von " + geplant + " Einheiten erledigt.");
                assertThat(prozent(planText(a.box))).isZero();
            } finally {
                a.abbauen();
            }
            return null;
        });
    }

    @Test
    void einHakenImKalenderRechnetDieAnzeigenSofortNeu() throws Exception {
        Studiengang p = profilMitPlan();
        fx(() -> {
            Aufbau a = new Aufbau(p.getId());
            try {
                int geplant = nachholen.fortschritt(p.getId()).heuteGeplant();
                TagesZeilen.TagesZeile zeile = kalender.tagesZeilen(p.getId(), kalender.heute()).stream()
                        .filter(z -> z.art() == KalenderArt.LERNEINHEIT).findFirst().orElseThrow();
                // So hakt der Kalender ab: eigene Symbole, kein Bezug zur Karte "Heute".
                klick(a.symboleKalender.fuer(zeile.termin(), "#424242", 16));

                assertThat(heuteText(a.box)).isEqualTo("Heute: 1 von " + geplant + " Einheiten erledigt.");
                assertThat(prozent(planText(a.box))).isPositive();
                assertThat(a.reiter.fortschrittFuerTest()).contains(planText(a.box));
            } finally {
                a.abbauen();
            }
            return null;
        });
    }

    @Test
    void abgemeldeteAnzeigenRechnenNichtMehrUndBlockierenNichts() throws Exception {
        Studiengang p = profilMitPlan();
        fx(() -> {
            int vorher = Fortschrittsmelder.angemeldetFuerTest();
            Aufbau a = new Aufbau(p.getId());
            assertThat(Fortschrittsmelder.angemeldetFuerTest()).as("Karte, Box und Reiter sind angemeldet").isGreaterThanOrEqualTo(vorher + 3);
            a.abbauen();
            assertThat(Fortschrittsmelder.angemeldetFuerTest()).as("beim Seitenwechsel melden sie sich ab").isEqualTo(vorher);
            Fortschrittsmelder.melden(); // nichts passiert, nichts fliegt
            return null;
        });
    }

    // ---------- 2: Zählung ----------

    @Test
    void heuteZaehltLerneinheitenUndUebungsblaetterMitHakenDerStartEinesBlattsOhneHakenZaehltNicht() throws Exception {
        Studiengang p = profilMitPlan();
        Long mathe = modulService.alleModule(p.getId()).stream().filter(z -> "Mathe".equals(z.name())).findFirst().orElseThrow().id();
        LocalDate heute = LocalDate.of(2027, 1, 25);
        LocalTime zehn = LocalTime.of(10, 0);
        // Blatt A: ab heute verfügbar (START heute, Klemmbrett ohne Haken); Blatt B: heute fällig (ENDE heute mit Haken).
        kalender.eintragAnlegen(p.getId(), new KalenderEingabe(KalenderArt.UEBUNGSBLATT, "Blatt A", mathe, null, null, null, null, null, null, null, null,
                zehn, null, null, heute.plusDays(7), zehn, heute));
        kalender.eintragAnlegen(p.getId(), new KalenderEingabe(KalenderArt.UEBUNGSBLATT, "Blatt B", mathe, null, null, null, null, null, null, null, null,
                zehn, null, null, heute, zehn, heute.minusDays(6)));
        List<TagesZeilen.TagesZeile> zeilen = kalender.tagesZeilen(p.getId(), heute);
        long lerneinheiten = zeilen.stream().filter(z -> z.art() == KalenderArt.LERNEINHEIT).count();
        TagesZeilen.TagesZeile start = zeilen.stream().filter(z -> "Blatt A".equals(z.titel())).findFirst().orElseThrow();
        TagesZeilen.TagesZeile ende = zeilen.stream().filter(z -> "Blatt B".equals(z.titel())).findFirst().orElseThrow();
        assertThat(start.teil().typ()).isEqualTo(AufgabenTeile.Typ.START);
        assertThat(ende.teil().typ()).isEqualTo(AufgabenTeile.Typ.ENDE);

        NachholenService.Fortschritt vorher = nachholen.fortschritt(p.getId());
        assertThat(vorher.heuteGeplant()).as("Lerneinheiten plus die Abgabe von Blatt B; der Start von Blatt A hat keinen Haken").isEqualTo((int) lerneinheiten + 1);
        assertThat(vorher.heuteErledigt()).isZero();

        fx(() -> {
            Aufbau a = new Aufbau(p.getId());
            try {
                assertThat(a.symboleKalender.fuer(start.teil(), "#424242", 16)).as("der START hat keinen Haken").isNull();
                klick(a.symboleKalender.fuer(ende.teil(), "#424242", 16));
                assertThat(heuteText(a.box)).isEqualTo("Heute: 1 von " + (lerneinheiten + 1) + " Einheiten erledigt.");
            } finally {
                a.abbauen();
            }
            return null;
        });
        assertThat(nachholen.fortschritt(p.getId()).heuteErledigt()).isEqualTo(1);
    }

    @Test
    void terminUndFristZaehlenNicht() {
        Studiengang p = profilMitPlan();
        LocalDate heute = LocalDate.of(2027, 1, 25);
        int vorher = nachholen.fortschritt(p.getId()).heuteGeplant();
        kalender.eintragAnlegen(p.getId(), new KalenderEingabe(KalenderArt.SONSTIGES_TERMIN, "Besprechung", null, null, null,
                java.util.Set.of(heute.getDayOfWeek()), LocalTime.of(14, 0), LocalTime.of(15, 0), heute, heute, null, null, null, null, null, null));
        kalender.eintragAnlegen(p.getId(), new KalenderEingabe(KalenderArt.SONSTIGE_FRIST, "Anmeldung", null, null, null, null, null, null, null, null, null,
                null, null, null, heute, LocalTime.of(23, 0)));
        assertThat(nachholen.fortschritt(p.getId()).heuteGeplant()).isEqualTo(vorher);
    }

    // ---------- 3: Überfälliges nachholen ----------

    @Test
    void karteUndBoxBietenBeiUeberfaelligemDenKnopfUndDenLinkNachholenUndHakenRechnenSofortNeu() throws Exception {
        Studiengang p = profilMitPlan();
        BeweglicheUhr.jetzt = Instant.parse("2027-02-10T12:00:00Z");
        int ueberfaellig = nachholen.ueberfaellige(p.getId()).size();
        assertThat(ueberfaellig).isGreaterThan(1);
        fx(() -> {
            Aufbau a = new Aufbau(p.getId());
            try {
                javafx.scene.control.Button knopf = a.karte.nachholenKnopfFuerTest();
                assertThat(knopf.isVisible()).as("Knopf in der Karte Heute").isTrue();
                assertThat(knopf.getText()).isEqualTo("Überfälliges nachholen");
                // Runde 13 (P4): Überfälliges steht im Menü nur noch EINMAL (Karte „Heute“); die Box „Dieses Semester“ hat weder Zahl noch Link.
                assertThat(a.box.linkFuerTest(LernHeuteText.NACHHOLEN_LINK)).as("kein Link in der Box").isNull();
                assertThat(a.box.texteFuerTest()).noneMatch(t -> t.startsWith("⚠"));

                // nichts abgeschnitten, nichts überlappt, alles im Fenster (1280 x 820)
                assertThat(SeitenPruefung.gekuerzt(a.wurzel)).as("kein …").isEmpty();
                Bounds karteB = a.karte.localToScene(a.karte.getBoundsInLocal());
                Bounds knopfB = knopf.localToScene(knopf.getBoundsInLocal());
                assertThat(knopfB.getMinX()).isGreaterThanOrEqualTo(karteB.getMinX());
                assertThat(knopfB.getMaxX()).isLessThanOrEqualTo(karteB.getMaxX());
                assertThat(knopf.getWidth()).as("Beschriftung passt ganz in den Knopf").isGreaterThanOrEqualTo(knopf.prefWidth(-1) - 1);
                Bounds boxB = a.box.localToScene(a.box.getBoundsInLocal());
                assertThat(boxB.getMaxY()).isLessThanOrEqualTo(820);
                assertThat(knopf.getStyle()).as("kein setStyle").isEmpty();
                javafx.scene.Node liste = a.karte.lookup(".tagesbox-bildlauf");
                assertThat(knopfB.getMinY() - liste.localToScene(liste.getBoundsInLocal()).getMaxY())
                        .as("Runde 15: mindestens 8 px Luft über „Überfälliges nachholen“").isGreaterThanOrEqualTo(8);

                // Runde 13 (P4): nur noch der Knopf öffnet die Vorschau (der Link in der Box ist weg).
                knopf.fire();
                assertThat(a.nachholenAufrufe.get()).isEqualTo(1);

                // Eine überfällige Einheit abhaken: die Liste rechnet sofort neu.
                NachholenService.Ueberfaellig alt = nachholen.ueberfaellige(p.getId()).get(0);
                TagesZeilen.TagesZeile zeile = kalender.tagesZeilen(p.getId(), alt.datum()).stream()
                        .filter(z -> z.termin().eintragId().equals(alt.eintragId())).findFirst().orElseThrow();
                klick(a.symboleKalender.fuer(zeile.termin(), "#424242", 16));
                a.layout();
                assertThat(nachholen.ueberfaellige(p.getId())).hasSize(ueberfaellig - 1); // Runde 13 (P4): statt der Zahl in der Box
                assertThat(a.reiter.tabelleFuerTest().getItems()).as("Reiter Heute: Liste der Überfälligen").hasSize(ueberfaellig - 1);
            } finally {
                a.abbauen();
            }
            return null;
        });
    }

    @Test
    void ohneUeberfaelligesGibtEsWederKnopfNochLink() throws Exception {
        Studiengang p = profilMitPlan(); // heute 25.1.: noch nichts überfällig
        fx(() -> {
            Aufbau a = new Aufbau(p.getId());
            try {
                assertThat(a.karte.nachholenKnopfFuerTest().isVisible()).isFalse();
                assertThat(a.karte.nachholenKnopfFuerTest().isManaged()).isFalse();
                assertThat(a.box.linkFuerTest(LernHeuteText.NACHHOLEN_LINK)).isNull(); // Runde 13 (P4): neue Box
                assertThat(a.box.texteFuerTest()).noneMatch(t -> t.startsWith("⚠"));
            } finally {
                a.abbauen();
            }
            return null;
        });
    }

    // ---------- Bilanz und "x von n" ----------

    @Test
    void dieSpalteBilanzRechnetNachEinerMeldungSofortNeu() throws Exception {
        Studiengang p = studiengangService.profilAnlegen("Beispielfach Nu", Abschluss.BACHELOR, 3, 180, 6, 0, 4, Semesterlage.WINTER);
        Long mathe = modulService.modulAnlegen(p.getId(), "Mathe", 6, null, null, Semesterlage.BEIDE, false, null).id();
        modulService.einplanen(mathe, 3, 1);
        AtomicInteger erledigt = new AtomicInteger(7);
        fx(() -> {
            KlausurAnsicht ansicht = new KlausurAnsicht(klausurService, modulService, p);
            ansicht.lernbilanzSetzen(nr -> nr == 3 ? Map.of(mathe, new Lernbilanz(6, Lernstufe.BOSS, erledigt.get() * 120, 12 * 120)) : Map.of());
            Scene szene = new Scene(new BorderPane(ansicht), 1280, 820);
            szene.getStylesheets().add(FortschrittLiveTest.class.getResource("/studienplaner.css").toExternalForm());
            try {
                for (int i = 0; i < 4; i++) {
                    szene.getRoot().applyCss();
                    szene.getRoot().layout();
                }
                assertThat(bilanzZellen(ansicht)).anySatisfy(t -> assertThat(t).contains("7/28"));
                erledigt.set(8);
                Fortschrittsmelder.melden();
                for (int i = 0; i < 4; i++) {
                    szene.getRoot().applyCss();
                    szene.getRoot().layout();
                }
                assertThat(bilanzZellen(ansicht)).anySatisfy(t -> assertThat(t).contains("8/28"));
            } finally {
                szene.setRoot(new Pane());
            }
            return null;
        });
    }

    private static List<String> bilanzZellen(KlausurAnsicht ansicht) {
        List<String> texte = new ArrayList<>();
        var spalte = ansicht.tabelleFuerTest().getColumns().stream().filter(s -> de.studienplaner.service.LernbilanzText.SPALTE.equals(s.getText())).findFirst()
                .orElseThrow();
        for (Node n : ansicht.tabelleFuerTest().lookupAll(".table-cell")) {
            if (n instanceof javafx.scene.control.TableCell<?, ?> z && z.getTableColumn() == spalte && !z.isEmpty() && z.getText() != null) {
                texte.add(z.getText());
            }
        }
        return texte;
    }

    @Test
    void xVonNImMaterialplanRechnetNachEinerMeldungSofortNeu() throws Exception {
        Studiengang p = studiengangService.profilAnlegen("Beispielfach Xi", Abschluss.BACHELOR, 3, 180, 6, 0, 4, Semesterlage.WINTER);
        Long modul = modulService.modulAnlegen(p.getId(), "Beispielmodul", 6, null, null, Semesterlage.BEIDE, false, null).id();
        fx(() -> {
            MaterialplanDialog dialog = MaterialplanDialog.zeigen(null, material, p.getId(), modul, "Beispielmodul", LocalDate.of(2027, 1, 25));
            try {
                dialog.felderSetzenFuerTest(2, 0);
                assertThat(dialog.speichernFuerTest()).isTrue();
                assertThat(dialog.fortschrittTextFuerTest()).isEqualTo("Folien 0 von 30"); // Lauf Regeln-Anzeigen: 2 je Runde, 15 Runden

                var eintrag = kalender.termineImZeitraum(p.getId(), LocalDate.of(2027, 1, 20), LocalDate.of(2027, 2, 20)).stream()
                        .filter(t -> "Folien 1".equals(t.titel())).findFirst().orElseThrow();
                kalender.erledigtSetzen(eintrag.eintragId(), eintrag.ursprungStart(), true);
                Fortschrittsmelder.melden();

                assertThat(dialog.fortschrittTextFuerTest()).isEqualTo("Folien 1 von 30");
            } finally {
                dialog.fensterFuerTest().close();
            }
            return null;
        });
    }
}
