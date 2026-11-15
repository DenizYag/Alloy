package de.studienplaner.ui;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Studiengang;
import de.studienplaner.service.DatenPfad;
import de.studienplaner.service.EinstellungService;
import de.studienplaner.service.EntwurfService;
import de.studienplaner.service.FehlversuchService;
import de.studienplaner.service.IcsDateiListe;
import de.studienplaner.service.IcsImportService;
import de.studienplaner.service.IcsParser;
import de.studienplaner.service.IcsText;
import de.studienplaner.service.IcsVorschau;
import de.studienplaner.service.JobService;
import de.studienplaner.service.KalenderService;
import de.studienplaner.service.KlausurService;
import de.studienplaner.service.KlausurTerminImportService;
import de.studienplaner.service.LernplanService;
import de.studienplaner.service.MaterialplanService;
import de.studienplaner.service.ModulErkennung;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.ModulbereichService;
import de.studienplaner.service.NachholenService;
import de.studienplaner.service.OptionenText;
import de.studienplaner.service.PlanerService;
import de.studienplaner.service.StatistikService;
import de.studienplaner.service.StudiengangService;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Labeled;
import javafx.scene.control.ScrollBar;
import javafx.scene.paint.Color;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Block C2 in der Oberfläche (erfundene Dateien in der Struktur der echten, feste Uhr Sa 14.11.2026): Quick-Add ohne Vorbelegung und Verteilen (P2 i), Entwurf mit drei
 * Dateien (P2 l), "Zuordnung ändern" im Kalender für alle Termine dieses Typs, Bilder bei 1280 x 820 (P3) und Leistung mit 2000 Terminen in drei Dateien (P4).
 */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({IcsImportService.class, KlausurTerminImportService.class, MaterialplanService.class, NachholenService.class, KalenderService.class, JobService.class,
        ModulService.class, FehlversuchService.class, StudiengangService.class, KlausurService.class, PlanerService.class, StatistikService.class,
        ModulbereichService.class, EinstellungService.class, LernplanService.class, EntwurfService.class, IcsC2UiTest.FesteUhr.class})
