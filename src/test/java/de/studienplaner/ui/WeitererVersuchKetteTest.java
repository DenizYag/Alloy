package de.studienplaner.ui;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Studiengang;
import de.studienplaner.model.Versuchsergebnis;
import de.studienplaner.service.EinstellungService;
import de.studienplaner.service.FehlversuchService;
import de.studienplaner.service.KlausurService;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.StudiengangService;
import javafx.application.Platform;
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

/**
 * Integrationstest (echte H2-Datenbank, echte Services) für die Kette "Zeile gewählt, Knopf 'Weiteren Versuch eintragen',
 * Formular vorbelegt" in der Klausurübersicht, für Module in verschiedenen Konstellationen.
 */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({ModulService.class, FehlversuchService.class, StudiengangService.class, KlausurService.class,
        de.studienplaner.service.PlanerService.class, de.studienplaner.service.StatistikService.class,
        de.studienplaner.service.ModulbereichService.class, EinstellungService.class, WeitererVersuchKetteTest.FesteUhr.class})
@org.junit.jupiter.api.Tag("ui")
class WeitererVersuchKetteTest {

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
            return Clock.fixed(Instant.parse("2026-10-15T12:00:00Z"), ZoneId.of("UTC"));
        }
    }

    @Autowired
    private StudiengangService studiengangService;
    @Autowired
    private ModulService modulService;
    @Autowired
    private KlausurService klausurService;

    private static void imFxThread(Runnable aktion) throws InterruptedException {
        CountDownLatch fertig = new CountDownLatch(1);
        Platform.runLater(() -> {
            try {
                aktion.run();
            } finally {
                fertig.countDown();
            }
        });
        assertThat(fertig.await(60, TimeUnit.SECONDS)).isTrue();
    }

    /** Ein Modul mit einem eingeplanten Versuch im Semester 1, 1. Termin; optional mit Datum und Ergebnis. */
    private Long modulMitVersuch(Studiengang profil, String name, Semesterlage lage, LocalTime uhrzeit,
                                 Versuchsergebnis ergebnis, Double note) {
        var modul = modulService.modulAnlegen(profil.getId(), name, 6, 1, null, lage, false, null);
        modulService.einplanen(modul.id(), 1);
        Long versuch = modulService.versuche(modul.id()).get(0).id();
        klausurService.terminSetzen(versuch, LocalDate.of(2027, 1, 27), uhrzeit, null);
        if (ergebnis != null) {
            modulService.ergebnisAendern(versuch, ergebnis, note);
        }
        return modul.id();
    }

    @Test
    void zeileWaehlenKnopfDrueckenBelegtDasFormularVor() throws Exception {
        assumeTrue(TOOLKIT, "Kein JavaFX-Toolkit");
        Studiengang profil = studiengangService.profilAnlegen("Informatik", Abschluss.BACHELOR, 1, 180, 6, 0, 4,
                Semesterlage.WINTER);
        List<String> probleme = new ArrayList<>();
        // Konstellationen: Semesterlage des Moduls (die Klasse "test" des Nutzers) und mit/ohne Uhrzeit.
        int nr = 0;
        for (Semesterlage lage : Semesterlage.values()) {
            if (lage == Semesterlage.SOMMER) {
                continue; // Semester 1 ist ein Wintersemester
            }
            for (LocalTime uhrzeit : new LocalTime[] {LocalTime.of(12, 24), null}) {
                modulMitVersuch(profil, "test-" + lage + (uhrzeit == null ? "-ohneZeit" : "-12:24") + "-" + nr++, lage, uhrzeit,
                        null, null);
            }
        }
        Long englisch = modulMitVersuch(profil, "Englisch", Semesterlage.BEIDE, null, Versuchsergebnis.NICHT_BESTANDEN, null);
        // Ein eingeplantes Modul, dessen Voraussetzung (Englisch) nicht bestanden ist: gesperrt für neue Einplanungen, der
        // Knopf "Weiteren Versuch eintragen" belegt trotzdem das Modul vor (Regel: das Modul der Zeile ist immer vorbelegt).
        Long offen = modulMitVersuch(profil, "Voraussetzung offen", Semesterlage.BEIDE, null, null, null);
        modulService.modulAendern(offen, new de.studienplaner.service.ModulEingabe("Voraussetzung offen", 6, 1, null,
                Semesterlage.BEIDE, false, null, null, null, null, null, new de.studienplaner.service.VoraussetzungenEingabe(
                        List.of(List.of(englisch)), null)));
        // Gesperrte Fälle: bestanden mit Note, alle Versuche nicht bestanden, drei nicht bestanden plus einer geplant.
        modulMitVersuch(profil, "Bestanden", Semesterlage.BEIDE, null, Versuchsergebnis.BESTANDEN, 2.0);
        var aus = modulService.modulAnlegen(profil.getId(), "Aufgebraucht", 6, 1, null, Semesterlage.BEIDE, false, null);
        var voll = modulService.modulAnlegen(profil.getId(), "Voll", 6, 1, null, Semesterlage.BEIDE, false, null);
        for (int semester = 1; semester <= 4; semester++) {
            modulService.einplanen(aus.id(), semester);
            modulService.ergebnisAendern(modulService.versuche(aus.id()).get(semester - 1).id(),
                    Versuchsergebnis.NICHT_BESTANDEN, null);
            modulService.einplanen(voll.id(), semester);
            if (semester < 4) {
                modulService.ergebnisAendern(modulService.versuche(voll.id()).get(semester - 1).id(),
                        Versuchsergebnis.NICHT_BESTANDEN, null);
            }
        }
        // Die Ursache des leeren Formulars: bestandene Module fehlen in der Auswahl "einplanbare Module".
        List<String> einplanbar = modulService.einplanbareModule(profil.getId()).stream().map(m -> m.name()).toList();
        assertThat(einplanbar).doesNotContain("Bestanden", "Aufgebraucht", "Voll").contains("Englisch");
        List<String> gesperrt = List.of("Bestanden", "Aufgebraucht", "Voll");
        imFxThread(() -> {
            KlausurAnsicht ansicht = new KlausurAnsicht(klausurService, modulService, profil);
            for (var m : modulService.alleModule(profil.getId())) {
                if (!ansicht.zeileWaehlenFuerTest(m.name())) {
                    probleme.add(m.name() + ": Zeile nicht in der Tabelle");
                    continue;
                }
                boolean soll = gesperrt.contains(m.name());
                if (ansicht.eintragenKnopfAktivFuerTest() == soll) {
                    probleme.add(m.name() + ": Knopf aktiv = " + ansicht.eintragenKnopfAktivFuerTest());
                }
                if (soll) {
                    assertThat(ansicht.eintragenKnopfTooltipFuerTest()).as(m.name()).isNotNull();
                    continue;
                }
                ansicht.eintragenKnopfDruecken();
                var gewaehlt = ansicht.formularFuerTest().gewaehltesModulFuerTest();
                if (gewaehlt == null || !gewaehlt.id().equals(m.id())) {
                    probleme.add(m.name() + ": Modul im Formular = " + (gewaehlt == null ? "leer" : gewaehlt.name()));
                }
            }
            // Auswahlwechsel bewertet neu: gesperrte Zeile, danach eine freie Zeile, danach keine Zeile.
            ansicht.zeileWaehlenFuerTest("Bestanden");
            assertThat(ansicht.eintragenKnopfAktivFuerTest()).isFalse();
            assertThat(ansicht.eintragenKnopfTooltipFuerTest()).isEqualTo("Dieses Modul ist bereits bestanden.");
            ansicht.zeileWaehlenFuerTest("Englisch");
            assertThat(ansicht.eintragenKnopfAktivFuerTest()).isTrue();
            assertThat(ansicht.knopfTextFuerTest()).isEqualTo("Weiteren Versuch eintragen");
            ansicht.zeileWaehlenFuerTest("Voll");
            assertThat(ansicht.eintragenKnopfTooltipFuerTest())
                    .isEqualTo("Für dieses Modul sind schon alle 4 Versuche eingetragen.");
        });
        assertThat(probleme).as("Zustand des Knopfs und Vorbelegung je Modul").isEmpty();
    }
}
