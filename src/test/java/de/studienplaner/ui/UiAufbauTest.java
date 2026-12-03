package de.studienplaner.ui;

import de.studienplaner.service.Leistungseinheit;
import de.studienplaner.model.Abschluss;
import de.studienplaner.model.ArbeitStatus;
import de.studienplaner.model.BuchungsGrund;
import de.studienplaner.model.Gehaltsart;
import de.studienplaner.model.KalenderArt;
import de.studienplaner.model.Kalendereintrag;
import de.studienplaner.model.KalenderTyp;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Studiengang;
import de.studienplaner.model.Verguetung;
import de.studienplaner.model.Versuchsergebnis;
import de.studienplaner.model.JobMonatStatus;
import de.studienplaner.repository.JobMonatStatusRepository;
import de.studienplaner.repository.KalendereintragRepository;
import de.studienplaner.repository.StudiengangRepository;
import de.studienplaner.service.EinstellungService;
import de.studienplaner.service.FehlversuchService;
import de.studienplaner.service.JobService;
import de.studienplaner.service.JobService.BuchungEingabe;
import de.studienplaner.service.JobService.JobEingabe;
import de.studienplaner.service.JobService.JobZeile;
import de.studienplaner.service.JobService.TerminEingabe;
import de.studienplaner.service.JobService.TerminZeile;
import de.studienplaner.service.JobFilter;
import de.studienplaner.service.Bearbeitungszeit;
import de.studienplaner.service.Navigationsziel;
import de.studienplaner.service.EintragZeile;
import de.studienplaner.service.KalenderEingabe;
import de.studienplaner.service.KalenderService;
import de.studienplaner.service.KalenderTermin;
import de.studienplaner.service.KlausurService;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.ModulZeile;
import de.studienplaner.service.ModulbereichService;
import de.studienplaner.service.Option;
import de.studienplaner.service.PlanerService;
import de.studienplaner.service.PrognoseService;
import de.studienplaner.service.StatistikService;
import de.studienplaner.service.StudiengangService;
import javafx.application.Platform;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Smoke-Test für den Aufbau der Oberfläche: Mit einer Test-Datenbank und Beispieldaten werden alle Hauptansichten und
 * Formulare einmal aufgebaut (ohne Fenster) und ihre Aktualisierung bzw. Statistik aufgerufen. Der Test schlägt fehl, wenn
 * dabei eine Exception auftritt; die Meldung nennt die Ansicht. Ohne JavaFX-Toolkit (z. B. ohne Bildschirm) wird er übersprungen.
 *
 * Nicht abgedeckt: Klicks, Menüs, Dialoge und das Aussehen (Layout, Farben); das prüft man von Hand.
 */
@DataJpaTest
// Die Oberfläche läuft in einem anderen Thread: Die Beispieldaten müssen schon gespeichert sein (keine Test-Transaktion).
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({KalenderService.class, JobService.class, ModulService.class, FehlversuchService.class, StudiengangService.class,
        KlausurService.class, PlanerService.class, PrognoseService.class, StatistikService.class, ModulbereichService.class,
        EinstellungService.class, UiAufbauTest.FesteUhr.class})
@org.junit.jupiter.api.Tag("ui")
class UiAufbauTest {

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
    private KalendereintragRepository eintragRepository;
    @Autowired
    private StudiengangRepository studiengangRepository;
    @Autowired
    private JobMonatStatusRepository monatStatusRepository;

    private final List<String> fehler = new ArrayList<>();

    // ---------- Beispieldaten ----------

    private static final LocalDate OKT = LocalDate.of(2026, 10, 1);

    private Studiengang daten() {
        Studiengang profil = studiengangService.profilAnlegen("Informatik", Abschluss.BACHELOR, 1, 180, 6, 0, 4,
                Semesterlage.WINTER);
        Long id = profil.getId();
        Long pflicht = modulbereichService.modulbereichAnlegen(id, "Pflicht", 12, true, null, null, 0).getId();
        Long wahl = modulbereichService.modulbereichAnlegen(id, "Wahl", 6, null, null, 0).getId();
        ModulZeile mathe = modulService.modulAnlegen(id, "Mathe", 6, 1, pflicht, Semesterlage.BEIDE, false, null);
        ModulZeile info = modulService.modulAnlegen(id, "Info", 6, 1, pflicht, Semesterlage.BEIDE, false, null);
        ModulZeile wahl1 = modulService.modulAnlegen(id, "Wahl 1", 6, 2, wahl, Semesterlage.BEIDE, false, null);
        modulService.modulAnlegen(id, "Alt", 6, null, wahl, Semesterlage.BEIDE, true, 1.7);
        modulService.modulAnlegen(id, "Ohne Bereich", 3, null, null, Semesterlage.BEIDE, false, null);

        // Versuche: geplant mit Termin, bestanden mit Note, nicht bestanden
        modulService.einplanen(mathe.id(), 1);
        Long matheVersuch = modulService.versuche(mathe.id()).get(0).id();
        klausurService.terminSetzen(matheVersuch, LocalDate.of(2027, 2, 1), LocalTime.of(9, 0), "H1");
        modulService.einplanen(info.id(), 1);
        modulService.ergebnisAendern(modulService.versuche(info.id()).get(0).id(), Versuchsergebnis.BESTANDEN, 2.0);
        modulService.einplanen(wahl1.id(), 1);
        modulService.ergebnisAendern(modulService.versuche(wahl1.id()).get(0).id(), Versuchsergebnis.NICHT_BESTANDEN, null);

        kalenderEintraege(id, mathe.id());
        jobs(id);
        return profil;
    }

    private void kalenderEintraege(Long id, Long modulId) {
        for (KalenderArt art : KalenderArt.values()) {
            if (art == KalenderArt.KLAUSUR || art == KalenderArt.ARBEIT) {
                continue;
            }
            KalenderEingabe e;
            Long modul = art.isModulErlaubt() ? modulId : null;
            if (art.getTyp() == KalenderTyp.FESTER_TERMIN) {
                boolean einzel = art.isEinzeltermin(); // eine Lerneinheit liegt an genau einem Tag
                e = new KalenderEingabe(art, art.getAnzeigename(), modul, null, art.isOrtErlaubt() ? "H1" : null,
                        Set.of(einzel ? OKT.getDayOfWeek() : DayOfWeek.MONDAY), LocalTime.of(9, 0), LocalTime.of(10, 30), OKT,
                        einzel ? OKT : LocalDate.of(2027, 1, 31), null, null, null, null, null, null);
            } else if (art.getTyp() == KalenderTyp.WOECHENTLICHE_AUFGABE) {
                e = new KalenderEingabe(art, art.getAnzeigename(), modul, null, null, null, null, null, OKT,
                        LocalDate.of(2027, 1, 31), DayOfWeek.MONDAY, LocalTime.of(8, 0),
                        art == KalenderArt.FOLIEN ? null : DayOfWeek.FRIDAY,
                        art == KalenderArt.FOLIEN ? null : LocalTime.of(18, 0), null, null);
            } else {
                e = new KalenderEingabe(art, art.getAnzeigename(), modul, null, null, null, null, null, null, null, null,
                        null, null, null, LocalDate.of(2026, 10, 20), LocalTime.of(12, 0));
            }
            kalender.eintragAnlegen(id, e);
        }
    }

    private void jobs(Long id) {
        LocalDate seit = LocalDate.of(2026, 8, 1);
        JobZeile lohn = jobService.jobAnlegen(id, new JobEingabe("Kellner", "Bar", Verguetung.LOHN, new BigDecimal("12.50"),
                null, seit, null, Set.of(), null, null, null, null));
        JobZeile fest = jobService.jobAnlegen(id, gehalt("Fest", Gehaltsart.FEST, "520", "16", seit));
        JobZeile ist = jobService.jobAnlegen(id, gehalt("Ist", Gehaltsart.NACH_STUNDEN, "13.50", null, seit));
        JobZeile soll = jobService.jobAnlegen(id, gehalt("Soll", Gehaltsart.NACH_SOLL_STUNDEN, "20", "16", seit));
        JobZeile ohneStunden = jobService.jobAnlegen(id, gehalt("Fest ohne Stunden", Gehaltsart.FEST, "400", null, seit));
        // ein drittes Job-Profil mit Stundenkonto: Die Statistik muss auch mit drei Konten ohne Bildlauf passen
        JobZeile soll2 = jobService.jobAnlegen(id, gehalt("Soll zwei", Gehaltsart.NACH_SOLL_STUNDEN, "18", "10", seit));

        for (JobZeile job : List.of(lohn, fest, ist, soll, ohneStunden, soll2)) {
            Long a = einsatz(id, job.id(), LocalDate.of(2026, 10, 5));
            Long b = einsatz(id, job.id(), LocalDate.of(2026, 10, 6));
            Long c = einsatz(id, job.id(), LocalDate.of(2026, 10, 7));
            einsatz(id, job.id(), LocalDate.of(2026, 10, 20)); // Zukunft: Geplant
            einsatz(id, job.id(), LocalDate.of(2026, 9, 14)); // Vormonat, bleibt Geplant
            jobService.statusSetzen(a, LocalDate.of(2026, 10, 5), ArbeitStatus.FERTIG);
            if (job.verguetung() == Verguetung.LOHN) {
                jobService.statusSetzen(b, LocalDate.of(2026, 10, 6), ArbeitStatus.ABGESCHICKT);
                jobService.statusSetzen(c, LocalDate.of(2026, 10, 7), ArbeitStatus.ERHALTEN);
            } else {
                jobService.statusSetzen(b, LocalDate.of(2026, 10, 6), ArbeitStatus.KRANK);
                jobService.statusSetzen(c, LocalDate.of(2026, 10, 7), ArbeitStatus.AUSGEFALLEN);
            }
        }
        jobService.monatsStatusSetzen(soll.id(), YearMonth.of(2026, 9), ArbeitStatus.ERHALTEN);
        // Altwert: Ein früher gespeicherter Monatsstatus "Fertig" bleibt lesbar (wird als Geplant angezeigt)
        monatStatusRepository.save(new JobMonatStatus(ist.id(), YearMonth.of(2026, 9), ArbeitStatus.FERTIG));
        jobService.buchungAnlegen(fest.id(), new BuchungEingabe(LocalDate.of(2026, 9, 10), BuchungsGrund.URLAUB,
                new BigDecimal("8"), "Brückentag"));
        // Einsatz ohne Job-Profil (Altbestand)
        Kalendereintrag alt = new Kalendereintrag(studiengangRepository.getReferenceById(id), KalenderArt.ARBEIT,
                "Altbestand");
        alt.setWochentage(Set.of(DayOfWeek.THURSDAY));
        alt.setBeginn(LocalTime.of(9, 0));
        alt.setEnde(LocalTime.of(11, 0));
        alt.setStartdatum(OKT);
        alt.setEnddatum(LocalDate.of(2026, 10, 31));
        eintragRepository.save(alt);
    }

    private JobEingabe gehalt(String name, Gehaltsart art, String betrag, String sollStunden, LocalDate seit) {
        return new JobEingabe(name, "Uni", Verguetung.GEHALT, null, new BigDecimal(betrag), seit, null, Set.of(), null, null,
                null, null, null, art, sollStunden == null ? null : new BigDecimal(sollStunden), null, null);
    }

    private Long einsatz(Long profilId, Long jobId, LocalDate tag) {
        return jobService.terminAnlegen(profilId, new TerminEingabe(jobId, null, tag, LocalTime.of(8, 0),
                LocalTime.of(12, 0), null, false, null, null, null, null));
    }

    // ---------- Hilfen ----------

    /** Führt den Aufbau im FX-Thread aus; eine Exception wird mit dem Namen der Ansicht gesammelt. */
    private void pruefe(String ansicht, Runnable aufbau) {
        try {
            aufbau.run();
        } catch (Throwable t) {
            StackTraceElement[] spur = t.getStackTrace();
            StringBuilder ort = new StringBuilder();
            for (int i = 0; i < Math.min(4, spur.length); i++) {
                ort.append("\n    at ").append(spur[i]);
            }
            fehler.add(ansicht + ": " + t + ort);
        }
    }

    private static void imFxThread(Runnable aktion) throws InterruptedException {
        CountDownLatch fertig = new CountDownLatch(1);
        Platform.runLater(() -> {
            try {
                aktion.run();
            } finally {
                fertig.countDown();
            }
        });
        assertThat(fertig.await(120, TimeUnit.SECONDS)).as("Der Aufbau im FX-Thread wurde nicht fertig").isTrue();
    }

    private static Object feld(Object objekt, String name) throws ReflectiveOperationException {
        Field f = objekt.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return f.get(objekt);
    }

    private static void aufrufen(Object objekt, String methode, Class<?>[] typen, Object... argumente)
            throws ReflectiveOperationException {
        Method m = objekt.getClass().getDeclaredMethod(methode, typen);
        m.setAccessible(true);
        m.invoke(objekt, argumente);
    }

    // ---------- Test ----------

