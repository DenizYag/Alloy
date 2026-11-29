package de.studienplaner.ui;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.KalenderArt;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Studiengang;
import de.studienplaner.repository.KalendereintragRepository;
import de.studienplaner.service.KlausurService;
import de.studienplaner.service.LernplanService;
import de.studienplaner.service.MaterialplanService;
import de.studienplaner.service.MaterialplanText;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.StudiengangService;
import javafx.application.Platform;
import javafx.scene.control.Hyperlink;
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
import java.time.ZoneId;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;

/** B6: Fenster "Materialplan" und der Link im Modul-Panel; nichts wird gekürzt, Speichern legt die Einträge an. Fester Tag 10.02.2027, erfundene Daten. */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({MaterialplanService.class, LernplanService.class, de.studienplaner.service.KalenderService.class, ModulService.class,
        de.studienplaner.service.FehlversuchService.class, StudiengangService.class, KlausurService.class, de.studienplaner.service.PlanerService.class,
        de.studienplaner.service.StatistikService.class, de.studienplaner.service.ModulbereichService.class,
        de.studienplaner.service.EinstellungService.class, MaterialplanUiTest.FesteUhr.class})
@Tag("ui")
class MaterialplanUiTest {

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

    @Autowired
    private StudiengangService studiengangService;
    @Autowired
    private ModulService modulService;
    @Autowired
    private MaterialplanService material;
    @Autowired
    private KalendereintragRepository kalenderRepository;

