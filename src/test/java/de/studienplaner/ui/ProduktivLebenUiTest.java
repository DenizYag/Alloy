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
import de.studienplaner.service.MaterialplanService;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.ModulbereichService;
import de.studienplaner.service.NachholenService;
import de.studienplaner.service.ProduktivService;
import de.studienplaner.service.StudiengangService;
import de.studienplaner.service.TrainingImport;
import de.studienplaner.service.WidgetService;
import javafx.application.Platform;
import javafx.scene.Node;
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
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.function.Supplier;

import static de.studienplaner.ui.ImportAblaufTest.imFx;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Blöcke G und H in der Oberfläche mit dem Beispielprofil und erfundenen Werten (Heute 13.11.2026): jede neue Seite leer und mit Daten bei
 * 1280 x 820 ohne „…“ und ohne Scrollen der ganzen Seite (Bilder in target/bilder), Hinweis „Keine medizinische Beratung“ auf den
 * Gesundheitsseiten, Lern-Timer in Seite und Widget mit demselben Zustand, Widget mit Messung von CPU und Speicher im Leerlauf.
 */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({BeispielProfil.class, ProduktivService.class, LernTimerService.class, LebenService.class, de.studienplaner.service.LifestyleService.class, WidgetService.class, MaterialplanService.class,
        NachholenService.class, LernplanService.class, EntwurfService.class, KalenderService.class, JobService.class, ModulService.class,
        FehlversuchService.class, StudiengangService.class, KlausurService.class, EinstellungService.class, ModulbereichService.class,
        ProduktivLebenUiTest.Uhr.class})