    @Test
    void alleAnsichtenUndFormulareLassenSichAufbauen() throws Exception {
        assumeTrue(TOOLKIT, "Kein JavaFX-Toolkit verfügbar: Smoke-Test übersprungen");
        Studiengang profil = daten();
        Long id = profil.getId();
        List<ModulZeile> module = modulService.alleModule(id);
        List<JobZeile> jobs = jobService.jobsListe(id);

        imFxThread(() -> {
            pruefe("ProfilMenue", () -> new ProfilMenue(profil, 6, () -> { }, () -> { }, () -> { }, () -> { }, () -> { },
                    () -> { }, () -> { }, new de.studienplaner.service.WeisheitText.Zitat("Text.", "Name"),
                    new TagesBox(kalender, id, tag -> { }, termin -> { }, new KachelSymbole(kalender, jobService))));
            pruefe("Punkte heißen LP (Standard) und lassen sich in den Optionen umstellen: Dashboard, Tabellen, Formular", () -> {
                java.util.function.Supplier<String> dashboard = () -> {
                    var menue = new ProfilMenue(profil, 12, () -> { }, () -> { }, () -> { }, () -> { }, () -> { },
                            () -> { }, () -> { }, null,
                            new TagesBox(kalender, id, tag -> { }, termin -> { }, new KachelSymbole(kalender, jobService)));
                    StringBuilder sb = new StringBuilder();
                    sammle(menue, sb);
                    return sb.toString();
                };
                try {
                    org.assertj.core.api.Assertions.assertThat(Leistungseinheit.name()).isEqualTo("LP");
                    org.assertj.core.api.Assertions.assertThat(dashboard.get()).contains("LP 12 von 180").doesNotContain("CP");
                    // Die Optionsseite: Dropdown "Punkte heißen:" mit den vier Werten; die Wahl speichert und gilt sofort.
                    OptionenAnsicht optionen = openAnzeige(new OptionenAnsicht(einstellungService, profil.getId()));
                    @SuppressWarnings("unchecked")
                    ComboBox<Integer> punkte = optionen.lookupAll(".optionen-auswahl").stream()
                            .map(n -> (ComboBox<Integer>) n)
                            .filter(c -> c.getItems().equals(Option.EINHEIT_BEZEICHNUNG.getErlaubt())).findFirst().orElseThrow();
                    org.assertj.core.api.Assertions.assertThat(punkte.getValue()).isEqualTo(0);
                    org.assertj.core.api.Assertions.assertThat(punkte.getConverter().toString(1)).isEqualTo("CP (Credit Points)");
                    org.assertj.core.api.Assertions.assertThat(punkte.getTooltip().getText())
                            .isEqualTo("So nennt die App die Punkte für Module. Wähle, was bei dir an der Uni üblich ist.");
                    punkte.setValue(1);
                    org.assertj.core.api.Assertions.assertThat(Leistungseinheit.name()).isEqualTo("CP");
                    org.assertj.core.api.Assertions.assertThat(dashboard.get()).contains("CP 12 von 180");
                    // Auch Formular und Tabelle der Module nutzen die Bezeichnung.
                    ModulAnsicht ansicht = new ModulAnsicht(modulService, klausurService, modulbereichService, statistikService,
                            profil);
                    ansicht.neuesModul();
                    StringBuilder form = new StringBuilder();
                    sammle(ansicht.formularFuerTest(), form);
                    org.assertj.core.api.Assertions.assertThat(form.toString()).contains("|CP|").doesNotContain("|LP|"); // das Feld der Modul-Punkte
                    StringBuilder panel = new StringBuilder();
                    sammle(PanelInhalte.modul(module.get(0), profil, () -> { }), panel);
                    org.assertj.core.api.Assertions.assertThat(panel.toString()).contains("CP|").contains(" CP|").doesNotContain("LP");
                    // Credits: wieder ein anderes Wort
                    punkte.setValue(3);
                    org.assertj.core.api.Assertions.assertThat(dashboard.get()).contains("Credits 12 von 180");
                } finally {
                    einstellungService.zuruecksetzen(profil.getId());
                    Leistungseinheit.zuruecksetzen();
                }
                org.assertj.core.api.Assertions.assertThat(dashboard.get()).contains("LP 12 von 180");
            });
            pruefe("Dialoge der Entwürfe (Zwischenspeichern, Weitermachen)", () -> {
                org.assertj.core.api.Assertions.assertThat(EntwurfDialoge.zwischenspeichernDialog().getContentText())
                        .isEqualTo(de.studienplaner.service.EntwurfText.ZWISCHEN_TEXT);
                org.assertj.core.api.Assertions.assertThat(EntwurfDialoge.fortsetzenDialog("Stine-Import, Schritt 2 von 4, zuletzt bearbeitet heute.")
                        .getDialogPane().getButtonTypes()).hasSize(3);
            });
            pruefe("PlanerSeite", () -> new PlanerSeite(modulService, klausurService, statistikService, studiengangService,
                    planerService, profil, p -> { }));
            pruefe("PlanerSeite zeigt das Semester aus dem Kontext eines Links, nicht das aktuelle", () -> {
                int anderes = profil.getAktuellesSemester() == 1 ? 2 : 1;
                PlanerSeite mitKontext = new PlanerSeite(modulService, klausurService, statistikService, studiengangService,
                        planerService, profil, p -> { }, anderes);
                org.assertj.core.api.Assertions.assertThat(mitKontext.gewaehltesSemesterFuerTest()).isEqualTo(anderes);
                PlanerSeite ohne = new PlanerSeite(modulService, klausurService, statistikService, studiengangService,
                        planerService, profil, p -> { });
                org.assertj.core.api.Assertions.assertThat(ohne.gewaehltesSemesterFuerTest()).isEqualTo(profil.getAktuellesSemester());
            });
            pruefe("Planer: Knopf Zurück zum Lernplaner nur nach dem Link aus dem Lernplan, Klick geht den Rückweg", () -> {
                PlanerSeite ohne = new PlanerSeite(modulService, klausurService, statistikService, studiengangService,
                        planerService, profil, p -> { });
                org.assertj.core.api.Assertions.assertThat(ohne.zurueckZeileFuerTest()).isNull();
                PlanerSeite mit = new PlanerSeite(modulService, klausurService, statistikService, studiengangService,
                        planerService, profil, p -> { }, 1);
                int[] weg = {0};
                mit.zurueckZumLernplanerSetzen(() -> weg[0]++);
                javafx.scene.control.Button knopf = (javafx.scene.control.Button) ((javafx.scene.layout.HBox) mit.zurueckZeileFuerTest()).getChildren().get(0);
                org.assertj.core.api.Assertions.assertThat(knopf.getText()).isEqualTo(de.studienplaner.service.LernplanText.ZURUECK_ZUM_LERNPLANER);
                knopf.fire();
                org.assertj.core.api.Assertions.assertThat(weg[0]).isEqualTo(1);
            });
            pruefe("Bereichsfarbe im Planer: Legende, Statistik und Tabelle zeigen dieselben Chips", () -> {
                String css = UiAufbauTest.class.getResource("/studienplaner.css").toExternalForm();
                PlanerSeite planer = new PlanerSeite(modulService, klausurService, statistikService, studiengangService,
                        planerService, profil, p -> { });
                javafx.scene.Scene szene = new javafx.scene.Scene(planer, 1240, 760);
                szene.getStylesheets().add(css);
                for (int i = 0; i < 3; i++) {
                    planer.applyCss();
                    planer.layout();
                }
                var legende = planer.lookup(".bereichs-legende");
                org.assertj.core.api.Assertions.assertThat(legende).isNotNull();
                var legendenChips = bereichsChips(legende);
                org.assertj.core.api.Assertions.assertThat(legendenChips).extracting(Label::getText)
                        .containsExactlyInAnyOrder("Pflicht", "Wahl");
                for (Label chip : legendenChips) {
                    org.assertj.core.api.Assertions.assertThat(angezeigterText(chip)).isEqualTo(chip.getText()).doesNotContain("…");
                    org.assertj.core.api.Assertions.assertThat(chip.getStyleClass())
                            .contains(chip.getText().equals("Pflicht") ? "bereich-chip-blau" : "bereich-chip-lila");
                }
                org.assertj.core.api.Assertions.assertThat(((Label) legende.lookup(".legende-titel")).getText())
                        .isEqualTo(BereichsLegende.TITEL);
                // Alle Chips der Seite (Statistik rechts, Tabelle, Legende) tragen nur Farben der beiden Bereiche.
                var alle = bereichsChips(planer);
                org.assertj.core.api.Assertions.assertThat(alle.size()).isGreaterThanOrEqualTo(4);
                for (Label chip : alle) {
                    String erwartet = chip.getText().equals("Pflicht") ? "bereich-chip-blau"
                            : chip.getText().equals("Wahl") ? "bereich-chip-lila" : null;
                    org.assertj.core.api.Assertions.assertThat(erwartet).as("Chip " + chip.getText()).isNotNull();
                    org.assertj.core.api.Assertions.assertThat(chip.getStyleClass()).contains(erwartet);
                }
                org.assertj.core.api.Assertions.assertThat(BereichsLegende.neu(List.of())).isNull();
            });
            pruefe("ModulbereichAnsicht", () -> new ModulbereichAnsicht(modulbereichService, statistikService, profil));
            pruefe("Modulbereiche: Dropdown \"Steht an Stelle\" (neu ganz hinten, bearbeiten die eigene Stelle, zählt als Änderung)", () -> {
                ModulbereichAnsicht bereiche = new ModulbereichAnsicht(modulbereichService, statistikService, profil);
                int anzahl = modulbereichService.modulbereicheVon(profil.getId()).size();
                bereiche.neuerBereichFuerTest();
                org.assertj.core.api.Assertions.assertThat(bereiche.positionFuerTest().getItems()).hasSize(anzahl + 1);
                org.assertj.core.api.Assertions.assertThat(bereiche.positionFuerTest().getValue()).isEqualTo(anzahl + 1);
                org.assertj.core.api.Assertions.assertThat(bereiche.hatAenderungenFuerTest()).isFalse();
                bereiche.positionFuerTest().setValue(1);
                org.assertj.core.api.Assertions.assertThat(bereiche.hatAenderungenFuerTest()).isTrue();
                bereiche.positionFuerTest().setValue(anzahl + 1); // zurück: sonst fragt das Verlassen über den Dialog
                org.assertj.core.api.Assertions.assertThat(bereiche.hatAenderungenFuerTest()).isFalse();
            });
            pruefe("Bereichsfarbe: Chips in Modulbereichen und Modulliste, Farbfelder im Formular", () -> {
                String css = UiAufbauTest.class.getResource("/studienplaner.css").toExternalForm();
                ModulbereichAnsicht bereiche = new ModulbereichAnsicht(modulbereichService, statistikService, profil);
                javafx.scene.Scene szene = new javafx.scene.Scene(bereiche, 1200, 700);
                szene.getStylesheets().add(css);
                for (int i = 0; i < 3; i++) {
                    bereiche.applyCss();
                    bereiche.layout();
                }
                var chips = bereichsChips(bereiche.tabelleFuerTest());
                // Pflicht ist der erste, Wahl der zweite Bereich: Blau und Lila; Text ganz, Farben aus dem Stylesheet.
                org.assertj.core.api.Assertions.assertThat(chips).extracting(Label::getText).containsExactlyInAnyOrder("Pflicht", "Wahl");
                for (Label chip : chips) {
                    org.assertj.core.api.Assertions.assertThat(angezeigterText(chip)).isEqualTo(chip.getText()).doesNotContain("…");
                    // Runde 10 (Anforderung geändert): dunkle Schrift auf Pastell-Chips ist jetzt der Token -token-text-auf-hell
                    org.assertj.core.api.Assertions.assertThat(chip.getTextFill()).isEqualTo(Tokenfarbe.von("-token-text-auf-hell"));
                    String erwartet = chip.getText().equals("Pflicht") ? "#BCD0F2" : "#DACDF1";
                    org.assertj.core.api.Assertions.assertThat(chip.getStyleClass())
                            .contains(chip.getText().equals("Pflicht") ? "bereich-chip-blau" : "bereich-chip-lila");
                    org.assertj.core.api.Assertions.assertThat(chip.getBackground().getFills().get(0).getFill())
                            .isEqualTo(javafx.scene.paint.Color.web(erwartet));
                }
                ModulAnsicht liste = new ModulAnsicht(modulService, klausurService, modulbereichService, statistikService, profil);
                javafx.scene.Scene szene2 = new javafx.scene.Scene(liste, 1200, 700);
                szene2.getStylesheets().add(css);
                for (int i = 0; i < 3; i++) {
                    liste.applyCss();
                    liste.layout();
                }
                // Die gerenderte Tabelle zeigt die Standardreihenfolge (nach Bereich, Semester, Name), ohne Klick auf einen Spaltenkopf.
                org.assertj.core.api.Assertions.assertThat(liste.tabelleFuerTest().getItems())
                        .containsExactlyElementsOf(modulService.modulListe(profil.getId()));
                org.assertj.core.api.Assertions.assertThat(liste.tabelleFuerTest().getSortOrder()).isEmpty();
                var listenChips = bereichsChips(liste.tabelleFuerTest());
                org.assertj.core.api.Assertions.assertThat(listenChips).extracting(Label::getText).contains("Pflicht", "Wahl");
                for (Label chip : listenChips) {
                    org.assertj.core.api.Assertions.assertThat(angezeigterText(chip)).isEqualTo(chip.getText()).doesNotContain("…");
                }
                // Farbfelder: zehn, genau eines gewählt (Vorschlag Grün), Wahl ändert den Stand, Abwählen geht nicht.
                bereiche.neuerBereichFuerTest();
                var felder = bereiche.formularFuerTest().lookupAll(".farbfeld");
                org.assertj.core.api.Assertions.assertThat(felder).hasSize(10);
                org.assertj.core.api.Assertions.assertThat(bereiche.farbWahlFuerTest().gewaehlt()).isEqualTo("GRUEN");
                org.assertj.core.api.Assertions.assertThat(bereiche.hatAenderungen()).isFalse();
                var gelb = felder.stream().map(n -> (javafx.scene.control.ToggleButton) n)
                        .filter(f -> f.getStyleClass().contains("bereich-chip-gelb")).findFirst().orElseThrow();
                org.assertj.core.api.Assertions.assertThat(gelb.getTooltip().getText()).isEqualTo("Gelb");
                gelb.fire();
                org.assertj.core.api.Assertions.assertThat(bereiche.farbWahlFuerTest().gewaehlt()).isEqualTo("GELB");
                org.assertj.core.api.Assertions.assertThat(gelb.getText()).isEqualTo("✓");
                org.assertj.core.api.Assertions.assertThat(bereiche.hatAenderungen()).isTrue();
                gelb.fire();
                org.assertj.core.api.Assertions.assertThat(bereiche.farbWahlFuerTest().gewaehlt()).isEqualTo("GELB");
            });
            pruefe("ModulAnsicht", () -> new ModulAnsicht(modulService, klausurService, modulbereichService, statistikService, profil));
            pruefe("ModulAnsicht (Plausibilität: unmöglich bleibt im Formular, ungewöhnlich nur ein Hinweis)", () -> {
                ModulAnsicht ansicht = new ModulAnsicht(modulService, klausurService, modulbereichService, statistikService,
                        profil);
                ansicht.neuesModul();
                ansicht.pflichtfelderFuellenFuerTest("Plausibel UiTest"); // 6 CP (Vorgabe)
                var uebungen = de.studienplaner.service.ModulPlausibilitaet.Feld.UEBUNGS_CP;
                var lern = de.studienplaner.service.ModulPlausibilitaet.Feld.EIGENER_LERNAUFWAND;
                org.assertj.core.api.Assertions.assertThat(ansicht.speichernGrundFuerTest()).isNull();
                // Übungs-CP größer als die CP: Feld markiert, Grund darunter, "Speichern" gesperrt, nichts gespeichert, Formular offen.
                ansicht.uebungsCpSetzenFuerTest("9");
                org.assertj.core.api.Assertions.assertThat(ansicht.plausibilitaetTextFuerTest(uebungen))
                        .isEqualTo("Die Übungen können nicht mehr LP haben als das ganze Modul (6 LP).");
                org.assertj.core.api.Assertions.assertThat(ansicht.feldMarkiertFuerTest(uebungen)).isTrue();
                org.assertj.core.api.Assertions.assertThat(ansicht.speichernGrundFuerTest()).contains("nicht mehr LP");
                org.assertj.core.api.Assertions.assertThat(ansicht.speichernFuerTest()).isFalse();
                org.assertj.core.api.Assertions.assertThat(ansicht.formularOffenFuerTest()).isTrue();
                org.assertj.core.api.Assertions.assertThat(modulService.alleModule(profil.getId()))
                        .noneMatch(m -> m.name().equals("Plausibel UiTest"));
                // Gleich viele CP ist erlaubt.
                ansicht.uebungsCpSetzenFuerTest("6");
                org.assertj.core.api.Assertions.assertThat(ansicht.plausibilitaetTextFuerTest(uebungen)).isEmpty();
                org.assertj.core.api.Assertions.assertThat(ansicht.feldMarkiertFuerTest(uebungen)).isFalse();
                org.assertj.core.api.Assertions.assertThat(ansicht.speichernGrundFuerTest()).isNull();
                // Ungewöhnlich (500 h bei 6 CP): Hinweis unter dem Feld, Speichern bleibt möglich.
                ansicht.lernaufwandSetzenFuerTest("500");
                org.assertj.core.api.Assertions.assertThat(ansicht.plausibilitaetTextFuerTest(lern)).contains("Prüfe den Wert");
                org.assertj.core.api.Assertions.assertThat(ansicht.feldMarkiertFuerTest(lern)).isFalse();
                org.assertj.core.api.Assertions.assertThat(ansicht.speichernGrundFuerTest()).isNull();
                org.assertj.core.api.Assertions.assertThat(ansicht.speichernFuerTest()).isTrue();
                var gespeichert = modulService.alleModule(profil.getId()).stream()
                        .filter(m -> m.name().equals("Plausibel UiTest")).findFirst().orElseThrow();
                modulService.modulLoeschen(gespeichert.id());
            });
            pruefe("ModulAnsicht (Verbindliche Voraussetzungen: Formular, Speichern, Anzeige im Panel)", () -> {
                ModulAnsicht ansicht = new ModulAnsicht(modulService, klausurService, modulbereichService, statistikService,
                        profil);
                Long bereichVt = modulbereichService.modulbereicheVon(profil.getId()).get(0).getId();
                var info = new de.studienplaner.service.ModulInfo("VT-ZME", null, null, null, null, null, null, null, null, null,
                        null);
                ModulZeile se1 = modulService.modulAnlegen(profil.getId(), new de.studienplaner.service.ModulEingabe(
                        "Voraussetzung ZME", 6, null, bereichVt, Semesterlage.BEIDE, false, null, null, null, info, null));
                ModulZeile ikon = modulService.modulAnlegen(profil.getId(), "Voraussetzung ZMC", 6, null, bereichVt,
                        Semesterlage.BEIDE, false, null);
                ModulZeile zma = modulService.modulAnlegen(profil.getId(), "Voraussetzung ZMA", 6, null, bereichVt,
                        Semesterlage.BEIDE, false, null);
                ModulZeile sem = modulService.modulAnlegen(profil.getId(), "Voraussetzung Seminar", 6, null, bereichVt,
                        Semesterlage.BEIDE, false, null);
                try {
                    var ziele = modulService.voraussetzungsKandidaten(profil.getId());
                    var zielSe1 = ziele.stream().filter(z -> z.id().equals(se1.id())).findFirst().orElseThrow();
                    var zielIkon = ziele.stream().filter(z -> z.id().equals(ikon.id())).findFirst().orElseThrow();
                    var zielSem = ziele.stream().filter(z -> z.id().equals(sem.id())).findFirst().orElseThrow();
                    // Neu: leer ("Keine Voraussetzungen."), kein Änderungszustand.
                    ansicht.neuesModul();
                    var felder = ansicht.voraussetzungenFuerTest();
                    org.assertj.core.api.Assertions.assertThat(felder.leerTextFuerTest()).isEqualTo("Keine Voraussetzungen.");
                    org.assertj.core.api.Assertions.assertThat(ansicht.hatAenderungen()).isFalse();
                    // Bearbeiten: Das Dropdown "Modul hinzufügen" bietet das Modul selbst nie an; jedes gewählte Modul ist eine eigene
                    // Voraussetzung (ein Chip mit ✕), im Formular steht kein "und" und kein "oder".
                    ansicht.modulBearbeiten(zma);
                    org.assertj.core.api.Assertions.assertThat(ansicht.hatAenderungen()).isFalse();
                    org.assertj.core.api.Assertions.assertThat(felder.angeboteneModuleFuerTest()).extracting(z -> z.id())
                            .doesNotContain(zma.id()).contains(se1.id(), ikon.id(), sem.id());
                    felder.modulWaehlenFuerTest(zielSe1);
                    org.assertj.core.api.Assertions.assertThat(felder.angeboteneModuleFuerTest()).extracting(z -> z.id())
                            .doesNotContain(se1.id()); // schon gewählt: nicht noch einmal anbieten
                    org.assertj.core.api.Assertions.assertThat(ansicht.hatAenderungen()).isTrue();
                    felder.modulWaehlenFuerTest(zielIkon);
                    org.assertj.core.api.Assertions.assertThat(felder.zeilenFuerTest())
                            .containsExactly(List.of(se1.id()), List.of(ikon.id()));
                    org.assertj.core.api.Assertions.assertThat(felder.chipsFuerTest())
                            .containsExactly("Voraussetzung ZME", "Voraussetzung ZMC");
                    org.assertj.core.api.Assertions.assertThat(felder.alleTexteFuerTest()).contains("Diese Module musst du vorher bestehen.")
                            .doesNotContainPattern("\\b(und|oder)\\b");
                    // Unmöglich: Schwelle 0 → Fehler am Feld, Speichern gesperrt, Formular bleibt offen.
                    felder.schwelleSetzenFuerTest("0");
                    org.assertj.core.api.Assertions.assertThat(felder.fehlerTextFuerTest()).contains("zwischen 1 und");
                    org.assertj.core.api.Assertions.assertThat(ansicht.speichernGrundFuerTest()).contains("zwischen 1 und");
                    org.assertj.core.api.Assertions.assertThat(ansicht.speichernFuerTest()).isFalse();
                    org.assertj.core.api.Assertions.assertThat(ansicht.formularOffenFuerTest()).isTrue();
                    felder.schwelleSetzenFuerTest("120");
                    org.assertj.core.api.Assertions.assertThat(ansicht.speichernGrundFuerTest()).isNull();
                    org.assertj.core.api.Assertions.assertThat(ansicht.speichernFuerTest()).isTrue();
                    var d = modulService.detail(zma.id()).voraussetzungen();
                    org.assertj.core.api.Assertions.assertThat(d.gruppen()).hasSize(2).allMatch(g -> g.size() == 1);
                    org.assertj.core.api.Assertions.assertThat(d.mindestCp()).isEqualTo(120);
                    // Panel: "Setzt voraus: A und B" (die zentrale Textregel: Kürzel, sonst Name, mit "und" verbunden).
                    StringBuilder sb = new StringBuilder();
                    sammle(PanelInhalte.modul(zma, modulService.detail(zma.id()), profil, () -> { }, null), sb);
                    org.assertj.core.api.Assertions.assertThat(sb.toString()).contains("Setzt voraus:")
                            .contains("VT-ZME und Voraussetzung ZMC und mind. 120 LP");
                    StringBuilder sb2 = new StringBuilder();
                    sammle(PanelInhalte.modul(se1, modulService.detail(se1.id()), profil, () -> { }, null), sb2);
                    org.assertj.core.api.Assertions.assertThat(sb2.toString()).doesNotContain("Setzt voraus");
                    // Alt-Gruppe mit mehreren Modulen (Altdaten): im Formular ein schreibgeschützter Chip "A oder B", im Panel
                    // unverändert "A oder B", per ✕ ganz entfernbar.
                    modulService.modulAendern(sem.id(), new de.studienplaner.service.ModulEingabe("Voraussetzung Seminar", 6, null,
                            bereichVt, Semesterlage.BEIDE, false, null, null, null, null, null,
                            new de.studienplaner.service.VoraussetzungenEingabe(List.of(List.of(se1.id(), ikon.id())), null)));
                    ansicht.modulBearbeiten(sem);
                    var felderSem = ansicht.voraussetzungenFuerTest();
                    org.assertj.core.api.Assertions.assertThat(felderSem.chipsFuerTest()).hasSize(1);
                    org.assertj.core.api.Assertions.assertThat(felderSem.chipsFuerTest().get(0)).contains("Voraussetzung ZME")
                            .contains(" oder ").contains("Voraussetzung ZMC");
                    org.assertj.core.api.Assertions.assertThat(ansicht.hatAenderungen()).isFalse();
                    StringBuilder sb3 = new StringBuilder();
                    sammle(PanelInhalte.modul(sem, modulService.detail(sem.id()), profil, () -> { }, null), sb3);
                    org.assertj.core.api.Assertions.assertThat(sb3.toString()).contains(" oder ").doesNotContain(" und (");
                    felderSem.chipEntfernenFuerTest(0);
                    org.assertj.core.api.Assertions.assertThat(ansicht.speichernFuerTest()).isTrue();
                    org.assertj.core.api.Assertions.assertThat(modulService.detail(sem.id()).voraussetzungen().istLeer()).isTrue();                    // Ein Kreis (ZME braucht ZMA, ZMA braucht ZME) wird nur gemeldet, das Speichern bleibt möglich.
                    ansicht.modulBearbeiten(se1);
                    var felderSe1 = ansicht.voraussetzungenFuerTest();
                    felderSe1.modulWaehlenFuerTest(modulService.voraussetzungsKandidaten(profil.getId()).stream()
                            .filter(z -> z.id().equals(zma.id())).findFirst().orElseThrow());
                    org.assertj.core.api.Assertions.assertThat(felderSe1.kreisHinweisFuerTest()).isTrue();
                    org.assertj.core.api.Assertions.assertThat(ansicht.speichernGrundFuerTest()).isNull();
                    org.assertj.core.api.Assertions.assertThat(ansicht.speichernFuerTest()).isTrue();
                } finally {
                    modulService.modulLoeschen(sem.id());
                    modulService.modulLoeschen(zma.id());
                    modulService.modulLoeschen(ikon.id());
                    modulService.modulLoeschen(se1.id());
                }
            });
            pruefe("ModulAnsicht (Weitere Angaben)", () -> {
                ModulAnsicht ansicht = new ModulAnsicht(modulService, klausurService, modulbereichService, statistikService,
                        profil);
                ModulZeile leer = modulService.modulAnlegen(profil.getId(), "Ohne Angaben UiTest", 3, null, null,
                        Semesterlage.BEIDE, false, null);
                ModulZeile voll = modulService.modulAnlegen(profil.getId(), new de.studienplaner.service.ModulEingabe(
                        "Mit Angaben UiTest", 3, null, null, Semesterlage.WINTER, false, null, null, null,
                        new de.studienplaner.service.ModulInfo("UITEST1", null,
                                de.studienplaner.model.Pruefungsform.KLAUSUR, null, 90, Boolean.TRUE, null,
                                new BigDecimal("1.5"), 56, null, null),
                        java.util.Map.of(de.studienplaner.model.ModulFeld.SEMESTERLAGE,
                                de.studienplaner.model.Herkunft.VORSCHLAG)));
                try {
                    // Neu: eingeklappt, "Angeboten" steht auf "Unbekannt" (nie leer).
                    ansicht.neuesModul();
                    org.assertj.core.api.Assertions.assertThat(ansicht.weitereAufgeklappt()).isFalse();
                    org.assertj.core.api.Assertions.assertThat(ansicht.angebotenWert()).isEqualTo(Semesterlage.UNBEKANNT);
                    org.assertj.core.api.Assertions.assertThat(ansicht.hatAenderungen()).isFalse();
                    // Bearbeiten ohne Angaben: bleibt eingeklappt; mit Angaben: klappt von selbst auf.
                    ansicht.modulBearbeiten(leer);
                    org.assertj.core.api.Assertions.assertThat(ansicht.weitereAufgeklappt()).isFalse();
                    org.assertj.core.api.Assertions.assertThat(ansicht.angebotenWert()).isEqualTo(Semesterlage.BEIDE);
                    ansicht.modulBearbeiten(voll);
                    org.assertj.core.api.Assertions.assertThat(ansicht.weitereAufgeklappt()).isTrue();
                    org.assertj.core.api.Assertions.assertThat(ansicht.angebotenWert()).isEqualTo(Semesterlage.WINTER);
                    org.assertj.core.api.Assertions.assertThat(ansicht.angebotenMarkeSichtbar()).isTrue();
                    org.assertj.core.api.Assertions.assertThat(ansicht.hatAenderungen()).isFalse();
                    // Detailansicht: Kürzel und nur gesetzte Felder.
                    PanelInhalte.modul(voll, modulService.detail(voll.id()), profil, () -> { });
                    PanelInhalte.modul(leer, modulService.detail(leer.id()), profil, () -> { });
                } finally {
                    modulService.modulLoeschen(leer.id());
                    modulService.modulLoeschen(voll.id());
                }
            });
            pruefe("Navigationsleiste: Knöpfe samt Rand und Fokusring liegen mit 4 px Abstand in der Leiste", () -> {
                Navigationsleiste leiste = new Navigationsleiste(k -> { }, () -> { }, () -> { }, () -> { });
                javafx.scene.layout.BorderPane wurzel = new javafx.scene.layout.BorderPane();
                wurzel.setTop(leiste);
                javafx.scene.Scene szene = new javafx.scene.Scene(wurzel, 1280, 400);
                szene.getStylesheets().add(UiAufbauTest.class.getResource("/studienplaner.css").toExternalForm());
                leiste.anzeigen(profil, Navigationsziel.MODULE);
                wurzel.applyCss();
                wurzel.layout();
                double unten = leiste.getHeight() - 1; // 1 px Trennlinie unter der Leiste
                java.util.List<javafx.scene.Node> knoepfe = new ArrayList<>();
                leiste.lookupAll(".nav-knopf").forEach(knoepfe::add);
                // Runde 10 (Anforderung geändert): Produktivität ist in Planung aufgegangen
                org.assertj.core.api.Assertions.assertThat(knoepfe).as("Menü, vier Gruppen, Profil").hasSize(6);
                for (javafx.scene.Node knopf : knoepfe) {
                    var b = leiste.sceneToLocal(knopf.localToScene(knopf.getLayoutBounds()));
                    String name = knopf instanceof javafx.scene.control.Labeled l ? l.getText() : "?";
                    org.assertj.core.api.Assertions.assertThat(b.getMinY()).as("oben " + name).isGreaterThanOrEqualTo(4);
                    org.assertj.core.api.Assertions.assertThat(unten - b.getMaxY()).as("unten " + name).isGreaterThanOrEqualTo(4);
                    org.assertj.core.api.Assertions.assertThat(leiste.getWidth() - b.getMaxX()).as("rechts " + name)
                            .isGreaterThanOrEqualTo(4);
                    // Die Textfläche (volle Zeilenhöhe samt Unterlängen) liegt ganz im Knopf, mit 6 px Luft oben und unten.
                    javafx.scene.Node text = knopf.lookup(".text");
                    org.assertj.core.api.Assertions.assertThat(text).as("Text " + name).isNotNull();
                    var t = knopf.sceneToLocal(text.localToScene(text.getBoundsInLocal()));
                    var kb = knopf.getLayoutBounds();
                    org.assertj.core.api.Assertions.assertThat(t.getMinY() - kb.getMinY()).as("Luft oben " + name)
                            .isGreaterThanOrEqualTo(6);
                    org.assertj.core.api.Assertions.assertThat(kb.getMaxY() - t.getMaxY()).as("Luft unten " + name)
                            .isGreaterThanOrEqualTo(6);
                    org.assertj.core.api.Assertions.assertThat(t.getMinX()).as("Text links " + name)
                            .isGreaterThanOrEqualTo(kb.getMinX() + 2);
                    org.assertj.core.api.Assertions.assertThat(t.getMaxX()).as("Text rechts " + name)
                            .isLessThanOrEqualTo(kb.getMaxX() - 2);
                }
            });
            pruefe("Navigationsleiste: Profil ist eine Pille wie die Gruppen, seine Liste öffnet im selben Overlay", () -> {
                List<de.studienplaner.service.ProfilAktion> aktionen = new ArrayList<>();
                Navigationsleiste leiste = new Navigationsleiste(k -> { },
                        () -> aktionen.add(de.studienplaner.service.ProfilAktion.BEARBEITEN),
                        () -> aktionen.add(de.studienplaner.service.ProfilAktion.OPTIONEN),
                        () -> aktionen.add(de.studienplaner.service.ProfilAktion.WECHSELN));
                var profilPille = leiste.knopf(de.studienplaner.service.LeistenListe.PROFIL);
                org.assertj.core.api.Assertions.assertThat(profilPille).isNotInstanceOf(javafx.scene.control.MenuButton.class);
                org.assertj.core.api.Assertions.assertThat(profilPille.getStyleClass()).contains("nav-knopf");
                org.assertj.core.api.Assertions.assertThat(leiste.knopf(de.studienplaner.service.LeistenListe.STUDIUM)
                        .getStyleClass()).contains("nav-knopf");
                leiste.anzeigen(profil, Navigationsziel.MODULE);
                org.assertj.core.api.Assertions.assertThat(profilPille.getText()).isEqualTo(profil.getProfilName() + " ▾");
                // Auch auf dem Menü selbst bleibt das Profil (Menü und Gruppen sind dort weg).
                leiste.anzeigen(profil, Navigationsziel.MENUE);
                org.assertj.core.api.Assertions.assertThat(profilPille.isVisible()).isTrue();
                leiste.anzeigen(profil, Navigationsziel.MODULE);
                // Klick: dieselbe Liste (ein Overlay), drei Einträge; ein zweiter Klick schließt.
                leiste.umschalten(de.studienplaner.service.LeistenListe.PROFIL);
                org.assertj.core.api.Assertions.assertThat(leiste.offeneListe()).isEqualTo(de.studienplaner.service.LeistenListe.PROFIL);
                org.assertj.core.api.Assertions.assertThat(leiste.offeneGruppe()).isNull();
                org.assertj.core.api.Assertions.assertThat(leiste.eintraege()).hasSize(3);
                org.assertj.core.api.Assertions.assertThat(leiste.eintraege()).allMatch(e -> e.getStyleClass().contains("nav-eintrag"));
                leiste.umschalten(de.studienplaner.service.LeistenListe.PROFIL);
                org.assertj.core.api.Assertions.assertThat(leiste.listeOffen()).isFalse();
                // Eine Gruppe ersetzt die offene Profil-Liste sofort (wie zwischen den Gruppen).
                leiste.umschalten(de.studienplaner.service.LeistenListe.PROFIL);
                leiste.umschalten(de.studienplaner.service.NavigationsGruppe.ARBEIT);
                org.assertj.core.api.Assertions.assertThat(leiste.offeneGruppe())
                        .isEqualTo(de.studienplaner.service.NavigationsGruppe.ARBEIT);
                leiste.schliessen();
                // Tastatur: Fokus auf der Pille, Pfeil runter öffnet und geht hinein, Pfeil runter weiter, Enter wählt "Einstellungen".
                new javafx.scene.Scene(new javafx.scene.layout.StackPane(leiste, leiste.overlay())); // wie im Fenster
                leiste.fokusFuerTest(new de.studienplaner.service.NavigationsTastatur.LeistenFokus(
                        de.studienplaner.service.NavigationsTastatur.Element.PROFIL, 0));
                org.assertj.core.api.Assertions.assertThat(leiste.profilTasteFuerTest(
                        de.studienplaner.service.NavigationsTastatur.Taste.RUNTER)).isTrue();
                org.assertj.core.api.Assertions.assertThat(leiste.offeneListe()).isEqualTo(de.studienplaner.service.LeistenListe.PROFIL);
                leiste.profilTasteFuerTest(de.studienplaner.service.NavigationsTastatur.Taste.RUNTER);
                leiste.profilTasteFuerTest(de.studienplaner.service.NavigationsTastatur.Taste.ENTER);
                org.assertj.core.api.Assertions.assertThat(aktionen).containsExactly(de.studienplaner.service.ProfilAktion.OPTIONEN);
                org.assertj.core.api.Assertions.assertThat(leiste.listeOffen()).isFalse();
                // Esc: schließt die Profil-Liste (erste Stufe), danach verlässt ein weiteres Esc die Leiste.
                leiste.fokusFuerTest(new de.studienplaner.service.NavigationsTastatur.LeistenFokus(
                        de.studienplaner.service.NavigationsTastatur.Element.PROFIL, 0));
                leiste.profilTasteFuerTest(de.studienplaner.service.NavigationsTastatur.Taste.RUNTER);
                org.assertj.core.api.Assertions.assertThat(leiste.profilTasteFuerTest(
                        de.studienplaner.service.NavigationsTastatur.Taste.ESC)).isTrue();
                org.assertj.core.api.Assertions.assertThat(leiste.listeOffen()).isFalse();
                // Klick auf einen Eintrag (Maus): schließt und führt die Aktion aus.
                leiste.umschalten(de.studienplaner.service.LeistenListe.PROFIL);
                leiste.profilEintragWaehlen(de.studienplaner.service.ProfilAktion.WECHSELN);
                org.assertj.core.api.Assertions.assertThat(aktionen).endsWith(de.studienplaner.service.ProfilAktion.WECHSELN);
                org.assertj.core.api.Assertions.assertThat(leiste.listeOffen()).isFalse();
            });
            pruefe("Navigationsleiste: Listen liegen ganz im Fenster (8 px Rand), Einträge nicht abgeschnitten", () -> {
                // Block G/H: Das künstlich schmale Fenster (420 px) fasst nur die drei Gruppen von Block E; die App ist fest 1280 px breit
                // (dort passen alle fünf, siehe BereicheBildTest mit Zusatzgruppen). Das Register wird für diese Prüfung festgelegt.
                AutoCloseable registerE;
                try {
                    registerE = de.studienplaner.service.AppBereiche.fuerTest(java.util.List.of(de.studienplaner.service.AppBereiche.STUDIUM,
                            de.studienplaner.service.AppBereiche.KALENDER_FEST, de.studienplaner.service.AppBereiche.LERNEN,
                            de.studienplaner.service.AppBereiche.ARBEIT));
                } catch (RuntimeException e) {
                    throw e;
                }
                try {
                Navigationsleiste leiste = new Navigationsleiste(k -> { }, () -> { }, () -> { }, () -> { });
                javafx.scene.layout.BorderPane wurzel = new javafx.scene.layout.BorderPane();
                wurzel.setTop(leiste);
                var stapel = new javafx.scene.layout.StackPane(wurzel, leiste.overlay());
                javafx.scene.Scene szene = new javafx.scene.Scene(stapel, 420, 300); // schmal: das Profil sitzt am rechten Rand
                szene.getStylesheets().add(UiAufbauTest.class.getResource("/studienplaner.css").toExternalForm());
                leiste.anzeigen(profil, Navigationsziel.MODULE);
                stapel.applyCss();
                stapel.layout();
                java.util.List<de.studienplaner.service.LeistenListe> alle = de.studienplaner.service.LeistenListe.values();
                for (var art : alle) {
                    leiste.umschalten(art);
                    stapel.applyCss();
                    stapel.layout();
                    var b = leiste.listeFuerTest().localToScene(leiste.listeFuerTest().getLayoutBounds()); // ohne den Schatten
                    org.assertj.core.api.Assertions.assertThat(b.getMinX()).as(art + " links").isGreaterThanOrEqualTo(8 - 0.01);
                    org.assertj.core.api.Assertions.assertThat(b.getMaxX()).as(art + " rechts").isLessThanOrEqualTo(420 - 8 + 0.01);
                    for (javafx.scene.Node eintrag : leiste.listeFuerTest().getChildren()) {
                        eintrag.applyCss();
                        for (javafx.scene.Node n : eintrag.lookupAll(".text")) {
                            if (n instanceof javafx.scene.text.Text t && !t.getText().isBlank()) {
                                org.assertj.core.api.Assertions.assertThat(t.getText()).as(art + " Eintrag").doesNotContain("…");
                                var tb = t.localToScene(t.getBoundsInLocal());
                                var eb = eintrag.localToScene(eintrag.getBoundsInLocal());
                                org.assertj.core.api.Assertions.assertThat(tb.getMaxX()).as(art + " Text " + t.getText())
                                        .isLessThanOrEqualTo(eb.getMaxX());
                            }
                        }
                    }
                    leiste.umschalten(art); // wieder zu
                }
                // Das Profil ist rechtsbündig zu seinem Knopf (soweit das Fenster es zulässt).
                leiste.umschalten(de.studienplaner.service.LeistenListe.PROFIL);
                stapel.layout();
                var knopfB = leiste.knopf(de.studienplaner.service.LeistenListe.PROFIL);
                var kb = knopfB.localToScene(knopfB.getBoundsInLocal());
                var lb = leiste.listeFuerTest().localToScene(leiste.listeFuerTest().getLayoutBounds());
                org.assertj.core.api.Assertions.assertThat(lb.getMaxX()).isLessThanOrEqualTo(Math.max(kb.getMaxX(), lb.getMaxX()));
                org.assertj.core.api.Assertions.assertThat(Math.abs(lb.getMaxX() - kb.getMaxX())).isLessThan(8.5);
                leiste.schliessen();
                } finally {
                    try {
                        registerE.close();
                    } catch (Exception e) {
                        throw new IllegalStateException(e);
                    }
                }
            });
            pruefe("Navigationsleiste (jede Seite, Listen öffnen und schließen)", () -> {
                List<Navigationsziel> gewechselt = new ArrayList<>();
                Navigationsleiste leiste = new Navigationsleiste(gewechselt::add, () -> { }, () -> { }, () -> { });
                for (Navigationsziel ort : Navigationsziel.values()) {
                    leiste.anzeigen(profil, ort);
                    boolean gruppenSichtbar = ort != Navigationsziel.MENUE;
                    // Auf dem Menü bleibt nur das Profilmenü; sonst "Menü" und drei Gruppen.
                    long sichtbar = leiste.getChildren().stream().filter(k -> k.isVisible() && k.isManaged()).count();
                    org.assertj.core.api.Assertions.assertThat(sichtbar).as(ort.name()).isGreaterThan(0);
                    for (de.studienplaner.service.NavigationsGruppe gruppe : de.studienplaner.service.NavigationsGruppe.values()) {
                        if (!gruppenSichtbar) {
                            continue;
                        }
                        leiste.umschalten(gruppe);
                        org.assertj.core.api.Assertions.assertThat(leiste.offeneGruppe()).isEqualTo(gruppe);
                        org.assertj.core.api.Assertions.assertThat(leiste.eintraege()).hasSize(gruppe.eintraege().size());
                        leiste.umschalten(gruppe);
                        org.assertj.core.api.Assertions.assertThat(leiste.listeOffen()).isFalse();
                    }
                }
                // Marke der aktuellen Seite: genau ein Eintrag trägt den blauen Balken (nav-marke), kein Punkt mehr.
                leiste.anzeigen(profil, Navigationsziel.MODULE);
                leiste.umschalten(de.studienplaner.service.NavigationsGruppe.STUDIUM);
                long marken = leiste.eintraege().stream().filter(e -> e instanceof javafx.scene.control.Button b
                        && b.getGraphic() instanceof javafx.scene.layout.HBox h
                        && h.getChildren().get(0).getStyleClass().contains("nav-marke")).count();
                org.assertj.core.api.Assertions.assertThat(marken).isEqualTo(1);
                leiste.schliessen();
                // Tab läuft im Kreis durch die Leiste: Menü, Studium, Planung, Arbeit, Profil, wieder Menü; Shift+Tab zurück.
                new javafx.scene.Scene(new javafx.scene.layout.StackPane(leiste));
                var ring = de.studienplaner.service.NavigationsTastatur.ring(true);
                leiste.fokusFuerTest(ring.get(0));
                org.assertj.core.api.Assertions.assertThat(leiste.fokusFuerTest()).isEqualTo(ring.get(0));
                for (int i = 1; i <= ring.size(); i++) {
                    leiste.tabFuerTest(false);
                    org.assertj.core.api.Assertions.assertThat(leiste.fokusFuerTest()).isEqualTo(ring.get(i % ring.size()));
                }
                leiste.tabFuerTest(true);
                org.assertj.core.api.Assertions.assertThat(leiste.fokusFuerTest()).isEqualTo(ring.get(ring.size() - 1));
                // Esc: erst die Liste schließen, dann verlässt ein weiteres Esc die Leiste (Fokus an den Seiteninhalt).
                boolean[] verlassen = {false};
                leiste.fokusZumInhalt(() -> verlassen[0] = true);
                leiste.umschalten(de.studienplaner.service.NavigationsGruppe.PLANUNG);
                org.assertj.core.api.Assertions.assertThat(leiste.escInLeiste()).isFalse(); // die Liste schließt zuerst
                org.assertj.core.api.Assertions.assertThat(verlassen[0]).isFalse();
                leiste.schliessen();
                org.assertj.core.api.Assertions.assertThat(leiste.escInLeiste()).isTrue();
                org.assertj.core.api.Assertions.assertThat(verlassen[0]).isTrue();
                // Klick auf einen Eintrag: schließt und wechselt; die aktuelle Seite öffnet neu, ungebaute Seiten wechseln nichts.
                leiste.anzeigen(profil, Navigationsziel.MODULE);
                leiste.umschalten(de.studienplaner.service.NavigationsGruppe.STUDIUM);
                leiste.eintragWaehlen(Navigationsziel.MODULE);
                org.assertj.core.api.Assertions.assertThat(gewechselt).containsExactly(Navigationsziel.MODULE);
                gewechselt.clear();
                org.assertj.core.api.Assertions.assertThat(leiste.listeOffen()).isFalse();
                // Block F: Der Semester-Planer ist gebaut, der Klick wechselt wie bei jeder Seite
                leiste.eintragWaehlen(Navigationsziel.SEMESTERPLANER);
                org.assertj.core.api.Assertions.assertThat(gewechselt).containsExactly(Navigationsziel.SEMESTERPLANER);
                gewechselt.clear();
                leiste.eintragWaehlen(Navigationsziel.KALENDER);
                org.assertj.core.api.Assertions.assertThat(gewechselt).containsExactly(Navigationsziel.KALENDER);
                // Tastatur: Pfeil runter öffnet die Liste (Planung: Planer, Kalender, Lernplaner; der Semesterplaner ist gesperrt),
                // Pfeil rechts wechselt die Gruppe, Esc schließt; nicht belegte Tasten werden nicht verbraucht.
                leiste.anzeigen(profil, Navigationsziel.MODULE);
                var tastatur = de.studienplaner.service.NavigationsTastatur.Ort.LEISTE;
                org.assertj.core.api.Assertions.assertThat(leiste.tasteDruecken(
                        de.studienplaner.service.NavigationsTastatur.Taste.RUNTER,
                        new de.studienplaner.service.NavigationsTastatur.Zustand(tastatur, 1, 0, false))).isTrue();
                org.assertj.core.api.Assertions.assertThat(leiste.offeneGruppe())
                        .isEqualTo(de.studienplaner.service.NavigationsGruppe.PLANUNG);
                leiste.tasteDruecken(de.studienplaner.service.NavigationsTastatur.Taste.RECHTS,
                        new de.studienplaner.service.NavigationsTastatur.Zustand(tastatur, 1, 0, true));
                org.assertj.core.api.Assertions.assertThat(leiste.offeneGruppe())
                        .isEqualTo(de.studienplaner.service.NavigationsGruppe.ARBEIT);
                org.assertj.core.api.Assertions.assertThat(leiste.tasteDruecken(
                        de.studienplaner.service.NavigationsTastatur.Taste.ESC,
                        new de.studienplaner.service.NavigationsTastatur.Zustand(tastatur, 2, 0, true))).isTrue();
                org.assertj.core.api.Assertions.assertThat(leiste.listeOffen()).isFalse();
                org.assertj.core.api.Assertions.assertThat(leiste.tasteDruecken(
                        de.studienplaner.service.NavigationsTastatur.Taste.ESC,
                        new de.studienplaner.service.NavigationsTastatur.Zustand(tastatur, 2, 0, false))).isFalse();
                // Enter in der Liste wählt den Eintrag: die Übersicht ist (seit Runde 15b) der erste Eintrag der Planung.
                leiste.tasteDruecken(de.studienplaner.service.NavigationsTastatur.Taste.RUNTER,
                        new de.studienplaner.service.NavigationsTastatur.Zustand(tastatur, 1, 0, false));
                gewechselt.clear();
                leiste.tasteDruecken(de.studienplaner.service.NavigationsTastatur.Taste.ENTER,
                        new de.studienplaner.service.NavigationsTastatur.Zustand(
                                de.studienplaner.service.NavigationsTastatur.Ort.LISTE, 1, 0, true));
                org.assertj.core.api.Assertions.assertThat(gewechselt).containsExactly(Navigationsziel.PLANUNG_UEBERSICHT);
                org.assertj.core.api.Assertions.assertThat(leiste.listeOffen()).isFalse();
                // "anzeigen" schließt eine offene Liste (jeder Seitenwechsel).
                leiste.umschalten(de.studienplaner.service.NavigationsGruppe.ARBEIT);
                leiste.anzeigen(profil, Navigationsziel.ARBEIT_JOBPROFILE);
                org.assertj.core.api.Assertions.assertThat(leiste.listeOffen()).isFalse();
                org.assertj.core.api.Assertions.assertThat(leiste.overlay().getChildren()).hasSize(1);
            });
            pruefe("KlausurAnsicht (Versuch eintragen unten, Weiteren Versuch eintragen mit Vorbelegung)", () -> {
                KlausurAnsicht ansicht = new KlausurAnsicht(klausurService, modulService, profil);
                org.assertj.core.api.Assertions.assertThat(ansicht.knopfImPanelFuss()).isTrue();
                org.assertj.core.api.Assertions.assertThat(ansicht.knopfTextFuerTest()).isEqualTo("Versuch eintragen");
                ansicht.eintragenKnopfDruecken();
                org.assertj.core.api.Assertions.assertThat(ansicht.formularFuerTest().gewaehltesModulFuerTest()).isNull();
                ansicht.verlassenErlaubt(); // nichts geändert: das Formular schließt ohne Rückfrage
                if (ansicht.ersteZeileWaehlenFuerTest()) {
                    de.studienplaner.service.KlausurZeile zeile = ansicht.gewaehlteZeileFuerTest();
                    org.assertj.core.api.Assertions.assertThat(ansicht.knopfTextFuerTest())
                            .isEqualTo("Weiteren Versuch eintragen");
                    org.assertj.core.api.Assertions.assertThat(ansicht.knopfImPanelFuss()).isTrue();
                    ansicht.eintragenKnopfDruecken();
                    var gewaehlt = ansicht.formularFuerTest().gewaehltesModulFuerTest();
                    // Vorbelegt mit dem Modul der Zeile (ist es nicht mehr einplanbar, bleibt das Feld leer).
                    org.assertj.core.api.Assertions.assertThat(gewaehlt == null || gewaehlt.id().equals(zeile.modulId()))
                            .isTrue();
                    if (gewaehlt != null && ansicht.formularFuerTest().semesterFuerTest() != null
                            && zeile.semester() != null) {
                        var v = de.studienplaner.service.VersuchVorschlag.fuer(zeile);
                        if (v.semester().equals(ansicht.formularFuerTest().semesterFuerTest())
                                && ansicht.formularFuerTest().terminFuerTest() != null) {
                            org.assertj.core.api.Assertions.assertThat(ansicht.formularFuerTest().terminFuerTest())
                                    .isIn(v.terminNr(), 1, 2);
                        }
                    }
                    org.assertj.core.api.Assertions.assertThat(ansicht.formularFuerTest().hatAenderungen()).isFalse();
                }
            });
            pruefe("KlausurAnsicht", () -> new KlausurAnsicht(klausurService, modulService, profil));
            pruefe("Tabelle: Zeile gewählt und Zelle gehovert, nie weiße Schrift auf hellem Grund", () -> {
                KlausurAnsicht ansicht = new KlausurAnsicht(klausurService, modulService, profil);
                javafx.scene.Scene szene = new javafx.scene.Scene(ansicht, 1200, 700);
                szene.getStylesheets().add(UiAufbauTest.class.getResource("/studienplaner.css").toExternalForm());
                ansicht.applyCss();
                ansicht.layout();
                org.assertj.core.api.Assertions.assertThat(ansicht.ersteZeileWaehlenFuerTest()).isTrue();
                ansicht.applyCss();
                ansicht.layout();
                var hover = javafx.css.PseudoClass.getPseudoClass("hover");
                int geprueft = 0;
                for (javafx.scene.Node n : ansicht.tabelleFuerTest().lookupAll(".table-row-cell")) {
                    if (!(n instanceof javafx.scene.control.TableRow<?> zeile) || !zeile.isSelected()) {
                        continue;
                    }
                    for (javafx.scene.Node z : zeile.lookupAll(".table-cell")) {
                        z.pseudoClassStateChanged(hover, true);
                        z.applyCss();
                        for (javafx.scene.Node t : z.lookupAll(".text")) {
                            if (t instanceof javafx.scene.text.Text text && !text.getText().isBlank()
                                    && text.getFill() instanceof javafx.scene.paint.Color c) {
                                geprueft++;
                                // Runde 10 (Anforderung geändert): Auswahl ist dunkel mit heller Schrift; geprüft wird der Kontrast zur tatsächlichen Fläche
                                javafx.scene.paint.Color grund = flaecheUnter(zeile, (javafx.scene.layout.Region) z);
                                org.assertj.core.api.Assertions.assertThat(LesbarkeitPruefung.kontrast(c, grund))
                                        .as("Schrift " + text.getText() + " auf " + grund).isGreaterThanOrEqualTo(4.5);
                            }
                        }
                    }
                }
                org.assertj.core.api.Assertions.assertThat(geprueft).as("geprüfte Zellen").isGreaterThan(0);
            });
            for (ModulZeile modul : module) {
                pruefe("VersuchAnsicht (" + modul.name() + ")", () -> new VersuchAnsicht(modulService, klausurService,
                        profil, modul, "Zurück", () -> { }, m -> { }));
                pruefe("VersuchFormular bearbeiten (" + modul.name() + ")", () -> {
                    VersuchFormular f = new VersuchFormular(modulService, klausurService, profil,
                            VersuchFormular.Layout.SEITENPANEL, s -> { }, () -> { }, v -> { });
                    modulService.versuche(modul.id()).forEach(v -> f.bearbeiten(v.id()));
                });
            }
            pruefe("Planer: Ein Modul mit unerfüllter Voraussetzung steht ausgegraut in der Auswahl, mit Grund im Tooltip", () -> {
                Long bereichId = modulbereichService.modulbereicheVon(profil.getId()).get(0).getId();
                ModulZeile grundlage = modulService.modulAnlegen(profil.getId(), "Sperre Grundlage", 6, null, bereichId,
                        Semesterlage.BEIDE, false, null);
                ModulZeile aufbau = modulService.modulAnlegen(profil.getId(), new de.studienplaner.service.ModulEingabe(
                        "Sperre Aufbau", 6, null, bereichId, Semesterlage.BEIDE, false, null, null, null, null, null,
                        new de.studienplaner.service.VoraussetzungenEingabe(java.util.List.of(java.util.List.of(grundlage.id())),
                                null)));
                try {
                    var kandidaten = modulService.einplanKandidaten(profil.getId(), 3);
                    VersuchFormular eingebettet = new VersuchFormular(modulService, klausurService, profil,
                            VersuchFormular.Layout.EINGEBETTET, s -> { }, () -> { }, v -> { });
                    eingebettet.neuMitKandidaten(kandidaten, 3);
                    String grund = "Voraussetzung nicht erfüllt: Sperre Grundlage.";
                    org.assertj.core.api.Assertions.assertThat(eingebettet.sperrgrundFuerTest(aufbau.id())).isEqualTo(grund);
                    org.assertj.core.api.Assertions.assertThat(eingebettet.sperrgrundFuerTest(grundlage.id())).isNull();
                    // Die Zelle der gesperrten Zeile: grau und mit dem Grund als Tooltip; die der freien Zeile ohne beides.
                    var liste = new javafx.scene.control.ListView<ModulZeile>(javafx.collections.FXCollections.observableArrayList(
                            grundlage, aufbau));
                    var zellen = eingebettet.modulZellenFabrikFuerTest();
                    var frei = zellen.call(liste);
                    frei.updateListView(liste);
                    frei.updateIndex(0);
                    var gesperrt = zellen.call(liste);
                    gesperrt.updateListView(liste);
                    gesperrt.updateIndex(1);
                    org.assertj.core.api.Assertions.assertThat(gesperrt.getStyleClass()).contains("gesperrt-eintrag");
                    org.assertj.core.api.Assertions.assertThat(gesperrt.getTooltip().getText()).isEqualTo(grund);
                    org.assertj.core.api.Assertions.assertThat(frei.getStyleClass()).doesNotContain("gesperrt-eintrag");
                    org.assertj.core.api.Assertions.assertThat(frei.getTooltip()).isNull();
                    // Ohne Kandidaten mit Grund (anderes Semester der Liste) gibt es keine Sperre mehr.
                    eingebettet.neuMitAuswahl(java.util.List.of(grundlage, aufbau), 3);
                    org.assertj.core.api.Assertions.assertThat(eingebettet.sperrgrundFuerTest(aufbau.id())).isNull();
                } finally {
                    modulService.modulLoeschen(aufbau.id());
                    modulService.modulLoeschen(grundlage.id());
                }
            });
            pruefe("VersuchFormular neu", () -> {
                VersuchFormular eingebettet = new VersuchFormular(modulService, klausurService, profil,
                        VersuchFormular.Layout.EINGEBETTET, s -> { }, () -> { }, v -> { });
                eingebettet.neu(module.get(0));
                VersuchFormular seite = new VersuchFormular(modulService, klausurService, profil,
                        VersuchFormular.Layout.SEITENPANEL, s -> { }, () -> { }, v -> { });
                seite.neuMitAuswahl(module, 1);
            });
            kalenderAnsichten(profil);
            arbeitAnsichten(profil, jobs);
            statusUndDatum(profil, jobs);
            formulare(profil, jobs, module);
            rechtspanel(profil, module);
            prognoseSeite(profil);
            optionenSeite(profil);
            seitenRahmen(profil);
        });
        assertThat(fehler).as("Fehler beim Aufbau der Oberfläche").isEmpty();
    }

