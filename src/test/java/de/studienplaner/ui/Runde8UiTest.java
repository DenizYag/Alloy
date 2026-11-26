package de.studienplaner.ui;

import de.studienplaner.service.BeispielProfil;
import de.studienplaner.service.EinstellungService;
import de.studienplaner.service.EntwurfService;
import de.studienplaner.service.FehlversuchService;
import de.studienplaner.service.JobService;
import de.studienplaner.service.KalenderService;
import de.studienplaner.service.KlausurService;
import de.studienplaner.service.LebenRechnung;
import de.studienplaner.service.LebenService;
import de.studienplaner.service.LernTimerService;
import de.studienplaner.service.LernplanService;
import de.studienplaner.service.LifestyleService;
import de.studienplaner.service.MaterialplanService;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.ModulbereichService;
import de.studienplaner.service.NachholenService;
import de.studienplaner.service.ProduktivService;
import de.studienplaner.service.StudiengangService;
import javafx.application.Platform;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.TableColumn;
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

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

import static de.studienplaner.ui.ImportAblaufTest.imFx;
import static org.assertj.core.api.Assertions.assertThat;

/** Runde 8 in der Oberfläche, mit dem Beispielprofil und erfundenen Werten (heute 20.11.2026). */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({BeispielProfil.class, ProduktivService.class, LernTimerService.class, LebenService.class, LifestyleService.class,
        MaterialplanService.class, NachholenService.class, LernplanService.class, EntwurfService.class, KalenderService.class, JobService.class,
        ModulService.class, FehlversuchService.class, StudiengangService.class, KlausurService.class, EinstellungService.class,
        ModulbereichService.class, Runde8UiTest.Uhr.class})
@Tag("ui")
class Runde8UiTest {

    static {
        try {
            Platform.startup(() -> { });
            Platform.setImplicitExit(false);
        } catch (IllegalStateException schonGestartet) {
            // Toolkit läuft schon
        }
    }

    @TestConfiguration
    static class Uhr {
        @Bean
        @Primary
        Clock feste() {
            return Clock.fixed(Instant.parse("2026-11-20T10:00:00Z"), ZoneId.of("UTC"));
        }
    }

    private static final LocalDate T = LocalDate.of(2026, 11, 20);

    @Autowired
    private BeispielProfil beispiel;
    @Autowired
    private LebenService leben;
    @Autowired
    private LifestyleService lifestyle;

    private long fixe(Long p) {
        return leben.buchungen(p).stream().filter(LebenRechnung.Buchung::fix).count();
    }

    /** Fehler 9: Ein Klick auf den Kopf „Fix“ machte ALLE Buchungen zu Fixkosten. Der Kopf schaltet nichts. */
    @Test
    void derKopfFixSchaltetNichts() throws Exception {
        Long p = beispiel.anlegen().profilId();
        leben.buchungSpeichern(p, null, T, new BigDecimal("12.50"), false, "Essen", "Mensa Beispiel", false);
        leben.buchungSpeichern(p, null, T.minusDays(1), new BigDecimal("30"), false, "Freizeit", "Kino Beispiel", false);
        long vorher = fixe(p);
        imFx(() -> {
            FinanzAnsicht f = new FinanzAnsicht(leben, p);
            TableColumn<?, ?> fix = f.tabelleFuerTest().getColumns().stream().filter(c -> "Fix".equals(Formularbausteine.spaltenTitel(c)))
                    .findFirst().orElseThrow();
            if (fix.getGraphic() instanceof Hyperlink link) {
                link.fire();
            }
        });
        imFx(() -> { }); // ein späteres Neuladen abwarten
        assertThat(fixe(p)).as("der Kopf ändert keine Buchung").isEqualTo(vorher);
    }

    private static java.util.List<String> texte(javafx.scene.Node wurzel) {
        return wurzel.lookupAll(".label").stream().filter(n -> n instanceof javafx.scene.control.Labeled).map(n -> ((javafx.scene.control.Labeled) n).getText())
                .filter(java.util.Objects::nonNull).toList();
    }

