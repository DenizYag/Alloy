package de.studienplaner.ui;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Studiengang;
import de.studienplaner.model.Versuchsergebnis;
import de.studienplaner.service.EinstellungService;
import de.studienplaner.service.FehlversuchService;
import de.studienplaner.service.JobService;
import de.studienplaner.service.KalenderService;
import de.studienplaner.service.KlausurService;
import de.studienplaner.service.KlausurTerminImportService;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.ModulZeile;
import de.studienplaner.service.ModulbereichService;
import de.studienplaner.service.Navigationsziel;
import de.studienplaner.service.PlanerService;
import de.studienplaner.service.PrognoseService;
import de.studienplaner.service.StatistikService;
import de.studienplaner.service.StudiengangService;
import de.studienplaner.service.Zitat;
import javafx.application.Platform;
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
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Rauchtest: Jede Seite des Menüs (Menü, Studium, Planung, Arbeit, Optionen, Profil bearbeiten) und jedes Formular mit
 * {@code platzhalterAuswahl} wird einmal aufgebaut (erfundene Daten, ohne Fenster). Eine Exception beim Aufbau lässt den Test
 * fehlschlagen; die Meldung nennt die Seite und die Zeile. Ob ein Ziel in {@code StudienplanerFx.navigationen()} registriert ist,
 * prüft {@code NavigationsRegistrierungTest}.
 */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({KalenderService.class, JobService.class, ModulService.class, FehlversuchService.class, StudiengangService.class,
        KlausurService.class, PlanerService.class, PrognoseService.class, StatistikService.class, ModulbereichService.class,
        EinstellungService.class, KlausurTerminImportService.class, SeitenRauchTest.FesteUhr.class})