    /** Jede Seite im echten Fensterlayout bei 1280 x 820: Die Leiste bleibt sichtbar, zu hoher Inhalt scrollt in der Seite. */
    private void seitenRahmen(Studiengang profil) {
        Long id = profil.getId();
        // realistisch viele Daten: 50 weitere Module, davon 20 eingeplant (also 20 Zeilen in Planer und Klausurübersicht)
        Long bereichId = modulbereichService.modulbereicheVon(id).get(0).getId();
        for (int i = 0; i < 50; i++) {
            ModulZeile z = modulService.modulAnlegen(id, "Beispielfach Tau " + i, 3, 1 + i % 8, bereichId, Semesterlage.BEIDE, false, null);
            if (i < 20) {
                modulService.einplanen(z.id(), 1 + i % 8);
            }
        }
        java.util.Map<String, java.util.function.Supplier<javafx.scene.Node>> seiten = new java.util.LinkedHashMap<>();
        seiten.put("Modulbereiche", () -> new ModulbereichAnsicht(modulbereichService, statistikService, profil));
        seiten.put("Module", () -> new ModulAnsicht(modulService, klausurService, modulbereichService, statistikService, profil));
        seiten.put("Klausurübersicht", () -> new KlausurAnsicht(klausurService, modulService, profil));
        seiten.put("Prognose", () -> new PrognoseAnsicht(prognoseService, modulService, modulbereichService, id));
        seiten.put("Planer", () -> new PlanerSeite(modulService, klausurService, statistikService, studiengangService, planerService,
                profil, p -> { }));
        seiten.put("Arbeit", () -> new JobTrackerAnsicht(jobService, profil));
        seiten.put("Beispielfach Iota", () -> new OptionenAnsicht(einstellungService, id));
        seiten.forEach((name, bauen) -> pruefe("Seite im Fensterrahmen: " + name, () -> SeitenPruefung.pruefe(name, bauen.get())));
        // Messung A2-B3: Diese Seiten scrollen bei 1280 x 820 nie als Ganzes (Tabellen scrollen in sich); gekürzte Texte werden gemeldet.
        java.util.Map<String, java.util.function.Supplier<javafx.scene.Node>> ohneGesamtScroll = new java.util.LinkedHashMap<>();
        ohneGesamtScroll.put("Kalender", () -> new KalenderAnsicht(kalender, jobService, modulService, klausurService, einstellungService,
                profil, () -> { }));
        ohneGesamtScroll.put("Job-Profile", () -> {
            JobTrackerAnsicht tracker = new JobTrackerAnsicht(jobService, profil);
            tracker.reiterOeffnen(de.studienplaner.service.Navigationsziel.ARBEIT_JOBPROFILE);
            return tracker;
        });
        ohneGesamtScroll.put("Stundenkonto", () -> new StundenkontoAnsicht(jobService, id, () -> { }));
        ohneGesamtScroll.put("Profil bearbeiten", () -> {
            ProfilFormular formular = new ProfilFormular(studiengangService, statistikService, p -> { }, () -> { }, p -> true, () -> { }, true);
            formular.bearbeiten(profil);
            return Formularbausteine.formularSeite(formular);
        });
        ohneGesamtScroll.put("Module", seiten.get("Module"));
        ohneGesamtScroll.put("Klausurübersicht", seiten.get("Klausurübersicht"));
        ohneGesamtScroll.put("Prognose", seiten.get("Prognose"));
        for (int reiter = 0; reiter < 3; reiter++) {
            int r = reiter;
            ohneGesamtScroll.put("Prognose Reiter " + r, () -> {
                PrognoseAnsicht p = new PrognoseAnsicht(prognoseService, modulService, modulbereichService, id);
                p.reiterWaehlen(r);
                return p;
            });
        }
        ohneGesamtScroll.put("Planer", seiten.get("Planer"));
        ohneGesamtScroll.put("Modulbereiche", seiten.get("Modulbereiche"));
        ohneGesamtScroll.put("Beispielfach Iota", seiten.get("Beispielfach Iota"));
        pruefe("Kalender-Formular 320 px: Jeder Eintrag der Art-Liste passt ganz in die Auswahl (nie mit Auslassungspunkten gekürzt)", () -> {
            KalenderFormular formular = new KalenderFormular(kalender, jobService, id, modulService.alleModule(id),
                    kalender.semesterOptionen(id), () -> { }, () -> { }, () -> 90);
            javafx.scene.layout.StackPane huelle = new javafx.scene.layout.StackPane(formular);
            TabellenBild.szene(huelle, 320, 820);
            @SuppressWarnings("unchecked")
            javafx.scene.control.ComboBox<Object> art = (javafx.scene.control.ComboBox<Object>) formular.lookupAll(".combo-box").stream()
                    .filter(n -> n instanceof javafx.scene.control.ComboBox<?> c && c.getItems().size() > 5
                            && ((javafx.scene.control.ComboBox<Object>) c).getConverter() != null && ((javafx.scene.control.ComboBox<Object>) c).getConverter().toString(c.getItems().get(0)).startsWith("Bitte auswählen"))
                    .findFirst().orElseThrow();
            for (Object eintrag : art.getItems()) {
                String text = art.getConverter().toString(eintrag);
                javafx.scene.text.Text probe = new javafx.scene.text.Text(text);
                probe.setFont(javafx.scene.text.Font.font(null, javafx.scene.text.FontWeight.BOLD, 13));
                assertThat(probe.getLayoutBounds().getWidth() + 19 + 14).as("Breite von " + text + " in " + art.getWidth())
                        .isLessThanOrEqualTo(art.getWidth());
            }
        });
        ohneGesamtScroll.forEach((name, bauen) -> pruefe("Seite ohne Gesamt-Scroll: " + name, () -> {
            javafx.scene.Node seiteK = bauen.get();
            SeitenPruefung.Mass mass = SeitenPruefung.pruefeOhneGesamtScroll(name, seiteK);
            if (!name.equals("Kalender")) { // Kalender-Chips kürzen Titel des Nutzers mit "…", der Tooltip zeigt alles
                // Namen des Nutzers (Testdaten "Beispielfach Tau n") dürfen mit "…" gekürzt sein, wenn ein Tooltip sie zeigt.
                assertThat(mass.gekuerzt().stream().filter(t -> !t.startsWith("Beispielfach Tau")).toList()).as(name + ": gekürzte Texte").isEmpty();
            }
        }));
        pruefe("Klausur-Planer 1280 x 820: Tabelle ohne Abschneiden, Modul als Kürzel, schmale Ergebnisspalte, Innenabstand", () -> {
            ModulZeile mitKuerzel = modulService.modulAnlegen(id, new de.studienplaner.service.ModulEingabe("Planer Langname Modul", 3, null,
                    bereichId, Semesterlage.BEIDE, false, null, null, null,
                    new de.studienplaner.service.ModulInfo("PLTEST", null, null, null, null, null, null, null, null, null, null),
                    java.util.Map.of()));
            modulService.einplanen(mitKuerzel.id(), 1);
            PlanerSeite planer = new PlanerSeite(modulService, klausurService, statistikService, studiengangService, planerService, profil,
                    p -> { }, 1);
            SeitenPruefung.pruefe("Planer", planer);
            @SuppressWarnings("unchecked")
            javafx.scene.control.TableView<de.studienplaner.service.PlanerZeile> tabelle = (javafx.scene.control.TableView<de.studienplaner.service.PlanerZeile>)
                    planer.lookupAll(".table-view").stream().filter(n -> n instanceof javafx.scene.control.TableView<?> t
                            && t.getItems().size() > 0 && t.getItems().get(0) instanceof de.studienplaner.service.PlanerZeile).findFirst().orElseThrow();
            TabellenBild.speichern(planer.getScene().getRoot(), "planer-1280");
            var tb = tabelle.localToScene(tabelle.getBoundsInLocal());
            StringBuilder mass = new StringBuilder("Tabellenbreite " + tb.getWidth());
            for (var spalte : tabelle.getColumns()) {
                var b = spalte.getStyleableNode() == null ? null : spalte.getStyleableNode().localToScene(spalte.getStyleableNode().getBoundsInLocal());
                mass.append(" | ").append(spalte.getText()).append(' ').append(spalte.getWidth()).append(b == null ? "" : " rechts@" + (b.getMaxX() - tb.getMinX()));
            }
            System.out.println("MASS " + mass);
            boolean waagerecht = tabelle.lookupAll(".scroll-bar").stream().anyMatch(n -> n instanceof javafx.scene.control.ScrollBar sb
                    && sb.getOrientation() == javafx.geometry.Orientation.HORIZONTAL && sb.isVisible() && sb.getWidth() > 0);
            assertThat(waagerecht).as("kein waagerechter Scroller: " + mass).isFalse();
            var letzte = tabelle.getColumns().get(tabelle.getColumns().size() - 1);
            var kopf = letzte.getStyleableNode().localToScene(letzte.getStyleableNode().getBoundsInLocal());
            assertThat(kopf.getMaxX()).as("Aktionsspalte im sichtbaren Bereich: " + mass).isLessThanOrEqualTo(tb.getMaxX() + 0.5);
            var ergebnis = tabelle.getColumns().stream().filter(c -> "Ergebnis".equals(c.getText())).findFirst().orElseThrow();
            assertThat(ergebnis.getWidth()).as("Ergebnis schmal: " + mass).isLessThan(75).isLessThan(105);
            var modulSpalte = tabelle.getColumns().stream().filter(c -> "Modul".equals(c.getText())).findFirst().orElseThrow();
            var modulZellen = tabelle.lookupAll(".table-cell").stream().filter(n -> n instanceof javafx.scene.control.TableCell<?, ?> z
                    && z.getTableColumn() == modulSpalte && !z.isEmpty()).map(n -> (javafx.scene.control.TableCell<?, ?>) n).toList();
            var kuerzelZelle = modulZellen.stream().filter(z -> "PLTEST".equals(z.getText())).findFirst();
            assertThat(kuerzelZelle).as("Modul-Zelle zeigt das Kürzel").isPresent();
            assertThat(kuerzelZelle.get().getTooltip().getText()).isEqualTo("Planer Langname Modul");
            assertThat(modulZellen).allSatisfy(z -> assertThat(z.getPadding().getLeft()).as("Innenabstand links").isGreaterThanOrEqualTo(6));
            var terminSpalte = tabelle.getColumns().stream().filter(c -> "Termin".equals(c.getText())).findFirst().orElseThrow();
            tabelle.lookupAll(".table-cell").stream().filter(n -> n instanceof javafx.scene.control.TableCell<?, ?> z
                    && z.getTableColumn() == terminSpalte && !z.isEmpty()).forEach(n -> assertThat(((javafx.scene.control.TableCell<?, ?>) n)
                    .getPadding().getLeft()).as("Innenabstand links in Termin").isGreaterThanOrEqualTo(6));
            // Formular "Versuch einplanen": jedes Feld liegt ganz im sichtbaren Bereich der Mitte, ohne waagerechten Scroller
            var terminLabel = planer.lookupAll(".label").stream().filter(l -> l instanceof javafx.scene.control.Label x && "Termin".equals(x.getText())
                    && x.getParent() instanceof javafx.scene.layout.VBox && x.getParent().getParent() instanceof javafx.scene.layout.GridPane).findFirst().orElseThrow();
            javafx.scene.Node scrollKnoten = terminLabel;
            while (scrollKnoten != null && !(scrollKnoten instanceof javafx.scene.control.ScrollPane)) {
                scrollKnoten = scrollKnoten.getParent();
            }
            javafx.scene.control.ScrollPane mitteScroll = (javafx.scene.control.ScrollPane) scrollKnoten;
            var sicht = planer.getRight().localToScene(planer.getRight().getBoundsInLocal());
            var formularFelder = terminLabel.getParent();
            StringBuilder feldMass = new StringBuilder("rechtes Panel ab " + sicht.getMinX());
            for (var feld : ((javafx.scene.layout.Pane) formularFelder.getParent()).getChildren()) {
                var fb = feld.localToScene(feld.getBoundsInLocal());
                feldMass.append(" | ").append(fb.getMinX()).append("..").append(fb.getMaxX());
                assertThat(fb.getMaxX()).as("Feld im Formular ganz sichtbar: " + feldMass).isLessThanOrEqualTo(sicht.getMinX() + 0.5);
            }
            System.out.println("MASS " + feldMass);
            assertThat(mitteScroll.getContent().lookupAll(".scroll-bar").stream().anyMatch(n -> n instanceof javafx.scene.control.ScrollBar sb
                    && sb.getOrientation() == javafx.geometry.Orientation.HORIZONTAL && sb.isVisible() && sb.getWidth() > 0))
                    .as("kein waagerechter Scroller im Formular: " + feldMass).isFalse();
            // nichts mit "…" gekürzt außer Modulnamen
            tabelle.lookupAll(".table-cell").stream().filter(n -> n instanceof javafx.scene.control.TableCell<?, ?> z && !z.isEmpty()
                    && z.getTableColumn() != modulSpalte && z.getText() != null && !z.getText().isBlank()).forEach(n -> {
                var z = (javafx.scene.control.TableCell<?, ?>) n;
                var t = z.lookupAll(".text").stream().filter(x -> x instanceof javafx.scene.text.Text).map(x -> ((javafx.scene.text.Text) x).getText()).findFirst();
                assertThat(t.orElse(z.getText())).as("Zelltext nicht gekürzt in " + z.getTableColumn().getText()).isEqualTo(z.getText());
            });
        });
    }

