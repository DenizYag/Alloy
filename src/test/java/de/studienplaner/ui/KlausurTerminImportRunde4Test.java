package de.studienplaner.ui;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Studiengang;
import de.studienplaner.model.Versuchsergebnis;
import de.studienplaner.service.EinstellungService;
import de.studienplaner.service.ErgebnisAendernText;
import de.studienplaner.service.FehlversuchService;
import de.studienplaner.service.GeplantText;
import de.studienplaner.service.KlausurService;
import de.studienplaner.service.KlausurTerminImportService;
import de.studienplaner.service.KlausurTerminPlan;
import de.studienplaner.service.Leistungseinheit;
import de.studienplaner.service.KlausurTerminText;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.ModulbereichService;
import de.studienplaner.service.PlanerService;
import de.studienplaner.service.StatistikService;
import de.studienplaner.service.StudiengangService;
import javafx.application.Platform;
import javafx.scene.control.Button;
import javafx.scene.control.Hyperlink;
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
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Fixes Runde 4: Änderung hakt die Zeile an, kurze Status-Stichwörter, "Alter Termin fällt durch", Grund-Text, Regel "Ergebnis ändern",
 * Datumswähler, Knopf im Klausur-Planer, keine doppelten Hinweise. Feste Uhr: 10.02.2027 (Prüfungsphase 15.01. bis 31.03.2027).
 */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({KlausurTerminImportService.class, KlausurService.class, ModulService.class, FehlversuchService.class, StudiengangService.class,
        ModulbereichService.class, StatistikService.class, PlanerService.class, EinstellungService.class,
        KlausurTerminImportRunde4Test.FesteUhr.class})
@org.junit.jupiter.api.Tag("ui")
class KlausurTerminImportRunde4Test {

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
    private static final String BLOCK = String.join("\n", "99-1\t", "Statistik", "(Stat Statistik)", "Klausur\tMo, 15. Feb. 2027 09:00-10:30\t");

    @Autowired
    private KlausurTerminImportService dienst;
    @Autowired
    private StudiengangService studiengangService;
    @Autowired
    private KlausurService klausurService;
    @Autowired
    private ModulService modulService;
    @Autowired
    private PlanerService planerService;
    @Autowired
    private StatistikService statistikService;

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

    private KlausurTerminImportAnsicht vorschau(Studiengang p) {
        KlausurTerminImportAnsicht ansicht = new KlausurTerminImportAnsicht(dienst, p.getId(), () -> { });
        ansicht.textSetzen(BLOCK);
        ansicht.weiter();
        return ansicht;
    }

    // ---------- 1 bis 4: Haken, Status, Alter Termin, Grund ----------

    @Test
    void eineAenderungHaktDieZeileAnUndMachtUebernehmenAktiv() throws Exception {
        Studiengang p = profil("Haken");
        Long m = dienst.modulAnlegen(p.getId(), "Statistik", "Stat", 6);
        modulService.einplanen(m, 1, 1, T15, LocalTime.of(9, 0), null);
        imFx(() -> {
            KlausurTerminImportAnsicht ansicht = vorschau(p);
            var z = ansicht.zeilenFuerTest().get(0);
            assertThat(z.gewaehlt).as("schon eingetragen: nicht gewählt").isFalse();
            assertThat(FehlerkonzeptHilfe.grau(ansicht.fuss().weiter().knopf())).isTrue();
            assertThat(KlausurTerminPlan.sperrGruende(ansicht.zeilenFuerTest(), ansicht.ergebnisse())).containsExactly(KlausurTerminPlan.KEINE_ZEILE);

            ansicht.aendern(z, () -> {
                z.ort = "Raum 5";
                z.ersetzen = true;
            });
            assertThat(z.gewaehlt).as("die Änderung hakt die Zeile an").isTrue();
            assertThat(ansicht.ergebnisse().get(0).aktion()).isEqualTo(KlausurTerminPlan.Aktion.ERSETZEN);
            assertThat(FehlerkonzeptHilfe.grau(ansicht.fuss().weiter().knopf())).isFalse();
        });
    }

    @Test
    void derGrundBeiNichtsZuTunHatDenNeuenText() {
        assertThat(KlausurTerminPlan.KEINE_ZEILE).isEqualTo("Keine der Zeilen ändert bestehende Daten. Falsche Daten eingetragen? Passe sie an.");
    }

