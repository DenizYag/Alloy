package de.studienplaner.ui;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.KalenderArt;
import de.studienplaner.model.KalenderTyp;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Studiengang;
import de.studienplaner.model.Versuchsergebnis;
import de.studienplaner.service.EinstellungService;
import de.studienplaner.service.EntwurfService;
import de.studienplaner.service.FehlversuchService;
import de.studienplaner.service.JobService;
import de.studienplaner.service.KalenderEingabe;
import de.studienplaner.service.KalenderService;
import de.studienplaner.service.KlausurService;
import de.studienplaner.service.KlausurTerminImportService;
import de.studienplaner.service.LernplanService;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.ModulZeile;
import de.studienplaner.service.ModulbereichService;
import de.studienplaner.service.Navigationsziel;
import de.studienplaner.service.Option;
import de.studienplaner.service.PlanerService;
import de.studienplaner.service.PrognoseService;
import de.studienplaner.service.StatistikService;
import de.studienplaner.service.StudiengangService;
import de.studienplaner.service.Zitat;
import jakarta.persistence.EntityManagerFactory;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.layout.BorderPane;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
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
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Leistungs-Grenztest für den Menüwechsel (Daten wie echt: 5 Profile, rund 200 Module, 80 Versuche, 150 Einträge; erfundene Daten, Speicher-
 * Datenbank). Zeit je Seite (Aufbau, CSS und Layout in einer gemeinsamen Szene wie in der App, Verlassen-Prüfung) beim zweiten Öffnen mit
 * großzügiger Schwelle, damit der Test nicht flackert (gemessen liegen die Seiten bei 5 bis 150 ms; Ziel unter 100 ms, nie über 200 ms), dazu die
 * ZÄHLBAREN Ursachen, die nicht schwanken: Zahl der Abfragen je Seite (kein N+1) und Zahl der erzeugten Tooltips je Seite.
 */
@DataJpaTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({KalenderService.class, JobService.class, ModulService.class, FehlversuchService.class, StudiengangService.class,
        KlausurService.class, PlanerService.class, PrognoseService.class, StatistikService.class, ModulbereichService.class,
        EinstellungService.class, KlausurTerminImportService.class, LernplanService.class, EntwurfService.class,
        MenuewechselGrenzTest.FesteUhr.class})
@Tag("ui")
class MenuewechselGrenzTest {

    static {
        try {
            Platform.startup(() -> { });
            Platform.setImplicitExit(false);
        } catch (IllegalStateException schonGestartet) {
            // Toolkit läuft schon (anderer UI-Test)
        }
    }

    /** Großzügig: das Ziel ist unter 100 ms und nie über 200 ms; die Schwelle fängt nur grobe Rückschritte (zum Beispiel N+1 oder Hunderte Tooltips). */
    private static final double SCHWELLE_MS = 400;

    @TestConfiguration
    static class FesteUhr {
        @Bean
        @Primary
        Clock festeUhr() {
            return Clock.fixed(Instant.parse("2026-10-15T12:00:00Z"), ZoneId.of("UTC"));
        }
    }

    @Autowired
    private EntityManagerFactory emf;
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
    private LernplanService lernplanService;
    @Autowired
    private EntwurfService entwurfService;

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

    private static final LocalDate OKT = LocalDate.of(2026, 10, 1);