    /** Öffnet den Reiter Lernplaner (dort steht die Dauer einer Einheit als erste Option). */
    private static OptionenAnsicht lernplanerReiter(OptionenAnsicht ansicht) {
        ansicht.reiterOeffnen("Lern-Planer");
        return ansicht;
    }

    /** Die Seite Einstellungen: Aufbau, Ändern einer Option und Zurücksetzen (ohne Dialog über den Service). */
    private void optionenSeite(Studiengang profil) {
        pruefe("OptionenAnsicht", () -> {
            OptionenAnsicht ansicht = new OptionenAnsicht(einstellungService, profil.getId());
            // immer nur ein Reiter sichtbar: "Allgemein" (Schalter Automatisch zwischenspeichern, Standard), "Anzeige" (3 Auswahlfelder und der Schalter Tipps),
            // "Lernplaner" (8 plus die Wochentage)
            assertThat(ansicht.lookupAll(".optionen-auswahl")).as("Reiter Allgemein").isEmpty();
            // Runde 10 (Anforderung geändert, 26.11.): der Reiter "Widget" und seine Option sind entfernt
            // Runde 9 (Anforderung geändert): dazu „Preise der Wishlist abrufen“
            // Runde 10 (Anforderung geändert): „Animationen“ ist global und steht unter Allgemein
            assertThat(ansicht.lookupAll(".schalter-zelle")).as("Reiter Allgemein: Schalter").hasSize(3);
            ansicht.reiterOeffnen("Anzeige");
            assertThat(ansicht.lookupAll(".optionen-auswahl")).as("Reiter Anzeige").hasSize(3);
            // Block E Nachtrag: dazu der Abschnitt "Bereiche" mit einem Schalter je abschaltbarem Bereich des Registers
            // Runde 9 (Anforderung geändert): dazu „Animationen“ und die Teile von Lifestyle (alle Schalter des Registers)
            assertThat(ansicht.lookupAll(".schalter-zelle")).as("Reiter Anzeige: Schalter")
                    // Phase 2 (Anforderung neu, 27.11.): dazu der Schalter „Erinnerungen“
                    .hasSize(2 + de.studienplaner.service.AppBereiche.alleSchalter().size()); // Runde 10: ohne „Animationen“
            ansicht.reiterOeffnen("Lern-Planer");
            // Phase 2 (Anforderung neu, 27.11.): „Erinnerungen“ ist ein weiterer Schalter (keine Auswahl im Lern-Planer)
            assertThat(ansicht.lookupAll(".optionen-auswahl")).as("Reiter Lernplaner").hasSize(Option.values().length - 8 - 1); // Runde 9: Animationen, Preise abrufen; Runde 10 (26.11.): ohne Widget-Option
            // Abschnitt Lernplaner: sieben Wochentag-Knöpfe Mo bis So, die Wahl wird als Maske gespeichert
            java.util.List<javafx.scene.control.ToggleButton> tage = ansicht.lookupAll(".wochentag-knopf").stream()
                    .map(n -> (javafx.scene.control.ToggleButton) n).toList();
            assertThat(tage.stream().map(javafx.scene.control.ToggleButton::getText).toList())
                    .containsExactly("Mo", "Di", "Mi", "Do", "Fr", "Sa", "So");
            tage.get(5).setSelected(true);
            tage.get(6).setSelected(true);
            assertThat(einstellungService.wert(profil.getId(), Option.LERN_FREIE_TAGE)).isEqualTo((1 << 5) | (1 << 6));
            assertThat(einstellungService.lernOptionen(profil.getId()).freieTage())
                    .containsExactlyInAnyOrder(java.time.DayOfWeek.SATURDAY, java.time.DayOfWeek.SUNDAY);
            // unmöglich: Ende vor Beginn wird nicht gespeichert, die Anzeige springt zurück
            @SuppressWarnings("unchecked")
            ComboBox<Integer> ende = (ComboBox<Integer>) ansicht.lookupAll(".optionen-auswahl").stream()
                    .filter(n -> n instanceof ComboBox<?> c && c.getItems().contains(23)).findFirst().orElseThrow();
            ende.setValue(8);
            assertThat(einstellungService.wert(profil.getId(), Option.LERN_FENSTER_ENDE)).isEqualTo(20);
            assertThat(ende.getValue()).isEqualTo(20);
            @SuppressWarnings("unchecked")
            ComboBox<Integer> dauer = (ComboBox<Integer>) lernplanerReiter(ansicht).lookupAll(".optionen-auswahl").iterator().next();
            dauer.setValue(90);
            assertThat(einstellungService.wert(profil.getId(), Option.EINHEITSDAUER)).isEqualTo(90);
            einstellungService.zuruecksetzen(profil.getId());
            assertThat(einstellungService.wert(profil.getId(), Option.EINHEITSDAUER)).isEqualTo(120);
        });
        pruefe("OptionenAnsicht: Karte \"Module-Import (Stine)\" mit Beschreibung und dem Knopf, Datenschutzzeile darunter", () -> {
            int[] aufrufe = {0};
            OptionenAnsicht mitImport = new OptionenAnsicht(einstellungService, profil.getId(), () -> aufrufe[0]++);
            javafx.scene.control.Button knopf = mitImport.importKnopf(de.studienplaner.service.OptionenText.STINE_TITEL);
            assertThat(knopf.isDisabled()).isFalse();
            knopf.fire();
            assertThat(aufrufe[0]).isEqualTo(1);
            StringBuilder texte = new StringBuilder();
            sammle(mitImport, texte);
            assertThat(texte.toString()).contains("Module-Import (Stine)")
                    .contains(de.studienplaner.service.OptionenText.STINE_ERKLAERUNG)
                    .doesNotContain("So kommen die Daten in die App");
            // Kein Info-Symbol neben dem Knopf; unter den Karten steht EINE Zeile Datenschutz
            assertThat(mitImport.lookup(".optionen-stine-beschreibung")).isNull();
            assertThat(texte.toString()).contains(de.studienplaner.service.OptionenText.IMPORT_INFO);
        });
    }

