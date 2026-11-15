package de.studienplaner.ui;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.service.FehlversuchService;
import de.studienplaner.service.IcsDateiListe;
import de.studienplaner.service.IcsImportService;
import de.studienplaner.service.IcsText;
import de.studienplaner.service.IcsVorschau;
import de.studienplaner.service.KalenderService;
import de.studienplaner.service.KlausurService;
import de.studienplaner.service.KlausurTerminImportService;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.ModulbereichService;
import de.studienplaner.service.PlanerService;
import de.studienplaner.service.StatistikService;
import de.studienplaner.service.StudiengangService;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.Labeled;
import javafx.scene.control.ScrollBar;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableView;
import javafx.scene.paint.Color;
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
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Der Kalender-Import im Fenster 1280 x 820 (erfundene Dateien, feste Uhr Fr 13.11.2026): Stufen, Vorschau ohne waagerechten Scroller (nur der Titel wächst),
 * vollständiger Status, kein "…", Datenschutz (kein Name, keine UID in einer Zelle), Entwurf, Hintergrundarbeit.
 */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({IcsImportService.class, KalenderService.class, KlausurTerminImportService.class, KlausurService.class, ModulService.class, FehlversuchService.class,
        StudiengangService.class, ModulbereichService.class, StatistikService.class, PlanerService.class, IcsImportAnsichtTest.FesteUhr.class})