@Tag("ui")
class ProduktivLebenUiTest {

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
            return Clock.fixed(Instant.parse("2026-11-13T10:00:00Z"), ZoneId.of("UTC"));
        }
    }

    private static final LocalDate T = LocalDate.of(2026, 11, 13);

    @Autowired
    private BeispielProfil beispiel;
    @Autowired
    private ProduktivService produktiv;
    @Autowired
    private LernTimerService timerDienst;
    @Autowired
    private LebenService leben;
    @Autowired
    private WidgetService widgetDienst;
    @Autowired
    private de.studienplaner.service.LifestyleService lifestyle;
    @Autowired
    private ModulService module;

    private static void seite(String name, Node seite) {
        SeitenPruefung.Mass m = SeitenPruefung.pruefeOhneGesamtScroll(name, seite);
        assertThat(m.gekuerzt()).as(name + ": nichts mit „…“").isEmpty();
        TabellenBild.speichern(seite, name);
    }

    /** Die echte Lifestyle-Seite beim Reiter des Ziels (wie in der App). */
    private ReiterSeite lifestyle(Long p, de.studienplaner.service.Navigationsziel ziel) {
        return LifestyleSeite.bauen(leben, lifestyle, p, ziel, () -> null, z -> { }, z -> { });
    }

    /** Der innerste gezeigte Inhalt (durch alle Reiter). */
    private static Node innen(ReiterSeite s) {
        return s.inhalt() instanceof ReiterSeite u ? innen(u) : s.inhalt();
    }

    private static boolean enthaeltText(Node wurzel, String text) {
        return wurzel.lookupAll(".label").stream().anyMatch(n -> n instanceof javafx.scene.control.Labeled l && l.getText() != null
                && l.getText().contains(text));
    }

    @Test
    void kraftErsterEintragVonHandOhneImportfensterUndDatumGehtMit() throws Exception {
        Long p = beispiel.anlegen().profilId();
        imFx(() -> {
            FitnessAnsicht f = new FitnessAnsicht(leben, p, () -> null);
            int fensterVorher = javafx.stage.Window.getWindows().size();
            f.mitteFuerTest().lookupAll(".button").stream().map(b -> (javafx.scene.control.Button) b)
                    .filter(b -> LebenBausteine.ERSTER_EINTRAG.equals(b.getText())).findFirst().orElseThrow().fire();
            assertThat(javafx.stage.Window.getWindows()).as("„Ersten Eintrag anlegen“ öffnet kein Import-Fenster").hasSize(fensterVorher);
            f.neueUebungFuerTest().getEditor().setText("Beispielübung");
            f.zahlenFuerTest()[0].setText("40");
            f.zahlenFuerTest()[1].setText("10");
            f.zahlenFuerTest()[2].setText("3");
            assertThat(f.speichern()).isTrue();
            assertThat(f.uebungFuerTest().getValue()).isEqualTo("Beispielübung");
            assertThat(f.hatAenderungen()).as("nach dem Speichern fragt der Reiterwechsel nicht nach Verwerfen").isFalse();
            f.zahlenFuerTest()[0].setText("42,5");
            assertThat(f.hatAenderungen()).as("ein neuer, nicht gespeicherter Satz zählt").isTrue();
        });
        assertThat(leben.saetze(p)).singleElement().extracting(LebenRechnung.Satz::saetze).isEqualTo(3);
        imFx(() -> {
            LocalDate[] heute = {T};
            javafx.scene.control.DatePicker d = new javafx.scene.control.DatePicker();
            HeuteDatum.einrichten(d, () -> heute[0]);
            heute[0] = T.plusDays(1);
            HeuteDatum.auffrischen(d, () -> heute[0]);
            assertThat(d.getValue()).as("nach Mitternacht zeigt das Feld den neuen Tag").isEqualTo(T.plusDays(1));
            d.setValue(T.minusDays(5));
            heute[0] = T.plusDays(2);
            HeuteDatum.auffrischen(d, () -> heute[0]);
            assertThat(d.getValue()).as("ein selbst gewähltes Datum bleibt").isEqualTo(T.minusDays(5));
        });
    }

    @Test
    void lifestyleUebersichtErnaehrungSchritteKoerperMitErfundenenWerten() throws Exception {
        Long p = beispiel.anlegen().profilId();
        imFx(() -> {
            ReiterSeite leer = lifestyle(p, de.studienplaner.service.Navigationsziel.LIFESTYLE);
            seite("lifestyle-uebersicht-leer", leer);
            assertThat(((LifestyleUebersicht) leer.inhalt()).kartenFuerTest().getChildren()).hasSize(8);
            ReiterSeite ernaehrung = lifestyle(p, de.studienplaner.service.Navigationsziel.ERNAEHRUNG);
            assertThat(innen(ernaehrung)).isInstanceOf(ErnaehrungAnsicht.class);
            seite("lifestyle-ernaehrung-leer", ernaehrung);
        });
        // erfundene Werte: Körper, Gewicht über vier Wochen, Essen, Schritte
        leben.koerperSetzen(p, new LebenService.Koerper(180, 30, LebenRechnung.Geschlecht.MAENNLICH, null));
        for (int i = 28; i >= 0; i -= 7) {
            leben.gewichtSpeichern(p, null, T.minusDays(i), 80 - (28 - i) / 14.0);
        }
        leben.zielgewichtSetzen(p, 75.0);
        lifestyle.masseSetzen(p, new de.studienplaner.service.LifestyleService.Masse(null, 85.0, 38.0, null));
        lifestyle.zielSetzen(p, de.studienplaner.service.Ernaehrung.Ziel.ABNEHMEN, 0.5);
        for (int i = 0; i < 5; i++) {
            lifestyle.essenSpeichern(p, null, T.minusDays(i), "Beispielfrühstück", 450, 20.0, 60.0, 12.0);
            lifestyle.essenSpeichern(p, null, T.minusDays(i), "Beispielmittag", 800 + i * 50, null, null, null);
            lifestyle.schritteSpeichern(p, T.minusDays(i), 6000 + i * 1000);
        }
        leben.schlafSpeichern(p, null, T.minusDays(1), LocalTime.of(23, 30), LocalTime.of(6, 30), 4);
        for (int i = 0; i < 4; i++) {
            leben.importMerken(p, "Laufen", (i + 1) + " neu");
            leben.importMerken(p, "Kontoauszug", "12 neu, 3 schon vorhanden");
        }
        leben.importMerken(p, "Apple Health", "Apple Health übernommen. Schritte: 5 Tage, Gewicht: 97 Werte, Schlaf: 30 Nächte, Ernährung: keine Daten.");
        leben.importMerken(p, "Training", "400 neu");
        imFx(() -> {
            ReiterSeite uebersicht = lifestyle(p, de.studienplaner.service.Navigationsziel.LIFESTYLE);
            seite("lifestyle-uebersicht", uebersicht);
            LifestyleUebersicht u = (LifestyleUebersicht) uebersicht.inhalt();
            assertThat(enthaeltText(u, "Ziel 75,0 kg etwa im")).as("Prognose zum Zielgewicht").isTrue();
            ReiterSeite gewicht = lifestyle(p, de.studienplaner.service.Navigationsziel.ERNAEHRUNG);
            ErnaehrungAnsicht e = (ErnaehrungAnsicht) innen(gewicht);
            seite("lifestyle-ernaehrung", gewicht);
            assertThat(e.tabelleFuerTest().getItems()).hasSize(2);
            assertThat(e.zielTextFuerTest().getText()).startsWith("Tagesziel: ");
            // eine Vorlage übernimmt die Kalorien
            e.nameFuerTest().setValue("Beispielfrühstück");
            assertThat(e.kcalFuerTest().getText()).isEqualTo("450");
            assertThat(e.verlassenErlaubtOhneFrageFuerTest()).as("mit Eingaben fragt der Reiterwechsel nach").isFalse();
            e.nameFuerTest().getEditor().clear();
            e.kcalFuerTest().clear();
            ((ReiterSeite) gewicht.inhalt()).waehlen(1);
            KoerperAnsicht k = (KoerperAnsicht) innen(gewicht);
            seite("lifestyle-koerper", gewicht);
            assertThat(enthaeltText(k.ergebnisFuerTest(), "US-Navy")).as("Körperfett aus dem Maßband").isTrue();
            ReiterSeite sport = lifestyle(p, de.studienplaner.service.Navigationsziel.FITNESS);
            ((ReiterSeite) sport.inhalt()).waehlen(2);
            SchritteAnsicht schritte = (SchritteAnsicht) innen(sport);
            seite("lifestyle-schritte", sport);
            assertThat(schritte.tabelleFuerTest().getItems()).hasSize(5);
        });
    }

    @Test
    void lebenSeitenLeerUndMitDatenOhneAbschneiden() throws Exception {
        Long p = beispiel.anlegen().profilId();
        Node[] s = new Node[5];
        imFx(() -> {
            s[0] = new GewichtAnsicht(leben, lifestyle, p);
            s[1] = new SchlafAnsicht(leben, lifestyle, p);
            s[2] = new FitnessAnsicht(leben, p, () -> null);
            s[3] = new KoerperAnsicht(leben, lifestyle, p, () -> { });
            s[4] = new FinanzAnsicht(leben, p);
            String[] namen = {"leben-gewicht-leer", "leben-schlaf-leer", "leben-fitness-leer", "leben-koerper-leer", "leben-finanzen-leer"};
            for (int i = 0; i < 5; i++) {
                seite(namen[i], s[i]);
                assertThat(enthaeltText(s[i], LebenBausteine.ERSTER_EINTRAG) || s[i].lookupAll(".button").stream()
                        .anyMatch(b -> LebenBausteine.ERSTER_EINTRAG.equals(((javafx.scene.control.Button) b).getText())))
                        .as(namen[i] + ": Leerzustand mit Knopf").isTrue();
            }
            for (int i = 0; i < 4; i++) {
                assertThat(enthaeltText(s[i], "Keine medizinische Beratung")).as(namen[i] + ": Hinweis").isTrue();
            }
        });
        // erfundene Werte
        for (int i = 20; i >= 0; i -= 2) {
            leben.gewichtSpeichern(p, null, T.minusDays(i), 75 - i * 0.1);
            leben.schlafSpeichern(p, null, T.minusDays(i), LocalTime.of(23, 10 + i), LocalTime.of(7, 0), 3);
        }
        leben.zielgewichtSetzen(p, 72.0);
        TrainingImport.Tabelle t = TrainingImport.lesen("Datum;Übung;Gewicht;Wdh\n02.11.2026;Kniebeuge;80;5\n09.11.2026;Kniebeuge;82,5;5\n09.11.2026;Rudern;50;10\n");
        leben.importieren(p, TrainingImport.umsetzen(t, TrainingImport.vorschlag(t.kopf())).eintraege());
        leben.koerperSetzen(p, new LebenService.Koerper(175, 25, LebenRechnung.Geschlecht.WEIBLICH, LebenRechnung.Aktivitaet.LEICHT));
        leben.buchungSpeichern(p, null, T, new BigDecimal("12.50"), false, "Essen", "Mensa", false);
        leben.buchungSpeichern(p, null, T.minusMonths(1), new BigDecimal("450"), false, "Miete", null, true);
        leben.buchungSpeichern(p, null, T.withDayOfMonth(1), new BigDecimal("900"), true, "Job", null, true);
        imFx(() -> {
            seite("leben-gewicht", new GewichtAnsicht(leben, lifestyle, p));
            seite("leben-schlaf", new SchlafAnsicht(leben, lifestyle, p));
            seite("leben-fitness", new FitnessAnsicht(leben, p, () -> null));
            KoerperAnsicht k = new KoerperAnsicht(leben, lifestyle, p, () -> { });
            seite("leben-koerper", k);
            assertThat(enthaeltText(k.ergebnisFuerTest(), "kcal am Tag")).isTrue();
            FinanzAnsicht f = new FinanzAnsicht(leben, p);
            seite("leben-finanzen", f);
            assertThat(f.tabelleFuerTest().getItems()).hasSize(3); // Miete wiederkehrend, Lohn, Essen
        });
    }

    @Test
    void laufenLeerMitDatenVergleichUndUnmoeglichesTempo() throws Exception {
        Long p = beispiel.anlegen().profilId();
        imFx(() -> {
            ReiterSeite sport = lifestyle(p, de.studienplaner.service.Navigationsziel.FITNESS);
            ((ReiterSeite) sport.inhalt()).waehlen(1);
            LaufAnsicht leer = (LaufAnsicht) innen(sport);
            seite("leben-laufen-leer", sport);
            assertThat(leer.lookupAll(".button").stream().anyMatch(b -> LebenBausteine.ERSTER_EINTRAG.equals(((javafx.scene.control.Button) b).getText())))
                    .as("Leerzustand mit Knopf").isTrue();
        });
        // erfundene Läufe: erst langsamer, dann schneller
        int[] sekunden = {1650, 1640, 1620, 1590, 1560, 1530};
        for (int i = 0; i < sekunden.length; i++) {
            leben.laufSpeichern(p, null, T.minusDays(50 - i * 10L), 5, sekunden[i]);
        }
        leben.laufSpeichern(p, null, T.minusDays(2), 10, 3200);
        imFx(() -> {
            ReiterSeite seite = lifestyle(p, de.studienplaner.service.Navigationsziel.FITNESS);
            ((ReiterSeite) seite.inhalt()).waehlen(1);
            LaufAnsicht l = (LaufAnsicht) innen(seite);
            seite("leben-laufen", seite);
            assertThat(enthaeltText(l, "Du wirst schneller")).as("Entwicklung in einem Satz").isTrue();
            assertThat(l.tabelleFuerTest().getItems()).hasSize(7);
            // Runde 7: Klick auf „Datum“ sortiert nach dem Datum, nicht nach dem Text („10.10.“ vor „30.09.“ wäre falsch)
            javafx.scene.control.TableColumn<de.studienplaner.service.LebenService.LaufZeile, ?> datumSpalte = l.tabelleFuerTest().getColumns().get(0);
            datumSpalte.setSortType(javafx.scene.control.TableColumn.SortType.ASCENDING);
            l.tabelleFuerTest().getSortOrder().setAll(List.of(datumSpalte));
            l.tabelleFuerTest().sort();
            assertThat(l.tabelleFuerTest().getItems()).extracting(de.studienplaner.service.LebenService.LaufZeile::datum).isSorted();
            datumSpalte = l.tabelleFuerTest().getColumns().get(1);
            l.tabelleFuerTest().getSortOrder().setAll(List.of(datumSpalte));
            l.tabelleFuerTest().sort();
            assertThat(l.tabelleFuerTest().getItems().getLast().km()).as("10 km nach den 5 km (Zahl, nicht Text)").isEqualTo(10.0);
            l.tabelleFuerTest().getSortOrder().clear();
            // unmögliches Tempo wird nicht gespeichert, ein gültiger Lauf schon
            l.kmFuerTest().setText("5");
            l.zeitFuerTest().setText("8:00");
            assertThat(l.speichern()).isFalse();
            l.zeitFuerTest().setText("25:00");
            assertThat(l.tempoFuerTest().getText()).isEqualTo("Tempo: 5:00 min/km");
            assertThat(l.speichern()).isTrue();
            assertThat(l.hatAenderungen()).isFalse();
        });
        assertThat(leben.laeufe(p)).hasSize(8);
    }

    @Test
    void finanzPrognoseKrediteMitZusatzUndVermoegensaufbau() throws Exception {
        Long p = beispiel.anlegen().profilId();
        imFx(() -> {
            ReiterSeite finanzen = lifestyle(p, de.studienplaner.service.Navigationsziel.FINANZEN);
            ((ReiterSeite) finanzen.inhalt()).waehlen(3); // Runde 8: Steuern an Stelle 2
            FinanzPrognoseAnsicht leer = (FinanzPrognoseAnsicht) innen(finanzen);
            seite("leben-kredite-leer", finanzen);
            // eine Rate unter den Zinsen wird nicht gespeichert; mit gültiger Rate steht der Satz zum ersten Monat da
            leer.feldFuerTest("name").setText("Beispielkredit");
            leer.feldFuerTest("betrag").setText("10.000");
            leer.feldFuerTest("zins").setText("6");
            leer.feldFuerTest("rate").setText("40");
            assertThat(leer.speichern()).isFalse();
            leer.feldFuerTest("rate").setText("500");
            assertThat(leer.liveFuerTest().getText()).isEqualTo("Im ersten Monat: 50,00 € Zinsen, 450,00 € Tilgung.");
            assertThat(leer.speichern()).isTrue();
            assertThat(leer.hatAenderungen()).isFalse();
        });
        leben.planSpeichern(p, null, LebenService.KREDIT, "Beispielauto", 5000.0, 0, 2, 100);
        leben.planSpeichern(p, null, LebenService.SPARPLAN, "Beispielrad", 1200.0, 0, 0, 100);
        leben.planSpeichern(p, null, LebenService.SPARPLAN, "Beispieldepot", null, 1000, 5, 50);
        imFx(() -> {
            ReiterSeite seite = lifestyle(p, de.studienplaner.service.Navigationsziel.FINANZEN);
            ReiterSeite unter = (ReiterSeite) seite.inhalt();
            unter.waehlen(3); // 0 Einnahmen und Ausgaben, 1 Auswertung, 2 Steuern (Runde 8), 3 Kredite, 4 Vermögensaufbau
            FinanzPrognoseAnsicht kredite = (FinanzPrognoseAnsicht) innen(seite);
            assertThat(kredite.tabelleFuerTest().getItems()).hasSize(2);
            assertThat(kredite.ergebnis(kredite.tabelleFuerTest().getItems().get(0))).startsWith("Getilgt in 1 Jahr 10 Monaten (September 2028), Zinsen ");
            kredite.feldFuerTest("extra").setText("200");
            kredite.extraSpeichernFuerTest();
            // Runde 9 (E1, Anforderung geändert): das grüne Feld in Zeilen, Ergebnis zuerst („Schuldenfrei im …“)
            assertThat(kredite.lookupAll(".satz-ergebnis .satz-text").stream().map(n -> ((javafx.scene.text.Text) n).getText()))
                    .as("Satz zum Zusatzbetrag").contains("Schuldenfrei im ");
            seite("leben-kredite", seite);
            // Runde 7, G3: das Ende JEDER Linie ist markiert (vorher nur die orange), und der Punkt steht mit Monat und Jahr im Text
            javafx.scene.chart.LineChart<?, ?> kurve = (javafx.scene.chart.LineChart<?, ?>) kredite.lookupAll(".leben-diagramm").iterator().next();
            for (javafx.scene.chart.XYChart.Series<?, ?> reihe : kurve.getData()) {
                Node ende = reihe.getData().getLast().getNode();
                assertThat(ende.getStyleClass()).as(reihe.getName()).contains("linien-ende");
                assertThat(ende.isVisible()).as(reihe.getName() + " sichtbar").isTrue();
                assertThat(ende.getOpacity()).as(reihe.getName()).isEqualTo(1.0);
            }
            assertThat(LebenBausteine.zeigerText((javafx.scene.chart.XYChart.Data<Number, Number>) kurve.getData().getFirst().getData().getLast()))
                    .matches("[A-ZÄÖÜ][a-zä]+ 20\\d\\d: 0,00 € Restschuld");
            // Runde 6, Punkt 21: ein einzelner Kredit; die Kacheln rechnen nur für ihn
            assertThat(kredite.kreditWahlFuerTest().getItems()).contains(FinanzPrognoseAnsicht.ALLE_KREDITE, "Beispielauto");
            kredite.kreditWahlFuerTest().setValue("Beispielauto");
            kredite.neuLaden();
            assertThat(enthaeltText(kredite, "1 Kredit")).as("Auswahl: ein Kredit").isTrue();
            assertThat(kredite.kreditWahlFuerTest().getValue()).isEqualTo("Beispielauto");
            assertThat(enthaeltText(kredite.empfehlungFuerTest(), "Importiere Kontoauszüge")).as("ohne Kontodaten keine Zahl").isTrue();
            unter.waehlen(4);
            FinanzPrognoseAnsicht vermoegen = (FinanzPrognoseAnsicht) innen(seite);
            assertThat(vermoegen.ergebnis(vermoegen.tabelleFuerTest().getItems().get(0))).startsWith("Erreicht in 1 Jahr (November 2027)");
            assertThat(vermoegen.ergebnis(vermoegen.tabelleFuerTest().getItems().get(1))).startsWith("Nach 1 Jahr ");
            seite("leben-vermoegen", seite);
            assertThat(vermoegen.horizontFuerTest().getValue()).as("ein Plan ohne Ziel: kein „Zielbetrag erreicht“")
                    .isNotEqualTo(de.studienplaner.service.FinanzPrognose.Horizont.ZIEL);
            // Runde 7, H1: ein Plan mit Ziel: der Zeitraum springt auf „Zielbetrag erreicht“, die Kachel sagt wann
            vermoegen.planWahlFuerTest().setValue("Beispielrad");
            vermoegen.neuLaden();
            assertThat(vermoegen.horizontFuerTest().getValue()).isEqualTo(de.studienplaner.service.FinanzPrognose.Horizont.ZIEL);
            assertThat(enthaeltText(vermoegen, "ZIEL ERREICHT")).isTrue(); // Kacheltitel stehen groß
            assertThat(enthaeltText(vermoegen, "IN 10 JAHREN")).isFalse();
            seite("leben-vermoegen-ziel", seite);
            // Runde 6, Punkt 24: ein Sparplan allein; „Heute“ ist dann nur sein Startvermögen
            vermoegen.planWahlFuerTest().setValue("Beispieldepot");
            vermoegen.neuLaden();
            assertThat(vermoegen.planWahlFuerTest().getValue()).isEqualTo("Beispieldepot");
            assertThat(enthaeltText(vermoegen, "1.000,00 €")).as("Startvermögen des Depots").isTrue();
            assertThat(vermoegen.kontoWahlFuerTest().getItems()).as("ohne Kontoauszüge nur „Alle Konten“")
                    .containsExactly(FinanzPrognoseAnsicht.ALLE_KONTEN);
        });
        assertThat(leben.kreditExtra(p)).isEqualTo(200.0);
        assertThat(FinanzPrognoseAnsicht.zahl("8.000")).contains(8000.0);
        assertThat(FinanzPrognoseAnsicht.zahl("1.234,50")).contains(1234.5);
        assertThat(FinanzPrognoseAnsicht.zahl("4,5")).contains(4.5);
        assertThat(FinanzPrognoseAnsicht.zahl("abc")).isEmpty();
    }

    @Test
    void auswertungZeitraumWechselnVermehrtKeineSpalten() throws Exception {
        Long p = beispiel.anlegen().profilId();
        for (int m = 1; m <= 4; m++) {
            leben.buchungSpeichern(p, null, LocalDate.of(2026, m, 3), new BigDecimal("9.99"), false, "Abos", "Beispielabo", false);
        }
        leben.buchungSpeichern(p, null, LocalDate.of(2025, 12, 3), new BigDecimal("9.99"), false, "Abos", "Beispielabo", false);
        imFx(() -> {
            FinanzAuswertung a = new FinanzAuswertung(leben, p);
            new javafx.scene.Scene(a, 1280, 820);
            a.applyCss();
            a.layout();
            int spalten = a.wiederkehrendFuerTest().getColumns().size();
            a.zeitraumFuerTest().getSelectionModel().select("2026");
            a.zeitraumFuerTest().getSelectionModel().select(FinanzAuswertung.LETZTE_12);
            assertThat(a.wiederkehrendFuerTest().getColumns()).as("Filterwechsel baut die Spalten nicht neu an").hasSize(spalten);
            // Runde 6, Punkt 16: Striche der x-Achse liegen auf ganzen Monaten (genau unter den Punkten), Tooltip ein Satz
            javafx.scene.chart.NumberAxis x = (javafx.scene.chart.NumberAxis) a.diagrammFuerTest().getXAxis();
            assertThat(x.getLowerBound() % 1).isZero();
            assertThat(x.getTickUnit() % 1).isZero();
            javafx.scene.chart.XYChart.Data<Number, Number> erster = a.diagrammFuerTest().getData().get(0).getData().get(0);
            assertThat(LebenBausteine.zeigerText(erster)).matches("[A-ZÄÖÜ][a-zäöü]+ \\d{4}: [−+]?[\\d.,]+ € Bilanz");
            seite("leben-finanzen-auswertung", a);
        });
    }

    @Test
    void fixkostenZiehenBuendelnOhneNamenFehlerUndBuendelInDerTabelle() throws Exception {
        // Runde 7, Punkt F3: erfundene Zahlungen; zwei Posten beim selben Empfänger werden „Katzenfutter (2)“
        Long p = beispiel.anlegen().profilId();
        leben.kontoauszugImportieren(p, "Beispielkonto", de.studienplaner.service.KontoauszugLeser.lesen(String.join("\n",
                "Buchungstag;Verwendungszweck;Betrag", "03.10.2026;Lastschrift Beispielladen Futter;-25,00",
                "04.10.2026;Lastschrift Beispielladen Streu;-15,00", "05.11.2026;Kartenzahlung Beispielkino;-12,00")).buchungen());
        leben.buchungen(p).stream().filter(b -> b.notiz().contains("Beispielladen")).forEach(b -> leben.fixSetzen(p, b.id(), true));
        imFx(() -> {
            FinanzAuswertung a = new FinanzAuswertung(leben, p);
            new javafx.scene.Scene(a, 1280, 820);
            a.applyCss();
            a.layout();
            assertThat(a.wiederkehrendFuerTest().getColumns().get(0).getText()).isEqualTo("Name");
            FixkostenFenster f = a.fixkostenFuerTest(null);
            assertThat(f.tabelleFuerTest().getItems()).hasSize(2);
            assertThat(enthaeltText(f.empfohlenFuerTest(), "ähnlicher Tag")).as("Vorschlag: gleicher Empfänger, ähnlicher Tag").isTrue();
            // Runde 9 (D2, Anforderung geändert): Ziehen legt das Bündel sofort an („Bündel (1)“, monatlich), umbenannt wird per Klick
            f.ziehen(f.tabelleFuerTest().getItems().get(0), f.tabelleFuerTest().getItems().get(1));
            UmbenennEtikett name = f.nameFuerTest("Bündel (1)");
            name.beginnen();
            name.feldFuerTest().setText("Katzenfutter");
            name.fertig(true);
            assertThat(enthaeltText(f.buendelFuerTest(), "Katzenfutter")).isTrue();
            assertThat(enthaeltText(f.buendelFuerTest(), "Bündel · 2 Posten")).isTrue();
            assertThat(enthaeltText(f.buendelFuerTest(), "40,00 €")).isTrue();
            assertThat(f.tabelleFuerTest().getItems()).isEmpty();
            f.schliessenFuerTest();
            assertThat(a.wiederkehrendFuerTest().getItems()).extracting(de.studienplaner.service.FinanzMuster.Wiederkehrend::name)
                    .contains("Katzenfutter");
            seite("leben-finanzen-auswertung-fix", a);
        });
    }

    @Test
    void gewichtUngewoehnlichZeigtHinweisUnmoeglichSperrtSpeichern() throws Exception {
        Long p = beispiel.anlegen().profilId();
        leben.gewichtSpeichern(p, null, T.minusDays(1), 70);
        imFx(() -> {
            GewichtAnsicht g = new GewichtAnsicht(leben, lifestyle, p);
            g.kgFuerTest().setText("74,5");
            assertThat(g.hinweisFuerTest().isVisible()).as("mehr als 3 kg: Hinweis").isTrue();
            g.kgFuerTest().setText("25");
            assertThat(g.speichern()).as("unmöglich: nichts gespeichert").isFalse();
            g.kgFuerTest().setText("70,4");
            assertThat(g.speichern()).isTrue();
        });
        assertThat(leben.gewichte(p)).hasSize(2);
    }

    @Test
    void widgetReiterZiehenOrdnetVorschauFolgtUndAusgeschalteteBereicheFehlen() throws Exception {
        Long p = beispiel.anlegen().profilId();
        TimerSteuerung t = new TimerSteuerung(timerDienst);
        java.util.function.Function<java.util.List<de.studienplaner.service.WidgetRegeln.Inhalt>, Node> vorschau =
                inhalte -> WidgetFenster.vorschau(inhalte, p, widgetDienst, produktiv, t, () -> p);
        imFx(() -> {
            WidgetAbschnitt a = new WidgetAbschnitt(widgetDienst, vorschau, () -> { });
            javafx.scene.layout.VBox seite = new javafx.scene.layout.VBox(a);
            seite.setPadding(new javafx.geometry.Insets(15));
            seite("optionen-widget", seite);
            // Runde 9 (7b, Anforderung geändert): nur noch der Timer
            assertThat(a.listeFuerTest().getChildren()).as("nur der Timer").hasSize(1);
            assertThat(a.listeFuerTest().getChildren().get(0).getUserData()).isEqualTo(de.studienplaner.service.WidgetRegeln.Inhalt.TIMER);
        });
        de.studienplaner.service.AppBereiche.ausSetzen(java.util.Set.of("PRODUKTIVITAET"));
        try {
            imFx(() -> {
                WidgetAbschnitt a = new WidgetAbschnitt(widgetDienst, vorschau, () -> { });
                assertThat(a.listeFuerTest().getChildren()).as("Runde 9: der Timer fehlt mit dem Bereich").isEmpty();
            });
        } finally {
            de.studienplaner.service.AppBereiche.ausSetzen(java.util.Set.of());
        }
    }

    @Test
    void notizenAusTxtDateienUndExportAlsTxt(@org.junit.jupiter.api.io.TempDir java.nio.file.Path ordner) throws Exception {
        Long p = beispiel.anlegen().profilId();
        java.nio.file.Path rein = java.nio.file.Files.createDirectories(ordner.resolve("rein"));
        java.nio.file.Path raus = java.nio.file.Files.createDirectories(ordner.resolve("raus"));
        java.nio.file.Path txt = java.nio.file.Files.writeString(rein.resolve("Beispielnotiz Grüße.txt"), "Erfundener Inhalt äöü");
        java.nio.file.Path bild = java.nio.file.Files.write(rein.resolve("bild.png"), new byte[] {1, 2, 3});
        int[] neu = new int[1];
        imFx(() -> {
            NotizenAnsicht n = new NotizenAnsicht(produktiv, p, module.alleModule(p), module.anzeigeNamen(p));
            neu[0] = n.importieren(List.of(txt.toFile(), bild.toFile()));
        });
        assertThat(neu[0]).isEqualTo(1);
        List<de.studienplaner.service.ProduktivService.NotizZeile> notizen = produktiv.notizen(p, "Grüße");
        assertThat(notizen).singleElement().satisfies(z -> assertThat(z.text()).isEqualTo("Erfundener Inhalt äöü"));
        assertThat(NotizenAnsicht.exportieren(notizen, raus)).isEqualTo(1);
        assertThat(NotizenAnsicht.exportieren(notizen, raus)).as("vorhandene Dateien bleiben, die zweite heißt (2)").isEqualTo(1);
        assertThat(java.nio.file.Files.readString(raus.resolve("Beispielnotiz Grüße.txt"))).isEqualTo("Erfundener Inhalt äöü");
        assertThat(raus.resolve("Beispielnotiz Grüße (2).txt")).exists();
    }

    @Test
    void kontoauszugImportierenUndNachKontoFiltern(@org.junit.jupiter.api.io.TempDir java.nio.file.Path ordner) throws Exception {
        Long p = beispiel.anlegen().profilId();
        java.nio.file.Path csv = java.nio.file.Files.writeString(ordner.resolve("auszug.csv"), String.join("\n",
                "Kontonummer;DE00 0000;", "", "Buchungstag;Beguenstigter/Zahlungspflichtiger;Verwendungszweck;Betrag (EUR)",
                "02.11.2026;Beispiel Vermieter;Miete November;-450,00", "05.11.2026;Beispiel Mensa;Mittagessen;-32,10",
                "01.11.2026;Beispiel GmbH;Gehalt;1.200,00"));
        imFx(() -> {
            FinanzAnsicht f = new FinanzAnsicht(leben, p);
            f.importieren(List.of(csv.toFile()), frage -> java.util.Optional.of("Mein Konto"));
            assertThat(f.tabelleFuerTest().getItems()).hasSize(3);
            seite("leben-finanzen-konto", f);
        });
        assertThat(leben.konten(p)).containsExactly("Mein Konto");
        assertThat(leben.buchungen(p, "Mein Konto")).extracting(LebenRechnung.Buchung::rubrik).contains("Miete", "Essen", "Job");
    }

    @Test
    void laeufeAusGpxImportierenUndStreckeZeigen(@org.junit.jupiter.api.io.TempDir java.nio.file.Path ordner) throws Exception {
        Long p = beispiel.anlegen().profilId();
        // erfundene Runde am Äquator (kein echter Ort): ein Quadrat von etwa 1 km Kantenlänge, 5 Minuten je Kante
        double[][] ecken = {{0, 0}, {0, 0.009}, {0.009, 0.009}, {0.009, 0}, {0, 0}};
        StringBuilder gpx = new StringBuilder("<gpx><trk><trkseg>");
        for (int i = 0; i < ecken.length; i++) {
            gpx.append("<trkpt lat=\"").append(ecken[i][0]).append("\" lon=\"").append(ecken[i][1]).append("\"><time>2026-11-12T18:")
                    .append(String.format("%02d", i * 5)).append(":00Z</time></trkpt>");
        }
        gpx.append("</trkseg></trk></gpx>");
        java.nio.file.Path datei = java.nio.file.Files.writeString(ordner.resolve("runde.gpx"), gpx);
        leben.karteSetzen(p, false); // Runde 6: die Karte ist sonst an; der Test bleibt ohne Netz und prüft die Linie
        imFx(() -> {
            ReiterSeite sport = lifestyle(p, de.studienplaner.service.Navigationsziel.FITNESS);
            ((ReiterSeite) sport.inhalt()).waehlen(1);
            LaufAnsicht l = (LaufAnsicht) innen(sport);
            l.importieren(List.of(datei.toFile()));
            l.importieren(List.of(datei.toFile()));
            assertThat(l.tabelleFuerTest().getItems()).as("zweimal importiert, einmal da").hasSize(1);
            l.tabelleFuerTest().getSelectionModel().select(0);
            seite("leben-laufen-strecke", sport);
            assertThat(l.lookupAll(".strecke-linie")).hasSize(1);
        });
        assertThat(leben.laeufe(p)).singleElement().satisfies(z -> assertThat(z.km()).isBetween(3.9, 4.1));
    }

    @Test
    void notizenUndTimerUndWidgetMitMessung() throws Exception {
        Long p = beispiel.anlegen().profilId();
        produktiv.todoSpeichern(p, null, "Beispielaufgabe abgeben", T, null);
        produktiv.notizSpeichern(p, null, "Beispielnotiz", "Erfundener Text", null);
        TimerSteuerung[] steuerung = new TimerSteuerung[1];
        imFx(() -> {
            NotizenAnsicht n = new NotizenAnsicht(produktiv, p, module.alleModule(p), module.anzeigeNamen(p));
            seite("produktiv-notizen", n);
            assertThat(n.todoTabelleFuerTest().getItems()).hasSize(1);
            steuerung[0] = new TimerSteuerung(timerDienst);
            Supplier<Long> profil = () -> p;
            LernTimerSeite seite = new LernTimerSeite(steuerung[0], profil);
            seite("produktiv-timer", seite);
            assertThat(steuerung[0].taktLaeuftFuerTest()).as("ohne laufenden Timer kein Sekundentakt").isFalse();
        });
        WidgetFenster[] w = new WidgetFenster[1];
        imFx(() -> {
            w[0] = new WidgetFenster(widgetDienst, produktiv, steuerung[0], () -> p, () -> { });
            w[0].zeigen();
            assertThat(w[0].minutentaktLaeuftFuerTest()).isTrue();
            w[0].stageFuerTest().getScene().getRoot().applyCss();
            w[0].stageFuerTest().getScene().getRoot().layout();
            TabellenBild.speichern(w[0].stageFuerTest().getScene().getRoot(), "widget");
            // Runde 9 (7b, Anforderung geändert): kein To-do mehr im Widget, nur der Timer
            assertThat(enthaeltText(w[0].stageFuerTest().getScene().getRoot(), "Beispielaufgabe abgeben")).as("kein To-do im Widget").isFalse();
            assertThat(w[0].stageFuerTest().getScene().getRoot().lookupAll(".timer-karte")).as("nur der Timer").hasSize(1);
        });
        // Messung im Leerlauf: 10 s mit sichtbarem Widget, kein Timer
        com.sun.management.OperatingSystemMXBean os = (com.sun.management.OperatingSystemMXBean) java.lang.management.ManagementFactory.getOperatingSystemMXBean();
        long cpuVorher = os.getProcessCpuTime();
        long wandVorher = System.nanoTime();
        Thread.sleep(10_000); // Messfenster (kein Warten auf eine Bedingung: gemessen wird der Leerlauf selbst)
        long cpu = os.getProcessCpuTime() - cpuVorher;
        long wand = System.nanoTime() - wandVorher;
        System.gc();
        Runtime rt = Runtime.getRuntime();
        long speicherMb = (rt.totalMemory() - rt.freeMemory()) / (1024 * 1024);
        double prozent = 100.0 * cpu / wand / Runtime.getRuntime().availableProcessors();
        String bericht = String.format(java.util.Locale.GERMAN, "Widget im Leerlauf (10 s, %d Kerne): CPU %.2f %% eines Rechners (%.1f ms CPU-Zeit), Heap belegt %d MB%n",
                Runtime.getRuntime().availableProcessors(), prozent, cpu / 1e6, speicherMb);
        java.nio.file.Files.createDirectories(java.nio.file.Path.of("target"));
        java.nio.file.Files.writeString(java.nio.file.Path.of("target/messung-widget.txt"), bericht);
        assertThat(prozent).as("Leerlauf belastet die CPU kaum").isLessThan(5);

        // Timer im Widget und auf der Seite: derselbe Zustand
        Long modul = timerDienst.lernModule(p).get(0).id();
        imFx(() -> {
            steuerung[0].starten(p, modul, null);
            assertThat(steuerung[0].taktLaeuftFuerTest()).isTrue();
            steuerung[0].stoppen();
            assertThat(steuerung[0].frageOffen()).isTrue();
            assertThat(steuerung[0].taktLaeuftFuerTest()).isFalse();
            steuerung[0].verwerfen();
            w[0].verstecken();
            assertThat(w[0].minutentaktLaeuftFuerTest()).isFalse();
        });
        assertThat(timerDienst.timer()).isEmpty();
    }

    @Test
    void widgetZeigtNurInhalteEingeschalteterBereiche() throws Exception {
        Long p = beispiel.anlegen().profilId();
        try (AutoCloseable zurueck = de.studienplaner.service.AppBereiche.fuerTest(de.studienplaner.service.AppBereiche.STANDARD)) {
            de.studienplaner.service.AppBereiche.ausSetzen(java.util.Set.of("PRODUKTIVITAET"));
            imFx(() -> {
                WidgetFenster w = new WidgetFenster(widgetDienst, produktiv, new TimerSteuerung(timerDienst), () -> p, () -> { });
                w.aktualisieren();
                // Runde 9 (7b, Anforderung geändert): das Widget zeigt nur den Timer; ohne Produktivität bleibt es leer
                assertThat(w.inhaltFuerTest().lookupAll(".widget-schild")).isEmpty();
                assertThat(w.inhaltFuerTest().lookupAll(".timer-karte")).as("kein Timer ohne Produktivität").isEmpty();
            });
        }
    }
}