    @Test
    void derStatusIstEinKurzesStichwortMitTooltipUndDieSpalteIstBreitGenug() throws Exception {
        var neu = new KlausurTerminPlan.Ergebnis(KlausurTerminPlan.Aktion.NEU, null, null, null, null, false, false, GeplantText.WIRD_FEHLVERSUCH,
                1, 1, null, null, false, false, "Der 1. Termin (15.02.2027) wird auf Nicht bestanden gesetzt.");
        assertThat(KlausurTerminPlan.statusKurz(neu)).isEqualTo("Alter Termin fällt durch");
        assertThat(KlausurTerminPlan.statusLang(neu)).startsWith("Der 1. Termin");
        var gesperrt = new KlausurTerminPlan.Ergebnis(KlausurTerminPlan.Aktion.KEINE, KlausurTerminPlan.BESTANDEN, null, null, null, false, false,
                null, 0, 0, null);
        assertThat(KlausurTerminPlan.statusKurz(gesperrt)).isEqualTo("Gesperrt");
        assertThat(KlausurTerminPlan.statusLang(gesperrt)).isEqualTo(KlausurTerminPlan.BESTANDEN);
        imFx(() -> {
            double breite = KlausurTerminImportAnsicht.statusBreite();
            for (String s : new String[] {"Neu", "Gesperrt", "Schon eingetragen", "Alter Termin fällt durch", "Ergebnis wird gelöscht"}) {
                assertThat(breite).as("Breite gegen Textbreite von " + s)
                        .isGreaterThan(new javafx.scene.text.Text(s).getLayoutBounds().getWidth() + 40);
            }
            Studiengang p = profil("Status");
            KlausurTerminImportAnsicht ansicht = vorschau(p);
            var spalte = ansicht.tabelle().getColumns().stream().filter(c -> KlausurTerminText.KOPF_STATUS.equals(c.getText())).findFirst().orElseThrow();
            assertThat(spalte.getMinWidth()).isGreaterThanOrEqualTo(breite);
        });
    }

    @Test
    void einSpaeterTerminInEinerVorhandenenZeileLaesstUebernehmenAktivUndFragtNachDemFehlversuch() throws Exception {
        Studiengang p = profil("Fehlversuch");
        Long m = dienst.modulAnlegen(p.getId(), "Statistik", "Stat", 6);
        modulService.einplanen(m, 1, 1, T15, LocalTime.of(9, 0), null);
        var vorher = UebernehmenFrage.dialog;
        int[] gefragt = {0};
        UebernehmenFrage.dialog = t -> {
            gefragt[0]++;
            return true;
        };
        try {
            imFx(() -> {
                KlausurTerminImportAnsicht ansicht = vorschau(p);
                var z = ansicht.zeilenFuerTest().get(0);
                ansicht.aendern(z, () -> z.datum = T22);
                var e = ansicht.ergebnisse().get(0);
                assertThat(KlausurTerminPlan.statusKurz(e)).isEqualTo("Alter Termin fällt durch");
                assertThat(e.hatFehler()).as("nur ein Hinweis, kein Fehler").isFalse();
                assertThat(FehlerkonzeptHilfe.grau(ansicht.fuss().weiter().knopf())).isFalse();
                ansicht.uebernehmenFuerTest();
                assertThat(gefragt[0]).isEqualTo(1);
            });
            assertThat(modulService.versuche(m)).extracting(v -> v.ergebnis())
                    .containsExactlyInAnyOrder(Versuchsergebnis.NICHT_BESTANDEN, Versuchsergebnis.GEPLANT);
        } finally {
            UebernehmenFrage.dialog = vorher;
        }
    }

    // ---------- 5: Regel "Ergebnis ändern" ----------