    /** Punkte 11, 13, 14: ein Zeitraum für die ganze Seite; Bündel mit ⓘ und ohne Klick-Fenster; Größte Ausgaben ✎ ✕. */
    @Test
    void auswertungFolgtDemZeitraumUndBuendelZeigenIhrenInhalt() throws Exception {
        Long p = beispiel.anlegen().profilId();
        leben.buchungSpeichern(p, null, T.minusDays(2), new BigDecimal("50"), false, "Freizeit", "Beispielkino", false);
        leben.buchungSpeichern(p, null, LocalDate.of(2026, 6, 3), new BigDecimal("400"), false, "Technik", "Beispieltechnik", false);
        Long a = leben.buchungSpeichern(p, null, T.minusDays(5), new BigDecimal("12"), false, "Tier", "Futterladen Beispiel", false);
        Long c = leben.buchungSpeichern(p, null, T.minusDays(5), new BigDecimal("8"), false, "Tier", "Streu Beispiel", false);
        leben.buendeln(p, java.util.List.of(a, c), "Katze", de.studienplaner.service.FinanzMuster.Rhythmus.MONATLICH);
        imFx(() -> {
            FinanzAuswertung s = new FinanzAuswertung(leben, p);
            new javafx.scene.Scene(s, 1280, 820);
            s.applyCss();
            s.layout();
            assertThat(s.zeitraumFuerTest().getItems()).contains("Letzte 3 Monate", "Letzte 6 Monate", "Letzte 12 Monate", "2026", "Juni 2026");
            assertThat(texte(s)).anyMatch(t -> t.contains("Beispieltechnik"));
            s.zeitraumFuerTest().getSelectionModel().select("Letzte 3 Monate");
            s.applyCss();
            s.layout();
            assertThat(texte(s)).as("Juni liegt nicht in den letzten 3 Monaten").noneMatch(t -> t.contains("Beispieltechnik"))
                    .anyMatch(t -> t.contains("Größte Ausgaben (Letzte 3 Monate)".toUpperCase(java.util.Locale.GERMAN)));
            // Bündel: ⓘ am Namen, beim Hovern der Inhalt, ein Klick öffnet kein Fenster
            // Runde 9 (D3, Anforderung geändert): Marke „Bündel · 2 Posten“ statt ⓘ
            assertThat(s.wiederkehrendFuerTest().lookupAll(".buendel-marke")).isNotEmpty();
            s.wiederkehrendFuerTest().lookupAll(".table-row-cell").forEach(r -> assertThat(r.getOnMouseClicked()).isNull());
            TabellenBild.speichern(s, "runde8-auswertung");
        });
    }

    /** Punkt 12: mehrere Zeilen auf einmal bündeln und auf ein bestehendes Bündel ziehen. */
    @Test
    void mehrereZeilenBuendelnUndInsBestehendeBuendel() throws Exception {
        Long p = beispiel.anlegen().profilId();
        for (String name : java.util.List.of("Alpha", "Beta", "Gamma", "Delta")) {
            Long id = leben.buchungSpeichern(p, null, T.minusDays(3), new BigDecimal("10"), false, "Fixkosten", "Beispiel" + name + " GmbH", false);
            assertThat(leben.buchungen(p).stream().filter(b -> b.id().equals(id)).findFirst().orElseThrow().fix()).isTrue();
        }
        imFx(() -> {
            FinanzAuswertung s = new FinanzAuswertung(leben, p);
            new javafx.scene.Scene(s, 1280, 820);
            FixkostenFenster f = s.fixkostenFuerTest(null);
            var zeilen = f.tabelleFuerTest().getItems();
            assertThat(zeilen).hasSize(4);
            f.ziehen(java.util.List.of(zeilen.get(0), zeilen.get(1)), zeilen.get(2)); // Runde 9: sofort ein Bündel „Bündel (1)“
            assertThat(texte(f.buendelFuerTest())).anyMatch(t -> t.equals("Bündel · 3 Posten")); // Runde 9: Marke statt „(3)“
            de.studienplaner.service.FinanzFix.Buendel drei = de.studienplaner.service.FinanzFix.buendel(leben.buchungen(p)).get(0);
            f.inBuendel(java.util.List.of(f.tabelleFuerTest().getItems().get(0)), drei);
            assertThat(texte(f.buendelFuerTest())).anyMatch(t -> t.equals("Bündel · 4 Posten"));
            f.schliessenFuerTest();
        });
    }

