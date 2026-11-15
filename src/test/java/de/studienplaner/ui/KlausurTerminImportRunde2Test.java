package de.studienplaner.ui;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Pruefungsform;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Versuchsergebnis;
import de.studienplaner.repository.ModulRepository;
import de.studienplaner.service.EinstellungService;
import de.studienplaner.service.FehlversuchService;
import de.studienplaner.service.KlausurService;
import de.studienplaner.service.KlausurTerminImportService;
import de.studienplaner.service.KlausurTerminParser;
import de.studienplaner.service.KlausurTerminPlan;
import de.studienplaner.service.KlausurTerminText;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.ModulbereichService;
import de.studienplaner.service.PlanerService;
import de.studienplaner.service.StatistikService;
import de.studienplaner.service.StudiengangService;
import javafx.application.Platform;
import javafx.scene.control.Button;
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
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/** Fixes Runde 2 des Klausur-Termin-Imports: Termin ohne Datum, Art-Warnung, zweiter Import, Knopf in den Optionen, kein Seitenscroller. */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({KlausurTerminImportService.class, KlausurService.class, ModulService.class, FehlversuchService.class, StudiengangService.class,
        ModulbereichService.class, StatistikService.class, PlanerService.class, EinstellungService.class,
        KlausurTerminImportRunde2Test.FesteUhr.class})
@org.junit.jupiter.api.Tag("ui")
class KlausurTerminImportRunde2Test {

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

    private static final String BLOCK = String.join("\n", "99-1\t", "Statistik", "(Stat Statistik)",
            "Klausur\tMo, 15. Feb. 2027 09:00-10:30\t");
    private static final String REFERAT = String.join("\n", "99-3\t", "Seminar", "(Sem Seminar)", "Referat\tk.Terminbuchung\tAusgewählt");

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
    @Autowired
    private EinstellungService einstellungService;
    @Autowired
    private PlanerService planerService;
    @Autowired
    private StatistikService statistikService;
    @Autowired
    private ModulbereichService modulbereichService;

    private void entityManagerFlush() {
        // ohne Test-Transaktion ist alles schon gespeichert
    }

    private Long profil(String name) {
        return studiengangService.profilAnlegen(name, Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER).getId();
    }

    private List<KlausurTerminPlan.Zeile> zeilen(Long profil, String text) {
        var module = dienst.module(profil);
        List<KlausurTerminPlan.Zeile> zeilen = new ArrayList<>();
        for (var p : KlausurTerminParser.lesen(text).zeilen()) {
            zeilen.add(new KlausurTerminPlan.Zeile(p, KlausurTerminImportService.modulFinden(module, p)));
        }
        KlausurTerminPlan.standardAuswahl(zeilen, dienst.stand(profil));
        return zeilen;
    }