    @Test
    void dasPopupKommtBeimKlickInEineZeileMitErgebnisUndWeiterUnterdruecktWeitereBisManDieZeileVerlaesst() throws Exception {
        Studiengang p = profil("Popup");
        Long m = dienst.modulAnlegen(p.getId(), "Statistik", "Stat", 6);
        modulService.einplanen(m, 1, 1, T15, LocalTime.of(9, 0), null);
        modulService.ergebnisAendern(modulService.versuche(m).get(0).id(), Versuchsergebnis.BESTANDEN, 2.0);
        var vorher = ErgebnisAendernFrage.dialog;
        String[][] letzte = {null};
        int[] gefragt = {0};
        boolean[] antwort = {true};
        ErgebnisAendernFrage.dialog = t -> {
            gefragt[0]++;
            letzte[0] = t;
            return antwort[0];
        };
        try {
            imFx(() -> {
                KlausurTerminImportAnsicht ansicht = vorschau(p);
                var z = ansicht.zeilenFuerTest().get(0);
                assertThat(ansicht.ergebnisse().get(0).sperre()).as("Ergebnis sperrt nicht mehr").isNull();

                assertThat(ansicht.klickInZeileFuerTest(z)).isTrue(); // Weiter
                assertThat(gefragt[0]).isEqualTo(1);
                assertThat(letzte[0][1]).isEqualTo("Dieser Eintrag hat ein Ergebnis (Bestanden, 2,0). Wenn du ihn änderst, wird das Ergebnis gelöscht "
                        + "und der Versuch ist wieder geplant. " + Leistungseinheit.name() + ", Notendurchschnitt und Statistik ändern sich.");
                assertThat(ansicht.klickInZeileFuerTest(z)).isTrue();
                assertThat(gefragt[0]).as("nach Weiter kein weiteres Popup, solange die Zeile in Bearbeitung ist").isEqualTo(1);

                ansicht.zeileVerlassenFuerTest();
                assertThat(ansicht.klickInZeileFuerTest(z)).isTrue();
                assertThat(gefragt[0]).as("nach dem Verlassen kommt das Popup wieder").isEqualTo(2);

                // "Zeile zurücksetzen": die Zeile bekommt ihre Ausgangswerte zurück
                ansicht.zeileVerlassenFuerTest();
                ansicht.aendern(z, () -> z.ort = "Raum 9");
                antwort[0] = false;
                assertThat(ansicht.klickInZeileFuerTest(z)).isFalse();
                assertThat(z.ort).isNull();
                assertThat(ansicht.ergebnisse().get(0).aktion()).isEqualTo(KlausurTerminPlan.Aktion.KEINE);
            });
        } finally {
            ErgebnisAendernFrage.dialog = vorher;
        }
    }

    @Test
    void speichernLoeschtDasErgebnisUndDieStatistikRechnetNeu() throws Exception {
        Studiengang p = profil("Loeschen");
        Long m = dienst.modulAnlegen(p.getId(), "Statistik", "Stat", 6);
        modulService.einplanen(m, 1, 1, T15, LocalTime.of(9, 0), null);
        modulService.ergebnisAendern(modulService.versuche(m).get(0).id(), Versuchsergebnis.BESTANDEN, 2.0);
        String statistikVorher = statistikService.statistikVon(p.getId()).toString();
        var vorherFrage = UebernehmenFrage.dialog;
        UebernehmenFrage.dialog = t -> true; // die Warnliste nennt das Ergebnis, das gelöscht wird
        try {
        imFx(() -> {
            KlausurTerminImportAnsicht ansicht = vorschau(p);
            var z = ansicht.zeilenFuerTest().get(0);
            ansicht.aendern(z, () -> {
                z.ort = "Raum 9";
                z.ersetzen = true;
            });
            var e = ansicht.ergebnisse().get(0);
            assertThat(e.ergebnisWirdGeloescht()).isTrue();
            assertThat(KlausurTerminPlan.statusKurz(e)).isEqualTo(ErgebnisAendernText.STATUS_KURZ);
            ansicht.uebernehmenFuerTest();
        });
        } finally {
            UebernehmenFrage.dialog = vorherFrage;
        }
        var versuche = modulService.versuche(m);
        assertThat(versuche).hasSize(1);
        assertThat(versuche.get(0).ergebnis()).isEqualTo(Versuchsergebnis.GEPLANT);
        assertThat(versuche.get(0).note()).isNull();
        assertThat(versuche.get(0).ort()).isEqualTo("Raum 9");
        assertThat(statistikService.statistikVon(p.getId()).toString()).as("Statistik rechnet neu").isNotEqualTo(statistikVorher);
        assertThat(modulService.alleModule(p.getId()).get(0).status()).isNotEqualTo(de.studienplaner.model.ModulStatus.BESTANDEN);
    }

    @Test
    void zellBearbeitungUndFormularLoeschenDasErgebnisNurNachDerBestaetigung() throws Exception {
        Studiengang p = profil("Zelle");
        Long m = dienst.modulAnlegen(p.getId(), "Statistik", "Stat", 6);
        modulService.einplanen(m, 1, 1, T15, LocalTime.of(9, 0), null);
        Long id = modulService.versuche(m).get(0).id();
        modulService.ergebnisAendern(id, Versuchsergebnis.NICHT_BESTANDEN, null);
        // ohne Bestätigung ändert terminSetzen das Ergebnis nicht, mit Bestätigung ist der Versuch wieder geplant
        klausurService.terminSetzen(id, T15, LocalTime.of(10, 0), null, false);
        assertThat(modulService.versuche(m).get(0).ergebnis()).isEqualTo(Versuchsergebnis.NICHT_BESTANDEN);
        klausurService.terminSetzen(id, T15, LocalTime.of(11, 0), null, false, true);
        var v = modulService.versuche(m).get(0);
        assertThat(v.ergebnis()).isEqualTo(Versuchsergebnis.GEPLANT);
        assertThat(v.uhrzeit()).isEqualTo(LocalTime.of(11, 0));
        assertThat(modulService.versuche(m)).as("der Versuch bleibt bestehen und zählt weiter").hasSize(1);
    }