    @AfterEach
    void aufraeumen() {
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

    @Test
    void dasFensterZeigtAlleFelderUngekuerztUndSpeichernLegtEintraegeAn() throws Exception {
        Studiengang p = studiengangService.profilAnlegen("Beispielfach Iota", Abschluss.BACHELOR, 3, 180, 6, 0, 4, Semesterlage.WINTER);
        Long modul = modulService.modulAnlegen(p.getId(), "Beispielmodul Material", 6, null, null, Semesterlage.BEIDE, false, null).id();

        fx(() -> {
            MaterialplanDialog dialog = MaterialplanDialog.zeigen(null, material, p.getId(), modul, "Beispielmodul Material", LocalDate.of(2027, 2, 15));
            try {
                dialog.wurzelFuerTest().applyCss();
                ((javafx.scene.layout.Region) dialog.wurzelFuerTest()).layout();
                assertThat(SeitenPruefung.gekuerzt(dialog.wurzelFuerTest())).as("nichts mit … gekürzt").isEmpty();
                assertThat(dialog.fristFeldFuerTest().getText()).as("Frist ist mit 7 Tagen vorbelegt").isEqualTo("7");
                assertThat(dialog.wurzelFuerTest().lookupAll(".materialplan-hinweis").stream().map(n -> ((javafx.scene.control.Label) n).getText())
                        .filter(t -> !t.isEmpty())) // Lauf Material-Wochen: die Zeile unter den Blättern ist bei Anzahl 0 leer
                        .as("Hinweis neben dem Feld").containsExactly("0 oder leer = keine Frist");
                dialog.felderSetzenFuerTest(3, 2);
                dialog.skriptSetzenFuerTest(1);
                dialog.sonstigesSetzenFuerTest("Praktikum", 2);
                dialog.wurzelFuerTest().applyCss();
                ((javafx.scene.layout.Region) dialog.wurzelFuerTest()).layout();
                assertThat(SeitenPruefung.gekuerzt(dialog.wurzelFuerTest())).as("auch mit eigener Zeile nichts gekürzt").isEmpty();
                assertThat(dialog.speichernFuerTest()).isTrue();
            } finally {
                dialog.fensterFuerTest().close();
            }
            return null;
        });

        // Lauf Regeln-Anzeigen: Die Anzahl gilt je Runde; der Zeitraum des Formulars (heute bis in 14 Wochen, jede Woche) hat 15 Runden.
        assertThat(material.fortschritt(modul).orElseThrow().text()).isEqualTo("Folien 0 von 45, Skript 0 von 15, Blätter 0 von 30, Praktikum 0 von 30");
        assertThat(kalenderRepository.findAll().stream().filter(e -> e.getArt() == KalenderArt.FOLIEN).count()).as("je Runde 3 Folien, 1 Skript, 2 Praktikum").isEqualTo(90);
        assertThat(kalenderRepository.findAll().stream().filter(e -> e.getArt() == KalenderArt.UEBUNGSBLATT).count()).isEqualTo(30);
    }

    @Test
    void nachDemSpeichernSchliesstDasFensterBeiFehlernBleibtEsOffen() throws Exception {
        Studiengang p = studiengangService.profilAnlegen("Beispielfach Kappa", Abschluss.BACHELOR, 3, 180, 6, 0, 4, Semesterlage.WINTER);
        Long modul = modulService.modulAnlegen(p.getId(), "Beispielmodul Schliessen", 6, null, null, Semesterlage.BEIDE, false, null).id();

        fx(() -> {
            MaterialplanDialog dialog = MaterialplanDialog.zeigen(null, material, p.getId(), modul, "Beispielmodul Schliessen", LocalDate.of(2027, 2, 15));
            try {
                dialog.felderSetzenFuerTest(2, 2);
                dialog.fristFeldFuerTest().setText("abc");
                assertThat(dialog.speichernFuerTest()).as("ungültige Frist: nichts gespeichert").isFalse();
                assertThat(dialog.fensterFuerTest().isShowing()).as("bei einem Fehler bleibt das Fenster offen").isTrue();

                dialog.fristFeldFuerTest().setText("7");
                assertThat(dialog.speichernFuerTest()).isTrue();
                assertThat(dialog.fensterFuerTest().isShowing()).as("nach dem Speichern schließt es").isFalse();
            } finally {
                dialog.fensterFuerTest().close();
            }
            return null;
        });
        assertThat(material.fortschritt(modul)).as("gespeichert").isPresent();
    }

    @Test
    void dieHoeheDesFenstersPasstSichDemInhaltAnUndWaechstMit() throws Exception {
        Studiengang p = studiengangService.profilAnlegen("Beispielfach Lambda", Abschluss.BACHELOR, 3, 180, 6, 0, 4, Semesterlage.WINTER);
        Long modul = modulService.modulAnlegen(p.getId(), "Beispielmodul Hoehe", 6, null, null, Semesterlage.BEIDE, false, null).id();

        fx(() -> {
            MaterialplanDialog dialog = MaterialplanDialog.zeigen(null, material, p.getId(), modul, "Beispielmodul Hoehe", LocalDate.of(2027, 2, 15));
            try {
                dialog.hoeheAnpassenFuerTest();
                double vorher = dialog.fensterFuerTest().getScene().getHeight();
                double fensterVorher = dialog.fensterFuerTest().getHeight();
                assertThat(vorher).as("nicht mehr die feste Höhe mit leerer unterer Hälfte").isLessThan(760);
                assertThat(vorher).as("der Inhalt hat ohne Scrollen Platz").isGreaterThanOrEqualTo(dialog.inhaltHoeheFuerTest());
                // Runde 15: die Szene enthält jetzt die eigene Fensterleiste
                assertThat(vorher - FensterLeiste.HOEHE - dialog.inhaltHoeheFuerTest()).as("kaum Leerraum darunter").isLessThan(8);

                for (int i = 0; i < 3; i++) {
                    dialog.sonstigesSetzenFuerTest("Praktikum " + i, 1);
                }
                dialog.hoeheAnpassenFuerTest();
                assertThat(dialog.fensterFuerTest().getHeight()).as("mit dem Inhalt gewachsen").isGreaterThan(fensterVorher);
                assertThat(dialog.fensterFuerTest().getHeight()).as("höchstens bis zur Bildschirmhöhe").isLessThanOrEqualTo(dialog.hoechsteHoeheFuerTest() + 1);
            } finally {
                dialog.fensterFuerTest().close();
            }
            return null;
        });
    }

    @Test
    void dieFristIstEinZahlenfeldNullOderLeerHeisstKeineFristUngueltigesIstEinFeldfehlerUndSpeichertNichts() throws Exception {
        Studiengang p = studiengangService.profilAnlegen("Beispielfach Mu", Abschluss.BACHELOR, 3, 180, 6, 0, 4, Semesterlage.WINTER);
        Long modul = modulService.modulAnlegen(p.getId(), "Beispielmodul Frist", 6, null, null, Semesterlage.BEIDE, false, null).id();

        fx(() -> {
            MaterialplanDialog dialog = MaterialplanDialog.zeigen(null, material, p.getId(), modul, "Beispielmodul Frist", LocalDate.of(2027, 2, 15));
            try {
                dialog.felderSetzenFuerTest(1, 1);
                javafx.scene.control.TextField feld = dialog.fristFeldFuerTest();
                for (String falsch : new String[] {"abc", "-2", "91"}) {
                    feld.setText(falsch);
                    assertThat(dialog.speichernFuerTest()).as("ungültig: " + falsch).isFalse();
                    assertThat(FehlerZelle.hat(feld)).as("roter Rand bei " + falsch).isTrue();
                }
                assertThat(material.laden(modul)).as("nichts gespeichert").isEmpty();
                feld.setText("5");
                assertThat(FehlerZelle.hat(feld)).as("der Rand verschwindet, sobald der Wert passt").isFalse();
                assertThat(dialog.speichernFuerTest()).isTrue();
                assertThat(material.laden(modul).orElseThrow().fristTage()).isEqualTo(5);

                feld.setText("");
                assertThat(dialog.speichernFuerTest()).as("leer = keine Frist").isTrue();
                assertThat(material.laden(modul).orElseThrow().fristTage()).isNull();
            } finally {
                dialog.fensterFuerTest().close();
            }
            // Wieder öffnen: "Aus" steht als 0, eine Frist mit Tagen bleibt stehen.
            MaterialplanDialog neu = MaterialplanDialog.zeigen(null, material, p.getId(), modul, "Beispielmodul Frist", LocalDate.of(2027, 2, 15));
            try {
                assertThat(neu.fristFeldFuerTest().getText()).isEqualTo("0");
                neu.fristFeldFuerTest().setText("14");
                assertThat(neu.speichernFuerTest()).isTrue();
            } finally {
                neu.fensterFuerTest().close();
            }
            MaterialplanDialog nochmal = MaterialplanDialog.zeigen(null, material, p.getId(), modul, "Beispielmodul Frist", LocalDate.of(2027, 2, 15));
            try {
                assertThat(nochmal.fristFeldFuerTest().getText()).isEqualTo("14");
            } finally {
                nochmal.fensterFuerTest().close();
            }
            return null;
        });
    }

    /** Fehler beim Speichern: roter Rand am Feld und eine Blase im Formular; das Statusband bleibt still, nichts wird gespeichert. */
    @Test
    void fehlerStehenAmFeldUndInEinerBlaseNieImStatusband() throws Exception {
        Studiengang p = studiengangService.profilAnlegen("Beispielfach Nu", Abschluss.BACHELOR, 3, 180, 6, 0, 4, Semesterlage.WINTER);
        Long modul = modulService.modulAnlegen(p.getId(), "Beispielmodul Fehler", 6, null, null, Semesterlage.BEIDE, false, null).id();

        fx(() -> {
            MaterialplanDialog dialog = MaterialplanDialog.zeigen(null, material, p.getId(), modul, "Beispielmodul Fehler", LocalDate.of(2027, 2, 15));
            try {
                long still = Statusband.gezaehlt();
                // 1. Frist "abc": roter Rand an der Frist
                dialog.felderSetzenFuerTest(1, 0);
                dialog.fristFeldFuerTest().setText("abc");
                fehlerAn(dialog, dialog.fristFeldFuerTest(), still);
                dialog.fristFeldFuerTest().setText("7");
                // 2. ein Datum, das es nicht gibt
                dialog.ersteFuerTest().getEditor().setText("31.02.2027");
                fehlerAn(dialog, dialog.ersteFuerTest(), still);
                KalenderFormular.datumSetzen(dialog.ersteFuerTest(), LocalDate.of(2027, 2, 15));
                // 3. Uhrzeit einer gefüllten Zeile unlesbar
                dialog.folienUhrzeitFuerTest().setText("2599");
                fehlerAn(dialog, dialog.folienUhrzeitFuerTest(), still);
                dialog.folienUhrzeitFuerTest().setText("10:00");
                // 4. keine Anzahl in irgendeiner Zeile
                dialog.felderSetzenFuerTest(0, 0);
                fehlerAn(dialog, dialog.folienAnzahlFuerTest(), still);
                // 5. letztes Datum vor dem ersten
                dialog.felderSetzenFuerTest(1, 0);
                KalenderFormular.datumSetzen(dialog.letzteFuerTest(), LocalDate.of(2027, 2, 1));
                fehlerAn(dialog, dialog.letzteFuerTest(), still);
                // 6. kein Termin bis zum letzten Datum: Anzahl und letztes Datum (Lauf Regeln-Anzeigen: die Anzahl gilt je Runde, also nur ohne jeden Montag)
                KalenderFormular.datumSetzen(dialog.ersteFuerTest(), LocalDate.of(2027, 2, 16));
                KalenderFormular.datumSetzen(dialog.letzteFuerTest(), LocalDate.of(2027, 2, 16));
                dialog.felderSetzenFuerTest(5, 0);
                fehlerAn(dialog, dialog.folienAnzahlFuerTest(), still);
                assertThat(FehlerZelle.hat(dialog.letzteFuerTest())).as("auch das letzte Datum hat den Rand").isTrue();
                // 7. eigene Zeile ohne Namen
                dialog.felderSetzenFuerTest(0, 0);
                dialog.sonstigesSetzenFuerTest("", 1);
                KalenderFormular.datumSetzen(dialog.letzteFuerTest(), LocalDate.of(2027, 6, 1));
                fehlerAn(dialog, dialog.sonstigeNameFuerTest(0), still);
                assertThat(material.laden(modul)).as("nichts gespeichert").isEmpty();

                // Der Rand verschwindet bei der nächsten Änderung; richtige Werte speichern, die Bestätigung geht ins Statusband.
                dialog.sonstigeNameFuerTest(0).setText("Praktikum");
                assertThat(FehlerZelle.hat(dialog.sonstigeNameFuerTest(0))).isFalse();
                assertThat(dialog.speichernFuerTest()).isTrue();
                assertThat(Statusband.gezaehlt()).as("genau die grüne Bestätigung").isEqualTo(still + 1);
                assertThat(Statusband.letzterTyp()).isNotEqualTo(MeldungBox.Typ.FEHLER);
                assertThat(material.laden(modul)).isPresent();
            } finally {
                Sprechblase.schliessen();
                dialog.fensterFuerTest().close();
            }
            return null;
        });
    }

    /** Speichern abgewiesen: Rand am Feld, genau eine Blase (am Feld oder daneben), Statusband unverändert. */
    private void fehlerAn(MaterialplanDialog dialog, javafx.scene.Node feld, long still) {
        Sprechblase.schliessen();
        assertThat(dialog.speichernFuerTest()).as("abgewiesen").isFalse();
        assertThat(FehlerZelle.hat(feld)).as("roter Rand am betroffenen Feld").isTrue();
        assertThat(Sprechblase.anzahl()).as("eine Blase im Formular").isEqualTo(1);
        assertThat(Statusband.gezaehlt()).as("kein Fehler im Statusband").isEqualTo(still);
        Sprechblase.schliessen();
    }

    @Test
    void dasModulPanelZeigtDenLinkMaterialplanUndRuftDenOeffnerAuf() throws Exception {
        Studiengang p = studiengangService.profilAnlegen("Beispielfach Kappa", Abschluss.BACHELOR, 3, 180, 6, 0, 4, Semesterlage.WINTER);
        Long modul = modulService.modulAnlegen(p.getId(), "Beispielmodul", 6, null, null, Semesterlage.BEIDE, false, null).id();
        AtomicBoolean geoeffnet = new AtomicBoolean();

        fx(() -> {
            var zeile = modulService.alleModule(p.getId()).stream().filter(z -> z.id().equals(modul)).findFirst().orElseThrow();
            var box = PanelInhalte.modul(zeile, modulService.detail(modul), p, () -> { }, () -> { }, () -> geoeffnet.set(true));
            Hyperlink link = box.lookupAll(".hyperlink").stream().filter(n -> n instanceof Hyperlink h && MaterialplanText.LINK.equals(h.getText()))
                    .map(n -> (Hyperlink) n).findFirst().orElseThrow();
            link.fire();
            return null;
        });
        assertThat(geoeffnet).isTrue();
    }
}