    /** Punkt 18: Geldfelder zeigen beim Verlassen „10.000,00“; Punkt 17: Felderpaare gleich breit. */
    @Test
    void geldfelderUndGleichBreiteFelderpaare() throws Exception {
        assertThat(Formularbausteine.geldText("10000")).hasValue("10.000,00");
        assertThat(Formularbausteine.geldText("12,5")).hasValue("12,50");
        assertThat(Formularbausteine.geldText("1.234,5")).hasValue("1.234,50");
        assertThat(Formularbausteine.geldText("abc")).isEmpty();
        assertThat(Formularbausteine.geldText("")).isEmpty();
        Long p = beispiel.anlegen().profilId();
        imFx(() -> {
            javafx.scene.control.TextField f = new javafx.scene.control.TextField();
            Formularbausteine.geldFeld(f);
            f.setText("10000");
            f.fireEvent(new javafx.event.ActionEvent());
            assertThat(f.getText()).isEqualTo("10.000,00");
            FinanzPrognoseAnsicht leer = new FinanzPrognoseAnsicht(leben, p, false);
            javafx.scene.Scene s = new javafx.scene.Scene(leer, 1280, 820);
            s.getStylesheets().add(getClass().getResource("/studienplaner.css").toExternalForm());
            leer.applyCss();
            leer.layout();
            TabellenBild.speichern(leer, "runde8-vermoegen-formular");
        });
        // Fehler 4: ohne Rendite liegen „Vermögen“ und „Eingezahlt“ aufeinander; Fehler 3: Kredit-Punkte auf den Strichen
        leben.planSpeichern(p, null, LebenService.SPARPLAN, "Beispielsparen", null, 1000, 0, 100);
        leben.planSpeichern(p, null, LebenService.KREDIT, "Beispielkredit", 8000.0, 0, 5, 150);
        imFx(() -> {
            for (boolean kredit : new boolean[] {false, true}) {
                FinanzPrognoseAnsicht v = new FinanzPrognoseAnsicht(leben, p, kredit);
                javafx.scene.Scene s = new javafx.scene.Scene(v, 1280, 820);
                s.getStylesheets().add(getClass().getResource("/studienplaner.css").toExternalForm());
                v.applyCss();
                v.layout();
                TabellenBild.speichern(v, kredit ? "runde8-kredite" : "runde8-vermoegen");
                assertThat(v.lookupAll(".mit-jetzt")).as("„heute“ über der Fläche").isNotEmpty();
            }
        });
    }

