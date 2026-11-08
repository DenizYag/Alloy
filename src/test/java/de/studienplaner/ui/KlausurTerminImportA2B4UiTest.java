package de.studienplaner.ui;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Studiengang;
import de.studienplaner.model.Versuchsergebnis;
import de.studienplaner.service.EinstellungService;
import de.studienplaner.service.FehlversuchService;
import de.studienplaner.service.GeplantText;
import de.studienplaner.service.KlausurService;
import de.studienplaner.service.KlausurTerminImportService;
import de.studienplaner.service.KlausurTerminText;
import de.studienplaner.service.ModulEingabe;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.ModulbereichService;
import de.studienplaner.service.PlanerService;
import de.studienplaner.service.StatistikService;
import de.studienplaner.service.StudiengangService;
import de.studienplaner.service.VoraussetzungenEingabe;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TableCell;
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
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A2-B4, Klausur-Termin-Import (gerendert, 1280 x 820, erfundene Daten, fester Tag 10.02.2027): die Versuchsnummer eines vorhandenen Eintrags
 * ist nur Anzeige, die orange Warnung beim Löschen des Ergebnisses (Zelle Status, ⚠) und die Voraussetzungs-Warnung (Zelle Modul, ⚠). Beide
 * sperren "Übernehmen" nicht.
 */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({KlausurTerminImportService.class, KlausurService.class, ModulService.class, FehlversuchService.class, StudiengangService.class,
        ModulbereichService.class, StatistikService.class, PlanerService.class, EinstellungService.class,
        KlausurTerminImportA2B4UiTest.FesteUhr.class})
@Tag("ui")
class KlausurTerminImportA2B4UiTest {