    private Studiengang profilMitDaten(String name, int module, int versuche, int eintraege) {
        Studiengang profil = studiengangService.profilAnlegen(name, Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER);
        Long id = profil.getId();
        List<Long> bereiche = new ArrayList<>();
        for (int b = 0; b < 12; b++) {
            bereiche.add(modulbereichService.modulbereichAnlegen(id, "Bereich " + b, 12, b < 4, null, null, 0).getId());
        }
        List<ModulZeile> zeilen = new ArrayList<>();
        for (int m = 0; m < module; m++) {
            zeilen.add(modulService.modulAnlegen(id, "Modul " + name + " " + m, 3 + m % 8, 1 + m % 6, bereiche.get(m % bereiche.size()),
                    Semesterlage.BEIDE, false, null));
        }
        for (int v = 0; v < versuche && v < zeilen.size(); v++) {
            modulService.einplanen(zeilen.get(v).id(), 1 + v % 6);
            Long versuchId = modulService.versuche(zeilen.get(v).id()).get(0).id();
            if (v % 3 == 0) {
                modulService.ergebnisAendern(versuchId, Versuchsergebnis.BESTANDEN, 1.0 + (v % 30) / 10.0);
            } else if (v % 7 == 0) {
                modulService.ergebnisAendern(versuchId, Versuchsergebnis.NICHT_BESTANDEN, null);
            }
        }
        List<KalenderArt> festeArten = java.util.Arrays.stream(KalenderArt.values())
                .filter(a -> a != KalenderArt.KLAUSUR && a != KalenderArt.ARBEIT && a.getTyp() == KalenderTyp.FESTER_TERMIN).toList();
        List<KalenderArt> aufgaben = java.util.Arrays.stream(KalenderArt.values())
                .filter(a -> a != KalenderArt.KLAUSUR && a != KalenderArt.ARBEIT && a.getTyp() == KalenderTyp.WOECHENTLICHE_AUFGABE).toList();
        for (int e = 0; e < eintraege; e++) {
            int frei = Math.max(1, zeilen.size() - versuche); // ein bestandenes Modul nimmt keine Einträge an
            Long modul = zeilen.get(Math.min(zeilen.size() - 1, versuche + e % frei)).id();
            KalenderEingabe eingabe;
            if (e % 4 == 3 && !aufgaben.isEmpty()) {
                KalenderArt art = aufgaben.get(e % aufgaben.size());
                eingabe = new KalenderEingabe(art, art.getAnzeigename() + " " + e, art.isModulErlaubt() ? modul : null, null, null, null, null, null,
                        OKT, LocalDate.of(2027, 1, 31), DayOfWeek.MONDAY, LocalTime.of(8, 0), art == KalenderArt.FOLIEN ? null : DayOfWeek.FRIDAY,
                        art == KalenderArt.FOLIEN ? null : LocalTime.of(18, 0), null, null);
            } else {
                KalenderArt art = festeArten.get(e % festeArten.size());
                boolean einzel = art.isEinzeltermin();
                LocalDate tag = OKT.plusDays(e % 60);
                eingabe = new KalenderEingabe(art, art.getAnzeigename() + " " + e, art.isModulErlaubt() ? modul : null, null, art.isOrtErlaubt() ? "H1" : null,
                        Set.of(einzel ? tag.getDayOfWeek() : DayOfWeek.of(1 + e % 5)), LocalTime.of(8 + e % 9, 0), LocalTime.of(9 + e % 9, 30),
                        einzel ? tag : OKT, einzel ? tag : LocalDate.of(2027, 1, 31), null, null, null, null, null, null);
            }
            kalender.eintragAnlegen(id, eingabe);
        }
        return profil;
    }

    // Wie die App: eine Szene mit einem Stylesheet, die Seiten tauschen nur die Mitte.
    private BorderPane haupt;

    private void seiteZeigen(Node knoten) {
        if (haupt == null) {
            haupt = new BorderPane();
            Scene szene = new Scene(haupt, 1280, 820);
            szene.getStylesheets().add(MenuewechselGrenzTest.class.getResource("/studienplaner.css").toExternalForm());
        }
        haupt.setCenter(SeitenRahmen.umhuellen(knoten));
        haupt.applyCss();
        haupt.layout();
    }

    private record Messung(double ms, long abfragen, int tooltips, long abfragenVerlassen) {
    }

    private Messung oeffnen(Supplier<Node> bauer) throws Exception {
        Statistics st = emf.unwrap(SessionFactory.class).getStatistics();
        return fx(() -> {
            long s0 = st.getPrepareStatementCount();
            int t0 = TooltipFabrik.erzeugt;
            long z0 = System.nanoTime();
            Node knoten = bauer.get();
            long s1 = st.getPrepareStatementCount();
            seiteZeigen(knoten);
            int tooltips = TooltipFabrik.erzeugt - t0;
            long v0 = st.getPrepareStatementCount();
            boolean darf = !(knoten instanceof Verlassbar seite) || seite.verlassenErlaubt();
            long z1 = System.nanoTime();
            assertThat(darf).as("ohne Änderung darf man jede Seite verlassen").isTrue();
            return new Messung((z1 - z0) / 1e6, s1 - s0, tooltips, st.getPrepareStatementCount() - v0);
        });
    }

