package de.studienplaner.ui;

import de.studienplaner.model.Studiengang;
import de.studienplaner.service.BeispielProfil;
import de.studienplaner.service.EinstellungService;
import de.studienplaner.service.EntwurfService;
import de.studienplaner.service.FehlversuchService;
import de.studienplaner.service.JobService;
import de.studienplaner.service.KalenderService;
import de.studienplaner.service.KlausurService;
import de.studienplaner.service.LernplanService;
import de.studienplaner.service.MaterialplanService;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.ModulbereichService;
import de.studienplaner.service.NachholenService;
import de.studienplaner.service.PlanerService;
import de.studienplaner.service.PrognoseService;
import de.studienplaner.service.StatistikService;
import de.studienplaner.service.StudiengangService;
import javafx.application.Platform;
import javafx.scene.Node;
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
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Rundlauf mit dem Beispielprofil (Nachbesserung 4, Q10): jede Seite der App wird mit seinen Daten bei 1280 x 820 aufgebaut und gerendert, ohne Ausnahme und
 * ohne abgeschnittenen Text; danach löschen und zweimal anlegen. Erfundene Daten, feste Uhr (12.11.2026).
 */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({BeispielProfil.class, MaterialplanService.class, NachholenService.class, LernplanService.class, EntwurfService.class, KalenderService.class, JobService.class,
        ModulService.class, FehlversuchService.class, StudiengangService.class, KlausurService.class, EinstellungService.class, ModulbereichService.class,
        PlanerService.class, StatistikService.class, PrognoseService.class, de.studienplaner.service.LernTimerService.class,
        de.studienplaner.service.KarteikartenService.class, BeispielProfilRundlaufTest.Uhr.class})
@Tag("ui")
class BeispielProfilRundlaufTest {

    static {
        try {
            Platform.startup(() -> { });
            Platform.setImplicitExit(false);
        } catch (IllegalStateException schonGestartet) {
            // Toolkit läuft schon (anderer UI-Test)
        }
    }

    @TestConfiguration
    static class Uhr {
        @Bean
        @Primary
        Clock feste() {
            return Clock.fixed(Instant.parse("2026-11-12T12:00:00Z"), ZoneId.of("UTC"));
        }
    }

