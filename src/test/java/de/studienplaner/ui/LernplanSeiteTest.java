package de.studienplaner.ui;

import de.studienplaner.service.LernOptionen;
import de.studienplaner.service.Lernstufe;
import de.studienplaner.service.Lernstufenbewertung.Stufe;
import de.studienplaner.service.LernplanAnalyse;
import de.studienplaner.service.LernplanAnalyse.ModulEingabe;
import de.studienplaner.service.LernplanEntwurf;
import de.studienplaner.service.LernplanPlan;
import de.studienplaner.service.LernplanPlan.ModulFortschritt;
import de.studienplaner.service.LernplanService;
import de.studienplaner.service.LernplanText;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.Labeled;
import javafx.scene.text.Text;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Die Seite Lernplaner und der Schritt Analyse bei 1280 x 820 mit erfundenen Plänen und Modulen (ohne Datenbank). */
class LernplanSeiteTest {

    private static final LocalDate HEUTE = LocalDate.of(2027, 1, 25);

    // ---------------------------------------------------------------- Hilfen

    private static List<Node> alle(Node wurzel) {
        List<Node> liste = new ArrayList<>();
        sammeln(wurzel, liste);
        return liste;
    }

    private static void sammeln(Node knoten, List<Node> liste) {
        liste.add(knoten);
        if (knoten instanceof javafx.scene.Parent p) {
            p.getChildrenUnmodifiable().forEach(k -> sammeln(k, liste));
        }
    }

    private static List<String> texte(Node wurzel) {
        return alle(wurzel).stream().filter(n -> n instanceof Labeled).map(n -> ((Labeled) n).getText())
                .filter(t -> t != null && !t.isBlank()).toList();
    }

    private static void rendern(javafx.scene.Parent seite) {
        Scene szene = new Scene(new javafx.scene.layout.StackPane(seite), SeitenPruefung.BREITE, SeitenPruefung.HOEHE);
        szene.getStylesheets().add(LernplanSeiteTest.class.getResource("/studienplaner.css").toExternalForm());
        for (int i = 0; i < 3; i++) {
            seite.applyCss();
            seite.layout();
        }
    }

    private static void keineAuslassungspunkte(Node seite) {
        for (Node n : alle(seite)) {
            if (n instanceof Labeled l && l.getText() != null && !l.getText().isEmpty()) {
                assertThat(l.getText()).as("Text").doesNotContain("…").doesNotContain("...");
                // der angezeigte Text-Knoten ist der volle Text (nicht gekürzt)
                for (Node t : l.lookupAll(".text")) {
                    if (t instanceof Text text && l.getScene() != null && !text.getText().isEmpty()) {
                        assertThat(text.getText()).as("angezeigt").doesNotContain("…");
                    }
                }
            }
        }
    }

    private static List<LernplanPlan> plaene() {
        return List.of(
                new LernplanPlan("Lernplan WiSe 2026/27", "WiSe 2026/27", true, List.of(
                        new ModulFortschritt("Mathe", Lernstufe.BOSS, Stufe.NERD, 300, 720),
                        new ModulFortschritt("Info", Lernstufe.ROOKIE, Stufe.ROOKIE, 0, 600))),
                new LernplanPlan("Alter Plan", "SoSe 2026", false, List.of()));
    }

    /** Ein Service mit festen Daten statt Datenbank: drei Module, die Analyse läuft über die reine Logik. */
    private static LernplanService dienst(int anzahlModule, LocalDate pruefungErste) {
        return new LernplanService(null, null, null, null) {
            @Override
            public LocalDate heute() {
                return HEUTE;
            }

            @Override
            public String semesterText(Long profilId) {
                return "WiSe 2026/27";
            }

            @Override
            public LernplanEntwurf neuerEntwurf(Long profilId, String semesterText) {
                return new LernplanEntwurf(HEUTE, Lernstufe.BOSS, semesterText);
            }

            @Override
            public LernplanAnalyse.Ergebnis analyse(Long profilId, LernplanEntwurf entwurf) {
                List<ModulEingabe> module = new ArrayList<>();
                for (int i = 0; i < anzahlModule; i++) {
                    module.add(new ModulEingabe(i + 1L, "Modul " + (i + 1), 6, pruefungErste.plusDays(i), true, null,
                            entwurf.ziel(i + 1L), 0, 0));
                }
                return LernplanAnalyse.analysiere(new LernplanAnalyse.Eingabe(HEUTE, entwurf.planStart(), module, List.of(),
                        entwurf.angewendet(LernOptionen.standard())));
            }
        };
    }