    /** Punkt 20 und 21: Stammdaten speichern; Größe und Geschlecht sind dieselben wie bei Körper, das Alter kommt aus dem Geburtsdatum. */
    @Test
    void stammdatenEineQuelleFuerKoerper() throws Exception {
        Long p = beispiel.anlegen().profilId();
        imFx(() -> {
            StammdatenAnsicht s = new StammdatenAnsicht(leben, p);
            javafx.scene.Scene szene = new javafx.scene.Scene(new javafx.scene.layout.StackPane(s), 1280, 820);
            szene.getStylesheets().add(getClass().getResource("/studienplaner.css").toExternalForm());
            s.geburtsdatum.setValue(LocalDate.of(2001, 6, 15));
            s.groesse.setText("181");
            s.geschlecht.setValue(LebenRechnung.Geschlecht.values()[0]);
            s.steuerklasse.setValue(1);
            s.beschaeftigung.setValue(de.studienplaner.service.Stammdaten.Beschaeftigung.WERKSTUDENT);
            s.kmArbeit.setText("12");
            s.homeoffice.setText("3");
            s.arbeitsTage.setText("2");
            assertThat(s.speichern()).as("Homeoffice größer als Arbeitstage: nicht gespeichert").isFalse();
            s.homeoffice.setText("1");
            s.brutto.setText("15000");
            assertThat(s.hatAenderungen()).isTrue();
            assertThat(s.speichern()).isTrue();
            assertThat(s.hatAenderungen()).isFalse();
            s.applyCss();
            s.layout();
            TabellenBild.speichern(s, "runde8-stammdaten");
        });
        de.studienplaner.service.Stammdaten d = leben.stammdaten(p);
        assertThat(d.beschaeftigung()).isEqualTo(de.studienplaner.service.Stammdaten.Beschaeftigung.WERKSTUDENT);
        assertThat(d.bruttoJahr()).isEqualTo(15_000);
        assertThat(leben.koerper(p).groesseCm()).as("eine Quelle mit Körper").isEqualTo(181);
        assertThat(leben.koerper(p).alter()).as("aus dem Geburtsdatum").isEqualTo(25);
    }

    /** Punkte 22 bis 24: Seite Steuern mit Konto und Jahr, Zuordnung lernt, PDF wird geschrieben. */
    @Test
    void steuernZeigtPostenLerntUndSchreibtPdf(@org.junit.jupiter.api.io.TempDir java.nio.file.Path ordner) throws Exception {
        Long p = beispiel.anlegen().profilId();
        leben.stammdatenSetzen(p, new de.studienplaner.service.Stammdaten(null, null, null, de.studienplaner.service.Stammdaten.Bundesland.HAMBURG,
                false, 1, null, null, null, null, true, de.studienplaner.service.Stammdaten.Studium.VOLLZEIT,
                de.studienplaner.service.Stammdaten.Studienart.ZWEIT, de.studienplaner.service.Stammdaten.Beschaeftigung.WERKSTUDENT, 18_000.0, null,
                10.0, 15.0, null, 3, 2, 1, 300.0, null));
        leben.buchungSpeichern(p, null, T.minusDays(10), new BigDecimal("80"), false, "Bildung", "Beispiel Buchhandlung Lehrbuch", false);
        Long laden = leben.buchungSpeichern(p, null, T.minusDays(12), new BigDecimal("650"), false, "Technik", "Beispieltechnik GmbH", false);
        imFx(() -> {
            FinanzSteuern s = new FinanzSteuern(leben, p);
            javafx.scene.Scene szene = new javafx.scene.Scene(s, 1280, 820);
            szene.getStylesheets().add(getClass().getResource("/studienplaner.css").toExternalForm());
            s.applyCss();
            s.layout();
            assertThat(s.jahrFuerTest().getValue()).isEqualTo(2026);
            assertThat(s.postenFuerTest().getItems()).extracting(z -> z.posten()).contains(de.studienplaner.service.SteuerRechnung.Posten.FACHLITERATUR,
                    de.studienplaner.service.SteuerRechnung.Posten.FAHRTEN, de.studienplaner.service.SteuerRechnung.Posten.HOMEOFFICE);
            assertThat(s.ergebnisFuerTest().erstattung()).isPresent();
            assertThat(texte(s)).anyMatch(t -> t.startsWith("Schätzung, keine Steuerberatung"));
            s.filterFuerTest().setValue(FinanzSteuern.ALLE);
            var technik = s.buchungenFuerTest().getItems().stream().filter(z -> z.buchung().id().equals(laden)).findFirst().orElseThrow();
            s.zuordnen(technik, de.studienplaner.service.SteuerRechnung.Posten.ARBEITSMITTEL);
        });
        imFx(() -> { });
        assertThat(leben.steuerBuchungen(p, 2026, null)).filteredOn(z -> z.buchung().id().equals(laden))
                .singleElement().satisfies(z -> {
                    assertThat(z.posten()).isEqualTo(de.studienplaner.service.SteuerRechnung.Posten.ARBEITSMITTEL);
                    assertThat(z.gelernt()).isTrue();
                });
        imFx(() -> {
            FinanzSteuern s = new FinanzSteuern(leben, p);
            javafx.scene.Scene szene = new javafx.scene.Scene(s, 1280, 820);
            szene.getStylesheets().add(getClass().getResource("/studienplaner.css").toExternalForm());
            s.applyCss();
            s.layout();
            assertThat(s.pdfNach(ordner.resolve("liste"))).isTrue();
            TabellenBild.speichern(s, "runde8-steuern");
        });
        assertThat(java.nio.file.Files.size(ordner.resolve("liste.pdf"))).isPositive();
    }