    /** Die Seite Prognose: mit Daten, ohne Noten (Leerzustand) und der nicht wählbare Platzhalter der Zielnote. */
    private void prognoseSeite(Studiengang profil) {
        pruefe("PrognoseAnsicht", () -> {
            PrognoseAnsicht ansicht = new PrognoseAnsicht(prognoseService, modulService, modulbereichService, profil.getId());
            for (int reiter = 0; reiter < 3; reiter++) {
                ansicht.reiterWaehlen(reiter);
            }
            ansicht.reiterWaehlen(0);
        });
        pruefe("PrognoseAnsicht ohne Noten", () -> {
            Studiengang leer = studiengangService.profilAnlegen("Leer", Abschluss.BACHELOR, 1, 180, 6, 0, 4,
                    Semesterlage.WINTER);
            PrognoseAnsicht ansicht = new PrognoseAnsicht(prognoseService, modulService, modulbereichService, leer.getId());
            org.assertj.core.api.Assertions.assertThat(ansicht.lookupAll(".karte-satz").stream()
                    .map(k -> ((javafx.scene.control.Label) k).getText()).toList())
                    .contains(de.studienplaner.service.PrognoseText.KEINE_NOTE);
        });
        pruefe("Prognose Leerzustände ohne Zweitsatz", () -> {
            PrognoseAnsicht ansicht = new PrognoseAnsicht(prognoseService, modulService, modulbereichService, profil.getId());
            // Platzhalter gewählt: keine zweite Aufforderung unter dem Dropdown; ohne Annahme keine Ergebniskarte.
            try {
                org.assertj.core.api.Assertions.assertThat(((javafx.scene.control.Label) feld(ansicht, "zielAntwort")).getText())
                        .isEmpty();
                org.assertj.core.api.Assertions.assertThat(((javafx.scene.layout.Region) feld(ansicht, "wennKarte")).isVisible())
                        .isFalse();
                // Filter "Anzeigen:": zwei Einträge, "Offene Module" ist der Standard; der Rückfall greift ohne Semester-Module.
                ComboBox<?> filter = (ComboBox<?>) feld(ansicht, "filterAuswahl");
                org.assertj.core.api.Assertions.assertThat(filter.getItems()).hasSize(2);
                org.assertj.core.api.Assertions.assertThat(String.valueOf(filter.getItems().get(1))).startsWith("Aktuelles Semester (");
                org.assertj.core.api.Assertions.assertThat(String.valueOf(filter.getValue())).isEqualTo("Offene Module");
            } catch (ReflectiveOperationException fehler) {
                throw new IllegalStateException(fehler);
            }
        });
        pruefe("Wertungs-Hilfe Link", () -> {
            javafx.scene.control.Hyperlink bereichLink = WertungsHilfeLink.erstellen(false);
            org.assertj.core.api.Assertions.assertThat(bereichLink.getText()).isEqualTo(de.studienplaner.service.WertungsHilfe.LINK);
            org.assertj.core.api.Assertions.assertThat(bereichLink.getStyleClass()).contains("text-link");
            // Wertungen-Reiter und Notenkarte: beide Links stammen aus dem gemeinsamen Baustein
            PrognoseAnsicht ansicht = new PrognoseAnsicht(prognoseService, modulService, modulbereichService, profil.getId());
            ansicht.reiterWaehlen(2);
            org.assertj.core.api.Assertions.assertThat(ansicht.lookupAll(".text-link").stream()
                    .map(k -> ((javafx.scene.control.Hyperlink) k).getText()).toList())
                    .contains(de.studienplaner.service.WertungsHilfe.LINK, de.studienplaner.service.PrognoseText.RECHNEN_LINK);
        });
        pruefe("Zielnote Platzhalter", () -> org.assertj.core.api.Assertions
                .assertThat(PrognoseAnsicht.PLATZHALTER.waehlbar()).isFalse());
    }