    @Autowired
    private BeispielProfil beispiel;
    @Autowired
    private StudiengangService studiengangService;
    @Autowired
    private ModulService modulService;
    @Autowired
    private de.studienplaner.service.KarteikartenService karteikartenService;
    @Autowired
    private ModulbereichService modulbereichService;
    @Autowired
    private KlausurService klausurService;
    @Autowired
    private PlanerService planerService;
    @Autowired
    private StatistikService statistikService;
    @Autowired
    private PrognoseService prognoseService;
    @Autowired
    private KalenderService kalender;
    @Autowired
    private JobService jobService;
    @Autowired
    private EinstellungService einstellungService;
    @Autowired
    private LernplanService lernplanService;
    @Autowired
    private NachholenService nachholenService;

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
        return ergebnis.get(300, TimeUnit.SECONDS);
    }

    @Test
    void jedeSeiteDerAppOeffnetMitDemBeispielprofilOhneAusnahmeUndOhneAbgeschnittenenText() throws Exception {
        BeispielProfil.Ergebnis ergebnis = beispiel.anlegen();
        Studiengang p = studiengangService.alleProfile().stream().filter(s -> s.getId().equals(ergebnis.profilId())).findFirst().orElseThrow();
        Long id = p.getId();

        Map<String, Supplier<Node>> seiten = seiten(p, id);
        List<String> probleme = new ArrayList<>();
        for (Map.Entry<String, Supplier<Node>> seite : seiten.entrySet()) {
            try {
                fx(() -> {
                    SeitenPruefung.Mass mass = SeitenPruefung.pruefe(seite.getKey(), seite.getValue().get());
                    // Die Termin-Chips des Kalenders kürzen lange Titel absichtlich (der Tooltip zeigt sie ganz); dort zählt nur: keine Ausnahme.
                    if (!"Kalender".equals(seite.getKey()) && !mass.gekuerzt().isEmpty()) {
                        probleme.add(seite.getKey() + ": abgeschnitten " + mass.gekuerzt());
                    }
                    return null;
                });
            } catch (Exception fehler) {
                probleme.add(seite.getKey() + ": " + fehler);
            }
        }
        assertThat(probleme).as("jede Seite mit dem Beispielprofil").isEmpty();
    }

    /**
     * Runde 15: Zielnote 2,3 in Prognose › Zielnote wählen, dann steht bei JEDEM offenen benoteten Modul rechts im Panel der Notenbedarf
     * (der Weg wie in der App: Prognose-Seite, dann Module mit dem Notenbedarf aus dem Dienst).
     */
    @Test
    @SuppressWarnings("unchecked")
    void nachGewaehlterZielnoteStehtBeiJedemOffenenModulDerNotenbedarf() throws Exception {
        Long id = beispiel.anlegen().profilId();
        Studiengang p = studiengangService.alleProfile().stream().filter(s -> s.getId().equals(id)).findFirst().orElseThrow();
        List<Long> offen = prognoseService.datenVon(id).offen().stream().filter(m -> m.faktor() > 0)
                .map(de.studienplaner.service.PrognoseDaten.OffenesModul::id).toList();
        assertThat(offen).isNotEmpty();
        List<String> ohne = new ArrayList<>();
        List<String> prognoseTexte = new ArrayList<>();
        fx(() -> {
            PrognoseAnsicht prognose = new PrognoseAnsicht(prognoseService, modulService, modulbereichService, id);
            new javafx.scene.Scene(prognose, 1280, 820);
            prognose.reiterWaehlen(0);
            prognose.applyCss();
            javafx.scene.control.ComboBox<PrognoseAnsicht.ZielEintrag> box =
                    (javafx.scene.control.ComboBox<PrognoseAnsicht.ZielEintrag>) prognose.lookup("#ziel-auswahl");
            box.setValue(box.getItems().stream().filter(e -> e.waehlbar() && e.stufe().compareTo(new java.math.BigDecimal("2.3")) == 0)
                    .findFirst().orElseThrow());
            prognoseTexte.addAll(texte(prognose));

            ModulAnsicht module = new ModulAnsicht(modulService, klausurService, modulbereichService, statistikService, p);
            module.notenbedarfSetzen(modulId -> prognoseService.notenbedarf(id, modulId));
            new javafx.scene.Scene(module, 1280, 820);
            for (de.studienplaner.service.ModulZeile z : module.tabelleFuerTest().getItems()) {
                if (!offen.contains(z.id())) {
                    continue;
                }
                module.tabelleFuerTest().getSelectionModel().select(z);
                module.applyCss();
                module.layout();
                boolean da = module.lookupAll(".notenbedarf").stream().anyMatch(n -> n instanceof javafx.scene.control.Label l && l.getText().contains("2,3"));
                if (!da) {
                    ohne.add(z.name());
                }
            }
            return null;
        });
        assertThat(ohne).as("offene benotete Module ohne Notenbedarf").isEmpty();
        assertThat(prognoseTexte).as("Prognose sagt, wo der Bedarf steht").contains(de.studienplaner.service.PrognoseText.ZIEL_JE_MODUL);
    }

    private static List<String> texte(Node wurzel) {
        List<String> texte = new ArrayList<>();
        wurzel.lookupAll(".label").forEach(n -> {
            if (n instanceof javafx.scene.control.Label l && l.getText() != null) {
                texte.add(l.getText());
            }
        });
        return texte;
    }

    /** Alle Seiten der App mit dem Beispielprofil (Rundlauf und Runde 10: Lesbarkeit). */
    private Map<String, Supplier<Node>> seiten(Studiengang p, Long id) {
        Map<String, Supplier<Node>> seiten = new LinkedHashMap<>();
        seiten.put("Menü", () -> new ProfilMenue(p, 12, () -> { }, () -> { }, () -> { }, () -> { }, () -> { }, () -> { }, () -> { },
                new de.studienplaner.service.WeisheitText.Zitat("Text.", "Name"),
                new TagesBox(kalender, id, tag -> { }, termin -> { }, new KachelSymbole(kalender, jobService))));
        seiten.put("Modulbereiche", () -> new ModulbereichAnsicht(modulbereichService, statistikService, p));
        seiten.put("Module", () -> new ModulAnsicht(modulService, klausurService, modulbereichService, statistikService, p));
        seiten.put("Klausuren", () -> new KlausurAnsicht(klausurService, modulService, p));
        seiten.put("Klausur-Planer", () -> new PlanerSeite(modulService, klausurService, statistikService, studiengangService, planerService, p, x -> { }, 4));
        seiten.put("Prognose", () -> new PrognoseAnsicht(prognoseService, modulService, modulbereichService, id));
        seiten.put("Kalender", () -> new KalenderAnsicht(kalender, jobService, modulService, klausurService, einstellungService, p, () -> { }));
        seiten.put("Arbeit", () -> new JobTrackerAnsicht(jobService, p));
        seiten.put("Lern-Planer", () -> new LernplanSeite(
                new LernplanAnsicht(() -> lernplanService.plaene(id), () -> { }, plan -> { }, plan -> { }, plan -> { }),
                new LernplanHeuteAnsicht(nachholenService, id, kalender::heute, () -> null), karteikartenService, id, modulService.alleModule(id)));
        seiten.put("Optionen", () -> new OptionenAnsicht(einstellungService, id));

        return seiten;
    }

    /** Runde 10 (Teil 9): im dunklen Design ist jeder sichtbare Text jeder Seite lesbar (Kontrast nach WCAG zur Fläche darunter). */
    @Test
    void jedeSeiteIstImDunklenDesignLesbar() throws Exception {
        BeispielProfil.Ergebnis ergebnis = beispiel.anlegen();
        Studiengang p = studiengangService.alleProfile().stream().filter(s -> s.getId().equals(ergebnis.profilId())).findFirst().orElseThrow();
        List<String> probleme = new ArrayList<>();
        for (Map.Entry<String, Supplier<Node>> seite : seiten(p, p.getId()).entrySet()) {
            fx(() -> probleme.addAll(LesbarkeitPruefung.pruefe(seite.getKey(), seite.getValue().get())));
        }
        java.nio.file.Files.createDirectories(java.nio.file.Path.of("target"));
        java.nio.file.Files.write(java.nio.file.Path.of("target/lesbarkeit.txt"), probleme);
        assertThat(probleme).as("unlesbare Texte (Liste in target/lesbarkeit.txt)").isEmpty();
    }

    @Test
    void anlegenLoeschenUndZweimalAnlegenLaesstAndereProfileUnveraendert() {
        Studiengang eigenes = studiengangService.profilAnlegen("Beispielfach Eigen", de.studienplaner.model.Abschluss.BACHELOR, 2, 180, 6, 0, 4,
                de.studienplaner.model.Semesterlage.WINTER);
        modulService.modulAnlegen(eigenes.getId(), "Beispielfremd", 6, 1, null, de.studienplaner.model.Semesterlage.BEIDE, false, null);
        int moduleVorher = modulService.alleModule(eigenes.getId()).size();
        int profileVorher = studiengangService.alleProfile().size();

        beispiel.anlegen();
        beispiel.anlegen();
        assertThat(studiengangService.alleProfile()).hasSize(profileVorher + 1);
        assertThat(beispiel.loeschen()).isTrue();

        assertThat(studiengangService.alleProfile()).hasSize(profileVorher);
        assertThat(modulService.alleModule(eigenes.getId())).hasSize(moduleVorher);
    }
}