    @Test
    void dasZweiteOeffnenJederSeiteBleibtUnterDerSchwelleOhneN1UndOhneTooltipFlut() throws Exception {
        for (int i = 0; i < 4; i++) {
            profilMitDaten("Fuell" + i, 20, 8, 10);
        }
        Studiengang profil = profilMitDaten("Haupt", 60, 30, 120);
        Long id = profil.getId();
        var job = jobService.jobAnlegen(id, new JobService.JobEingabe("Kellner", "Bar", de.studienplaner.model.Verguetung.LOHN,
                new java.math.BigDecimal("12.50"), null, LocalDate.of(2026, 8, 1), null, Set.of(), null, null, null, null));
        for (int e = 0; e < 30; e++) {
            jobService.terminAnlegen(id, new JobService.TerminEingabe(job.id(), null, LocalDate.of(2026, 9, 1).plusDays(e), LocalTime.of(8, 0),
                    LocalTime.of(12, 0), null, false, null, null, null, null));
        }
        Studiengang p = studiengangService.alleProfile().stream().filter(s -> s.getId().equals(id)).findFirst().orElseThrow();
        AutoSpeichern.an = () -> einstellungService.global(Option.AUTO_SPEICHERN) == 1; // wie StudienplanerFx: bei jedem Verlassen gelesen
        try {
            // Seite -> (Aufbau, höchste erlaubte Zahl Abfragen, höchste erlaubte Zahl Tooltips)
            Map<String, Supplier<Node>> seiten = new LinkedHashMap<>();
            Map<String, int[]> grenzen = new LinkedHashMap<>();
            seiten.put("Menü", () -> new ProfilMenue(p, statistikService.statistikVon(id).erreichteCp(), () -> { }, () -> { }, () -> { }, () -> { },
                    () -> { }, () -> { }, () -> { }, new Zitat("Text", "Autor", null, "Erklärung"),
                    new TagesBox(kalender, id, tag -> { }, termin -> { }, new KachelSymbole(kalender, jobService))));
            grenzen.put("Menü", new int[] {60, 30});
            seiten.put("Modulbereiche", () -> new ModulbereichAnsicht(modulbereichService, statistikService, p));
            grenzen.put("Modulbereiche", new int[] {40, 40});
            seiten.put("Module", () -> new ModulAnsicht(modulService, klausurService, modulbereichService, statistikService, p));
            grenzen.put("Module", new int[] {60, 40});
            seiten.put("Klausurübersicht", () -> new KlausurAnsicht(klausurService, modulService, p));
            grenzen.put("Klausurübersicht", new int[] {60, 40});
            seiten.put("Prognose", () -> new PrognoseAnsicht(prognoseService, modulService, modulbereichService, id));
            grenzen.put("Prognose", new int[] {60, 30});
            seiten.put("Planer", () -> new PlanerSeite(modulService, klausurService, statistikService, studiengangService, planerService, p, x -> { }));
            grenzen.put("Planer", new int[] {120, 60});
            seiten.put("Kalender", () -> new KalenderAnsicht(kalender, jobService, modulService, klausurService, einstellungService, p, () -> { }));
            grenzen.put("Kalender", new int[] {150, 60});
            seiten.put("Lern-Planer", () -> new LernplanAnsicht(() -> lernplanService.plaeneMitEntwuerfen(id,
                    entwurfService.liste(id, EntwurfService.Art.LERNPLAN)), () -> { }, x -> { }, x -> { }, x -> { }));
            grenzen.put("Lern-Planer", new int[] {40, 30});
            seiten.put("Arbeit", () -> {
                JobTrackerAnsicht a = new JobTrackerAnsicht(jobService, p);
                a.reiterOeffnen(Navigationsziel.ARBEIT_EINSAETZE);
                return a;
            });
            grenzen.put("Arbeit", new int[] {150, 120});
            seiten.put("Stundenkonto", () -> new StundenkontoAnsicht(jobService, id, () -> { }));
            grenzen.put("Stundenkonto", new int[] {40, 30});
            seiten.put("Optionen", () -> new OptionenAnsicht(einstellungService, id));
            grenzen.put("Optionen", new int[] {40, 40});
            seiten.put("Profil bearbeiten", () -> {
                ProfilFormular f = new ProfilFormular(studiengangService, statistikService, x -> { }, () -> { }, x -> true, () -> { });
                f.bearbeiten(p);
                return Formularbausteine.formularSeite(f);
            });
            grenzen.put("Profil bearbeiten", new int[] {40, 30});

            List<String> zuLangsam = new ArrayList<>();
            List<String> n1 = new ArrayList<>();
            List<String> flut = new ArrayList<>();
            for (var eintrag : seiten.entrySet()) {
                oeffnen(eintrag.getValue()); // das erste Öffnen (kalt) zählt nicht
                double beste = Double.MAX_VALUE;
                Messung letzte = null;
                for (int i = 0; i < 3; i++) {
                    letzte = oeffnen(eintrag.getValue());
                    beste = Math.min(beste, letzte.ms());
                }
                if (beste > SCHWELLE_MS) {
                    zuLangsam.add(eintrag.getKey() + " " + Math.round(beste) + " ms");
                }
                if (letzte.abfragen() > grenzen.get(eintrag.getKey())[0]) {
                    n1.add(eintrag.getKey() + " " + letzte.abfragen() + " Abfragen");
                }
                if (letzte.tooltips() > grenzen.get(eintrag.getKey())[1]) {
                    flut.add(eintrag.getKey() + " " + letzte.tooltips() + " Tooltips");
                }
                assertThat(letzte.abfragenVerlassen()).as(eintrag.getKey() + ": Verlassen ohne Änderung liest nichts aus der Datenbank").isZero();
            }
            assertThat(zuLangsam).as("Seiten über " + SCHWELLE_MS + " ms beim zweiten Öffnen").isEmpty();
            assertThat(n1).as("zu viele Datenbankabfragen (N+1)").isEmpty();
            assertThat(flut).as("zu viele Tooltips je Seitenaufbau").isEmpty();
        } finally {
            AutoSpeichern.an = () -> false;
            fx(() -> { // die letzte Seite (ein Formular mit fehlenden Angaben) darf nicht in der Szene stehen bleiben: Der Zustand "Formular ungültig" ist global
                haupt.setCenter(null);
                Sprechblase.schliessen();
                FormularAuswahl.waechterZuruecksetzen();
                return null;
            });
        }
    }
}