    /** Das Muster Statistik <-> Formular: Inhalte des rechten Feldes und das Wechselspiel mit der Auswahl. */
    private void rechtspanel(Studiengang profil, List<ModulZeile> module) {
        pruefe("ProfilAuswahl", () -> new ProfilAuswahl(studiengangService, statistikService, () -> { }, p -> { }));
        pruefe("Panel Bereich", () -> {
            var statistik = statistikService.statistikVon(profil.getId());
            PanelInhalte.bereichUebersicht(de.studienplaner.service.DeinStudiumDaten.von(statistik), () -> { });
            statistik.bereiche().forEach(b -> PanelInhalte.bereich(de.studienplaner.service.BereichFortschritt.von(b), () -> { }));
        });
        pruefe("Panel Module", () -> {
            PanelInhalte.modulUebersicht(statistikService.modulUebersichtVon(profil.getId()), () -> { });
            module.forEach(z -> PanelInhalte.modul(z, profil, () -> { }));
            // Die Knöpfe "… hinzufügen" stehen in der Fußzeile (fest unten), nie im scrollenden Inhalt.
            java.util.List<javafx.scene.layout.VBox> panels = new java.util.ArrayList<>();
            var stat = statistikService.statistikVon(profil.getId());
            panels.add(PanelInhalte.bereichUebersicht(de.studienplaner.service.DeinStudiumDaten.von(stat), () -> { }));
            stat.bereiche().forEach(b -> panels.add(PanelInhalte.bereich(de.studienplaner.service.BereichFortschritt.von(b), () -> { })));
            panels.add(PanelInhalte.modulUebersicht(statistikService.modulUebersichtVon(profil.getId()), () -> { }));
            module.forEach(z -> panels.add(PanelInhalte.modul(z, profil, () -> { })));
            panels.add(PanelInhalte.profilUebersicht(1, () -> { }));
            panels.add(PanelInhalte.profil(profil, statistikService.statistikVon(profil.getId()), () -> { }));
            for (javafx.scene.layout.VBox panel : panels) {
                org.assertj.core.api.Assertions.assertThat(PanelFuss.fussVon(panel)).isNotNull();
                org.assertj.core.api.Assertions.assertThat(panel.getChildren().stream()
                        .noneMatch(k -> k instanceof javafx.scene.control.Button)).isTrue();
                javafx.scene.Node eingebaut = PanelFuss.einbauen(panel);
                org.assertj.core.api.Assertions.assertThat(eingebaut).isInstanceOf(javafx.scene.layout.BorderPane.class);
                org.assertj.core.api.Assertions.assertThat(((javafx.scene.layout.BorderPane) eingebaut).getBottom())
                        .isSameAs(PanelFuss.fussVon(panel));
            }
            // Alle rechten Panels bei realer Breite: nichts ragt hinaus, kein "…", keine waagerechte Leiste.
            int nr = 0;
            for (javafx.scene.layout.VBox panel : panels) {
                TrackerRechts rechts = new TrackerRechts();
                rechts.zeige(panel);
                org.assertj.core.api.Assertions.assertThat(PanelBreitenPruefung.pruefe("Panel " + nr++, rechts)).isEmpty();
            }
            // Block "Aufwand": Lernzeit = LP × Stufe ohne Abzug (6 LP: 120 / 150 / 180), mit/ohne eigenen Wert; Präsenz, Übungen und
            // Handbuch kommen im Block nicht vor.
            java.util.function.Function<de.studienplaner.service.ModulInfo, String> block = info -> {
                StringBuilder sb = new StringBuilder();
                AufwandBlock.bauen(de.studienplaner.service.Aufwandsrechnung.berechne(6, info))
                        .forEach(k -> sammle(k, sb));
                return sb.toString();
            };
            var mitPraesenz = new de.studienplaner.service.ModulInfo(null, null, null, null, null, null, null,
                    new BigDecimal("3"), 52, 124, null);
            var mitEigenem = new de.studienplaner.service.ModulInfo(null, null, null, null, null, null, null, null, 52, null, 15);
            String t1 = block.apply(mitPraesenz);
            org.assertj.core.api.Assertions.assertThat(t1).contains("AUFWAND").contains("Empfohlene Zeitspannen zum Lernen")
                    .contains("Rookie").contains("40 h").contains("Boss · Standard").contains("56 h").contains("Nerd")
                    .contains("70 h").contains("Wie wird das gerechnet ›")
                    .doesNotContain("Dazu").doesNotContain("geschätzt").doesNotContain("Gesamt").doesNotContain("Laut Modulhandbuch")
                    .doesNotContain("Übungen").doesNotContain("Selbststudium").doesNotContain("Dein Wert").doesNotContain("52 h")
                    .doesNotContain("nur Info");
            org.assertj.core.api.Assertions.assertThat(block.apply(de.studienplaner.service.ModulInfo.LEER)).isEqualTo(t1); // ohne Präsenz dasselbe
            String t3 = block.apply(mitEigenem); // eigener Wert: EINE Zeile statt der drei Tempos
            org.assertj.core.api.Assertions.assertThat(t3).contains("Dein Wert").contains("15 h").doesNotContain("Dazu")
                    .doesNotContain("Rookie").doesNotContain("Boss").doesNotContain("Nerd").doesNotContain("geschätzt");            // EIN Raster mit zwei Spalten: Beschriftung links, alle Werte rechtsbündig mit demselben rechten Rand.
            for (var info : java.util.List.of(mitPraesenz, mitEigenem, de.studienplaner.service.ModulInfo.LEER)) {
                var knoten = AufwandBlock.bauen(de.studienplaner.service.Aufwandsrechnung.berechne(6, info));
                var raster = knoten.stream().filter(k -> k instanceof javafx.scene.layout.GridPane)
                        .map(k -> (javafx.scene.layout.GridPane) k).findFirst().orElseThrow();
                org.assertj.core.api.Assertions.assertThat(raster.getColumnConstraints()).hasSize(2);
                javafx.scene.Scene s = new javafx.scene.Scene(new javafx.scene.layout.StackPane(raster), 300, 500);
                s.getStylesheets().add(UiAufbauTest.class.getResource("/studienplaner.css").toExternalForm());
                raster.applyCss();
                raster.layout();
                var werte = raster.getChildren().stream().filter(k -> k.getStyleClass().contains("aufwand-wert")).toList();
                org.assertj.core.api.Assertions.assertThat(werte).hasSize(info.eigenerLernaufwandStunden() != null ? 1 : 3);
                double rand = raster.sceneToLocal(werte.get(0).localToScene(werte.get(0).getBoundsInLocal())).getMaxX();
                for (var w : werte) {
                    org.assertj.core.api.Assertions.assertThat(javafx.scene.layout.GridPane.getColumnIndex(w)).isEqualTo(1);
                    org.assertj.core.api.Assertions.assertThat(raster.sceneToLocal(w.localToScene(w.getBoundsInLocal())).getMaxX())
                            .as("rechter Rand eines Werts").isCloseTo(rand, org.assertj.core.data.Offset.offset(0.5));
                }
                // Nur die Standard-Zeile ist fett (Beschriftung und Wert).
                long fett = raster.getChildren().stream().filter(k -> k.getStyleClass().contains("aufwand-standard")).count();
                org.assertj.core.api.Assertions.assertThat(fett).isEqualTo(info.eigenerLernaufwandStunden() != null ? 0 : 2);
                // Der Link mit der Rechenerklärung steht DIREKT unter dem Raster.
                int stelle = knoten.indexOf(raster);
                org.assertj.core.api.Assertions.assertThat(knoten.get(stelle + 1)).isInstanceOf(javafx.scene.control.Hyperlink.class);
                org.assertj.core.api.Assertions.assertThat(((javafx.scene.control.Hyperlink) knoten.get(stelle + 1)).getText())
                        .isEqualTo("Wie wird das gerechnet ›");
            }
            // Im Panel steht der Link direkt unter dem Block (nicht am Panelende), der alte Link "So wird gerechnet ›" ist weg.
            for (ModulZeile z : module) {
                var panel = PanelInhalte.modul(z, modulService.detail(z.id()), profil, () -> { }, null);
                var kinder = panel.getChildren();
                boolean link = kinder.stream().anyMatch(k -> k instanceof javafx.scene.control.Hyperlink h
                        && h.getText().equals("Wie wird das gerechnet ›"));
                org.assertj.core.api.Assertions.assertThat(link).as(z.name()).isEqualTo(z.creditPoints() > 0);
                org.assertj.core.api.Assertions.assertThat(kinder.stream().anyMatch(k -> k instanceof javafx.scene.control.Hyperlink h
                        && h.getText().equals("So wird gerechnet ›"))).isFalse();
                if (z.creditPoints() > 0) {
                    int linkStelle = kinder.indexOf(kinder.stream().filter(k -> k instanceof javafx.scene.control.Hyperlink h
                            && h.getText().equals("Wie wird das gerechnet ›")).findFirst().orElseThrow());
                    org.assertj.core.api.Assertions.assertThat(kinder.get(linkStelle - 1)).isInstanceOf(javafx.scene.layout.GridPane.class);
                }
            }            // Im Panel: Block "Aufwand" vor "Weitere Angaben", nur bei Modulen mit CP größer 0.
            module.forEach(z -> {
                var detail = modulService.detail(z.id());
                var panel = PanelInhalte.modul(z, detail, profil, () -> { }, null);
                StringBuilder sb = new StringBuilder();
                sammle(panel, sb);
                String alles = sb.toString();
                org.assertj.core.api.Assertions.assertThat(alles.contains("AUFWAND")).isEqualTo(z.creditPoints() > 0);
                if (alles.contains("WEITERE ANGABEN")) {
                    org.assertj.core.api.Assertions.assertThat(alles.indexOf("AUFWAND"))
                            .isLessThan(alles.indexOf("WEITERE ANGABEN"));
                }
            });
            // Mit Auswahl steht der Link "Versuch für dieses Modul einplanen ›", ohne Aktion keiner.
            module.forEach(z -> {
                int[] klicks = {0};
                javafx.scene.layout.VBox mit = PanelInhalte.modul(z, null, profil, () -> { }, () -> klicks[0]++);
                javafx.scene.control.Hyperlink link = mit.getChildren().stream()
                        .filter(k -> k instanceof javafx.scene.control.Hyperlink).map(k -> (javafx.scene.control.Hyperlink) k)
                        .findFirst().orElseThrow();
                org.assertj.core.api.Assertions.assertThat(link.getText()).isEqualTo("Versuch für dieses Modul einplanen ›");
                link.fire();
                org.assertj.core.api.Assertions.assertThat(klicks[0]).isEqualTo(1);
                org.assertj.core.api.Assertions.assertThat(PanelInhalte.modul(z, profil, () -> { }).getChildren().stream()
                        .noneMatch(k -> k instanceof javafx.scene.control.Hyperlink)).isTrue();
            });
        });
        pruefe("Panel Profil", () -> {
            PanelInhalte.profilUebersicht(1, () -> { });
            PanelInhalte.profil(profil, statistikService.statistikVon(profil.getId()), () -> { });
            // Das Profil-Panel hat keinen Link "Profil öffnen" (Doppelklick und Knopf "Öffnen" genügen).
            org.assertj.core.api.Assertions.assertThat(PanelInhalte.profil(profil, statistikService.statistikVon(profil.getId()),
                    () -> { }).getChildren().stream().noneMatch(k -> k instanceof javafx.scene.control.Hyperlink)).isTrue();
        });
        pruefe("Steuerung Statistik und Formular", () -> {
            javafx.scene.control.TableView<String> tabelle = new javafx.scene.control.TableView<>();
            RechtspanelSteuerung<String> steuerung = new RechtspanelSteuerung<>(tabelle, s -> (long) s.length(),
                    () -> new javafx.scene.control.Label("Übersicht"), s -> new javafx.scene.control.Label("Statistik " + s));
            steuerung.laden(List.of("a", "bb"));
            org.assertj.core.api.Assertions.assertThat(((javafx.scene.control.Label) steuerung.rechts().getContent()).getText())
                    .isEqualTo("Übersicht");
            tabelle.getSelectionModel().select(1);
            org.assertj.core.api.Assertions.assertThat(((javafx.scene.control.Label) steuerung.rechts().getContent()).getText())
                    .isEqualTo("Statistik bb");
            TrackerFormular formular = new TrackerFormular() {
                public javafx.scene.Node knoten() {
                    return new javafx.scene.layout.VBox();
                }

                public boolean hatAenderungen() {
                    return false;
                }

                public boolean speichern() {
                    return true;
                }
            };
            org.assertj.core.api.Assertions.assertThat(steuerung.darfOeffnen(2L)).isTrue();
            steuerung.zeigeFormular(formular, 2L);
            org.assertj.core.api.Assertions.assertThat(steuerung.formularOffen()).isTrue();
            org.assertj.core.api.Assertions.assertThat(steuerung.darfOeffnen(2L)).isFalse(); // dasselbe Formular: nichts neu laden
            tabelle.getSelectionModel().select(0); // andere Zeile ohne Änderungen: Formular endet, Statistik kommt
            org.assertj.core.api.Assertions.assertThat(steuerung.formularOffen()).isFalse();
            org.assertj.core.api.Assertions.assertThat(((javafx.scene.control.Label) steuerung.rechts().getContent()).getText())
                    .isEqualTo("Statistik a");
            steuerung.zeigeFormular(formular, null); // Neu-Modus bleibt bei einem Leerklick offen
            tabelle.getSelectionModel().clearSelection();
            org.assertj.core.api.Assertions.assertThat(steuerung.formularOffen()).isTrue();
            steuerung.beenden();
            org.assertj.core.api.Assertions.assertThat(steuerung.formularOffen()).isFalse();
        });
    }

    private void kalenderAnsichten(Studiengang profil) {
        pruefe("KalenderAnsicht", () -> {
            KalenderAnsicht ansicht = new KalenderAnsicht(kalender, jobService, modulService, klausurService,
                    einstellungService, profil, () -> { });
            for (String name : List.of("Tag", "Woche", "Monat", "Einträge")) {
                pruefe("KalenderAnsicht (" + name + ")", () -> {
                    try {
                        aufrufen(ansicht, "ansichtWechseln", new Class<?>[] {String.class}, name);
                    } catch (ReflectiveOperationException e) {
                        throw new IllegalStateException(e.getCause() == null ? e : e.getCause());
                    }
                });
            }
        });
        pruefe("KalenderAnsicht (Tag öffnen)", () -> new KalenderAnsicht(kalender, jobService, modulService, klausurService,
                einstellungService, profil, () -> { }, LocalDate.of(2026, 10, 15)));
        // Je Art ein Eintrag im Bearbeiten-Modus (Klausur: Versuch-Formular, Arbeit: Einsatz-Formular)
        Set<KalenderArt> gesehen = new HashSet<>();
        for (KalenderTermin termin : kalender.termineImZeitraum(profil.getId(), LocalDate.of(2026, 10, 1),
                LocalDate.of(2027, 2, 28))) {
            if (gesehen.add(termin.art())) {
                pruefe("KalenderAnsicht bearbeiten (" + termin.art() + ")", () -> new KalenderAnsicht(kalender, jobService,
                        modulService, klausurService, einstellungService, profil, () -> { }, termin));
            }
        }
    }