    private List<KlausurTerminPlan.Ergebnis> plan(Long profil, List<KlausurTerminPlan.Zeile> zeilen) {
        return KlausurTerminPlan.pruefen(zeilen, dienst.stand(profil), dienst.regeln(profil));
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

    // ---------- 1. Termin ohne Datum ----------

    @Test
    void eineZeileOhneDatumWirdAlsTerminOhneDatumGespeichertMitArtUndHinweis() {
        Long profil = profil("Ohne Datum");
        Long modul = dienst.modulAnlegen(profil, "Seminar", "Sem", 6);
        var zeilen = zeilen(profil, REFERAT);
        var ergebnisse = plan(profil, zeilen);
        assertThat(zeilen.get(0).gewaehlt).isTrue();
        assertThat(ergebnisse.get(0).sperre()).isNull();
        assertThat(ergebnisse.get(0).aktion()).isEqualTo(KlausurTerminPlan.Aktion.NEU);
        assertThat(ergebnisse.get(0).hinweis()).isEqualTo("Termin selbst beantragen");
        assertThat(KlausurTerminPlan.uebernehmbar(zeilen, ergebnisse)).isTrue();

        assertThat(dienst.uebernehmen(profil, zeilen, ergebnisse, false).uebernommen()).isEqualTo(1);

        var versuch = modulService.versuche(modul).get(0);
        assertThat(versuch.datum()).isNull();
        assertThat(versuch.semester()).isEqualTo(1);
        assertThat(versuch.kommentar()).isEqualTo("Termin selbst beantragen"); // der Hinweis steht auch am Eintrag
        assertThat(klausurService.art(versuch.id())).isEqualTo(Pruefungsform.REFERAT_AUSARBEITUNG);
        // Bei Datum steht in Klausur-Planer und Klausurübersicht der übliche Fehler (die Warnung "kein Datum")
        assertThat(versuch.markierungen()).as("Warnung zum Datum").isNotEmpty();
    }

    // ---------- 2. Art-Warnung ----------

    @Test
    void dieArtWarnungErscheintMitListeUndBeidenKnoepfenAuchBeiEinemVorhandenenEintrag() throws Exception {
        Long profil = profil("Art Warnung");
        Long modul = dienst.modulAnlegen(profil, "Statistik", "Stat", 6);
        modulService.einplanen(modul, 1, 1, LocalDate.of(2027, 2, 15), LocalTime.of(14, 0), "Alter Raum");
        var m = modulRepository.findById(modul).orElseThrow();
        m.setPruefungsform(Pruefungsform.MUENDLICH);
        modulRepository.save(m);
        List<String[]> fragen = new ArrayList<>();
        var vorher = KlausurTerminImportAnsicht.artFrage;
        try {
            KlausurTerminImportAnsicht.artFrage = t -> {
                fragen.add(t);
                return fragen.size() == 2; // erst "Nochmal bearbeiten", dann "Weiter"
            };
            KlausurTerminImportAnsicht[] ansicht = new KlausurTerminImportAnsicht[1];
            imFx(() -> {
                ansicht[0] = new KlausurTerminImportAnsicht(dienst, profil, () -> { });
                ansicht[0].textSetzen(BLOCK);
                ansicht[0].weiter();
                var z = ansicht[0].zeilenFuerTest().get(0);
                z.gewaehlt = true; // der Eintrag steht schon da (Uhrzeit und Ort sind anders): aktualisieren
                z.ersetzen = true;
                ansicht[0].neuBerechnenFuerTest();
                assertThat(ansicht[0].ergebnisse().get(0).artAbweichung()).isTrue();
                ansicht[0].uebernehmenFuerTest(); // "Nochmal bearbeiten": nichts passiert
            });
            assertThat(fragen).hasSize(1);
            assertThat(fragen.get(0)[0]).isEqualTo(KlausurTerminText.ART_WARNUNG_TITEL);
            assertThat(fragen.get(0)[1]).contains("Stat: Modul-Art Mündliche Prüfung, neue Art Klausur");
            assertThat(fragen.get(0)[2]).isEqualTo("Weiter (Modul-Art wird angepasst)");
            assertThat(fragen.get(0)[3]).isEqualTo("Nochmal bearbeiten");
            assertThat(modulRepository.findById(modul).orElseThrow().getPruefungsform()).isEqualTo(Pruefungsform.MUENDLICH);
            assertThat(modulService.versuche(modul).get(0).ort()).isEqualTo("Alter Raum");

            imFx(() -> ansicht[0].uebernehmenFuerTest()); // "Weiter"
            assertThat(fragen).hasSize(2);
            assertThat(modulRepository.findById(modul).orElseThrow().getPruefungsform()).isEqualTo(Pruefungsform.KLAUSUR);
            assertThat(modulService.versuche(modul).get(0).uhrzeit()).isEqualTo(LocalTime.of(9, 0)); // aktualisiert, nicht doppelt
            assertThat(modulService.versuche(modul)).hasSize(1);
        } finally {
            KlausurTerminImportAnsicht.artFrage = vorher;
        }
    }

    // ---------- 3. Zweiter Import ----------

    @Test
    void beimZweitenImportAktualisiertTermin1Auf2DenVorhandenenEintragOhneDoppelung() {
        Long profil = profil("Zweiter Import");
        Long modul = dienst.modulAnlegen(profil, "Statistik", "Stat", 6);
        var erste = zeilen(profil, BLOCK);
        dienst.uebernehmen(profil, erste, plan(profil, erste), false);
        assertThat(modulService.versuche(modul)).hasSize(1);

        var zeilen = zeilen(profil, BLOCK);
        var z = zeilen.get(0);
        assertThat(z.gewaehlt).as("schon eingetragen: Haken standardmäßig aus").isFalse();
        var e = plan(profil, zeilen).get(0);
        assertThat(e.vorhanden()).isTrue();
        assertThat(e.hinweis()).isEqualTo("Schon eingetragen");
        assertThat(e.termin()).isEqualTo(1);
        assertThat(e.versuchNr()).isEqualTo(1);
        assertThat(e.frageErsetzen()).as("gleiche Uhrzeit, kein Ort: nichts zu ersetzen").isFalse();

        z.gewaehlt = true;
        z.termin = 2; // Termin 1 wird zu 2
        var e2 = plan(profil, zeilen).get(0);
        assertThat(e2.aktion()).isEqualTo(KlausurTerminPlan.Aktion.ERSETZEN);
        assertThat(e2.terminFehler()).isNull();
        dienst.uebernehmen(profil, zeilen, plan(profil, zeilen), false);
        var versuche = modulService.versuche(modul);
        assertThat(versuche).as("kein zweiter Eintrag").hasSize(1);
        assertThat(versuche.get(0).terminNr()).isEqualTo(2);
    }

    @Test
    void ErsetzenFragtNurBeiAnderenWertenUndAktualisiertDannUhrzeitUndOrt() {
        Long profil = profil("Ersetzen");
        Long modul = dienst.modulAnlegen(profil, "Statistik", "Stat", 6);
        modulService.einplanen(modul, 1, 1, LocalDate.of(2027, 2, 15), LocalTime.of(14, 0), "Alter Raum");
        var zeilen = zeilen(profil, BLOCK);
        var z = zeilen.get(0);
        assertThat(z.gewaehlt).isFalse();
        var e = plan(profil, zeilen).get(0);
        assertThat(e.frageErsetzen()).isTrue();
        assertThat(e.aktion()).isEqualTo(KlausurTerminPlan.Aktion.KEINE); // Standard: aus
        z.gewaehlt = true;
        dienst.uebernehmen(profil, zeilen, plan(profil, zeilen), false);
        assertThat(modulService.versuche(modul).get(0).ort()).isEqualTo("Alter Raum");
        z.ersetzen = true;
        dienst.uebernehmen(profil, zeilen, plan(profil, zeilen), false);
        assertThat(modulService.versuche(modul).get(0).uhrzeit()).isEqualTo(LocalTime.of(9, 0));
        assertThat(modulService.versuche(modul)).hasSize(1);
    }

    @Test
    void einVersuchMitErgebnisWirdBeimUebernehmenWiederGeplant() {
        Long profil = profil("Mit Ergebnis");
        Long modul = dienst.modulAnlegen(profil, "Statistik", "Stat", 6);
        modulService.einplanen(modul, 1, 1, LocalDate.of(2027, 2, 15), LocalTime.of(14, 0), "Alter Raum");
        modulService.ergebnisAendern(modulService.versuche(modul).get(0).id(), Versuchsergebnis.NICHT_BESTANDEN, null);
        var zeilen = zeilen(profil, BLOCK);
        zeilen.get(0).gewaehlt = true;
        zeilen.get(0).ersetzen = true;
        assertThat(plan(profil, zeilen).get(0).aktion()).as("ohne eigene Änderung bleibt der Eintrag unberührt")
                .isEqualTo(KlausurTerminPlan.Aktion.KEINE);
        zeilen.get(0).ort = "Neuer Raum";
        var e = plan(profil, zeilen).get(0);
        assertThat(e.sperre()).isNull();
        assertThat(e.ergebnisWirdGeloescht()).isTrue();
        dienst.uebernehmen(profil, zeilen, plan(profil, zeilen), false);
        var v = modulService.versuche(modul).get(0);
        assertThat(v.ergebnis()).isEqualTo(Versuchsergebnis.GEPLANT); // Regel "Ergebnis ändern": Ergebnis weg, Versuch bleibt
        assertThat(modulService.versuche(modul)).hasSize(1);
    }

    @Test
    void beimVerschiebenGeltenDieRegelnMaximalZweiTermineUndKeineDoppelteNummer() {
        Long profil = profil("Verschieben");
        Long modul = dienst.modulAnlegen(profil, "Statistik", "Stat", 6);
        // zwei geplante Termine mit Datum (Bestand): erst ohne Datum einplanen, dann den späteren und danach den früheren Termin eintragen
        modulService.einplanen(modul, 1, 1);
        modulService.einplanen(modul, 1, 2);
        entityManagerFlush();
        for (var v : modulService.versuche(modul).reversed()) { // erst der spätere, dann der frühere Termin: keine Rückfrage
            klausurService.terminSetzen(v.id(), v.terminNr() == 1 ? LocalDate.of(2027, 2, 15) : LocalDate.of(2027, 2, 22), null, null);
        }
        String zweiter = String.join("\n", "99-1\t", "Statistik", "(Stat Statistik)", "Klausur\tMo, 22. Feb. 2027 09:00\t");
        var zeilen = zeilen(profil, zweiter);
        var z = zeilen.get(0);
        z.gewaehlt = true;
        z.termin = 1; // Regel Y: Termin 1 ist belegt, die Zeile ersetzt diesen Eintrag (kein Fehler mehr)
        var e = plan(profil, zeilen).get(0);
        assertThat(e.terminFehler()).isNull();
        assertThat(e.vorhanden()).isTrue();
        assertThat(KlausurTerminPlan.uebernehmbar(zeilen, plan(profil, zeilen))).isTrue();
        z.termin = null;
        // A2-B4: Bei einem vorhandenen Eintrag wird die Versuchsnummer nur angezeigt (berechnet), eine alte Eingabe ist ohne Wirkung
        z.versuchNr = 1;
        assertThat(plan(profil, zeilen).get(0).versuchFehler()).isNull();
        z.versuchNr = 5;
        assertThat(plan(profil, zeilen).get(0).versuchFehler()).isNull();
    }

    // ---------- 4. Optionen ----------

    @Test
    void inDenOptionenStehtDerKlausurTerminImportNebenDemStineImport() throws Exception {
        Long profil = profil("Optionen");
        imFx(() -> {
            OptionenAnsicht ansicht = new OptionenAnsicht(einstellungService, profil, () -> { });
            boolean[] geoeffnet = {false};
            ansicht.klausurImportOeffnerSetzen(() -> geoeffnet[0] = true);
            SeitenPruefung.pruefe("Optionen", ansicht);
            Button stine = ansicht.importKnopf(de.studienplaner.service.OptionenText.STINE_TITEL);
            Button termine = ansicht.importKnopf(KlausurTerminText.TITEL);
            assertThat(termine.isVisible()).isTrue();
            assertThat(termine.getStyleClass()).isEqualTo(stine.getStyleClass()); // gleicher Stil
            var s = stine.localToScene(stine.getBoundsInLocal());
            var t = termine.localToScene(termine.getBoundsInLocal());
            // F1 (Block C2): Karten nebeneinander, gleiche Höhe der Knöpfe, Klausur-Termin-Import rechts neben dem Module-Import
            assertThat(t.getMinY()).isEqualTo(s.getMinY());
            assertThat(t.getMinX()).isGreaterThan(s.getMaxX() - 1);
            termine.fire();
            assertThat(geoeffnet[0]).isTrue();
        });
    }

    @Test
    void dieOptionenSindImHauptfensterMitDemKlausurImportVerdrahtet() throws Exception {
        String quelle = java.nio.file.Files.readString(java.nio.file.Path.of("src/main/java/de/studienplaner/ui/StudienplanerFx.java"));
        assertThat(quelle).contains("ansicht.klausurImportOeffnerSetzen(");
    }

    // ---------- 5. Kein Seitenscroller ----------

    @Test
    void dieKlausurSeitenScrollenNieAlsGanzesBei1280x820() throws Exception {
        var studiengang = studiengangService.profilAnlegen("Seitenscroll", Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER);
        Long profil = studiengang.getId();
        for (int i = 0; i < 25; i++) {
            modulService.einplanen(dienst.modulAnlegen(profil, "Modul " + i, "M" + i, 6), 1);
        }
        imFx(() -> {
            KlausurAnsicht ohne = new KlausurAnsicht(klausurService, modulService, studiengang);
            PlanerSeite planerOhne = new PlanerSeite(modulService, klausurService, statistikService, studiengangService, planerService,
                    studiengang, p -> { }, 1);
            SeitenPruefung.pruefe("ohne A", ohne);
            SeitenPruefung.pruefe("ohne B", planerOhne);
            System.out.println("MASS5 ohne Knopf: Übersicht min " + ohne.minHeight(1280) + " pref " + ohne.prefHeight(1280)
                    + " | Planer min " + planerOhne.minHeight(1280) + " pref " + planerOhne.prefHeight(1280));
            KlausurAnsicht uebersicht = new KlausurAnsicht(klausurService, modulService, studiengang);
            uebersicht.importOeffnerSetzen(() -> { });
            System.out.println("MASS5 mit Knopf: Übersicht min " + uebersicht.minHeight(1280));
            seitenScrollerPruefen("Klausurübersicht", uebersicht);
            PlanerSeite planer = new PlanerSeite(modulService, klausurService, statistikService, studiengangService, planerService,
                    studiengang, p -> { }, 1);
            planer.importOeffnerSetzen(() -> { });
            System.out.println("MASS5 mit Knopf: Planer min " + planer.minHeight(1280));
            assertThat(planer.minHeight(1280)).as("der Knopf in der Titelzeile macht die Seite nicht höher").isLessThanOrEqualTo(planerOhne.minHeight(1280) + 1);
            assertThat(uebersicht.minHeight(1280)).isLessThanOrEqualTo(ohne.minHeight(1280) + 1);
            assertThat(planer.zurueckZeileFuerTest()).as("keine Zusatzzeile oben: der Knopf sitzt in der Titelzeile").isNull();
            seitenScrollerPruefen("Klausur-Planer", planer);
        });
    }

    private static void seitenScrollerPruefen(String name, javafx.scene.Node seite) {
        SeitenPruefung.pruefe(name, seite);
        var rahmen = (javafx.scene.control.ScrollPane) seite.getScene().getRoot().lookupAll(".seiten-scroll").stream().findFirst().orElseThrow();
        double inhalt = ((javafx.scene.layout.Region) seite).minHeight(SeitenPruefung.BREITE);
        assertThat(inhalt).as(name + ": Mindesthöhe des Inhalts, sichtbar " + rahmen.getViewportBounds().getHeight())
                .isLessThanOrEqualTo(rahmen.getViewportBounds().getHeight() + 0.5);
        assertThat(rahmen.lookupAll(".scroll-bar").stream().anyMatch(n -> n instanceof javafx.scene.control.ScrollBar bar
                && bar.getOrientation() == javafx.geometry.Orientation.VERTICAL && bar.isVisible() && bar.getParent() == rahmen))
                .as(name + ": die Seite scrollt nicht als Ganzes").isFalse();
    }

    /** Block C2 (F7): Das gemeinsame Fenster "Neues Modul anlegen" bleibt im Klausur-Termin-Import mit Name und Kürzel aus Stine vorbelegt. */
    @Test
    void neuesModulAnlegenBleibtImKlausurTerminImportVorbelegt() throws Exception {
        Long profil = profil("Quick Klausur");
        String[] vorbelegt = new String[2];
        var vorher = ModulSchnellAnlegen.fenster;
        try {
            ModulSchnellAnlegen.fenster = (name, kuerzel, anleger) -> {
                vorbelegt[0] = name;
                vorbelegt[1] = kuerzel;
                return null; // abgebrochen
            };
            imFx(() -> {
                KlausurTerminImportAnsicht ansicht = new KlausurTerminImportAnsicht(dienst, profil, () -> { });
                ansicht.textSetzen(BLOCK);
                ansicht.weiter();
                var z = ansicht.zeilenFuerTest().get(0);
                try {
                    var m = KlausurTerminImportAnsicht.class.getDeclaredMethod("schnellAnlegen", de.studienplaner.service.KlausurTerminPlan.Zeile.class);
                    m.setAccessible(true);
                    m.invoke(ansicht, z);
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException(e);
                }
                assertThat(vorbelegt[0]).isEqualTo(z.quelle.name()).isNotBlank();
                assertThat(vorbelegt[1]).isEqualTo(z.quelle.kuerzel());
            });
        } finally {
            ModulSchnellAnlegen.fenster = vorher;
        }
    }
}