@Tag("ui")
class SeitenRauchTest {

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
            return Clock.fixed(Instant.parse("2026-10-15T12:00:00Z"), ZoneId.of("UTC"));
        }
    }

    @Autowired
    private StudiengangService studiengangService;
    @Autowired
    private ModulbereichService modulbereichService;
    @Autowired
    private ModulService modulService;
    @Autowired
    private KlausurService klausurService;
    @Autowired
    private KalenderService kalender;
    @Autowired
    private JobService jobService;
    @Autowired
    private StatistikService statistikService;
    @Autowired
    private PlanerService planerService;
    @Autowired
    private PrognoseService prognoseService;
    @Autowired
    private EinstellungService einstellungService;
    @Autowired
    private KlausurTerminImportService importService;

    @Test
    void jedeSeiteUndJedesPlatzhalterFormularLaesstSichAufbauen() throws Exception {
        Studiengang profil = studiengangService.profilAnlegen("Rauch", Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER);
        Long id = profil.getId();
        Long bereich = modulbereichService.modulbereichAnlegen(id, "Pflicht", 12, true, null, null, 0).getId();
        ModulZeile mathe = modulService.modulAnlegen(id, "Mathe", 6, 1, bereich, Semesterlage.BEIDE, false, null);
        ModulZeile info = modulService.modulAnlegen(id, "Info", 6, 1, bereich, Semesterlage.BEIDE, false, null);
        modulService.einplanen(mathe.id(), 1);
        modulService.einplanen(info.id(), 1);
        modulService.ergebnisAendern(modulService.versuche(info.id()).get(0).id(), Versuchsergebnis.BESTANDEN, 2.0);
        List<ModulZeile> module = modulService.alleModule(id);

        // Hochschule, Studienbeginn, Wunschnote und Kreisfarbe stehen für alle Seiten darunter (Begrüßung, Prognose-Startwert, Planer-Rückfrage).
        studiengangService.profilDetailsSetzen(id, "Beispielfach Delta", "2024W", 1, new java.math.BigDecimal("2.3"), 4);
        Studiengang mitDetails = studiengangService.alleProfile().stream().filter(p -> p.getId().equals(id)).findFirst().orElseThrow();

        // Name der Seite -> Aufbau wie in StudienplanerFx.navigationen() bzw. im Formular
        Map<String, Runnable> seiten = new LinkedHashMap<>();
        seiten.put("Menü", () -> new ProfilMenue(profil, 6, () -> { }, () -> { }, () -> { }, () -> { }, () -> { }, () -> { },
                () -> { }, new Zitat("Text", "Autor", null, "Erklärung"),
                new TagesBox(kalender, id, tag -> { }, termin -> { }, new KachelSymbole(kalender, jobService))));
        seiten.put("Modulbereiche", () -> new ModulbereichAnsicht(modulbereichService, statistikService, profil));
        seiten.put("Module (neues Modul: VoraussetzungenFelder)", () -> new ModulAnsicht(modulService, klausurService,
                modulbereichService, statistikService, profil).neuesModul());
        seiten.put("Klausurübersicht", () -> new KlausurAnsicht(klausurService, modulService, profil));
        seiten.put("Prognose", () -> new PrognoseAnsicht(prognoseService, modulService, modulbereichService, id));
        seiten.put("Klausur-Planer", () -> new PlanerSeite(modulService, klausurService, statistikService, studiengangService,
                planerService, profil, p -> { }));
        seiten.put("Kalender", () -> new KalenderAnsicht(kalender, jobService, modulService, klausurService, einstellungService,
                profil, () -> { }));
        seiten.put("Kalender-Formular", () -> new KalenderFormular(kalender, jobService, id, module,
                kalender.semesterOptionen(id), () -> { }, () -> { }, () -> 90));
        seiten.put("Lern-Planer", () -> new LernplanAnsicht(List::of, () -> { }, p -> { }, p -> { }, p -> { }));
        for (Navigationsziel reiter : List.of(Navigationsziel.ARBEIT_EINSAETZE, Navigationsziel.ARBEIT_JOBPROFILE,
                Navigationsziel.ARBEIT_STUNDENKONTO)) {
            seiten.put("Arbeit " + reiter, () -> new JobTrackerAnsicht(jobService, profil).reiterOeffnen(reiter));
        }
        seiten.put("Stundenkonto", () -> new StundenkontoAnsicht(jobService, id, () -> { }));
        seiten.put("Beispielfach Iota", () -> new OptionenAnsicht(einstellungService, id));
        // A3-1: Die App-weite Option "Automatisch zwischenspeichern" steht im Reiter Anzeige; die Seite scrollt nicht als Ganzes
        seiten.put("Optionen (Reiter Anzeige, Automatisch zwischenspeichern)", () -> {
            OptionenAnsicht ansicht = new OptionenAnsicht(einstellungService, id);
            assertThat(ansicht.schalterFuerTest(de.studienplaner.service.Option.AUTO_SPEICHERN).isSelected()).isTrue();
            SeitenPruefung.Mass mass = SeitenPruefung.pruefeOhneGesamtScroll("Optionen (Reiter Anzeige)", ansicht);
            assertThat(mass.gekuerzt()).isEmpty();
        });
        seiten.put("Profil bearbeiten", () -> {
            ProfilFormular formular = new ProfilFormular(studiengangService, statistikService, p -> { }, () -> { }, p -> true, () -> { });
            formular.bearbeiten(profil);
        });
        seiten.put("Profil neu", () -> new ProfilFormular(studiengangService, statistikService, p -> { }, () -> { }, p -> true,
                () -> { }));
        seiten.put("Prognose (Wunschnote als Startwert)", () -> new PrognoseAnsicht(prognoseService, modulService,
                modulbereichService, id).reiterWaehlen(0));
        seiten.put("Klausur-Planer (mit Studienbeginn, Rückfrage)", () -> new PlanerSeite(modulService, klausurService, statistikService,
                studiengangService, planerService, mitDetails, p -> { }));
        seiten.put("Navigationsleiste (Kreis neben dem Profil)", () -> new Navigationsleiste(z -> { }, () -> { }, () -> { }, () -> { })
                .anzeigen(mitDetails, Navigationsziel.MENUE));
        seiten.put("Profil bearbeiten (breit, Spalte, Studienbeginn, Kreis, Farbe)", () -> {
            ProfilFormular formular = new ProfilFormular(studiengangService, statistikService, p -> { }, () -> { }, p -> true,
                    () -> { }, true);
            formular.bearbeiten(studiengangService.alleProfile().stream().filter(p -> p.getId().equals(id)).findFirst().orElseThrow());
            Formularbausteine.formularSeite(formular);
        });
        seiten.put("Profil neu (breit)", () -> {
            ProfilFormular formular = new ProfilFormular(studiengangService, statistikService, p -> { }, () -> { }, p -> true,
                    () -> { }, true);
            formular.neu();
            Formularbausteine.formularSeite(formular);
        });
        seiten.put("Profil bearbeiten (Dropdown Aktuelles Semester ohne Studienbeginn, Wert außerhalb der Liste)", () -> {
            ProfilFormular formular = new ProfilFormular(studiengangService, statistikService, p -> { }, () -> { }, p -> true,
                    () -> { }, true);
            formular.bearbeiten(studiengangService.profilAnlegen("Rauch weit", Abschluss.BACHELOR, 15, 180, 6, 0, 4, Semesterlage.SOMMER));
            Formularbausteine.formularSeite(formular);
        });
        seiten.put("Klausur-Termin-Import", () -> new KlausurTerminImportAnsicht(importService, id, () -> { }));
        // A2-B4: Spalte "Lernplan" in der Klausurübersicht (Plan je Semester der Zeile) und die Vorschau des Klausur-Termin-Imports mit
        // vorhandenem Eintrag (Versuchsnummer nur Anzeige), Warnspalte und orangen Zellen
        seiten.put("Klausurübersicht (Spalte Lernplan)", () -> {
            KlausurAnsicht ansicht = new KlausurAnsicht(klausurService, modulService, profil);
            ansicht.lernplanNamenSetzen(nr -> Map.of(mathe.id(), "Mein Plan"));
            SeitenPruefung.pruefeOhneGesamtScroll("Klausurübersicht (Spalte Lernplan)", ansicht);
        });
        // A3-2: "Neu öffnen" (Klick auf die aktuelle Seite) baut die Seite ein zweites Mal mit denselben Diensten; der Aufbau muss wiederholbar sein
        seiten.put("Neu öffnen (Seiten zweimal gebaut)", () -> {
            for (int i = 0; i < 2; i++) {
                new KlausurAnsicht(klausurService, modulService, profil);
                new KalenderAnsicht(kalender, jobService, modulService, klausurService, einstellungService, profil, () -> { });
                new LernplanAnsicht(List::of, () -> { }, p -> { }, p -> { }, p -> { });
                new OptionenAnsicht(einstellungService, id);
            }
        });
        // Schalter: Ein/Aus-Einstellungen und Formular-Schalter rendern bei 1280 x 820 in voller Größe (40 x 24) und ohne Scrollen der Seite
        seiten.put("Schalter (Optionen, Klausurübersicht, Modulbereiche, Module)", () -> {
            OptionenAnsicht optionen = new OptionenAnsicht(einstellungService, id);
            assertThat(SeitenPruefung.pruefeOhneGesamtScroll("Optionen (Schalter)", optionen).gekuerzt()).isEmpty();
            assertThat(optionen.schalterFuerTest(de.studienplaner.service.Option.TIPPS_ANZEIGEN)).isNotNull();
            ModulAnsicht modulSeite = new ModulAnsicht(modulService, klausurService, modulbereichService, statistikService, profil);
            modulSeite.neuesModul();
            for (javafx.scene.Node knoten : List.<javafx.scene.Node>of(optionen,
                    new ModulbereichAnsicht(modulbereichService, statistikService, profil), modulSeite)) {
                SeitenPruefung.pruefe("Schalter", knoten);
                knoten.lookupAll(".schalter-spur").forEach(spur -> {
                    javafx.scene.layout.Region r = (javafx.scene.layout.Region) spur;
                    assertThat(r.getWidth()).isEqualTo(40);
                    assertThat(r.getHeight()).isEqualTo(24);
                });
            }
        });
        seiten.put("Klausur-Termin-Import (Vorschau mit vorhandenem Eintrag)", () -> {
            KlausurTerminImportAnsicht ansicht = new KlausurTerminImportAnsicht(importService, id, () -> { });
            ansicht.textSetzen(String.join("\n", "99-1\t", "Mathe", "(Mat Mathe)", "Klausur\tMo, 15. Feb. 2027 09:00-10:30\t"));
            ansicht.weiter();
            SeitenPruefung.pruefe("Klausur-Termin-Import (Vorschau)", ansicht);
        });

        // Fehlerkonzept: Formulare mit fehlenden Pflichtfeldern bei 1280 x 820, nichts scrollt, nichts gekürzt. Unberührt neutral (kein roter Rand,
        // grauer Knopf), nach dem Klick auf den Knopf roter Rand an den Feldern mit Fehler.
        seiten.put("Fehlerkonzept: Formulare unberührt neutral, nach dem Klick mit rotem Rand", () -> {
            JobFormular job = new JobFormular(jobService, id, text -> { }, () -> { }, jobId -> { });
            BuchungFormular buchung = new BuchungFormular(jobService, 1L, "Beispieljob", null, LocalDate.of(2026, 10, 15), text -> { },
                    () -> { }, () -> { });
            EinsatzFormular einsatz = new EinsatzFormular(jobService, id, List.of(), false, text -> { }, () -> { }, () -> { });
            einsatz.neu(null, LocalDate.of(2026, 10, 15));
            ModulbereichAnsicht bereiche = new ModulbereichAnsicht(modulbereichService, statistikService, profil);
            bereiche.neuerBereichFuerTest();
            ProfilFormular neuesProfil = new ProfilFormular(studiengangService, statistikService, p -> { }, () -> { }, p -> true,
                    () -> { }, true);
            neuesProfil.neu();
            for (var eintrag : Map.<String, javafx.scene.Parent>of("Job-Profil", job, "Buchung", buchung, "Einsatz", einsatz,
                    "Modulbereich", bereiche, "Profil", neuesProfil).entrySet()) {
                javafx.scene.Parent formular = eintrag.getValue();
                SeitenPruefung.pruefe(eintrag.getKey() + " unberührt (neutral)", formular);
                assertThat(formular.lookupAll("." + FehlerZelle.KLASSE)).as(eintrag.getKey() + ": neutral, kein roter Rand").isEmpty();
                formular.lookupAll(".button").stream().filter(n -> n instanceof javafx.scene.control.Button b
                                && java.util.Set.of("Speichern", "Aktualisieren").contains(b.getText())).findFirst()
                        .ifPresent(knopf -> ((javafx.scene.control.Button) knopf).fire());
                SeitenPruefung.pruefe(eintrag.getKey() + " mit Fehlerrand", formular);
                assertThat(formular.lookupAll("." + FehlerZelle.KLASSE)).as(eintrag.getKey() + ": nach dem Klick roter Rand").isNotEmpty();
            }
        });

        // Fehlerrand-Fixes: Kalender-Formular mit Wochentage-Fehlerrand (sieben gleich breite Knöpfe, Rahmen schließt ab) bei 1280 x 820
        seiten.put("Kalender-Formular: Wochentage mit Fehlerrand", () -> {
            KalenderFormular kal = new KalenderFormular(kalender, jobService, id, List.of(), kalender.semesterOptionen(id), () -> { }, () -> { },
                    () -> 90);
            kal.artWaehlenFuerTest(de.studienplaner.model.KalenderArt.VORLESUNG);
            kal.lookupAll(".button").stream().filter(n -> n instanceof javafx.scene.control.Button b && "Speichern".equals(b.getText())).findFirst()
                    .ifPresent(n -> ((javafx.scene.control.Button) n).fire());
            SeitenPruefung.Mass mass = SeitenPruefung.pruefeOhneGesamtScroll("Kalender-Formular mit Fehlerrand", kal);
            assertThat(mass.gekuerzt()).isEmpty();
            var tage = kal.lookupAll(".tages-knopf").stream().filter(n -> {
                for (javafx.scene.Node k = n; k != null; k = k.getParent()) {
                    if (!k.isVisible()) {
                        return false; // die Zeile des Arbeit-Formulars im Kalender-Formular ist ausgeblendet
                    }
                }
                return true;
            }).toList();
            assertThat(tage).hasSize(7);
            assertThat(((javafx.scene.control.ButtonBase) tage.get(0)).getWidth()).isGreaterThan(36);
        });

        List<String> fehler = new ArrayList<>();
        CompletableFuture<Void> fertig = new CompletableFuture<>();
        Platform.runLater(() -> {
            seiten.forEach((name, bauen) -> {
                try {
                    bauen.run();
                } catch (Throwable t) {
                    StackTraceElement[] spur = t.getStackTrace();
                    StringBuilder ort = new StringBuilder();
                    for (int i = 0; i < Math.min(4, spur.length); i++) {
                        ort.append("\n    at ").append(spur[i]);
                    }
                    fehler.add(name + ": " + t + ort);
                }
            });
            fertig.complete(null);
        });
        fertig.get(120, TimeUnit.SECONDS);
        assertThat(fehler).as("Seiten, die beim Aufbau eine Exception werfen").isEmpty();
    }
}