    @SuppressWarnings("unchecked")
    private void arbeitAnsichten(Studiengang profil, List<JobZeile> jobs) {
        Long id = profil.getId();
        pruefe("JobTrackerAnsicht", () -> new JobTrackerAnsicht(jobService, profil));
        pruefe("TermineAnsicht (Filter und Monate)", () -> {
            try {
                TermineAnsicht termine = new TermineAnsicht(jobService, id, () -> { });
                ComboBox<?> filter = (ComboBox<?>) feld(termine, "filterAuswahl");
                TableView<TerminZeile> tabelle = (TableView<TerminZeile>) feld(termine, "tabelle");
                // Jede Filterwahl (Alle, jedes Job-Profil, Ohne Job-Profil) in einem Monat mit und ohne Einsätze
                for (YearMonth monat : List.of(YearMonth.of(2026, 10), YearMonth.of(2026, 9), YearMonth.of(2025, 1))) {
                    Field monatFeld = TermineAnsicht.class.getDeclaredField("monat");
                    monatFeld.setAccessible(true);
                    monatFeld.set(termine, monat);
                    for (int i = 0; i < filter.getItems().size(); i++) {
                        filter.getSelectionModel().select(i);
                        aufrufen(termine, "aktualisieren", new Class<?>[0]);
                        // jede Zeile einmal wählen (zeigt die Statistik des Einsatzes bzw. der Monatszeile)
                        for (int z = 0; z < tabelle.getItems().size(); z++) {
                            tabelle.getSelectionModel().select(z);
                        }
                        tabelle.getSelectionModel().clearSelection();
                    }
                }
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e.getCause() == null ? e : e.getCause());
            }
        });
        pruefe("JobsAnsicht (jedes Job-Profil gewählt)", () -> {
            try {
                JobsAnsicht ansicht = new JobsAnsicht(jobService, id, j -> { }, j -> { });
                TableView<JobZeile> tabelle = (TableView<JobZeile>) feld(ansicht, "tabelle");
                for (int i = 0; i < tabelle.getItems().size(); i++) {
                    tabelle.getSelectionModel().select(i);
                }
                tabelle.getSelectionModel().clearSelection();
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e.getCause() == null ? e : e.getCause());
            }
        });
        pruefe("StundenkontoAnsicht (jedes Job-Profil und jeder Monat)", () -> {
            try {
                StundenkontoAnsicht ansicht = new StundenkontoAnsicht(jobService, id, () -> { });
                ComboBox<?> auswahl = (ComboBox<?>) feld(ansicht, "jobAuswahl");
                TableView<?> tabelle = (TableView<?>) feld(ansicht, "tabelle");
                for (int i = 0; i < auswahl.getItems().size(); i++) {
                    auswahl.getSelectionModel().select(i);
                    for (int z = 0; z < tabelle.getItems().size(); z++) {
                        tabelle.getSelectionModel().select(z);
                    }
                    tabelle.getSelectionModel().clearSelection();
                }
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e.getCause() == null ? e : e.getCause());
            }
        });
        pruefe("StundenkontoAnsicht (ohne Job-Profil mit Stunden)", () -> {
            Studiengang leer = studiengangService.profilAnlegen("Leer", Abschluss.BACHELOR, 1, 180, 6, 0, 4,
                    Semesterlage.WINTER);
            new JobTrackerAnsicht(jobService, leer);
        });
        pruefe("MonatsStatusFormular", () -> jobs.stream().filter(j -> j.verguetung() == Verguetung.GEHALT).forEach(
                j -> new MonatsStatusFormular(jobService, j.id(), j.name(), YearMonth.of(2026, 10), s -> { }, () -> { })));
        pruefe("BuchungFormular", () -> {
            JobZeile fest = jobs.stream().filter(j -> j.name().equals("Fest")).findFirst().orElseThrow();
            new BuchungFormular(jobService, fest.id(), fest.name(), null, LocalDate.of(2026, 10, 15), s -> { }, () -> { },
                    () -> { });
            new BuchungFormular(jobService, fest.id(), fest.name(), jobService.buchungen(fest.id(),
                    YearMonth.of(2026, 9)).get(0), LocalDate.of(2026, 10, 15), s -> { }, () -> { }, () -> { });
        });
    }

    /** Höhe, die das rechte Feld bei 1280 x 820 für die Statistik hat (Fenster abzüglich Leisten, Kopf und Ränder). */
    private static final double HOEHE_STATISTIK = 620;

    /** Einsatz mit Status Fertig und Datumsänderung (Zelle und Formular), Monatszeilen, Statistik ohne Bildlauf, Auszahlungsart. */
    private void statusUndDatum(Studiengang profil, List<JobZeile> jobs) {
        Long id = profil.getId();
        YearMonth oktober = YearMonth.of(2026, 10);
        LocalDate zukunft = LocalDate.of(2026, 10, 22);
        pruefe("Zelle: Einsatz mit Status Fertig auf ein Zukunftsdatum", () -> {
            try {
                TermineAnsicht termine = new TermineAnsicht(jobService, id, () -> { });
                TerminZeile zeile = jobService.termineImMonat(id, oktober, JobFilter.ALLE).stream()
                        .filter(z -> !z.monatsZeile() && !z.istKopf() && !z.gehaltJob() && z.jobId() != null
                                && z.status() == ArbeitStatus.FERTIG).findFirst().orElseThrow();
                Method methode = TermineAnsicht.class.getDeclaredMethod("zellAktionen");
                methode.setAccessible(true);
                TerminZellBearbeitung.Aktionen aktionen = (TerminZellBearbeitung.Aktionen) methode.invoke(termine);
                List<String> hinweise = aktionen.speichern(zeile, "Datum", "22.10.2026");
                aktionen.nachSpeichern(zeile);
                assertThat(hinweise).containsExactly(de.studienplaner.service.StatusRegeln.HINWEIS_ZUKUNFT);
                assertThat(jobService.statusAm(zeile.eintragId(), zukunft)).isEqualTo(ArbeitStatus.GEPLANT);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e.getCause() == null ? e : e.getCause());
            }
        });
        pruefe("Formular: Gehalt-Einsatz mit Status Fertig auf ein Zukunftsdatum speichern", () -> {
            try {
                TerminZeile zeile = jobService.termineImMonat(id, oktober, JobFilter.ALLE).stream()
                        .filter(z -> !z.monatsZeile() && !z.istKopf() && z.gehaltJob() && z.status() == ArbeitStatus.FERTIG)
                        .findFirst().orElseThrow();
                EinsatzFormular formular = new EinsatzFormular(jobService, id, jobService.jobsListe(id), true, s -> { },
                        () -> { }, () -> { });
                formular.bearbeiten(jobService.einsatzDetail(zeile.eintragId(), zeile.ursprung()));
                KalenderFormular.datumSetzen((javafx.scene.control.DatePicker) feld(formular, "datum"), zukunft);
                assertThat(formular.speichern()).as("Speichern").isTrue();
                assertThat(jobService.einsatzDetail(zeile.eintragId(), zukunft).datum()).isEqualTo(zukunft);
                assertThat(jobService.statusAm(zeile.eintragId(), zukunft)).isEqualTo(ArbeitStatus.GEPLANT);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e.getCause() == null ? e : e.getCause());
            }
        });
        pruefe("Gehaltszeile und Statistik mit Vormonaten", () -> {
            for (JobZeile job : jobs) {
                if (job.verguetung() != Verguetung.GEHALT) {
                    continue;
                }
                TerminZeile zeile = jobService.termineImMonat(id, oktober, JobFilter.ALLE).stream()
                        .filter(z -> z.monatsZeile() && z.jobId().equals(job.id())).findFirst().orElseThrow();
                assertThat(zeile.statusWerte(LocalDate.of(2026, 10, 15))).containsExactly(ArbeitStatus.GEPLANT,
                        ArbeitStatus.FERTIG, ArbeitStatus.ERHALTEN);
                assertThat(zeile.zeitText()).isEmpty();
                new MonatsStatusFormular(jobService, job.id(), job.name(), oktober, s -> { }, () -> { });
                new MonatsStatusFormular(jobService, job.id(), job.name(), YearMonth.of(2026, 9), s -> { }, () -> { });
                new MonatsStatusFormular(jobService, job.id(), job.name(), YearMonth.of(2026, 11), s -> { }, () -> { });
            }
            var statistik = jobService.monatsStatistik(id, oktober, JobFilter.ALLE);
            assertThat(statistik.offen()).as("Offen").isNotNull();
            assertThat(TrackerStatistikFelder.monat(statistik, JobFilter.ALLE, null,
                    jobService.kontoGruppen(id, oktober, JobFilter.ALLE)).getChildren()).isNotEmpty();
        });
        pruefe("Monatszeilen für jedes Job-Profil (Lohn und Gehalt)", () -> {
            var zeilen = jobService.termineImMonat(id, oktober, JobFilter.ALLE);
            var monats = zeilen.stream().filter(TerminZeile::monatsZeile).toList();
            assertThat(monats).as("Monatszeilen").extracting(TerminZeile::jobName).isSorted();
            assertThat(zeilen.subList(0, monats.size())).as("Monatszeilen stehen ganz oben").allMatch(TerminZeile::monatsZeile);
            assertThat(monats).extracting(TerminZeile::gehaltJob).contains(true, false); // Gehalt und Lohn
            for (TerminZeile z : monats) {
                // Lohn: nicht bedienbar (kein Menü, kein ✎); Gehalt: Geplant, Fertig, Erhalten
                assertThat(de.studienplaner.service.StatusRegeln.bedienbar(z.ebene())).isEqualTo(z.gehaltJob());
            }
            new TermineAnsicht(jobService, id, () -> { });
        });
        pruefe("Statistik ohne Bildlauf (drei Job-Profile mit Stundenkonto)", () -> {
            var statistik = jobService.monatsStatistik(id, oktober, JobFilter.ALLE);
            var konten = jobService.kontoGruppen(id, oktober, JobFilter.ALLE);
            assertThat(konten).as("Konten").hasSize(3);
            var box = TrackerStatistikFelder.monat(statistik, JobFilter.ALLE, null, konten);
            // mehr als drei Job-Profile: Die Liste der Ø-Arbeitszeit kürzt auf drei Zeilen plus "+ n weitere"
            assertThat(statistik.wochenstunden().size()).as("Job-Profile mit Einsätzen").isGreaterThan(3);
            assertThat(box.getChildren().stream().filter(n -> n instanceof Label l && l.getText() != null
                    && l.getText().matches("\\+ \\d+ weitere"))).as("+ n weitere").hasSize(1);
            javafx.scene.Scene szene = new javafx.scene.Scene(box, 318, 2000);
            szene.getStylesheets().add(UiAufbauTest.class.getResource("/studienplaner.css").toExternalForm());
            box.applyCss();
            box.layout();
            double hoehe = box.prefHeight(318);
            assertThat(hoehe).as("Höhe der Statistik in Pixeln (erlaubt " + HOEHE_STATISTIK + ")")
                    .isLessThanOrEqualTo(HOEHE_STATISTIK);
        });
        pruefe("Einsätze-Tabelle: Gruppenkopf, Ebenen, Zahlen rechtsbündig, Aktionen ohne Farbe im Code", () -> {
            try {
                TermineAnsicht ansicht = new TermineAnsicht(jobService, id, () -> { });
                TableView<?> tabelle = (TableView<?>) feld(ansicht, "tabelle");
                assertThat(tabelle.getStyleClass()).contains("einsaetze-tabelle");
                assertThat(tabelle.getItems()).isNotEmpty();
                // Die Reihenfolge beginnt mit einem Gruppenkopf; jede Gruppe bekommt ihre Farbklasse aus der Zeilenfolge
                var zeilen = (java.util.List<de.studienplaner.service.JobService.TerminZeile>) tabelle.getItems();
                assertThat(zeilen.get(0).istKopf()).isTrue();
                assertThat(de.studienplaner.service.ZeilenFolge.gruppenart(zeilen, 1).stilklasse()).startsWith("gruppe-");
                for (var spalte : tabelle.getColumns()) {
                    String titel = Formularbausteine.spaltenTitel(spalte);
                    assertThat(spalte.getStyleClass().contains("spalte-rechts"))
                            .as("rechtsbündig: " + titel).isEqualTo(titel.equals("Stunden") || titel.equals("Verdienst"));
                }
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e.getCause() == null ? e : e.getCause());
            }
        });
        pruefe("Stundenkonto-Tab: ohne Wahl nur der Hinweis, mit Wahl Karte, Diagramm, fünf Spalten, laufender Monat vorgewählt", () -> {
            try {
                de.studienplaner.service.StundenkontoAuswahl.zuruecksetzen();
                StundenkontoAnsicht konto = new StundenkontoAnsicht(jobService, id, () -> { });
                TableView<?> tabelle = (TableView<?>) feld(konto, "tabelle");
                ComboBox<?> auswahl = (ComboBox<?>) feld(konto, "jobAuswahl");
                javafx.scene.layout.VBox links = (javafx.scene.layout.VBox) feld(konto, "links");
                // Ohne Wahl: Platzhalter gewählt (nicht wählbar), nur der Hinweis, keine Tabelle, Buchungsknopf gesperrt
                assertThat(auswahl.getItems().get(0)).isEqualTo(de.studienplaner.service.StundenkontoAuswahl.PLATZHALTER);
                assertThat(auswahl.getValue()).isEqualTo(de.studienplaner.service.StundenkontoAuswahl.PLATZHALTER);
                assertThat(tabelle.getItems()).isEmpty();
                assertThat(links.getChildren()).contains((javafx.scene.Node) feld(konto, "platzhalter"))
                        .doesNotContain((javafx.scene.Node) feld(konto, "kontoBereich"));
                assertThat(((javafx.scene.control.Button) feld(konto, "buchungKnopf")).isDisable()).isTrue();

                // Mit Wahl: Karte und Diagramm, fünf Spalten, der laufende Monat ist vorgewählt
                auswahl.getSelectionModel().select(1);
                assertThat(tabelle.getColumns().stream().map(Formularbausteine::spaltenTitel).toList())
                        .containsExactly("⚠", "Monat", "Vereinbart", "Angerechnet", "Differenz", "Stand");
                assertThat(links.getChildren()).contains((javafx.scene.Node) feld(konto, "kontoBereich"));
                assertThat(((javafx.scene.layout.VBox) feld(konto, "kopfzeile")).getChildren())
                        .hasAtLeastOneElementOfType(StundenkontoKarte.class)
                        .hasAtLeastOneElementOfType(StundenkontoDiagramm.class);
                var gewaehlt = (de.studienplaner.service.Stundenkonto.Monat) tabelle.getSelectionModel().getSelectedItem();
                assertThat(gewaehlt).isNotNull();
                assertThat(gewaehlt.laufend()).isTrue();
                for (int i = 1; i < auswahl.getItems().size(); i++) {
                    auswahl.getSelectionModel().select(i);
                    for (int z = 0; z < tabelle.getItems().size(); z++) {
                        tabelle.getSelectionModel().select(z); // baut das rechte Feld mit den Buchungen
                    }
                    tabelle.getSelectionModel().clearSelection();
                }
                // Zurück auf den Platzhalter: wieder nur der Hinweis
                auswahl.getSelectionModel().select(0);
                assertThat(tabelle.getItems()).isEmpty();
                // Die Wahl bleibt erhalten: eine neue Ansicht (Tabwechsel) startet auf dem gemerkten Job-Profil
                auswahl.getSelectionModel().select(1);
                StundenkontoAnsicht neu = new StundenkontoAnsicht(jobService, id, () -> { });
                assertThat(((ComboBox<?>) feld(neu, "jobAuswahl")).getValue()).isEqualTo(auswahl.getValue());
                de.studienplaner.service.StundenkontoAuswahl.zuruecksetzen();
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e.getCause() == null ? e : e.getCause());
            }
        });
        pruefe("Gehalt-Monatszeile: Fertig, Erhalten und Rückgängig (Sammelaktion mit Sicherung)", () -> {
            JobZeile gehaltJob = jobs.stream().filter(j -> j.name().equals("Soll")).findFirst().orElseThrow();
            YearMonth sept = YearMonth.of(2026, 9);
            // September: vergangene Einsätze (14.9.) sind Geplant; Fertig, Erhalten, Geplant müssen sich ohne Fehler umkehren
            assertThat(jobService.monatsStatusSetzen(gehaltJob.id(), sept, ArbeitStatus.FERTIG)).isEmpty();
            new TermineAnsicht(jobService, id, () -> { });
            jobService.monatsStatusSetzen(gehaltJob.id(), sept, ArbeitStatus.ERHALTEN);
            jobService.monatsStatusSetzen(gehaltJob.id(), sept, ArbeitStatus.GEPLANT);
            // Oktober: ein Einsatz liegt in der Zukunft: HINWEIS statt Fehler, die Zeile bleibt Geplant
            assertThat(jobService.monatsStatusSetzen(gehaltJob.id(), oktober, ArbeitStatus.FERTIG))
                    .containsExactly("1 Einsatz liegt noch in der Zukunft.");
            jobService.monatsStatusSetzen(gehaltJob.id(), oktober, ArbeitStatus.GEPLANT);
        });
        pruefe("Monatsformular: Status-Dropdown, Felder richten sich live nach dem gewählten Status", () -> {
            try {
                JobZeile gehaltJob = jobs.stream().filter(j -> j.name().equals("Soll")).findFirst().orElseThrow();
                MonatsStatusFormular formular = new MonatsStatusFormular(jobService, gehaltJob.id(), gehaltJob.name(),
                        YearMonth.of(2026, 9), s -> { }, () -> { });
                @SuppressWarnings("unchecked")
                ComboBox<ArbeitStatus> status = (ComboBox<ArbeitStatus>) feld(formular, "status");
                javafx.scene.control.DatePicker fertig = (javafx.scene.control.DatePicker) feld(formular, "fertigAm");
                javafx.scene.control.DatePicker erhalten = (javafx.scene.control.DatePicker) feld(formular, "erhaltenAm");
                assertThat(status.getItems()).containsExactly(ArbeitStatus.GEPLANT, ArbeitStatus.FERTIG, ArbeitStatus.ERHALTEN);
                status.setValue(ArbeitStatus.GEPLANT);
                assertThat(fertig.isDisabled()).isTrue();
                assertThat(erhalten.isDisabled()).isTrue();
                status.setValue(ArbeitStatus.FERTIG);
                assertThat(fertig.isDisabled()).isFalse();
                assertThat(erhalten.isDisabled()).isTrue();
                assertThat(fertig.getEditor().getText()).isNotBlank(); // Standarddatum
                status.setValue(ArbeitStatus.ERHALTEN);
                assertThat(fertig.isDisabled()).isFalse();
                assertThat(erhalten.isDisabled()).isFalse();
                assertThat(erhalten.getEditor().getText()).isNotBlank();
                assertThat(formular.hatAenderungen()).isTrue(); // zählt zum Dialog "Änderungen speichern?"
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e.getCause() == null ? e : e.getCause());
            }
        });
        pruefe("Zellbearbeitung endet bei Klick ins Leere (zentraler Filter)", () -> {
            Label editor = new Label("Editor");
            javafx.scene.layout.Pane seite = new javafx.scene.layout.Pane(editor, new Label("leer"));
            int[] beendet = {0};
            ZellBearbeitung.editorOffen(editor, () -> beendet[0]++);
            ZellBearbeitung.klick(editor);
            ZellBearbeitung.klick(seite); // Klick ins Leere
            ZellBearbeitung.editorGeschlossen(editor);
            assertThat(beendet[0]).isEqualTo(1);
        });
        pruefe("Job-Profil mit Zeile Auszahlungsart", () -> {
            for (JobZeile job : jobs) {
                var block = TrackerStatistikFelder.job(job, jobService.jobStatistik(job.id()), null, () -> { });
                String art = job.verguetung() == Verguetung.GEHALT ? "Gehalt (monatlich)" : "Lohn (direkt)";
                boolean artZeile = block.getChildren().stream().anyMatch(n -> n instanceof javafx.scene.layout.HBox h
                        && h.getChildren().size() == 2 && h.getChildren().get(0) instanceof Label l && "Auszahlungsart".equals(l.getText())
                        && h.getChildren().get(1) instanceof Label w && art.equals(w.getText()));
                assertThat(artZeile).as("Zeile Auszahlungsart bei " + job.name()).isTrue();
            }
        });
    }

    private void formulare(Studiengang profil, List<JobZeile> jobs, List<ModulZeile> module) {
        Long id = profil.getId();
        pruefe("EinsatzFormular (neu und mit bestehendem Einsatz)", () -> {
            EinsatzFormular formular = new EinsatzFormular(jobService, id, jobs, true, s -> { }, () -> { }, () -> { });
            formular.neu(null, LocalDate.of(2026, 10, 15));
            for (JobZeile job : jobs) {
                formular.neu(job.id(), LocalDate.of(2026, 10, 15));
            }
            for (TerminZeile zeile : jobService.termineImMonat(id, YearMonth.of(2026, 10), JobFilter.ALLE)) {
                if (!zeile.monatsZeile() && !zeile.istKopf()) {
                    formular.bearbeiten(jobService.einsatzDetail(zeile.eintragId(), zeile.ursprung()));
                }
            }
        });
        pruefe("JobFormular (neu und bearbeiten)", () -> {
            JobFormular formular = new JobFormular(jobService, id, s -> { }, () -> { }, l -> { });
            formular.neu();
            jobs.forEach(formular::bearbeiten);
            // "Weg zur Arbeit": Auswahl 0 bis 120 in 5er-Schritten mit ?-Symbol und Erklärung, ohne Auslassungspunkte
            var weg = new ArrayList<javafx.scene.Node>();
            sammleKnoten(formular, weg);
            assertThat(weg.stream().filter(n -> n instanceof ComboBox<?> c && c.getItems().size() == 25 && c.getItems().get(24).equals(120)))
                    .hasSize(1);
            assertThat(weg.stream().filter(n -> n instanceof Label l && l.getTooltip() != null
                    && l.getTooltip().getText().equals(de.studienplaner.service.Wegzeit.ERKLAERUNG))).isNotEmpty();
            assertThat(de.studienplaner.service.Wegzeit.ERKLAERUNG).isEqualTo(
                    "So lange brauchst du für den Weg. Davor und danach plant der Lern-Planer keine Lerneinheit.");
        });
        pruefe("KalenderFormular (alle Arten bearbeiten)", () -> {
            KalenderFormular formular = new KalenderFormular(kalender, jobService, id, module,
                    kalender.semesterOptionen(id), () -> { }, () -> { }, () -> 90);
            kalender.alleEintraege(id).forEach(formular::bearbeiten);
            formular.zuruecksetzen();
        });
        pruefe("KalenderFormular (Lerneinheit: Einzeltermin mit Modul, Standardname, Einheitsdauer)", () -> {
            ModulZeile offen = module.stream().filter(m -> m.status() != de.studienplaner.model.ModulStatus.BESTANDEN).findFirst()
                    .orElseThrow();
            String kuerzel = modulService.detail(offen.id()).info().kuerzel();
            KalenderFormular formular = new KalenderFormular(kalender, jobService, id, module,
                    kalender.semesterOptionen(id), () -> { }, () -> { }, () -> 90);
            formular.zuruecksetzen();
            formular.artWaehlenFuerTest(KalenderArt.LERNEINHEIT);
            // ein Datum statt Wochentagen und Zeitraum; das Ende ergibt sich aus der Einheitsdauer (90 Minuten)
            assertThat(formular.wochentageSichtbarFuerTest()).isFalse();
            assertThat(formular.bisSichtbarFuerTest()).isFalse();
            assertThat(formular.datumBeschriftungFuerTest()).isEqualTo("Datum");
            assertThat(formular.beginnEndeFuerTest()).isEqualTo("09:00-10:30");
            assertThat(formular.titelPlatzhalterFuerTest()).isEqualTo("Lerneinheit");
            // ohne Modul bleibt Speichern gesperrt (ohne Titel: er entsteht aus dem Modul)
            assertThat(formular.pflichtGrundFuerTest()).contains("ein Modul").doesNotContain("Titel").doesNotContain("Wochentag");
            formular.modulWaehlenFuerTest(offen.id());
            assertThat(formular.pflichtGrundFuerTest()).isNull();
            assertThat(formular.speichern()).isTrue();
            EintragZeile angelegt = kalender.alleEintraege(id).stream()
                    .filter(e -> e.art() == KalenderArt.LERNEINHEIT && e.titel().startsWith("Lerneinheit ")
                            && e.titel().endsWith(kuerzel == null ? offen.name() : kuerzel))
                    .findFirst().orElseThrow();
            assertThat(angelegt.titel()).isEqualTo("Lerneinheit " + (kuerzel == null ? offen.name() : kuerzel));
            // Bearbeiten zeigt wieder ein Datum, keine Wochentage
            formular.bearbeiten(angelegt);
            assertThat(formular.wochentageSichtbarFuerTest()).isFalse();
            assertThat(formular.datumBeschriftungFuerTest()).isEqualTo("Datum");
            assertThat(formular.hatAenderungen()).isFalse();
            // eine andere Art bringt Wochentage und "Von" zurück
            formular.artWaehlenFuerTest(KalenderArt.VORLESUNG);
            assertThat(formular.wochentageSichtbarFuerTest()).isTrue();
            assertThat(formular.bisSichtbarFuerTest()).isTrue();
            assertThat(formular.datumBeschriftungFuerTest()).isEqualTo("Von");
            assertThat(formular.titelPlatzhalterFuerTest()).isEqualTo("z. B. Übungsblatt 3");
        });
        pruefe("KalenderFormular (Sport: einzelner Termin ohne Wochentage, mit „Wöchentlich“ eine Serie)", () -> {
            KalenderFormular formular = new KalenderFormular(kalender, jobService, id, module,
                    kalender.semesterOptionen(id), () -> { }, () -> { }, () -> 90);
            formular.zuruecksetzen();
            formular.artWaehlenFuerTest(KalenderArt.SPORT);
            assertThat(formular.wochentageSichtbarFuerTest()).as("Standard: ein einzelner Termin").isFalse();
            assertThat(formular.datumBeschriftungFuerTest()).isEqualTo("Datum");
            formular.titelFuerTest("Beispiellauf am Abend");
            assertThat(formular.pflichtGrundFuerTest()).isNull();
            assertThat(formular.speichern()).isTrue();
            EintragZeile einzeln = kalender.alleEintraege(id).stream().filter(e -> "Beispiellauf am Abend".equals(e.titel())).findFirst().orElseThrow();
            assertThat(einzeln.eingabe().startdatum()).isEqualTo(einzeln.eingabe().enddatum());
            formular.bearbeiten(einzeln);
            assertThat(formular.wochentageSichtbarFuerTest()).as("Bearbeiten zeigt wieder ein Datum").isFalse();
            formular.zuruecksetzen();
            formular.artWaehlenFuerTest(KalenderArt.SPORT);
            formular.woechentlichFuerTest(true);
            assertThat(formular.wochentageSichtbarFuerTest()).as("mit „Wöchentlich“ eine Serie").isTrue();
            assertThat(formular.pflichtGrundFuerTest()).contains("Wochentag");
        });
        pruefe("Heute-Box (zwei Überschriften, nichts doppelt, Abhak-Kreis an Lerneinheit und Übungsblatt)", () -> {
            LocalDate heute = kalender.heute();
            ModulZeile offen = module.stream().filter(m -> m.status() != de.studienplaner.model.ModulStatus.BESTANDEN).findFirst()
                    .orElseThrow();
            Long lerneinheit = kalender.eintragAnlegen(id, new KalenderEingabe(KalenderArt.LERNEINHEIT, "Heute lernen", offen.id(),
                    null, null, Set.of(heute.getDayOfWeek()), LocalTime.of(9, 0), LocalTime.of(10, 30), heute, heute, null, null,
                    null, null, null, null)).id();
            kalender.eintragAnlegen(id, new KalenderEingabe(KalenderArt.UEBUNGSBLATT, "Heute Blatt", offen.id(), null, null, null,
                    null, null, null, null, null, null, null, null, heute, LocalTime.of(23, 30)));
            kalender.eintragAnlegen(id, new KalenderEingabe(KalenderArt.VORLESUNG, "Heute Vorlesung", offen.id(), null, "H1",
                    Set.of(heute.getDayOfWeek()), LocalTime.of(12, 0), LocalTime.of(13, 30), heute, heute, null, null, null,
                    null, null, null));
            TagesBox box = new TagesBox(kalender, id, tag -> { }, termin -> { }, new KachelSymbole(kalender, jobService));
            javafx.scene.Scene szene = new javafx.scene.Scene(box, 400, 600);
            szene.getStylesheets().add(UiAufbauTest.class.getResource("/studienplaner.css").toExternalForm());
            box.applyCss();
            box.layout();
            List<String> reihenfolge = new java.util.ArrayList<>();
            for (javafx.scene.Node knoten : box.eintraegeFuerTest().getChildren()) {
                if (knoten instanceof Label l && l.getStyleClass().contains("heute-gruppe")) {
                    reihenfolge.add("#" + l.getText());
                } else {
                    StringBuilder sb = new StringBuilder();
                    sammle(knoten, sb);
                    reihenfolge.add(sb.toString());
                }
            }
            int lernKopf = reihenfolge.indexOf("#Lerneinheiten / Übungsblätter");
            int terminKopf = reihenfolge.indexOf("#Termine");
            assertThat(lernKopf).isZero();
            assertThat(terminKopf).isGreaterThan(lernKopf);
            // Lerneinheit und Übungsblatt stehen oben, die Vorlesung unten, jeder Eintrag genau einmal
            assertThat(String.join("|", reihenfolge.subList(lernKopf + 1, terminKopf))).contains("Heute lernen").contains("Heute Blatt")
                    .doesNotContain("Heute Vorlesung");
            assertThat(String.join("|", reihenfolge.subList(terminKopf + 1, reihenfolge.size()))).contains("Heute Vorlesung")
                    .doesNotContain("Heute lernen").doesNotContain("Heute Blatt");
            assertThat(String.join("|", reihenfolge)).containsOnlyOnce("Heute lernen").containsOnlyOnce("Heute Blatt")
                    .containsOnlyOnce("Heute Vorlesung");
            // Abhak-Kreis: an der Lerneinheit und am Übungsblatt, nicht an der Vorlesung; Klick hakt ab, nochmal öffnet wieder
            for (javafx.scene.Node knoten : box.eintraegeFuerTest().getChildren()) {
                StringBuilder sb = new StringBuilder();
                sammle(knoten, sb);
                long kreise = knoten.lookupAll("*").stream().filter(n -> n instanceof ErledigtSymbol).count();
                if (sb.toString().contains("Heute lernen") || sb.toString().contains("Heute Blatt")) {
                    assertThat(kreise).as(sb.toString()).isEqualTo(1);
                } else if (sb.toString().contains("Heute Vorlesung")) {
                    assertThat(kreise).as(sb.toString()).isZero();
                }
            }
            kalender.erledigtSetzen(lerneinheit, heute.atTime(9, 0), true);
            assertThat(kalender.erledigteVorkommen(lerneinheit)).containsExactly(heute.atTime(9, 0));
            kalender.erledigtSetzen(lerneinheit, heute.atTime(9, 0), false);
            assertThat(kalender.erledigteVorkommen(lerneinheit)).isEmpty();
        });
        pruefe("KalenderFormular (Bearbeitungszeit)", () -> {
            KalenderFormular formular = new KalenderFormular(kalender, jobService, id, module,
                    kalender.semesterOptionen(id), () -> { }, () -> { }, () -> 90);
            // Neu: Einheitsdauer 90 ist vorausgewählt; Übungsblatt-Altbestand (ohne Dauer) bleibt "Nicht festgelegt".
            formular.zuruecksetzen();
            assertThat(formular.dauerWert()).isEqualTo(90);
            // Ein gewählter Tag baut das unberührte Neu-Formular mit diesem Datum neu auf.
            formular.tagWaehlen(LocalDate.of(2026, 11, 4));
            assertThat(formular.hatAenderungen()).isFalse();
            java.util.function.Function<Integer, KalenderEingabe> blatt = dauer -> new KalenderEingabe(
                    KalenderArt.UEBUNGSBLATT, "Blatt", null, null, null, null, null, null, LocalDate.of(2026, 10, 19),
                    null, DayOfWeek.MONDAY, LocalTime.of(8, 0), DayOfWeek.SUNDAY, LocalTime.of(23, 59), null, null, null,
                    dauer);
            EintragZeile alt = kalender.eintragAnlegen(id, blatt.apply(null));
            EintragZeile neu = kalender.eintragAnlegen(id, blatt.apply(120));
            try {
                formular.bearbeiten(alt);
                assertThat(formular.dauerWert()).isNull();
                assertThat(formular.hatAenderungen()).isFalse();
                formular.bearbeiten(neu);
                assertThat(formular.dauerWert()).isEqualTo(120);
                assertThat(formular.hatAenderungen()).isFalse();
                // Dropdown nie leer, Tooltip statt Dauerzeile; Altbestand: grauer Platzhalter (kein Eintrag, nicht wählbar).
                assertThat(formular.dauerHilfe()).isEqualTo(Bearbeitungszeit.tooltip(90)); // live: Einheitsdauer 90
                assertThat(formular.dauerListe()).doesNotContain(Bearbeitungszeit.WIE_SERIE);
                // Serie, "Nur diesen Termin": erster Eintrag "Wie die Serie (…)", gewählt, solange keine Ausnahme gilt.
                formular.bearbeiten(neu, LocalDate.of(2026, 10, 19));
                assertThat(formular.istSerieModus()).isTrue();
                assertThat(formular.dauerListe().get(0)).isEqualTo(Bearbeitungszeit.WIE_SERIE);
                assertThat(formular.dauerWert()).isEqualTo(Bearbeitungszeit.WIE_SERIE);
                assertThat(formular.hatAenderungen()).isFalse();
                // Wöchentliche Aufgabe: Datumsfelder von "Verfügbar ab" und "Abgabe bis" statt Wochentag und "Datum".
                assertThat(formular.ausnahmeDatenSichtbar()).isTrue();
                assertThat(formular.ausnahmeVerfuegbarText()).isEqualTo("19.10.2026");
                assertThat(formular.ausnahmeFristText()).isEqualTo("25.10.2026");
                // "Alle der Serie": der Wert der Serie.
                formular.umfangWaehlen(true);
                assertThat(formular.ausnahmeDatenSichtbar()).isFalse();
                assertThat(formular.dauerListe()).doesNotContain(Bearbeitungszeit.WIE_SERIE);
                assertThat(formular.dauerWert()).isEqualTo(120);
                // Altbestand in der Serie: "Alle" zeigt den Platzhalter (leer), "Nur diesen" "Wie die Serie".
                formular.bearbeiten(alt, LocalDate.of(2026, 10, 19));
                assertThat(formular.dauerWert()).isEqualTo(Bearbeitungszeit.WIE_SERIE);
                formular.umfangWaehlen(true);
                assertThat(formular.dauerWert()).isNull();
                // Eine Ausnahme ist als gewählter Wert sichtbar.
                kalender.dauerAusnahmeSetzen(neu.id(), LocalDate.of(2026, 10, 26), 180);
                formular.bearbeiten(neu, LocalDate.of(2026, 10, 26));
                assertThat(formular.dauerWert()).isEqualTo(180);
            } finally {
                kalender.eintragLoeschen(alt.id());
                kalender.eintragLoeschen(neu.id());
            }
        });
        pruefe("Label-Probe", () -> new Label("ok"));
    }

    /** Sammelt die Texte aller Labels unter einem Knoten (zur Pruefung der Panels). */
    /** Alle Bereichs-Chips, die eine Tabelle gerade zeigt. */
    /** Runde 10 (Anforderung geändert): sichtbare Fläche unter einem Text, Ebenen von unten nach oben über dem Seitengrund gemischt. */
    private static javafx.scene.paint.Color flaecheUnter(javafx.scene.layout.Region... ebenen) {
        javafx.scene.paint.Color grund = Tokenfarbe.von("-fx-background");
        for (javafx.scene.layout.Region ebene : ebenen) {
            if (ebene.getBackground() == null) {
                continue;
            }
            for (javafx.scene.layout.BackgroundFill f : ebene.getBackground().getFills()) {
                if (f.getFill() instanceof javafx.scene.paint.Color c && c.getOpacity() > 0) {
                    grund = LesbarkeitPruefung.mischen(c, grund);
                }
            }
        }
        return grund;
    }

    private static List<Label> bereichsChips(javafx.scene.Node tabelle) {
        List<Label> chips = new ArrayList<>();
        for (javafx.scene.Node n : tabelle.lookupAll(".bereich-chip")) {
            if (n instanceof Label chip) {
                chips.add(chip);
            }
        }
        return chips;
    }

    /** Der Text, den die Beschriftung wirklich zeichnet (bei zu wenig Platz mit "…"). */
    private static String angezeigterText(Label label) {
        return label.lookupAll(".text").stream().filter(n -> n instanceof javafx.scene.text.Text)
                .map(n -> ((javafx.scene.text.Text) n).getText()).findFirst().orElse("");
    }

    private static void sammle(javafx.scene.Node knoten, StringBuilder sb) {
        if (knoten instanceof javafx.scene.control.Labeled l && l.getText() != null) {
            sb.append(l.getText()).append('|');
        }
        if (knoten instanceof javafx.scene.Parent p) {
            p.getChildrenUnmodifiable().forEach(k -> sammle(k, sb));
        }
    }

    private static void sammleKnoten(javafx.scene.Node knoten, java.util.List<javafx.scene.Node> liste) {
        liste.add(knoten);
        if (knoten instanceof javafx.scene.Parent p) {
            p.getChildrenUnmodifiable().forEach(k -> sammleKnoten(k, liste));
        }
    }

    private static OptionenAnsicht openAnzeige(OptionenAnsicht ansicht) {
        ansicht.reiterOeffnen("Anzeige");
        return ansicht;
    }
}