    /** Punkt 21: Job-Formular warnt aus den Stammdaten (Mindestlohn, Minijob-Grenze, 20 Stunden). */
    @Test
    void jobHinweiseAusDenStammdaten() throws Exception {
        assertThat(de.studienplaner.service.JobGrenzen.hinweise(de.studienplaner.service.Stammdaten.Beschaeftigung.MINIJOB, 2026,
                new BigDecimal("650"), new BigDecimal("14"), null)).singleElement().satisfies(h -> assertThat(h).contains("603,00 €"));
        assertThat(de.studienplaner.service.JobGrenzen.hinweise(de.studienplaner.service.Stammdaten.Beschaeftigung.WERKSTUDENT, 2026, null,
                new BigDecimal("12"), new BigDecimal("25"))).hasSize(2);
        imFx(() -> {
            VerguetungFelder v = new VerguetungFelder(true, () -> { });
            v.grenzenSetzen(de.studienplaner.service.Stammdaten.Beschaeftigung.MINIJOB, 2026);
            v.setzen(de.studienplaner.model.Verguetung.LOHN, null, new BigDecimal("12.00"), null, null, null, null, null);
            assertThat(v.grenzeFuerTest().isVisible()).isTrue();
            assertThat(v.grenzeFuerTest().getText()).contains("Mindestlohn");
        });
    }

    /** Punkte 5 und 6: Zahnrad im Kopf „Auf einen Blick“, Karten füllen jede Zeile. */
    @Test
    void uebersichtMitZahnradUndOhneLuecken() throws Exception {
        Long p = beispiel.anlegen().profilId();
        assertThat(LifestyleUebersicht.zeilen(6)).containsExactly(3, 3);
        assertThat(LifestyleUebersicht.zeilen(5)).containsExactly(3, 2);
        assertThat(LifestyleUebersicht.zeilen(8)).containsExactly(4, 4);
        assertThat(LifestyleUebersicht.zeilen(3)).containsExactly(3);
        assertThat(LifestyleUebersicht.zeilen(11)).containsExactly(4, 4);
        lifestyle.grenzenSetzen(p, new de.studienplaner.service.LifestyleKennzahlen.Grenzen(6, 9, 9000,
                de.studienplaner.service.LifestyleKennzahlen.Richtung.ABNEHMEN, 3, 20));
        imFx(() -> {
            LifestyleUebersicht u = new LifestyleUebersicht(leben, lifestyle, p, z -> { });
            assertThat(u.zahnradFuerTest()).isNotNull();
            // Runde 10 (Anforderung geändert): das Zahnrad ist ein Knopf mit Text
            assertThat(u.zahnradFuerTest().getText()).isEqualTo("⚙ Ziele");
            GrenzenFenster g = GrenzenFenster.fuerTest(lifestyle, p, () -> { });
            assertThat(g.schritte.getText()).isEqualTo("9000");
            g.schlafAb.setText("10");
            assertThat(g.speichern()).as("ab größer als bis: nicht gespeichert").isFalse();
            g.schlafAb.setText("7,5");
            assertThat(g.hatAenderungen()).isTrue();
        });
        assertThat(lifestyle.grenzen(p).schritteZiel()).isEqualTo(9000);
    }
}