    // ---------------------------------------------------------------- Seite Lernplaner

    @Test
    void ohnePlaeneSteheLeerzustandUndGesperrteKnoepfeMitGrund() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            int[] neu = {0};
            LernplanAnsicht seite = new LernplanAnsicht(List::of, () -> neu[0]++, p -> { }, p -> { }, p -> { });
            rendern(seite);

            assertThat(texte(seite)).contains("Lernplaner", "Keine Lernpläne vorhanden", LernplanText.LEER_ERKLAERUNG,
                    "Dein Lernplaner", "Neuer Lernplan", "Bearbeiten", "Aktiv setzen", "Löschen");
            assertThat(seite.neuFuerTest().isDisabled()).isFalse();
            for (var knopf : List.of(seite.bearbeitenFuerTest(), seite.aktivFuerTest(), seite.loeschenFuerTest())) {
                assertThat(knopf.grund()).isEqualTo("Wähle zuerst einen Lernplan.");
            }
            seite.neuFuerTest().fire();
            assertThat(neu[0]).isEqualTo(1);
            assertThat(seite.tabelleFuerTest().getColumns()).extracting(c -> c.getText().isBlank() ? "Aktionen" : c.getText())
                    .containsExactly("Name", "Semester", "Aktiv", "Module", "Fortschritt", "Aktionen");
            keineAuslassungspunkte(seite);
            SeitenPruefung.pruefe("Lernplaner leer", new LernplanAnsicht(List::of, () -> { }, p -> { }, p -> { }, p -> { }));
        });
    }

    @Test
    void mitPlaenenZeigtDieStatistikJeModulBalkenProzentStundenUndStufen() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            List<LernplanPlan> bearbeitet = new ArrayList<>();
            List<LernplanPlan> aktiv = new ArrayList<>();
            List<LernplanPlan> geloescht = new ArrayList<>();
            boolean[] antwort = {false};
            LernplanAnsicht seite = new LernplanAnsicht(LernplanSeiteTest::plaene, () -> { }, bearbeitet::add, aktiv::add,
                    geloescht::add, (titel, text, ja) -> {
                        assertThat(titel).isEqualTo("Lernplan löschen");
                        assertThat(text).contains("„Alter Plan“").doesNotContain("…");
                        assertThat(ja).isEqualTo("Löschen");
                        return antwort[0];
                    });
            rendern(seite);
            assertThat(seite.tabelleFuerTest().getItems()).hasSize(2);

            seite.tabelleFuerTest().getSelectionModel().select(0);
            rendern(seite);
            // 300 + 0 von 720 + 600 Minuten = 23 %; Mathe 42 %: "5 von 12 h"
            assertThat(texte(seite)).contains("Lernplan WiSe 2026/27", "Semester", "WiSe 2026/27", "Status", "Aktiv", "Fortschritt", "23 %",
                    "Mathe", "42 % · 5 von 12 h", "Ziel Boss · Plan Nerd", "Info", "0 % · 0 von 10 h", "Ziel Rookie · Plan Rookie");
            assertThat(alle(seite).stream().filter(n -> n instanceof javafx.scene.control.ProgressBar)).hasSize(3);
            assertThat(seite.aktivFuerTest().grund()).isEqualTo("Dieser Lernplan ist schon aktiv.");
            assertThat(seite.bearbeitenFuerTest().grund()).isNull();
            seite.bearbeitenFuerTest().knopf().fire();
            assertThat(bearbeitet).extracting(LernplanPlan::name).containsExactly("Lernplan WiSe 2026/27");

            seite.tabelleFuerTest().getSelectionModel().select(1);
            rendern(seite);
            assertThat(texte(seite)).contains("Alter Plan", "Nicht aktiv", "In diesem Plan steht noch kein Modul.");
            assertThat(seite.aktivFuerTest().grund()).isNull();
            seite.aktivFuerTest().knopf().fire();
            assertThat(aktiv).extracting(LernplanPlan::name).containsExactly("Alter Plan");

            seite.loeschenFuerTest().knopf().fire();
            assertThat(geloescht).as("Abbrechen löscht nichts").isEmpty();
            antwort[0] = true;
            seite.loeschenFuerTest().knopf().fire();
            assertThat(geloescht).extracting(LernplanPlan::name).containsExactly("Alter Plan");
            keineAuslassungspunkte(seite);
            SeitenPruefung.pruefe("Lernplaner mit Plänen", new LernplanAnsicht(LernplanSeiteTest::plaene, () -> { }, p -> { }, p -> { },
                    p -> { }));
        });
    }

    // ---------------------------------------------------------------- Schritt Analyse

    @Test
    void derAnalyseSchrittZeigtTabelleBerichtUndGesperrteSchritte() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            int[] zurueck = {0};
            LernplanAssistent assistent = new LernplanAssistent(dienst(3, LocalDate.of(2027, 3, 1)), 1L, () -> zurueck[0]++);
            rendern(assistent);

            assertThat(assistent.schritteFuerTest().knoepfe()).extracting(Button::getText)
                    .containsExactly("1 Analyse", "2 Vorschlag", "3 Speichern");
            assertThat(assistent.schritteFuerTest().knoepfe().get(0).getStyleClass()).contains("import-schritt-aktiv");
            for (int i = 1; i <= 2; i++) {
                Button schritt = assistent.schritteFuerTest().knoepfe().get(i);
                assertThat(schritt.getStyleClass()).contains("import-schritt-gesperrt");
                assertThat(schritt.getTooltip().getText()).isEqualTo("Kommt mit dem nächsten Ausbau");
            }
            // Weiter ist gesperrt mit Grund, Zurück ebenso (erster Schritt)
            var weiter = alle(assistent).stream().filter(n -> n.getParent() instanceof Node p
                    && "Weiter".equals(n instanceof Labeled l ? l.getText() : null)).findFirst().orElseThrow();
            assertThat(weiter.isDisabled()).isTrue();

            assertThat(assistent.tabelleFuerTest().getItems()).hasSize(3);
            assertThat(assistent.tabelleFuerTest().getColumns()).extracting(c -> c.getText() == null || c.getText().isBlank() ? "⚠" : c.getText())
                    .containsExactly("⚠", "Modul", "LP", "Prüfung", "Wochen", "Lernzeit", "Geplant", "Abdeckung", "Ist-Stufe", "Ziel-Stufe");
            assertThat(texte(assistent)).contains("Neuer Lernplan", "Name", "Semester", "Planstart", "Ziel-Stufe", "Pause von", "Pause bis",
                    "Reicht die Zeit?", "Das kannst du tun", "Hinweise", "Welche Stufe passt zu mir? ›", "Was ist die Intensivphase? ›",
                    "Modul 1", "01.03.2027", "150 h", "Boss");
            assertThat(assistent.aussageFuerTest().getText()).startsWith("Dein Plan deckt");
            // Tabellenregel: Warnspalte links, nur die Modulspalte wächst
            assertThat(assistent.tabelleFuerTest().getColumns().get(0).getMaxWidth()).isEqualTo(36);
            keineAuslassungspunkte(assistent);
            SeitenPruefung.pruefe("Lernplan-Analyse", new LernplanAssistent(dienst(3, LocalDate.of(2027, 3, 1)), 1L, () -> { }));
        });
    }

    @Test
    void engeKlausurenZeigenDangerSatzMitGrundLeiseHinweiseUndGegenmassnahmenMitWirkung() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            LernplanAssistent assistent = new LernplanAssistent(dienst(5, LocalDate.of(2027, 2, 8)), 1L, () -> { });
            rendern(assistent);

            List<String> hinweise = texte(assistent.hinweiseFuerTest());
            assertThat(hinweise).anyMatch(t -> t.startsWith("✕ Modul 1: Das ist zu viel und unrealistisch. "
                    + "Für dieses Modul bleibt bis zur Prüfung nicht genug Zeit."));
            assertThat(assistent.aussageFuerTest().getText()).matches("Dein Plan deckt \\d+ von \\d+ h, dir fehlen \\d+ h\\.");
            List<String> knoepfe = texte(assistent.massnahmenFuerTest());
            assertThat(knoepfe).isNotEmpty().allMatch(t -> t.matches(".+: \\d+ % → \\d+ %"));
            assertThat(knoepfe).anyMatch(t -> t.startsWith("Tageslimit +2 h: "));
            // das Warnzeichen steht in der ersten Spalte der Zeile, der Tooltip nennt den Satz
            var warn = assistent.tabelleFuerTest().getColumns().get(0);
            assertThat(warn.getCellData(0)).isNotNull();

            // Eine Gegenmaßnahme anwenden: die Abdeckung steigt (nur für diesen Entwurf)
            Button limit = alle(assistent.massnahmenFuerTest()).stream().filter(n -> n instanceof Button b && b.getText().startsWith("Tageslimit"))
                    .map(n -> (Button) n).findFirst().orElseThrow();
            long vorher = assistent.ergebnisFuerTest().bericht().gesamtMin();
            limit.fire();
            assertThat(assistent.ergebnisFuerTest().bericht().gesamtMin()).isGreaterThan(vorher);
            assertThat(assistent.entwurfFuerTest().zusatzLimitStunden()).isEqualTo(2);
            assertThat(assistent.hatAenderungen()).isTrue();
            keineAuslassungspunkte(assistent);
            SeitenPruefung.pruefe("Lernplan-Analyse eng", new LernplanAssistent(dienst(5, LocalDate.of(2027, 2, 8)), 1L, () -> { }));
        });
    }

    @Test
    void zielStufeUndPlanstartRechnenNeuUndZaehlenAlsAenderungErstOhneAenderungKeineRueckfrage() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            LernplanAssistent assistent = new LernplanAssistent(dienst(2, LocalDate.of(2027, 3, 1)), 1L, () -> { });
            rendern(assistent);
            assertThat(assistent.hatAenderungen()).isFalse();
            assertThat(assistent.verlassenErlaubt()).isTrue();

            @SuppressWarnings("unchecked")
            ComboBox<Lernstufe> ziel = (ComboBox<Lernstufe>) alle(assistent).stream()
                    .filter(n -> n instanceof ComboBox<?> c && !c.getStyleClass().contains("zellen-auswahl")).findFirst().orElseThrow();
            ziel.setValue(Lernstufe.NERD);
            assertThat(assistent.tabelleFuerTest().getItems()).allMatch(m -> m.zielMin() == 180 * 60);
            assertThat(assistent.hatAenderungen()).isTrue();

            DatePicker start = (DatePicker) alle(assistent).stream().filter(n -> n instanceof DatePicker).findFirst().orElseThrow();
            start.setValue(LocalDate.of(2027, 2, 1));
            assertThat(assistent.entwurfFuerTest().planStart()).isEqualTo(LocalDate.of(2027, 2, 1));
            ziel.setValue(Lernstufe.BOSS);
            start.setValue(HEUTE);
            assertThat(assistent.hatAenderungen()).as("zurück auf den Ausgang").isFalse();
        });
    }

    @Test
    void jedeAnalyseSeiteEnthaeltKeineSetStyleAufrufeUndDieTexteStehenZentral() throws Exception {
        for (String datei : List.of("LernplanAnsicht", "LernplanAssistent", "SchrittAnzeige", "SeitenRahmen")) {
            String quelle = java.nio.file.Files.readString(java.nio.file.Path.of("src/main/java/de/studienplaner/ui/" + datei + ".java"));
            assertThat(quelle).as(datei).doesNotContain("setStyle(").doesNotContain("new Tooltip(").doesNotContain("…");
        }
        String assistent = java.nio.file.Files.readString(java.nio.file.Path.of("src/main/java/de/studienplaner/ui/LernplanAssistent.java"));
        assertThat(assistent).doesNotContain("Das ist zu viel und unrealistisch").doesNotContain("Es fehlen noch");
    }
}