@Tag("ui")
class IcsC2UiTest {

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
            return Clock.fixed(Instant.parse("2026-11-14T12:00:00Z"), ZoneId.of("UTC"));
        }
    }

    @Autowired
    private StudiengangService studiengangService;
    @Autowired
    private KalenderService kalender;
    @Autowired
    private JobService jobService;
    @Autowired
    private ModulService modulService;
    @Autowired
    private KlausurService klausurService;
    @Autowired
    private EinstellungService einstellungService;
    @Autowired
    private IcsImportService dienst;

    @TempDir
    Path ordner;

    @AfterEach
    void aufraeumen() {
        studiengangService.alleProfile().forEach(p -> studiengangService.profilLoeschen(p.getId()));
    }

    private static <T> T fx(Callable<T> aufgabe) throws Exception {
        CompletableFuture<T> ergebnis = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                ergebnis.complete(aufgabe.call());
            } catch (Throwable t) {
                ergebnis.completeExceptionally(t);
            }
        });
        return ergebnis.get(120, TimeUnit.SECONDS);
    }

    private static void warte(Callable<Boolean> bedingung, String was) throws Exception {
        long ende = System.currentTimeMillis() + 30_000;
        while (System.currentTimeMillis() < ende) {
            if (fx(bedingung)) {
                return;
            }
            Thread.sleep(40);
        }
        throw new AssertionError("nicht erreicht: " + was);
    }

    private static void gelesen(IcsImportAnsicht a) throws Exception {
        warte(() -> !a.dateienFuerTest().dateien().isEmpty() && !a.dateienFuerTest().liestNoch(), "alle Dateien gelesen");
    }

    private static void vorschau(IcsImportAnsicht a) throws Exception {
        fx(() -> {
            a.weiter();
            return null;
        });
        warte(a::vorschauBereit, "Vorschau steht");
    }

    private Path datei(String name, String text) throws IOException {
        return Files.writeString(ordner.resolve(name), text, StandardCharsets.UTF_8);
    }

    private Long profil(String name) {
        return studiengangService.profilAnlegen(name, Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER).getId();
    }

    private static String januar() {
        return de.studienplaner.service.IcsBeispieleFuerUi.stine(2027, 1, "Vorlesung Beispieltheorie", 4, 11, 18);
    }

    // ---------- P2 (i): Neues Modul anlegen ohne Vorbelegung ----------

    @Test
    void neuesModulAnlegenImKalenderImportHatLeereFelderUndGiltFuerAlleGleichenZeilen() throws Exception {
        Long profil = profil("C2 Quick");
        Path moodle = datei("icalexport.ics", de.studienplaner.service.IcsBeispieleFuerUi.moodleNovember());
        IcsImportAnsicht[] a = new IcsImportAnsicht[1];
        fx(() -> {
            a[0] = new IcsImportAnsicht(dienst, profil, () -> { });
            a[0].dateiGewaehlt(moodle);
            return null;
        });
        gelesen(a[0]);
        vorschau(a[0]);
        String[] vorbelegt = {"nicht aufgerufen", "nicht aufgerufen"};
        var vorher = ModulSchnellAnlegen.fenster;
        try {
            ModulSchnellAnlegen.fenster = (name, kuerzel, anleger) -> {
                vorbelegt[0] = name;
                vorbelegt[1] = kuerzel;
                return anleger.anlegen("Erfundenes Rechnungswesen", "ERW", 6);
            };
            fx(() -> {
                var blatt = a[0].plan().zeilen().stream().filter(z -> z.titel.startsWith("Übungsblatt")).toList();
                assertThat(blatt).hasSize(2);
                a[0].neuesModulFuer(blatt.get(0));
                assertThat(vorbelegt[0]).as("Name leer, nie der Titel").isNull();
                assertThat(vorbelegt[1]).as("Kürzel leer").isNull();
                assertThat(blatt.get(0).modulId).isNotNull();
                assertThat(blatt.get(1).modulId).as("über die Regel auch die gleiche Zeile").isEqualTo(blatt.get(0).modulId);
                assertThat(blatt.get(1).herkunft).isEqualTo(ModulErkennung.Herkunft.GELERNT);
                return null;
            });
        } finally {
            ModulSchnellAnlegen.fenster = vorher;
        }
    }

    // ---------- P2 (l): Entwurf mit drei Dateien ----------

    @Test
    void derEntwurfMitDreiDateienKommtZurueckUndEineFehlendeDateiZeigtNurAnIhrerZeileDenHinweis() throws Exception {
        Long profil = profil("C2 Entwurf");
        Long modul = dienst.modulAnlegen(profil, "Erfundenes Fach", "EFA", 6);
        Path nov = datei("nov.ics", de.studienplaner.service.IcsBeispieleFuerUi.stineNovember());
        Path jan = datei("jan.ics", januar());
        Path moodle = datei("icalexport.ics", de.studienplaner.service.IcsBeispieleFuerUi.moodleNovember());
        IcsImportAnsicht[] a = new IcsImportAnsicht[1];
        fx(() -> {
            a[0] = new IcsImportAnsicht(dienst, profil, () -> { });
            a[0].dateienGewaehlt(List.of(nov, jan, moodle));
            return null;
        });
        gelesen(a[0]);
        vorschau(a[0]);
        String text = fx(() -> {
            var zeilen = a[0].plan().zeilen();
            var blatt = zeilen.stream().filter(z -> z.titel.startsWith("Übungsblatt")).findFirst().orElseThrow();
            a[0].modulWaehlen(blatt, modul, false);
            var aus = zeilen.stream().filter(z -> z.titel.equals("Erfundene Systeme")).findFirst().orElseThrow();
            aus.gewaehlt = false;
            String t = a[0].entwurfAlsText();
            assertThat(t).contains("nov.ics", "jan.ics", "icalexport.ics").doesNotContain("Übungsblatt").doesNotContain("Erfundene Systeme")
                    .doesNotContain("ABC2627").doesNotContain("4877");
            return t;
        });
        IcsImportAnsicht[] zwei = new IcsImportAnsicht[1];
        fx(() -> {
            zwei[0] = new IcsImportAnsicht(dienst, profil, () -> { });
            zwei[0].entwurfLaden(text, 1);
            return null;
        });
        warte(() -> zwei[0].vorschauBereit(), "Vorschau aus dem Entwurf");
        fx(() -> {
            var zeilen = zwei[0].plan().zeilen();
            assertThat(zwei[0].dateienFuerTest().dateien()).hasSize(3);
            assertThat(zeilen.stream().filter(z -> z.titel.startsWith("Übungsblatt"))).allSatisfy(z -> assertThat(z.modulId).isEqualTo(modul));
            assertThat(zeilen.stream().filter(z -> z.titel.equals("Erfundene Systeme"))).allSatisfy(z -> assertThat(z.gewaehlt).isFalse());
            return null;
        });
        Files.delete(jan);
        IcsImportAnsicht[] drei = new IcsImportAnsicht[1];
        fx(() -> {
            drei[0] = new IcsImportAnsicht(dienst, profil, () -> { });
            drei[0].entwurfLaden(text, 1);
            return null;
        });
        warte(() -> drei[0].vorschauBereit(), "Vorschau ohne die fehlende Datei");
        fx(() -> {
            var dateien = drei[0].dateienFuerTest().dateien();
            assertThat(dateien).hasSize(3);
            assertThat(dateien).filteredOn(d -> d.zustand() == IcsDateiListe.Zustand.FEHLER).hasSize(1)
                    .allSatisfy(d -> {
                        assertThat(d.name()).isEqualTo("jan.ics");
                        assertThat(IcsDateiListe.grund(d)).isEqualTo(IcsText.ENTWURF_DATEI_FEHLT);
                    });
            assertThat(dateien).filteredOn(IcsDateiListe.Datei::brauchbar).hasSize(2);
            return null;
        });
    }

    // ---------- F7: Zuordnung ändern im Kalender ----------

    @Test
    void zuordnungAendernImKalenderFragtUndGiltAufWunschFuerAlleTermineDiesesTyps() throws Exception {
        Long profilId = profil("C2 Kalender");
        dienst.uebernehmen(profilId, dienst.vorschau(profilId, IcsVorschau.Quelle.STINE,
                IcsParser.lesen(de.studienplaner.service.IcsBeispieleFuerUi.stineNovember(), LocalDate.of(2026, 11, 14)), false), java.util.Set.of());
        Long modul = dienst.modulAnlegen(profilId, "Ganz anderes Fach", "GAF", 6);
        Studiengang profil = studiengangService.alleProfile().stream().filter(p -> p.getId().equals(profilId)).findFirst().orElseThrow();
        var eintrag = kalender.importBestand(profilId).stream().filter(v -> v.titel().equals("Beispieltheorie - Z2")).findFirst().orElseThrow();
        List<String[]> fragen = new ArrayList<>();
        var vorher = ImportTerminPanel.alleFrage;
        try {
            ImportTerminPanel.alleFrage = t -> {
                fragen.add(t);
                return true;
            };
            fx(() -> {
                KalenderAnsicht ansicht = new KalenderAnsicht(kalender, jobService, modulService, klausurService, einstellungService, profil, () -> { });
                ansicht.importAlleSetzen(new ImportTerminPanel.AlleZuordnen() {
                    @Override
                    public List<Long> gleiche(Long id) {
                        return dienst.gleicheTermine(profilId, id);
                    }

                    @Override
                    public void zuordnen(Long id, Long modulId) {
                        dienst.alleZuordnen(profilId, id, modulId);
                    }
                });
                SeitenPruefung.pruefeOhneGesamtScroll("Kalender", ansicht);
                var m = KalenderAnsicht.class.getDeclaredMethod("eintragBearbeiten", Long.class, LocalDate.class);
                m.setAccessible(true);
                m.invoke(ansicht, eintrag.id(), eintrag.beginn().toLocalDate());
                ImportTerminPanel panel = ansicht.lookupAll("*").stream().filter(n -> n instanceof ImportTerminPanel).map(n -> (ImportTerminPanel) n).findFirst()
                        .orElseThrow();
                @SuppressWarnings("unchecked")
                ComboBox<Object> feld = (ComboBox<Object>) panel.modulFeld();
                Object wahl = feld.getItems().stream().filter(w -> w.toString().contains("Ganz anderes Fach")).findFirst().orElseThrow();
                feld.setValue(wahl);
                assertThat(panel.speichern()).isTrue();
                return null;
            });
        } finally {
            ImportTerminPanel.alleFrage = vorher;
        }
        assertThat(fragen).hasSize(1);
        assertThat(fragen.get(0)[1]).isEqualTo(IcsText.alleFrage(5));
        assertThat(fragen.get(0)[2]).isEqualTo(IcsText.ALLE_JA);
        assertThat(fragen.get(0)[3]).isEqualTo(IcsText.ALLE_NEIN);
        assertThat(kalender.importBestand(profilId).stream().filter(v -> v.titel().contains("Beispieltheorie")))
                .hasSize(5).allSatisfy(v -> assertThat(v.modulId()).isEqualTo(modul));
        assertThat(dienst.regelnAnzahl(profilId)).isEqualTo(1);
    }

    // ---------- P3: Bilder bei 1280 x 820 ----------

    private static void ohneGesamtScrollUndOhnePunkte(String name, Node seite) {
        ohneGesamtScrollUndOhnePunkte(name, seite, List.of());
    }

    /** @param orte Orte der Vorschau: Sie werden nach zwei Zeilen still abgeschnitten (nie "…", voller Ort im Tooltip, Block C4b); Titel nie. */
    private static void ohneGesamtScrollUndOhnePunkte(String name, Node seite, List<String> orte) {
        SeitenPruefung.Mass mass = SeitenPruefung.pruefeOhneGesamtScroll(name, seite);
        assertThat(mass.gekuerzt().stream().filter(g -> orte.stream().noneMatch(o -> g.startsWith(o + " -> ")))).as(name + ": nichts gekürzt").isEmpty();
        assertThat(seite.lookupAll(".scroll-bar").stream().anyMatch(n -> n instanceof ScrollBar sb
                && sb.getOrientation() == javafx.geometry.Orientation.HORIZONTAL && sb.isVisible() && sb.getWidth() > 0)).as(name + ": kein waagerechter Scroller")
                .isFalse();
        for (Node n : seite.lookupAll(".text")) {
            if (n instanceof javafx.scene.text.Text t && t.getText() != null) {
                assertThat(t.getText()).as(name + ": kein …").doesNotEndWith("…").doesNotEndWith("...");
            }
        }
    }

    private static String hex(Color c) {
        return String.format("#%02X%02X%02X", (int) Math.round(c.getRed() * 255), (int) Math.round(c.getGreen() * 255), (int) Math.round(c.getBlue() * 255));
    }

    @Test
    void p3DieOptionenInAllenDreiReiternOhneScrollen() throws Exception {
        Long profil = profil("C2 Optionen");
        Path standard = ordner.resolve("standard");
        DatenOrdnerDialog.Angaben angaben = new DatenOrdnerDialog.Angaben(new DatenPfad.Ort(standard, null),
                ordner.resolve("Programm").resolve(DatenPfad.EINSTELLUNGSDATEI), standard);
        fx(() -> {
            for (String reiter : List.of(OptionenText.REITER_ALLGEMEIN, OptionenText.REITER_ANZEIGE, OptionenText.REITER_LERNPLANER)) {
                OptionenAnsicht ansicht = new OptionenAnsicht(einstellungService, profil, () -> { });
                ansicht.klausurImportOeffnerSetzen(() -> { });
                ansicht.icsImportOeffnerSetzen(() -> { });
                ansicht.zuordnungenSetzen(new OptionenAnsicht.ZuordnungenAktion() {
                    @Override
                    public int anzahl() {
                        return 3;
                    }

                    @Override
                    public void zuruecksetzen() {
                    }
                });
                ansicht.datenOrteZeigen(angaben, standard, "Letzte Sicherung: noch keine");
                ansicht.reiterOeffnen(reiter);
                ohneGesamtScrollUndOhnePunkte("Optionen " + reiter, ansicht);
                if (reiter.equals(OptionenText.REITER_ALLGEMEIN)) {
                    assertThat(ansicht.zuordnungenKnopfFuerTest().isVisible()).isTrue();
                    assertThat(ansicht.zuordnungenKnopfFuerTest().getText()).isEqualTo(IcsText.regelnZuruecksetzen(3));
                    double y = ansicht.importKnopf(OptionenText.STINE_TITEL).localToScene(0, 0).getY();
                    assertThat(ansicht.importKnopf(IcsText.TITEL).localToScene(0, 0).getY()).as("Knöpfe der drei Karten auf einer Höhe").isEqualTo(y);
                    assertThat(ansicht.importKnopf(de.studienplaner.service.KlausurTerminText.TITEL).localToScene(0, 0).getY()).isEqualTo(y);
                }
                TabellenBild.speichern(ansicht.getScene().getRoot(), "c2-optionen-" + reiter.toLowerCase().replace("-", ""));
            }
            return null;
        });
    }

    @Test
    void p3StufeEinsLeerMitDreiDateienMitFehlerUndStufeZweiMitGelerntenUndMehrdeutigenZeilen() throws Exception {
        Long profil = profil("C2 Bilder");
        // zwei Module, die beide zu "Beispieltheorie" passen (mehrdeutig), und eine gelernte Regel für den Kurs ABC2627
        dienst.modulAnlegen(profil, "Beispieltheorie 1", "WI-BT1", 6);
        dienst.modulAnlegen(profil, "Beispieltheorie 2", "INF-BT2", 6);
        Long gelernt = dienst.modulAnlegen(profil, "Erfundenes Rechnungswesen", "ERW", 6);
        IcsVorschau.Plan lernen = dienst.vorschau(profil, IcsVorschau.Quelle.MOODLE,
                IcsParser.lesen(de.studienplaner.service.IcsBeispieleFuerUi.moodleNovember(), LocalDate.of(2026, 11, 14)), false);
        IcsVorschau.waehlen(lernen, lernen.zeilen().stream().filter(z -> z.titel.startsWith("Übungsblatt")).findFirst().orElseThrow(), gelernt, false);
        lernen.zeilen().forEach(z -> z.gewaehlt = false);
        dienst.uebernehmen(profil, lernen, java.util.Set.of());
        assertThat(dienst.regelnAnzahl(profil)).isEqualTo(1);
        Path nov = datei("487707455860478.ics", de.studienplaner.service.IcsBeispieleFuerUi.stineNovember());
        Path jan = datei("Ein sehr langer Dateiname für den Januar mit Umlauten äöü und Leerzeichen 2027.ics", januar());
        Path moodle = datei("icalexport.ics", de.studienplaner.service.IcsBeispieleFuerUi.moodleNovember());
        Path kaputt = datei("kaputt.ics", "kein Kalender");
        IcsImportAnsicht[] a = new IcsImportAnsicht[1];
        fx(() -> {
            a[0] = new IcsImportAnsicht(dienst, profil, () -> { });
            ohneGesamtScrollUndOhnePunkte("Stufe 1 leer", a[0]);
            TabellenBild.speichern(a[0].getScene().getRoot(), "c2-stufe1-leer");
            a[0].dateienGewaehlt(List.of(nov, jan, moodle));
            return null;
        });
        gelesen(a[0]);
        fx(() -> {
            assertThat(a[0].anleitung().isExpanded()).isFalse();
            ohneGesamtScrollUndOhnePunkte("Stufe 1 mit 3 Dateien", a[0]);
            TabellenBild.speichern(a[0].getScene().getRoot(), "c2-stufe1-drei");
            a[0].anleitung().setExpanded(true);
            ohneGesamtScrollUndOhnePunkte("Stufe 1 mit 3 Dateien, Anleitung offen", a[0]);
            TabellenBild.speichern(a[0].getScene().getRoot(), "c2-stufe1-drei-anleitung");
            a[0].anleitung().setExpanded(false);
            a[0].dateiGewaehlt(kaputt);
            return null;
        });
        gelesen(a[0]);
        fx(() -> {
            ohneGesamtScrollUndOhnePunkte("Stufe 1 mit Fehlerdatei", a[0]);
            var tabelle = a[0].dateiTabelle();
            // nur die Spalte Datei wächst; der Chip hat genug Kontrast; der Fehler steht als grauer Knopf da
            var name = tabelle.getColumns().get(0);
            for (var s : tabelle.getColumns()) {
                if (s != name) {
                    assertThat(s.getWidth()).as("feste Spalte " + s.getText()).isEqualTo(s.getMinWidth());
                }
            }
            assertThat(tabelle.getColumns().stream().mapToDouble(c -> c.getWidth()).sum()).isLessThanOrEqualTo(tabelle.getWidth() + 2);
            List<Label> chips = tabelle.lookupAll(".ics-quelle-chip").stream().map(n -> (Label) n).filter(Node::isVisible).toList();
            assertThat(chips).isNotEmpty();
            for (Label chip : chips) {
                Color grund = (Color) chip.getBackground().getFills().get(0).getFill();
                assertThat(KontrastHilfe.kontrast(hex((Color) chip.getTextFill()), hex(grund))).isGreaterThanOrEqualTo(4.5);
            }
            assertThat(tabelle.lookupAll(".knopf-unvollstaendig").stream().filter(n -> n instanceof Labeled l && IcsText.DATEI_FEHLER.equals(l.getText())))
                    .hasSize(1);
            assertThat(FehlerkonzeptHilfe.grau(a[0].fuss().weiter().knopf())).as("die Fehlerdatei blockiert die anderen nicht").isFalse();
            TabellenBild.speichern(a[0].getScene().getRoot(), "c2-stufe1-fehler");
            return null;
        });
        vorschau(a[0]);
        fx(() -> {
            var plan = a[0].plan();
            assertThat(plan.zeilen()).anySatisfy(z -> assertThat(z.herkunft).isEqualTo(ModulErkennung.Herkunft.REGEL));
            assertThat(plan.zeilen()).anySatisfy(z -> assertThat(z.modulMehrdeutig).isTrue());
            ohneGesamtScrollUndOhnePunkte("Stufe 2", a[0], plan.zeilen().stream().map(z -> z.ort).filter(java.util.Objects::nonNull).toList());
            // der Hinweis zählt Zeilen (nicht Termine), wie er es sagt
            long zeilenOhne = plan.zeilen().stream().filter(z -> z.gewaehlt && z.modulId == null).count();
            assertThat(a[0].lookupAll(".import-warnung").stream().map(n -> ((Label) n).getText()))
                    .contains(IcsText.ohneModul((int) zeilenOhne));
            Label kopf = a[0].lookupAll(".label").stream().map(n -> (Label) n).filter(l -> l.getText() != null && l.getText().startsWith("3 Dateien"))
                    .findFirst().orElseThrow();
            assertThat(kopf.getText()).isEqualTo("3 Dateien · Stine Nov, Jan · Moodle Nov · 21 vergangene ausgeblendet");
            var tabelle = a[0].tabelle();
            var titel = tabelle.getColumns().stream().filter(c -> IcsText.KOPF_TITEL.equals(c.getText())).findFirst().orElseThrow();
            for (var s : tabelle.getColumns()) {
                if (s != titel) {
                    assertThat(s.getWidth()).as("feste Spalte " + s.getText()).isEqualTo(s.getMinWidth());
                }
            }
            TabellenBild.speichern(a[0].getScene().getRoot(), "c2-stufe2");
            // Block C4: Lehrveranstaltungen und Moodle-Fristen zusammen im Bild; Haken (Standard aus) und "–" mit Tooltip
            var pflicht = tabelle.getColumns().stream().filter(c -> c.getStyleClass().contains("spalte-kopf-klein")).findFirst().orElseThrow();
            int ersteFrist = plan.zeilen().indexOf(plan.zeilen().stream().filter(z -> z.quelle == IcsVorschau.Quelle.MOODLE).findFirst().orElseThrow());
            tabelle.scrollTo(Math.max(0, ersteFrist - 3));
            tabelle.layout();
            ohneGesamtScrollUndOhnePunkte("Stufe 2 mit Fristen", a[0], plan.zeilen().stream().map(z -> z.ort).filter(java.util.Objects::nonNull).toList());
            boolean strich = false;
            boolean kaestchen = false;
            for (Node n : tabelle.lookupAll(".table-cell")) {
                if (n instanceof javafx.scene.control.TableCell<?, ?> z && z.getTableColumn() == pflicht && !z.isEmpty() && z.isVisible()) {
                    if ("–".equals(z.getText())) {
                        strich = true;
                        assertThat(z.getTooltip().getText()).isEqualTo(IcsText.ANWESENHEIT_FRIST);
                    }
                    if (z.getGraphic() instanceof javafx.scene.control.CheckBox box) {
                        kaestchen = true;
                        assertThat(box.isSelected()).as("Standard aus").isFalse();
                    }
                }
            }
            assertThat(strich).as("Moodle-Zeile mit –").isTrue();
            assertThat(kaestchen).as("Lehrveranstaltung mit Haken").isTrue();
            TabellenBild.speichern(a[0].getScene().getRoot(), "c4-anwesenheit");
            try {
                StringBuilder b = new StringBuilder("Dateiliste " + a[0].dateiTabelle().getWidth() + " px\n");
                b.append("Vorschau ").append(tabelle.getWidth()).append(" px\n");
                tabelle.getColumns().forEach(c -> b.append(c.getText().isBlank() ? (c == pflicht ? IcsText.ANWESENHEIT : "(Haken/Warnung)") : c.getText())
                        .append(' ').append(c.getWidth()).append('\n'));
                var pflichtKopf = (javafx.scene.layout.HBox) pflicht.getGraphic();
                var kopfText = (Label) pflichtKopf.getChildren().get(0);
                b.append("Kopf ").append(IcsText.ANWESENHEIT).append(": Text ").append(kopfText.getWidth()).append(" px, Schrift ").append(kopfText.getFont())
                        .append(", ganzer Kopf ").append(pflichtKopf.getWidth()).append(" px\n");
                Files.writeString(Path.of("target/c2-breiten.txt"), b.toString());
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
            return null;
        });
    }

    // ---------- P4: Leistung ----------

    @Test
    void p4DreiDateienMitZusammen2000TerminenLaufenImHintergrund() throws Exception {
        Long profil = profil("C2 Leistung");
        List<Path> pfade = new ArrayList<>();
        for (int k = 0; k < 3; k++) {
            List<String> termine = new ArrayList<>();
            int anzahl = k < 2 ? 667 : 666;
            for (int i = 0; i < anzahl; i++) {
                LocalDate tag = LocalDate.of(2026, 11, 1).plusMonths(k).plusDays(i % 28);
                termine.add(de.studienplaner.service.IcsBeispieleFuerUi.termin(k + "-" + i, "Termin " + (i % 40) + " Beispiel", tag, 8 + i % 9));
            }
            pfade.add(datei("monat" + k + ".ics", de.studienplaner.service.IcsBeispieleFuerUi.datei(termine)));
        }
        IcsImportAnsicht[] a = new IcsImportAnsicht[1];
        long[] maxPause = {0};
        boolean[] laeuft = {true};
        fx(() -> a[0] = new IcsImportAnsicht(dienst, profil, () -> { }));
        Thread puls = new Thread(() -> {
            while (laeuft[0]) {
                long gesendet = System.nanoTime();
                CountDownLatch da = new CountDownLatch(1);
                Platform.runLater(da::countDown);
                try {
                    da.await(10, TimeUnit.SECONDS);
                    maxPause[0] = Math.max(maxPause[0], (System.nanoTime() - gesendet) / 1_000_000);
                    Thread.sleep(20);
                } catch (InterruptedException e) {
                    return;
                }
            }
        });
        puls.start();
        long start = System.nanoTime();
        fx(() -> {
            a[0].dateienGewaehlt(pfade);
            return null;
        });
        gelesen(a[0]);
        long einlesen = (System.nanoTime() - start) / 1_000_000;
        long v = System.nanoTime();
        vorschau(a[0]);
        long vorschauMs = (System.nanoTime() - v) / 1_000_000;
        laeuft[0] = false;
        puls.join(5000);
        int summe = fx(() -> a[0].plan().zeilen().stream().mapToInt(IcsVorschau.Zeile::anzahl).sum() + a[0].plan().vergangen());
        Files.writeString(Path.of("target/c2-zeiten.txt"), "3 Dateien, 2000 Termine: Einlesen " + einlesen + " ms, Vorschau " + vorschauMs + " ms, längste FX-Pause "
                + maxPause[0] + " ms\n");
        assertThat(summe).isEqualTo(2000);
        assertThat(maxPause[0]).as("der FX-Thread blieb frei").isLessThan(1000);
    }
}