    static {
        try {
            Platform.startup(() -> { });
            Platform.setImplicitExit(false);
        } catch (IllegalStateException schonGestartet) {
            // Toolkit läuft schon (anderer UI-Test)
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

    private static final LocalDate V_DATUM = LocalDate.of(2027, 2, 15);
    private static final LocalDate G_DATUM = LocalDate.of(2027, 2, 17);
    private static final LocalDate NEU = LocalDate.of(2027, 2, 24);

    @Autowired
    private KlausurTerminImportService dienst;
    @Autowired
    private StudiengangService studiengangService;
    @Autowired
    private KlausurService klausurService;
    @Autowired
    private ModulService modulService;

    @AfterEach
    void aufraeumen() {
        studiengangService.alleProfile().forEach(p -> studiengangService.profilLoeschen(p.getId()));
    }

    private Studiengang profil() {
        return studiengangService.profilAnlegen("A2B4", Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER);
    }

    private static String block(String nr, String name, String kuerzel, String datum) {
        return String.join("\n", nr + "\t", name, "(" + kuerzel + " " + name + ")", "Klausur\t" + datum + " 09:00-10:30\t");
    }

    private static void imFx(Runnable aktion) throws Exception {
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

    private KlausurTerminImportAnsicht vorschau(Studiengang p, String text) {
        KlausurTerminImportAnsicht ansicht = new KlausurTerminImportAnsicht(dienst, p.getId(), () -> { });
        ansicht.textSetzen(text);
        ansicht.weiter();
        SeitenPruefung.pruefe("Klausur-Termin-Import, Vorschau", ansicht);
        return ansicht;
    }

    /** Die gerenderte Zelle der Spalte {@code spalte} in der Zeile des Moduls mit diesem Kürzel. */
    private static TableCell<?, ?> zelle(Node wurzel, String spalte, String kuerzel) {
        for (Node n : wurzel.lookupAll(".table-cell")) {
            if (n instanceof TableCell<?, ?> z && !z.isEmpty() && z.getTableColumn() != null && spalte.equals(Formularbausteine.spaltenTitel(z.getTableColumn()))
                    && z.getTableRow().getItem() instanceof de.studienplaner.service.KlausurTerminPlan.Zeile zeile && kuerzel.equals(zeile.name())) {
                return z;
            }
        }
        throw new AssertionError("Zelle " + spalte + " der Zeile " + kuerzel + " nicht gefunden");
    }

    /** Der Text der ⚠-Zelle der Zeile ("⚠ 1"); null, wenn die Zeile keins zeigt. */
    private static String warnText(Node wurzel, String kuerzel) {
        for (Node n : wurzel.lookupAll(".table-cell")) {
            if (n instanceof TableCell<?, ?> z && !z.isEmpty() && z.getText() != null && z.getText().startsWith("⚠")
                    && z.getTableRow().getItem() instanceof de.studienplaner.service.KlausurTerminPlan.Zeile zeile && kuerzel.equals(zeile.name())) {
                return z.getText();
            }
        }
        return null;
    }

    private static boolean orange(TableCell<?, ?> zelle) {
        return zelle.getPseudoClassStates().contains(Formularbausteine.WARNFELD);
    }

    // ---------- 2. Versuchsnummer ----------

    @Test
    void beiVorhandenenEintraegenIstDieVersuchsnummerNurAnzeigeBeiNeuenEineAuswahl() throws Exception {
        Studiengang p = profil();
        Long stat = dienst.modulAnlegen(p.getId(), "Statistik", "Stat", 6);
        dienst.modulAnlegen(p.getId(), "Informatik", "Inf", 6);
        modulService.einplanen(stat, 1, 1, V_DATUM, LocalTime.of(9, 0), null); // vorhanden
        imFx(() -> {
            KlausurTerminImportAnsicht ansicht = vorschau(p, block("99-1", "Statistik", "Stat", "Mo, 15. Feb. 2027") + "\n"
                    + block("99-2", "Informatik", "Inf", "Mo, 22. Feb. 2027"));
            TableCell<?, ?> vorhanden = zelle(ansicht, KlausurTerminText.KOPF_VERSUCH, "Stat");
            assertThat(vorhanden.getText()).as("die berechnete Nummer als Text").isEqualTo("1");
            assertThat(vorhanden.getGraphic()).as("keine Auswahl").isNull();
            assertThat(vorhanden.getTooltip().getText()).isEqualTo(KlausurTerminText.VERSUCH_ANZEIGE_TIPP);
            TableCell<?, ?> neu = zelle(ansicht, KlausurTerminText.KOPF_VERSUCH, "Inf");
            assertThat(neu.getGraphic()).as("ein neuer Eintrag bekommt die Auswahl").isInstanceOf(ComboBox.class);
        });
    }

    // ---------- 3. Ergebnis löschen ----------

    @Test
    void faelltBeimLoeschenDesErgebnissesEinAndererTerminDurchIstDieStatusZelleOrangeUndUebernehmenBleibtMoeglich() throws Exception {
        Studiengang p = profil();
        Long stat = dienst.modulAnlegen(p.getId(), "Statistik", "Stat", 6);
        modulService.einplanen(stat, 1, 1);
        modulService.einplanen(stat, 1, 2);
        var versuche = modulService.versuche(stat);
        Long erster = versuche.stream().filter(v -> v.terminNr() == 1).findFirst().orElseThrow().id();
        Long zweiter = versuche.stream().filter(v -> v.terminNr() == 2).findFirst().orElseThrow().id();
        klausurService.terminSetzen(zweiter, G_DATUM, null, null);
        klausurService.terminSetzen(erster, V_DATUM, null, null);
        modulService.ergebnisAendern(erster, Versuchsergebnis.NICHT_BESTANDEN, null);
        imFx(() -> {
            KlausurTerminImportAnsicht ansicht = vorschau(p, block("99-1", "Statistik", "Stat", "Mo, 15. Feb. 2027"));
            var z = ansicht.zeilenFuerTest().get(0);
            // ohne Änderung steht nichts an
            assertThat(orange(zelle(ansicht, KlausurTerminText.KOPF_STATUS, "Stat"))).isFalse();
            ansicht.aendern(z, () -> z.datum = NEU); // neues Datum: das Ergebnis wird gelöscht, der 2. Termin (17.02.) fällt durch
            SeitenPruefung.pruefe("Klausur-Termin-Import, Vorschau nach der Änderung", ansicht);
            var e = ansicht.ergebnisse().get(0);
            String text = GeplantText.loeschenFaelltDurch(2, G_DATUM, 1, 4);
            assertThat(e.warnText()).isEqualTo(text);
            TableCell<?, ?> status = zelle(ansicht, KlausurTerminText.KOPF_STATUS, "Stat");
            assertThat(orange(status)).as("die Zelle Status ist orange markiert").isTrue();
            assertThat(orange(zelle(ansicht, KlausurTerminText.KOPF_DATUM, "Stat"))).isFalse();
            assertThat(status.getText()).isEqualTo(de.studienplaner.service.ErgebnisAendernText.STATUS_KURZ);
            // das ⚠ der Zeile zählt den Hinweis (Fehler gibt es keinen)
            assertThat(warnText(ansicht, "Stat")).isEqualTo(Formularbausteine.warnZeichen(1));
            assertThat(FehlerkonzeptHilfe.grau(ansicht.fuss().weiter().knopf())).as("nur eine Warnung, sie sperrt nicht").isFalse();
        });
    }

    // ---------- 4. Voraussetzung ----------

    @Test
    void eineFehlendeVoraussetzungMarkiertDieModulZelleOrangeUndSperrtNicht() throws Exception {
        Studiengang p = profil();
        Long basis = dienst.modulAnlegen(p.getId(), "Basis", "Bas", 6);
        Long aufbau = dienst.modulAnlegen(p.getId(), "Aufbau", "Aufb", 6);
        dienst.modulAnlegen(p.getId(), "Ohne", "Oh", 6);
        modulService.modulAendern(aufbau, new ModulEingabe("Aufbau", 6, 1, null, Semesterlage.BEIDE, false, null, null, null, null, null,
                new VoraussetzungenEingabe(List.of(List.of(basis)), null)));
        imFx(() -> {
            KlausurTerminImportAnsicht ansicht = vorschau(p, block("99-1", "Aufbau", "Aufb", "Mo, 15. Feb. 2027") + "\n"
                    + block("99-2", "Ohne", "Oh", "Mo, 22. Feb. 2027"));
            TableCell<?, ?> mit = zelle(ansicht, KlausurTerminText.KOPF_MODUL, "Aufb");
            assertThat(orange(mit)).as("Modul mit fehlender Voraussetzung ist orange").isTrue();
            assertThat(orange(zelle(ansicht, KlausurTerminText.KOPF_MODUL, "Oh"))).as("ohne angelegte Voraussetzung nichts").isFalse();
            assertThat(warnText(ansicht, "Aufb")).isEqualTo(Formularbausteine.warnZeichen(1));
            assertThat(warnText(ansicht, "Oh")).isNull();
            assertThat(ansicht.ergebnisse().get(0).voraussetzung()).startsWith("Voraussetzung fehlt");
            assertThat(FehlerkonzeptHilfe.grau(ansicht.fuss().weiter().knopf())).as("Warnung, keine Sperre").isFalse();
            // Abgewählt wird nicht übernommen, also auch nicht gewarnt
            ansicht.zeilenFuerTest().get(0).gewaehlt = false;
            ansicht.neuBerechnenFuerTest();
            SeitenPruefung.pruefe("Klausur-Termin-Import, Zeile abgewählt", ansicht);
            assertThat(orange(zelle(ansicht, KlausurTerminText.KOPF_MODUL, "Aufb"))).isFalse();
        });
    }
}