    // ---------- 6: Datumswähler ----------

    @Test
    void derDatumswaehlerSperrtTageAusserhalbDerPruefungsphase() throws Exception {
        Studiengang p = profil("Datum");
        dienst.modulAnlegen(p.getId(), "Statistik", "Stat", 6);
        imFx(() -> {
            KlausurTerminImportAnsicht ansicht = vorschau(p);
            assertThat(ansicht.tagWaehlbar(T15)).isTrue();
            assertThat(ansicht.tagWaehlbar(LocalDate.of(2027, 1, 14))).isFalse();
            assertThat(ansicht.tagWaehlbar(LocalDate.of(2027, 4, 1))).isFalse();
            javafx.scene.Scene szene = new javafx.scene.Scene(ansicht, 1280, 820);
            ansicht.applyCss();
            ansicht.layout();
            assertThat(ansicht.lookupAll(".date-picker")).as("die Datumszelle ist ein Datumswähler").isNotEmpty();
            assertThat(szene).isNotNull();
        });
    }

    // ---------- 7 und 8: Knopf im Klausur-Planer, keine doppelten Hinweise ----------

    @Test
    void derImportKnopfStehtGanzRechtsInDerZeileMitEinplanenUndAbbrechenOhneTextLinkDaneben() throws Exception {
        Studiengang p = profil("Planer Knopf");
        for (int i = 0; i < 14; i++) {
            modulService.einplanen(dienst.modulAnlegen(p.getId(), "Modul " + i, "M" + i, 6), 1);
        }
        imFx(() -> {
            PlanerSeite planer = new PlanerSeite(modulService, klausurService, statistikService, studiengangService, planerService, p, x -> { }, 1);
            planer.importOeffnerSetzen(() -> { });
            SeitenPruefung.pruefe("Klausur-Planer", planer);
            Button knopf = (Button) planer.lookupAll(".button").stream()
                    .filter(n -> n instanceof Button b && KlausurTerminText.KNOPF.equals(b.getText())).findFirst().orElseThrow();
            var zeile = (javafx.scene.layout.HBox) knopf.getParent();
            var kinder = zeile.getChildren();
            assertThat(kinder.get(kinder.size() - 1)).as("ganz rechts").isSameAs(knopf);
            assertThat(kinder).extracting(n -> n instanceof Formularbausteine.GrundKnopf g ? g.knopf().getText() : n instanceof Button b ? b.getText() : "")
                    .contains("Einplanen", "Abbrechen");
            assertThat(knopf.getTooltip().getText()).isEqualTo(KlausurTerminText.HINWEIS_TERMINE);
            assertThat(planer.lookupAll(".hyperlink").stream().map(n -> ((Hyperlink) n).getText())).doesNotContain(KlausurTerminText.HINWEIS_TERMINE);
            // die Seite scrollt nicht als Ganzes, die Tabelle zeigt mindestens 8 Zeilen (Prüfung in Runde 3 mit demselben Aufbau)
            var scroll = (javafx.scene.control.ScrollPane) planer.getScene().getRoot().lookupAll(".seiten-scroll").stream().findFirst().orElseThrow();
            assertThat(scroll.lookupAll(".scroll-bar").stream().anyMatch(n -> n instanceof javafx.scene.control.ScrollBar b
                    && b.getOrientation() == javafx.geometry.Orientation.VERTICAL && b.isVisible() && b.getParent() == scroll)).isFalse();
        });
    }

    @Test
    void inDerKlausuruebersichtStehtDerHinweisNurAlsTooltipDesKnopfs() throws Exception {
        Studiengang p = profil("Uebersicht Knopf");
        modulService.einplanen(dienst.modulAnlegen(p.getId(), "Statistik", "Stat", 6), 1); // ein Versuch ohne Termin
        imFx(() -> {
            KlausurAnsicht ansicht = new KlausurAnsicht(klausurService, modulService, p);
            ansicht.importOeffnerSetzen(() -> { });
            Button knopf = (Button) ansicht.lookupAll(".button").stream()
                    .filter(n -> n instanceof Button b && KlausurTerminText.KNOPF.equals(b.getText())).findFirst().orElseThrow();
            assertThat(knopf.getTooltip().getText()).isEqualTo(KlausurTerminText.HINWEIS_TERMINE);
            assertThat(knopf.getParent().getChildrenUnmodifiable()).noneMatch(n -> n instanceof Hyperlink);
        });
    }
}