@org.junit.jupiter.api.Tag("ui")
class IcsImportAnsichtTest {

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
            return Clock.fixed(Instant.parse("2026-11-13T12:00:00Z"), ZoneId.of("UTC"));
        }
    }

    @Autowired
    private IcsImportService dienst;
    @Autowired
    private KalenderService kalender;
    @Autowired
    private StudiengangService studiengangService;

    @TempDir
    Path ordner;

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

    private static String ereignis(String... zeilen) {
        return "BEGIN:VEVENT\r\n" + String.join("\r\n", zeilen) + "\r\nEND:VEVENT\r\n";
    }

    private static String ics(String prodid, String... ereignisse) {
        return "BEGIN:VCALENDAR\r\nVERSION:2.0\r\nPRODID:" + prodid + "\r\n" + String.join("", ereignisse) + "END:VCALENDAR\r\n";
    }

    /** Eine Stine-Datei mit allem, was die Vorschau zeigt; Name und UID sind erfunden und dürfen nirgends erscheinen. */
    private static String stineDatei() {
        return ics("-//STiNE//Terminexport//DE",
                ereignis("UID:UID-GEHEIM-4711", "SUMMARY:Programmieren Vorlesung", "DTSTART;TZID=Europe/Berlin:20261116T100000", "DTEND;TZID=Europe/Berlin:20261116T113000",
                        "LOCATION:Raum A1", "RRULE:FREQ=WEEKLY;COUNT=14", "ORGANIZER;CN=Erika Beispiel:mailto:erika@example.org", "ATTENDEE;CN=Erika Beispiel:mailto:erika@example.org"),
                ereignis("UID:UID-GEHEIM-4712", "SUMMARY:Statistik Übung", "DTSTART;TZID=Europe/Berlin:20261120T140000", "DTEND;TZID=Europe/Berlin:20261120T153000",
                        "LOCATION:Gebäude Hauptgebäude Raum 12345 Erdgeschoss links", "DESCRIPTION:Erika Beispiel hält die Übung"),
                ereignis("UID:UID-GEHEIM-4713", "SUMMARY:Klausur Statistik", "DTSTART;TZID=Europe/Berlin:20270215T090000", "DTEND;TZID=Europe/Berlin:20270215T103000"),
                ereignis("UID:UID-GEHEIM-4714", "SUMMARY:Monatliches Treffen", "DTSTART;TZID=Europe/Berlin:20261123T100000", "DTEND;TZID=Europe/Berlin:20261123T110000",
                        "RRULE:FREQ=MONTHLY;COUNT=3"),
                ereignis("UID:UID-GEHEIM-4715", "SUMMARY:Sehr langer Titel einer Lehrveranstaltung mit vielen Wörtern damit zwei Zeilen nötig werden",
                        "DTSTART;VALUE=DATE:20261125"),
                ereignis("UID:UID-GEHEIM-4716", "SUMMARY:Vergangenes Seminar", "DTSTART;TZID=Europe/Berlin:20261110T100000", "DTEND;TZID=Europe/Berlin:20261110T113000"),
                ereignis("UID:UID-GEHEIM-4717", "SUMMARY:Programmieren Praktikum offen", "DTSTART;TZID=Europe/Berlin:20261118T160000", "DTEND;TZID=Europe/Berlin:20261118T180000",
                        "RRULE:FREQ=WEEKLY"));
    }

    private Path schreiben(String name, String inhalt) throws IOException {
        return Files.writeString(ordner.resolve(name), inhalt, StandardCharsets.UTF_8);
    }

    private Long profil(String name) {
        Long profil = studiengangService.profilAnlegen(name, Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER).getId();
        dienst.modulAnlegen(profil, "Programmieren", "PRG", 6);
        dienst.modulAnlegen(profil, "Statistik", "STA", 6);
        return profil;
    }

    /** Wartet, bis keine Datei der Liste mehr gelesen wird (jede Datei liest einzeln im Hintergrund). */
    static void warteBisGelesen(IcsImportAnsicht ansicht) throws Exception {
        long ende = System.currentTimeMillis() + 30_000;
        boolean[] ok = {false};
        while (!ok[0] && System.currentTimeMillis() < ende) {
            Thread.sleep(50);
            imFx(() -> ok[0] = !ansicht.dateienFuerTest().dateien().isEmpty() && !ansicht.dateienFuerTest().liestNoch());
        }
        assertThat(ok[0]).as("alle Dateien gelesen").isTrue();
    }

    /** Die letzte Datei der Liste. */
    private static IcsDateiListe.Datei letzte(IcsImportAnsicht ansicht) {
        var d = ansicht.dateienFuerTest().dateien();
        return d.get(d.size() - 1);
    }

    /** Klickt "Weiter" (die Vorschau rechnet im Hintergrund) und wartet, bis die Tabelle steht. */
    private static void weiterUndWarten(IcsImportAnsicht ansicht) throws Exception {
        imFx(ansicht::weiter);
        long ende = System.currentTimeMillis() + 30_000;
        boolean[] ok = {false};
        while (!ok[0] && System.currentTimeMillis() < ende) {
            Thread.sleep(50);
            imFx(() -> ok[0] = ansicht.vorschauBereit());
        }
        assertThat(ok[0]).as("Vorschau steht").isTrue();
    }

    private static List<String> alleTexte(Node wurzel) {
        List<String> texte = new ArrayList<>();
        for (Node n : wurzel.lookupAll("*")) {
            if (n instanceof Labeled l && l.getText() != null) {
                texte.add(l.getText());
            }
            if (n instanceof javafx.scene.control.Control c && c.getTooltip() != null) {
                texte.add(c.getTooltip().getText());
            }
            if (n instanceof javafx.scene.control.TextInputControl t && t.getText() != null) {
                texte.add(t.getText());
            }
        }
        return texte;
    }

    private static String hex(Color c) {
        return String.format("#%02X%02X%02X", (int) Math.round(c.getRed() * 255), (int) Math.round(c.getGreen() * 255), (int) Math.round(c.getBlue() * 255));
    }

    @Test
    void stufeEinsUndDieVorschauImFensterOhneScrollerMitVollemStatusUndOhneNamen() throws Exception {
        Long profil = profil("Ics Bild");
        Path datei = schreiben("stine.ics", stineDatei());
        IcsImportAnsicht[] ansicht = new IcsImportAnsicht[1];
        imFx(() -> {
            ansicht[0] = new IcsImportAnsicht(dienst, profil, () -> { });
            SeitenPruefung.pruefeOhneGesamtScroll("Kalender-Import Stufe 1", ansicht[0]);
            var texte = alleTexte(ansicht[0]);
            assertThat(texte).contains(IcsText.ANLEITUNG_STINE, IcsText.ANLEITUNG_MOODLE, IcsText.ANLEITUNG_MONAT);
            assertThat(ansicht[0].anleitung().isExpanded()).as("Anleitung offen, solange die Liste leer ist").isTrue();
            assertThat(texte.stream().filter(IcsText.DATENSCHUTZ::equals)).as("Datenschutz genau einmal").hasSize(1);
            assertThat(FehlerkonzeptHilfe.grau(ansicht[0].fuss().weiter().knopf())).isTrue();
            TabellenBild.speichern(ansicht[0].getScene().getRoot(), "ics-import-stufe1");
            ansicht[0].dateiGewaehlt(datei);
            assertThat(letzte(ansicht[0]).zustand()).isEqualTo(IcsDateiListe.Zustand.LIEST);
        });
        warteBisGelesen(ansicht[0]);
        imFx(() -> {
            var d = letzte(ansicht[0]);
            assertThat(IcsDateiListe.grund(d)).startsWith(d.ergebnis().erkannt() + " Termine erkannt, 1 übersprungen (1 Regel nicht unterstützt).").contains("Codierung UTF-8");
            assertThat(d.quelle()).as("PRODID mit STiNE: erkannt").isEqualTo(IcsVorschau.Quelle.STINE);
            assertThat(d.zustand()).as("übersprungen: Hinweis").isEqualTo(IcsDateiListe.Zustand.HINWEIS);
            assertThat(ansicht[0].anleitung().isExpanded()).as("nach der ersten Datei eingeklappt").isFalse();
            assertThat(FehlerkonzeptHilfe.grau(ansicht[0].fuss().weiter().knopf())).isFalse();
        });
        weiterUndWarten(ansicht[0]);
        imFx(() -> {
            var mass = SeitenPruefung.pruefeOhneGesamtScroll("Kalender-Import Vorschau", ansicht[0]);
            try {
                StringBuilder b = new StringBuilder("Tabelle " + ansicht[0].tabelle().getWidth() + " px" + System.lineSeparator());
                ansicht[0].tabelle().getColumns().forEach(c -> b.append(c.getText().isBlank() ? "(Haken/Warnung)" : c.getText()).append(' ').append(c.getWidth())
                        .append(System.lineSeparator()));
                // Block C4: was der Kopf "Anwesenheitspflicht" wirklich braucht (Text, "?", ganzer Kopf)
                for (var c : ansicht[0].tabelle().getColumns()) {
                    if (c.getGraphic() instanceof javafx.scene.layout.HBox h && h.getChildren().get(0) instanceof Label l) {
                        b.append("Kopf ").append(l.getText()).append(": Text ").append(l.getWidth()).append(" (pref ").append(l.prefWidth(-1)).append("), ? ")
                                .append(h.getChildren().get(1).getLayoutBounds().getWidth()).append(", Kopf ").append(h.getWidth()).append(", Schrift ")
                                .append(l.getFont()).append(System.lineSeparator());
                    }
                }
                Files.writeString(Path.of("target/ics-breiten.txt"), b.toString());
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
            // kein "…" irgendwo (ein überlanger Titel wird still nach zwei Zeilen abgeschnitten; sein voller Text steht im Tooltip)
            List<String> mitPunkten = new ArrayList<>();
            for (Node n : ansicht[0].lookupAll(".text")) {
                if (n instanceof javafx.scene.text.Text t && t.getText() != null && (t.getText().endsWith("…") || t.getText().endsWith("..."))) {
                    mitPunkten.add(t.getText());
                }
            }
            assertThat(mitPunkten).as("kein …").isEmpty();
            // still abgeschnitten nach zwei Zeilen (voller Text im Tooltip): der überlange Titel und, seit Block C4b, lange Orte
            List<String> orte = ansicht[0].plan().zeilen().stream().map(z -> z.ort).filter(java.util.Objects::nonNull).toList();
            assertThat(mass.gekuerzt().stream().filter(g -> !g.contains("Sehr langer Titel") && orte.stream().noneMatch(o -> g.startsWith(o + " -> "))))
                    .as("kein …").isEmpty();
            TableView<IcsVorschau.Zeile> tabelle = ansicht[0].tabelle();
            assertThat(tabelle.getItems()).hasSizeGreaterThanOrEqualTo(6);
            // ein Kopf mit "?" (kopfTooltip) trägt seinen Text im Label vor dem Symbol
            assertThat(tabelle.getColumns()).extracting(c -> c.getText().isBlank() && c.getGraphic() instanceof javafx.scene.layout.HBox h
                            && h.getChildren().get(0) instanceof Label l ? l.getText() : c.getText()).filteredOn(t -> !t.isBlank())
                    .containsExactly("Art", "Titel", "Modul", "Datum", "Zeit", "Ort", "Termine", "Anwesenheitspflicht", "Status");
            // Block C4: Kopf "Anwesenheitspflicht" vollständig mit sichtbarem "?", Zellen: Haken bei Lehrveranstaltungen, "–" bei Fristen
            var pflicht = tabelle.getColumns().stream().filter(c -> c.getGraphic() instanceof javafx.scene.layout.HBox h
                    && h.getChildren().get(0) instanceof Label l && IcsText.ANWESENHEIT.equals(l.getText())).findFirst().orElseThrow();
            var kopf = (javafx.scene.layout.HBox) pflicht.getGraphic();
            Label kopfText = (Label) kopf.getChildren().get(0);
            Label frage = (Label) kopf.getChildren().get(1);
            assertThat(frage.getText()).isEqualTo("?");
            assertThat(frage.isVisible() && frage.getWidth() > 0).as("? sichtbar").isTrue();
            assertThat(kopfText.getWidth()).as("Kopf nicht gekürzt").isGreaterThanOrEqualTo(kopfText.prefWidth(-1) - 0.5);
            assertThat(frage.localToScene(frage.getBoundsInLocal()).getMaxX()).as("? innerhalb der Spalte")
                    .isLessThanOrEqualTo(kopf.getParent().localToScene(kopf.getParent().getBoundsInLocal()).getMaxX() + 0.5);
            assertThat(frage.getTooltip().getText()).isEqualTo(IcsText.ANWESENHEIT_ERKLAERUNG);
            assertThat(tabelle.getItems()).filteredOn(z -> z.quelle == IcsVorschau.Quelle.STINE).allMatch(z -> !z.blockiert);
            for (Node n : tabelle.lookupAll(".table-cell")) {
                if (n instanceof TableCell<?, ?> z && z.getTableColumn() == pflicht && !z.isEmpty() && z.getGraphic() instanceof javafx.scene.control.CheckBox box) {
                    assertThat(box.isSelected()).as("Standard aus").isFalse();
                    assertThat(box.getTooltip().getText()).isEqualTo(IcsText.anwesenheitTipp(false));
                }
            }
            // Breiten: nur "Titel" wächst, alles zusammen füllt die Tabelle genau (kein waagerechter Scroller)
            double summe = tabelle.getColumns().stream().mapToDouble(c -> c.getWidth()).sum();
            var titel = tabelle.getColumns().stream().filter(c -> "Titel".equals(c.getText())).findFirst().orElseThrow();
            // Block C4b: wieder mindestens 160 (die Breite für "Anwesenheitspflicht" kommt seitdem von der Spalte Ort)
            assertThat(titel.getWidth()).as("Titel hat Platz für zwei Zeilen").isGreaterThanOrEqualTo(160);
            // Ort bricht in zwei Zeilen um (nie "…"), der volle Ort steht im Tooltip
            var ort = tabelle.getColumns().stream().filter(c -> "Ort".equals(c.getText())).findFirst().orElseThrow();
            int ortZellen = 0;
            for (Node n : tabelle.lookupAll(".table-cell")) {
                if (n instanceof TableCell<?, ?> z && z.getTableColumn() == ort && !z.isEmpty() && z.getGraphic() instanceof Label l && !l.getText().isEmpty()) {
                    ortZellen++;
                    assertThat(l.isWrapText()).as("Ort zweizeilig").isTrue();
                    assertThat(l.getEllipsisString()).as("nie …").isEmpty();
                    assertThat(z.getTooltip().getText()).isEqualTo(l.getText());
                }
            }
            assertThat(ortZellen).as("Zeilen mit Ort").isPositive();
            for (var spalte : tabelle.getColumns()) {
                if (spalte != titel) {
                    assertThat(spalte.getWidth()).as("feste Spalte " + spalte.getText()).isEqualTo(spalte.getMinWidth());
                }
            }
            assertThat(summe).isLessThanOrEqualTo(tabelle.getWidth() + 2);
            boolean waagerecht = tabelle.lookupAll(".scroll-bar").stream().anyMatch(n -> n instanceof ScrollBar sb
                    && sb.getOrientation() == javafx.geometry.Orientation.HORIZONTAL && sb.isVisible() && sb.getWidth() > 0);
            assertThat(waagerecht).as("kein waagerechter Scroller").isFalse();
            // Status vollständig
            for (Node n : tabelle.lookupAll(".table-cell")) {
                if (n instanceof TableCell<?, ?> z && z.getTableColumn() != null && "Status".equals(z.getTableColumn().getText()) && !z.isEmpty()) {
                    double breit = new javafx.scene.text.Text(z.getText()).getLayoutBounds().getWidth();
                    assertThat(breit).as("Status " + z.getText()).isLessThan(z.getTableColumn().getWidth() - 8);
                }
            }
            // Datenschutz: kein Name, keine UID in irgendeinem Text oder Tooltip
            for (String text : alleTexte(ansicht[0])) {
                assertThat(text).doesNotContain("Erika").doesNotContain("erika").doesNotContain("UID-GEHEIM");
            }
            for (Node n : tabelle.lookupAll(".table-cell")) {
                if (n instanceof TableCell<?, ?> z) {
                    assertThat(String.valueOf(z.getText())).doesNotContain("UID-GEHEIM").doesNotContain("Erika");
                    if (z.getTooltip() != null) {
                        assertThat(z.getTooltip().getText()).doesNotContain("UID-GEHEIM").doesNotContain("Erika");
                    }
                }
            }
            // Kontrast der orangen Hinweise
            for (Node n : ansicht[0].lookupAll(".import-warnung")) {
                if (n instanceof Labeled l && l.isVisible() && l.getBackground() != null && !l.getBackground().getFills().isEmpty()
                        && l.getBackground().getFills().get(0).getFill() instanceof Color grund) {
                    assertThat(KontrastHilfe.kontrast(hex((Color) l.getTextFill()), hex(grund))).isGreaterThanOrEqualTo(4.5);
                }
            }
            TabellenBild.speichern(ansicht[0].getScene().getRoot(), "ics-import-vorschau-1280");
        });
    }

    /** Block C3 (P2): die echte Stine-Datei (UTF-16 LE ohne BOM) und die echte Moodle-Datei; nur Zustände und Zahlen, kein Bild; ohne Dateien übersprungen. */
    @Test
    void dieEchtenDateienAusStineUndMoodleSindBeideOk() throws Exception {
        Path stine = Path.of(System.getProperty("user.home"), "Downloads", "487707455860478.ics");
        Path moodle = Path.of(System.getProperty("user.home"), "Downloads", "icalexport.ics");
        assumeTrue(Files.isRegularFile(stine) && Files.isRegularFile(moodle), "echte Dateien fehlen");
        Long profil = profil("Ics Echt");
        IcsImportAnsicht[] ansicht = new IcsImportAnsicht[1];
        imFx(() -> {
            ansicht[0] = new IcsImportAnsicht(dienst, profil, () -> { });
            ansicht[0].dateiGewaehlt(stine);
            ansicht[0].dateiGewaehlt(moodle);
        });
        warteBisGelesen(ansicht[0]);
        imFx(() -> {
            var dateien = ansicht[0].dateienFuerTest().dateien();
            assertThat(dateien).hasSize(2);
            assertThat(dateien).extracting(IcsDateiListe.Datei::zustand).containsExactly(IcsDateiListe.Zustand.OK, IcsDateiListe.Zustand.OK);
            assertThat(dateien).extracting(IcsDateiListe.Datei::quelle).containsExactly(IcsVorschau.Quelle.STINE, IcsVorschau.Quelle.MOODLE);
            assertThat(dateien).allSatisfy(d -> assertThat(IcsDateiListe.zeitraum(d)).isNotBlank());
            assertThat(IcsDateiListe.termine(dateien.get(0), java.time.LocalDate.of(2026, 11, 13))).startsWith("33");
            assertThat(IcsDateiListe.termine(dateien.get(1), java.time.LocalDate.of(2026, 11, 13))).startsWith("11");
            assertThat(IcsDateiListe.grund(dateien.get(0))).contains("Codierung UTF-16 LE");
            assertThat(FehlerkonzeptHilfe.grau(ansicht[0].fuss().weiter().knopf())).isFalse();
            SeitenPruefung.pruefeOhneGesamtScroll("Kalender-Import echte Dateien", ansicht[0]);
        });
    }

    @Test
    void uebernehmenReImportMitFehlendemTerminUndErgebnis() throws Exception {
        Long profil = profil("Ics Ablauf");
        Path datei = schreiben("a.ics", ics("-//STiNE//DE", ereignis("UID:x1", "SUMMARY:Programmieren Vorlesung", "DTSTART;TZID=Europe/Berlin:20261116T100000",
                        "DTEND;TZID=Europe/Berlin:20261116T113000", "RRULE:FREQ=WEEKLY;COUNT=4"),
                ereignis("UID:x2", "SUMMARY:Statistik Übung", "DTSTART;TZID=Europe/Berlin:20261120T140000", "DTEND;TZID=Europe/Berlin:20261120T153000")));
        IcsImportAnsicht[] ansicht = new IcsImportAnsicht[1];
        imFx(() -> {
            ansicht[0] = new IcsImportAnsicht(dienst, profil, () -> { });
            ansicht[0].dateiGewaehlt(datei);
        });
        warteBisGelesen(ansicht[0]);
        weiterUndWarten(ansicht[0]);
        imFx(() -> {
            assertThat(ansicht[0].tabelle().getItems()).hasSize(2);
            assertThat(ansicht[0].tabelle().getItems()).allMatch(z -> z.gewaehlt && z.modulId != null);
            ansicht[0].uebernehmenFuerTest();
        });
        assertThat(kalender.importBestand(profil)).hasSize(5);
        // Re-Import mit kürzerer Datei: der Statistik-Termin fehlt (im Zeitraum), der Haken zum Löschen ist aus
        Path kurz = schreiben("b.ics", ics("-//STiNE//DE", ereignis("UID:x1", "SUMMARY:Programmieren Vorlesung", "DTSTART;TZID=Europe/Berlin:20261116T100000",
                "DTEND;TZID=Europe/Berlin:20261116T113000", "RRULE:FREQ=WEEKLY;COUNT=4"), ereignis("UID:x3", "SUMMARY:Spaeter", "DTSTART;TZID=Europe/Berlin:20261204T100000",
                "DTEND;TZID=Europe/Berlin:20261204T110000")));
        IcsImportAnsicht[] zwei = new IcsImportAnsicht[1];
        imFx(() -> {
            zwei[0] = new IcsImportAnsicht(dienst, profil, () -> { });
            zwei[0].dateiGewaehlt(kurz);
        });
        warteBisGelesen(zwei[0]);
        weiterUndWarten(zwei[0]);
        imFx(() -> {
            var plan = zwei[0].plan();
            assertThat(plan.zeilen()).extracting(z -> z.status).containsExactlyInAnyOrder(IcsVorschau.Status.SCHON, IcsVorschau.Status.NEU);
            assertThat(plan.fehlend()).as("Gruppe Fehlt in der Datei").hasSize(1);
            assertThat(zwei[0].loeschenFuerTest()).as("Standard aus").isEmpty();
            assertThat(zwei[0].fehltTabelle().getItems()).hasSize(1);
            SeitenPruefung.pruefeOhneGesamtScroll("Kalender-Import Fehlt in der Datei", zwei[0]);
            TabellenBild.speichern(zwei[0].getScene().getRoot(), "ics-import-fehlt-1280");
            IcsImportAnsicht.loeschFrage = t -> true;
            zwei[0].loeschenFuerTest().add(plan.fehlend().get(0).id());
            zwei[0].uebernehmenFuerTest();
        });
        assertThat(kalender.importBestand(profil)).as("1 neu, 1 gelöscht").hasSize(5);
        imFx(() -> IcsImportAnsicht.loeschFrage = t -> de.studienplaner.ui.Formularbausteine.bestaetigen(t[0], t[1], t[2], t[3]));
    }

    @Test
    void fehlerfaelleStehenAlsZeileMitGrundUndWeiterBleibtGrauBisEineDateiPasst() throws Exception {
        Long profil = profil("Ics Fehler");
        IcsImportAnsicht[] ansicht = new IcsImportAnsicht[1];
        imFx(() -> ansicht[0] = new IcsImportAnsicht(dienst, profil, () -> { }));
        record Fall(String name, String inhalt, String erwartet) {
        }
        List<Fall> faelle = List.of(
                new Fall("leer.ics", ics("-//STiNE//DE"), IcsText.KEINE_TERMINE),
                new Fall("falsch.txt", ics("-//STiNE//DE", ereignis("UID:a", "SUMMARY:A", "DTSTART:20261120T080000Z")), IcsText.FALSCHE_ENDUNG),
                new Fall("kaputt.ics", "Das ist kein Kalender", IcsText.KEIN_KALENDER),
                new Fall("viele.ics", ics("-//STiNE//DE", ereignis("UID:v", "SUMMARY:V", "DTSTART:20261120T080000Z", "RRULE:FREQ=DAILY;COUNT=6000")), IcsText.ZU_VIELE));
        for (Fall fall : faelle) {
            Path datei = schreiben(fall.name(), fall.inhalt());
            imFx(() -> ansicht[0].dateiGewaehlt(datei));
            warteBisGelesen(ansicht[0]);
            imFx(() -> {
                var d = letzte(ansicht[0]);
                assertThat(d.zustand()).as(fall.name()).isEqualTo(IcsDateiListe.Zustand.FEHLER);
                assertThat(IcsDateiListe.grund(d)).as(fall.name()).isEqualTo(fall.erwartet());
                assertThat(FehlerkonzeptHilfe.grau(ansicht[0].fuss().weiter().knopf())).isTrue();
            });
        }
        // Ohne Ende: die Serie wird nur bis 24 Monate nach heute aufgefaltet, die Zeile trägt den Hinweis (⚠)
        Path offen = schreiben("offen.ics", ics("-//STiNE//DE", ereignis("UID:o", "SUMMARY:Programmieren offen", "DTSTART;TZID=Europe/Berlin:20261116T100000",
                "DTEND;TZID=Europe/Berlin:20261116T113000", "RRULE:FREQ=WEEKLY")));
        imFx(() -> ansicht[0].dateiGewaehlt(offen));
        warteBisGelesen(ansicht[0]);
        imFx(() -> assertThat(FehlerkonzeptHilfe.grau(ansicht[0].fuss().weiter().knopf())).as("eine Datei passt: die Fehler blockieren nicht").isFalse());
        weiterUndWarten(ansicht[0]);
        imFx(() -> {
            var zeile = ansicht[0].plan().zeilen().get(0);
            assertThat(zeile.begrenzt).isTrue();
            assertThat(zeile.anzahl()).isBetween(100, 110);
        });
    }

    @Test
    void derEntwurfSpeichertNurPfadHakenUndZuordnungenUndMeldetEineFehlendeDatei() throws Exception {
        Long profil = profil("Ics Entwurf");
        Path datei = schreiben("e.ics", ics("-//STiNE//DE", ereignis("UID:e1", "SUMMARY:Geheime Vorlesung Programmieren", "DTSTART;TZID=Europe/Berlin:20261116T100000",
                "DTEND;TZID=Europe/Berlin:20261116T113000", "RRULE:FREQ=WEEKLY;COUNT=3")));
        IcsImportAnsicht[] ansicht = new IcsImportAnsicht[1];
        String[] text = {null};
        imFx(() -> {
            ansicht[0] = new IcsImportAnsicht(dienst, profil, () -> { });
            ansicht[0].dateiGewaehlt(datei);
        });
        warteBisGelesen(ansicht[0]);
        weiterUndWarten(ansicht[0]);
        imFx(() -> {
            var z = ansicht[0].plan().zeilen().get(0);
            z.gewaehlt = false;
            z.blockiert = true;
            text[0] = ansicht[0].entwurfAlsText();
            assertThat(text[0]).doesNotContain("Geheime").doesNotContain("e1\"").contains(z.schluessel());
            assertThat(ansicht[0].art()).isEqualTo(de.studienplaner.service.EntwurfService.Art.ICS_IMPORT);
        });
        // Fortsetzen: die Datei wird neu gelesen, Haken und Zuordnung kommen zurück
        IcsImportAnsicht[] zwei = new IcsImportAnsicht[1];
        imFx(() -> {
            zwei[0] = new IcsImportAnsicht(dienst, profil, () -> { });
            zwei[0].entwurfLaden(text[0], 1);
        });
        warteBisGelesen(zwei[0]);
        long ende = System.currentTimeMillis() + 30_000;
        boolean[] bereit = {false};
        while (!bereit[0] && System.currentTimeMillis() < ende) {
            Thread.sleep(50);
            imFx(() -> bereit[0] = zwei[0].vorschauBereit());
        }
        imFx(() -> {
            assertThat(zwei[0].plan()).isNotNull();
            var z = zwei[0].plan().zeilen().get(0);
            assertThat(z.gewaehlt).isFalse();
            assertThat(z.blockiert).isTrue();
        });
        // Datei gelöscht: Hinweis, nichts geht kaputt
        Files.delete(datei);
        imFx(() -> {
            IcsImportAnsicht drei = new IcsImportAnsicht(dienst, profil, () -> { });
            drei.entwurfLaden(text[0], 1);
            assertThat(IcsDateiListe.grund(drei.dateienFuerTest().dateien().get(0))).as("Hinweis an genau dieser Zeile").isEqualTo(IcsText.ENTWURF_DATEI_FEHLT);
            assertThat(drei.plan()).isNull();
        });
    }

    @Test
    void zweitausendTermineLaufenImHintergrundUndDerFxThreadBleibtFrei() throws Exception {
        Long profil = profil("Ics Leistung");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 2000; i++) {
            int tag = 16 + (i % 300);
            java.time.LocalDate d = java.time.LocalDate.of(2026, 11, 16).plusDays(i % 300);
            sb.append(ereignis("UID:l" + i, "SUMMARY:Termin " + (i % 40) + " Programmieren", String.format("DTSTART;TZID=Europe/Berlin:%04d%02d%02dT%02d0000", d.getYear(),
                    d.getMonthValue(), d.getDayOfMonth(), 8 + (i % 9)), String.format("DTEND;TZID=Europe/Berlin:%04d%02d%02dT%02d3000", d.getYear(), d.getMonthValue(),
                    d.getDayOfMonth(), 8 + (i % 9)), "LOCATION:Raum " + (i % 7)));
        }
        Path datei = schreiben("gross.ics", ics("-//STiNE//DE", sb.toString()));
        IcsImportAnsicht[] ansicht = new IcsImportAnsicht[1];
        long[] maxPause = {0};
        long[] zuletzt = {0};
        boolean[] laeuft = {true};
        imFx(() -> ansicht[0] = new IcsImportAnsicht(dienst, profil, () -> { }));
        long start = System.nanoTime();
        imFx(() -> ansicht[0].dateiGewaehlt(datei));
        // Puls auf dem FX-Thread: Jede Pause über 500 ms wäre ein blockierter Thread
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
        warteBisGelesen(ansicht[0]);
        long einlesenMs = (System.nanoTime() - start) / 1_000_000;
        long vorschauStart = System.nanoTime();
        weiterUndWarten(ansicht[0]);
        long vorschauMs = (System.nanoTime() - vorschauStart) / 1_000_000;
        laeuft[0] = false;
        puls.join(5000);
        Files.writeString(Path.of("target/ics-zeiten.txt"), "Einlesen (Hintergrund, mit Warten) " + einlesenMs + " ms; Vorschau (Hintergrund rechnen, dann Tabelle bauen; mit Warten) " + vorschauMs
                + " ms; längste FX-Pause beim Einlesen " + maxPause[0] + " ms\n");
        imFx(() -> assertThat(ansicht[0].plan().zeilen().stream().mapToInt(IcsVorschau.Zeile::anzahl).sum()).isEqualTo(2000));
        assertThat(maxPause[0]).as("der FX-Thread blieb frei").isLessThan(1000);
    }
}
