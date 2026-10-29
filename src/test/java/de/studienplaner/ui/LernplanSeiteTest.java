package de.studienplaner.ui;

import de.studienplaner.service.EntwurfAblauf;
import de.studienplaner.service.EntwurfService;
import de.studienplaner.service.Lernstufe;
import de.studienplaner.service.Lernstufenbewertung.Stufe;
import de.studienplaner.service.LernplanAnalyse;
import de.studienplaner.service.LernplanSemester;
import de.studienplaner.service.Lernstufenbewertung;
import de.studienplaner.service.LernplanEntwurf;
import de.studienplaner.service.LernplanPlan;
import de.studienplaner.service.LernplanPlan.ModulFortschritt;
import de.studienplaner.service.LernplanService;
import de.studienplaner.service.LernplanText;
import de.studienplaner.service.Navigationsziel;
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
@org.junit.jupiter.api.Tag("ui")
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
        return alle(wurzel).stream().filter(n -> n instanceof Labeled || n instanceof Text)
                .map(n -> n instanceof Labeled l ? l.getText() : ((Text) n).getText())
                .filter(t -> t != null && !t.isBlank()).toList();
    }

    private static void rendern(javafx.scene.Parent seite) {
        Scene szene = new Scene(new javafx.scene.layout.BorderPane(seite), SeitenPruefung.BREITE, SeitenPruefung.HOEHE);
        szene.getStylesheets().add(LernplanSeiteTest.class.getResource("/studienplaner.css").toExternalForm());
        for (int i = 0; i < 3; i++) {
            szene.getRoot().applyCss();
            szene.getRoot().layout();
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
                    .containsExactly("Name", "Semester", "Status", "Module", "Fortschritt", "Aktionen");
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
                    "Mathe", "5 von 12 h", "Ziel Boss", "Info", "0 von 10 h", "Ziel Rookie");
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

    /** Ein Modul des Dienstes: Prüfung (null = fehlt) und die Stunden, die der Plan insgesamt für Boss schafft. */
    private record Spez(long id, String name, int lp, LocalDate pruefung, int moeglichStunden) { }

    private static final List<LernplanSemester.Wahl> SEMESTER = List.of(new LernplanSemester.Wahl(2, "SoSe 2026"),
            new LernplanSemester.Wahl(3, "WiSe 2026/27"), new LernplanSemester.Wahl(4, "SoSe 2027"));

    /** Ein Dienst mit festen Daten statt Datenbank: das Ergebnis je Modul ist von Hand gebaut (Zielzeit nach Stufe, feste Möglichkeit). */
    private static LernplanService dienst(List<Spez> module) {
        return new LernplanService(null, null, null, null, null, null, null, null) {
            @Override
            public LocalDate heute() {
                return HEUTE;
            }

            @Override
            public List<LernplanSemester.Wahl> semesterOptionen(Long profilId) {
                return SEMESTER;
            }

            @Override
            public LernplanEntwurf neuerEntwurf(Long profilId) {
                return new LernplanEntwurf(HEUTE, Lernstufe.BOSS, SEMESTER.get(1));
            }

            @Override
            public java.util.Map<Long, String> anzeigeNamen(Long profilId) {
                return java.util.Map.of();
            }

            @Override
            public List<de.studienplaner.service.KalenderTermin> belegteTermine(Long profilId, LocalDate von, LocalDate bis) {
                return List.of();
            }

            @Override
            public LernplanAnalyse.Ergebnis analyse(Long profilId, LernplanEntwurf entwurf) {
                List<LernplanAnalyse.ModulErgebnis> liste = new ArrayList<>();
                long ziel = 0;
                long gesamt = 0;
                for (Spez s : module) {
                    if (s.pruefung() == null) {
                        liste.add(new LernplanAnalyse.ModulErgebnis(s.id(), s.name(), s.lp(), null, 0, 0, 0, 0, 0, 0, Stufe.NICHT_GEPLANT,
                                LernplanAnalyse.Zustand.OHNE_TERMIN, List.of(), new java.util.TreeMap<>()));
                        continue;
                    }
                    long z = Lernstufenbewertung.zielMinuten(s.lp(), entwurf.ziel(s.id()), null);
                    long g = Math.min(z, s.moeglichStunden() * 60L + (entwurf.zusatzWochen() > 0 ? 90 : 0));
                    liste.add(new LernplanAnalyse.ModulErgebnis(s.id(), s.name(), s.lp(), s.pruefung(), 10, z, 0, 0, (int) g,
                            z == 0 ? 0 : (int) Math.round(g * 100.0 / z), Lernstufenbewertung.bewerte(g, s.lp()),
                            LernplanAnalyse.Zustand.LUECKE, List.of(), new java.util.TreeMap<>()));
                    ziel += z;
                    gesamt += g;
                }
                return new LernplanAnalyse.Ergebnis(liste, new LernplanAnalyse.Bericht(ziel, gesamt, 0, 0, 0, List.of()));
            }

            @Override
            public java.util.Optional<LernplanPlan> planFuerSemester(Long profilId, int semesterNummer, Long ausser) {
                return vorhanden;
            }

            @Override
            public String zusammenfassung(Long profilId, LernplanEntwurf entwurf) {
                return "Es werden 5 Lerneinheiten vom 25.01. bis 01.03. im Kalender angelegt. Dein Plan: " + module.size() + " Module, Ziel Boss.";
            }

            @Override
            public LernplanEntwurf entwurfVon(Long planId) {
                LernplanEntwurf e = new LernplanEntwurf(HEUTE, Lernstufe.NERD, SEMESTER.get(0));
                e.setName("Gespeicherter Plan");
                e.setPlanId(planId);
                return e;
            }

            @Override
            public LernplanPlan speichern(Long profilId, LernplanEntwurf entwurf, Long ersetzePlanId) {
                if (speicherFehler != null) {
                    throw speicherFehler;
                }
                GESPEICHERT.add(new Object[] {entwurf.name(), ersetzePlanId, entwurf.planId()});
                return new LernplanPlan(7L, entwurf.name(), entwurf.semester().text(), true, 0, List.of());
            }

            @Override
            public List<Ausschluss> ausschluesse(Long profilId, LernplanEntwurf entwurf) {
                return ausgeschlossen;
            }

            @Override
            public PruefungInfo pruefungsInfo(Long profilId, LernplanEntwurf entwurf, long modulId) {
                return module.stream().filter(s -> s.id() == modulId && s.pruefung() != null).findFirst()
                        .map(s -> new PruefungInfo(100L + modulId, s.pruefung(), 1, 87L, "Informatik", "BLAU")).orElse(null);
            }

            @Override
            public de.studienplaner.service.LernplanUebersicht uebersicht(Long profilId, LernplanEntwurf entwurf) {
                return new de.studienplaner.service.LernplanUebersicht(List.of(new de.studienplaner.service.LernplanUebersicht.Zeile("Mathe", 5,
                        450, HEUTE.plusDays(3))), 5, 450);
            }

            @Override
            public Wirkung zielWirkung(Long profilId, LernplanEntwurf entwurf, long modulId) {
                return entwurf.ziel(modulId) == Lernstufe.ROOKIE ? null : new Wirkung(87, 100);
            }

            @Override
            public Wirkung intensivWirkung(Long profilId, LernplanEntwurf entwurf, long modulId) {
                return entwurf.zusatzWochen() >= 2 ? null : new Wirkung(87, 90);
            }
        };
    }

    static {
        VerweisText.spaeter = Runnable::run;
    }

    private static final LocalDate FERN = LocalDate.of(2027, 3, 1);
    /** Was der Dienst beim Speichern bekam: {Name, ersetzePlanId, planId}. */
    private static final List<Object[]> GESPEICHERT = new ArrayList<>();
    private static java.util.Optional<LernplanPlan> vorhanden = java.util.Optional.empty();
    private static RuntimeException speicherFehler;
    private static List<LernplanService.Ausschluss> ausgeschlossen = List.of();

    private static LernplanAssistent assistent(List<Spez> module, int[] zurueck, int[] klausuren) {
        return new LernplanAssistent(dienst(module), 1L, () -> zurueck[0]++, z -> klausuren[0]++);
    }

    private static LernplanAssistent assistent(List<Spez> module) {
        return assistent(module, new int[1], new int[1]);
    }

    // ---------------------------------------------------------------- Schritt 1 "Module"

    @Test
    void ohneModuleSindWeiterUndSchritt2GesperrtMitGrundUndDerLeerzustandErklaertEs() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            LernplanAssistent a = assistent(List.of());
            rendern(a);

            assertThat(a.schritteFuerTest().knoepfe()).extracting(Button::getText).containsExactly("1 Module", "2 Wochenplan", "3 Speichern");
            assertThat(a.fussFuerTest().weiter().grund()).isEqualTo("Es gibt noch kein Modul mit Prüfungstermin.");
            assertThat(a.schritteFuerTest().knoepfe().get(1).getTooltip().getText()).isEqualTo("Es gibt noch kein Modul mit Prüfungstermin.");
            assertThat(a.schritteFuerTest().knoepfe().get(1).getStyleClass()).contains("import-schritt-gesperrt");
            assertThat(texte(a)).contains("Keine Module mit geplanter Prüfung", "Planer");
            assertThat(alle(a).stream().filter(n -> n instanceof javafx.scene.control.Hyperlink h && h.getText().equals("Planer"))).hasSize(1);
            // die alten Blöcke gibt es nicht mehr
            assertThat(texte(a)).doesNotContain("Reicht die Zeit?", "Das kannst du tun", "Hinweise");
            a.schritteFuerTest().knoepfe().get(1).fire();
            assertThat(a.schrittFuerTest()).as("gesperrter Schritt tut nichts").isEqualTo(0);
            keineAuslassungspunkte(a);
            SeitenPruefung.pruefe("Lernplan Module leer", assistent(List.of()));
        });
    }

    @Test
    void einModulDasReichtZeigtReichtAlleReichenUndWeiterFuehrtZuSchritt2() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            LernplanAssistent a = assistent(List.of(new Spez(1, "Mathe", 6, FERN, 60)));
            rendern(a);

            assertThat(a.tabelleFuerTest().getColumns()).extracting(c -> Formularbausteine.spaltenTitel(c).isBlank() ? "⚠" : Formularbausteine.spaltenTitel(c))
                    .containsExactly("⚠", "Modul", "LP", "Prüfung", "Ziel-Stufe", "Status");
            assertThat(texte(a)).contains("Mathe", "01.03.2027", "Reicht", "Reicht für dein Ziel.");
            assertThat(texte(a)).as("Panel: Prüfung mit Versuch und Tagen, Lernzeit, Möglich").contains("Prüfung", "01.03.2027 (1. Versuch), in 87 Tagen",
                    "Lernzeit für Boss", "56 h", "Möglich bis zur Prüfung", "Informatik", "Prüfungsversuch bearbeiten");
            assertThat(texte(a)).doesNotContain("Knapp", "Reicht nicht");
            assertThat(a.fussFuerTest().weiter().grund()).isNull();
            assertThat(alle(a).stream().filter(n -> n instanceof Button b && (b.getText().contains("senken")
                    || b.getText().contains("Intensivphase")))).isEmpty();

            a.fussFuerTest().weiter().knopf().fire();
            assertThat(a.schrittFuerTest()).isEqualTo(1);
            assertThat(a.schritteFuerTest().knoepfe().get(0).getStyleClass()).contains("import-schritt-fertig");
            assertThat(a.fussFuerTest().zurueck().grund()).isNull();
            a.fussFuerTest().zurueck().knopf().fire();
            assertThat(a.schrittFuerTest()).isEqualTo(0);
            a.schritteFuerTest().knoepfe().get(1).fire();
            assertThat(a.schrittFuerTest()).as("auch über die Schrittanzeige erreichbar").isEqualTo(1);
            keineAuslassungspunkte(a);
        });
    }

    @Test
    void knappUndReichtNichtZeigenDieZahlImPanelMitEinerEmpfehlungUndNurDannKnoepfe() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            int[] klausuren = {0};
            LernplanAssistent a = assistent(List.of(new Spez(1, "Englisch", 6, FERN, 50), new Spez(2, "Recht", 6, FERN, 40),
                    new Spez(3, "Statistik", 6, FERN, 60), new Spez(4, "Ohne Termin", 6, null, 0)), new int[1], klausuren);
            rendern(a);

            // vorgewählt: das erste Problem-Modul; Knapp: 150 h Ziel, 131 h möglich -> es fehlen 19 h
            assertThat(a.gewaehltFuerTest()).isEqualTo(1L);
            assertThat(texte(a.panelFuerTest())).contains("Englisch", "Es fehlen 6 h bis Boss.", "Möglich bis zur Prüfung", "50 h");
            assertThat(texte(a.panelFuerTest())).doesNotContain("Reicht für dein Ziel.");
            // genau EINE Empfehlung als Hauptknopf; sie sagt, was danach gilt
            List<Button> knoepfe = alle(a.panelFuerTest()).stream()
                    .filter(n -> n instanceof Button b && !b.getText().equals("Prüfungsversuch bearbeiten")).map(n -> (Button) n).toList();
            assertThat(knoepfe).extracting(Button::getText).containsExactly("Ziel auf Rookie senken: danach reicht es");
            assertThat(knoepfe.get(0).getStyleClass()).contains("hauptknopf");
            assertThat(knoepfe.get(0).getTooltip().getText()).isEqualTo("von 87 % auf 100 %");

            // Reicht nicht: Grund im Satz, ohne den alten Danger-Satz
            a.tabelleFuerTest().getSelectionModel().select(1);
            rendern(a);
            assertThat(texte(a.panelFuerTest())).contains("Es fehlen 16 h bis Boss. Bis zur Prüfung bleibt nicht genug Zeit.");
            assertThat(texte(a)).doesNotContain("Das ist zu viel und unrealistisch.");

            // Status als ein Wort, Tooltip nennt dieselbe Zahl
            var zellen = alle(a).stream().filter(n -> n instanceof javafx.scene.control.TableCell<?, ?> c && c.getText() != null
                    && (c.getText().equals("Knapp") || c.getText().equals("Reicht nicht") || c.getText().equals("Reicht")))
                    .map(n -> (javafx.scene.control.TableCell<?, ?>) n).toList();
            assertThat(zellen).extracting(javafx.scene.control.TableCell::getText).containsExactly("Knapp", "Reicht nicht", "Reicht");
            assertThat(zellen.get(0).getTooltip().getText()).isEqualTo("50 von 56 h möglich");
            assertThat(zellen.get(0).getStyleClass()).contains("lern-status-knapp");
            assertThat(zellen.get(1).getStyleClass()).contains("lern-status-nicht");
            assertThat(zellen.get(2).getStyleClass()).contains("lern-status-reicht");

            // Ohne Termin: Hinweis mit Link zu den Klausuren im Panel
            a.tabelleFuerTest().getSelectionModel().select(3);
            rendern(a);
            assertThat(texte(a.panelFuerTest())).contains("Ohne Termin", "Klausuren");
            alle(a.panelFuerTest()).stream().filter(n -> n instanceof javafx.scene.control.Hyperlink h && h.getText().equals("Klausuren"))
                    .map(n -> (javafx.scene.control.Hyperlink) n).findFirst().orElseThrow().fire();
            assertThat(klausuren[0]).isEqualTo(1);
            assertThat(alle(a.panelFuerTest()).stream().filter(n -> n instanceof Button b && b.getText().equals("Prüfungsversuch bearbeiten")
                    && b.isDisabled())).as("ohne Versuch gesperrt").hasSize(1);
            keineAuslassungspunkte(a);
            SeitenPruefung.pruefe("Lernplan Module mit Problemen", assistent(List.of(new Spez(1, "Englisch", 6, FERN, 50),
                    new Spez(2, "Recht", 6, FERN, 40), new Spez(4, "Ohne Termin", 6, null, 0))));
        });
    }

    @Test
    void einDoppelklickAufEineZeileOeffnetDenVersuchUndDerKnopfDasselbe() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            List<Long> geoeffnet = new ArrayList<>();
            LernplanAssistent a = new LernplanAssistent(dienst(List.of(new Spez(1, "Mathe", 6, FERN, 60))), 1L, null, () -> { }, z -> { },
                    (versuch, danach) -> geoeffnet.add(versuch));
            rendern(a);
            a.doppelklickFuerTest(a.ergebnisFuerTest().module().get(0));
            alle(a.panelFuerTest()).stream().filter(n -> n instanceof Button b && b.getText().equals("Prüfungsversuch bearbeiten"))
                    .map(n -> (Button) n).findFirst().orElseThrow().fire();
            assertThat(geoeffnet).containsExactly(101L, 101L);
        });
    }

    @Test
    void dieKnoepfeWirkenNurAufDenEntwurfUndRechnenNeu() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            LernplanAssistent a = assistent(List.of(new Spez(1, "Englisch", 6, FERN, 50)));
            rendern(a);
            assertThat(a.hatAenderungen()).isFalse();
            Button senken = alle(a.panelFuerTest()).stream().filter(n -> n instanceof Button b && b.getText().startsWith("Ziel auf"))
                    .map(n -> (Button) n).findFirst().orElseThrow();
            senken.fire();
            rendern(a);
            assertThat(a.entwurfFuerTest().ziel(1L)).isEqualTo(Lernstufe.ROOKIE);
            assertThat(texte(a.panelFuerTest())).contains("Reicht für dein Ziel.");
            assertThat(a.hatAenderungen()).isTrue();
            assertThat(alle(a).stream().filter(n -> n instanceof Button b && b.getText().startsWith("Ziel auf"))).isEmpty();
        });
    }

    @Test
    void lernfreieZeitIstEineListeVonZeilenMitVorbelegtemEndeUndFehlerBeiFalscherReihenfolge() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            LernplanAssistent a = assistent(List.of(new Spez(1, "Mathe", 6, FERN, 60)));
            rendern(a);
            assertThat(texte(a)).contains("Lernfreie Zeit").doesNotContain("Pausen (optional)");
            Button neu = (Button) alle(a).stream().filter(n -> n instanceof Button b && b.getText().equals("+ Lernfreie Zeit einfügen"))
                    .findFirst().orElseThrow();
            neu.fire();
            neu.fire();
            assertThat(a.lernfreiFuerTest().getChildren()).hasSize(2);
            List<DatePicker> picker = alle(a.lernfreiFuerTest()).stream().filter(n -> n instanceof DatePicker).map(n -> (DatePicker) n).toList();
            assertThat(picker.get(1).getValue()).as("bis ist mit von vorbelegt").isEqualTo(picker.get(0).getValue());
            // zwei überschneidende Zeilen werden still zu einer zusammengefasst
            picker.get(0).setValue(LocalDate.of(2026, 12, 1));
            picker.get(1).setValue(LocalDate.of(2026, 12, 10));
            picker.get(2).setValue(LocalDate.of(2026, 12, 5));
            picker.get(3).setValue(LocalDate.of(2026, 12, 20));
            assertThat(a.entwurfFuerTest().lernfrei()).hasSize(1);
            assertThat(a.entwurfFuerTest().lernfrei().get(0).bis()).isEqualTo(LocalDate.of(2026, 12, 20));
            assertThat(a.hatAenderungen()).isTrue();
            // bis vor von: Fehler am Feld, Weiter gesperrt mit Grund
            picker.get(3).setValue(LocalDate.of(2026, 12, 2));
            assertThat(picker.get(3).getStyleClass()).contains("fehlerfeld");
            assertThat(texte(a)).contains("Das Ende liegt vor dem Beginn.");
            assertThat(a.fussFuerTest().weiter().grund()).isEqualTo(LernplanText.LERNFREI_SPERRE);
            // Entfernen
            alle(a.lernfreiFuerTest()).stream().filter(n -> n instanceof Button b && "✕".equals(b.getText())).map(n -> (Button) n)
                    .toList().forEach(Button::fire);
            assertThat(a.lernfreiFuerTest().getChildren()).isEmpty();
            assertThat(a.entwurfFuerTest().lernfrei()).isEmpty();
        });
    }

    @Test
    void dasSemesterIstEinDropdownMitNamenVorschlag() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            LernplanAssistent a = assistent(List.of(new Spez(1, "Mathe", 6, FERN, 60)));
            rendern(a);

            @SuppressWarnings("unchecked")
            ComboBox<LernplanSemester.Wahl> semester = (ComboBox<LernplanSemester.Wahl>) alle(a).stream()
                    .filter(n -> n instanceof ComboBox<?> c && !c.getItems().isEmpty() && c.getItems().get(0) instanceof LernplanSemester.Wahl)
                    .findFirst().orElseThrow();
            assertThat(semester.getItems()).extracting(LernplanSemester.Wahl::text).containsExactly("SoSe 2026", "WiSe 2026/27", "SoSe 2027");
            assertThat(semester.getValue().text()).as("Vorbelegung: aktuelles Semester").isEqualTo("WiSe 2026/27");
            assertThat(a.nameFeldFuerTest().getText()).isEqualTo("Lernplan WiSe 2026/27");
            semester.setValue(SEMESTER.get(2));
            assertThat(a.nameFeldFuerTest().getText()).as("Name folgt dem Semester").isEqualTo("Lernplan SoSe 2027");
            a.nameFeldFuerTest().setText("Mein Plan");
            semester.setValue(SEMESTER.get(0));
            assertThat(a.nameFeldFuerTest().getText()).as("eigener Name bleibt").isEqualTo("Mein Plan");
            assertThat(a.entwurfFuerTest().semester().text()).isEqualTo("SoSe 2026");
            // kein Freitextfeld mehr für das Semester
            assertThat(texte(a)).contains("Semester", "Name", "Planstart");
        });
    }

    @Test
    void verlassenOhneAenderungFragtNichtPlanstartUndZielRechnenNeu() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            LernplanAssistent a = assistent(List.of(new Spez(1, "Mathe", 6, FERN, 60)));
            rendern(a);
            assertThat(a.hatAenderungen()).isFalse();
            assertThat(a.verlassenErlaubt()).isTrue();
            DatePicker start = (DatePicker) alle(a).stream().filter(n -> n instanceof DatePicker).findFirst().orElseThrow();
            start.setValue(LocalDate.of(2027, 2, 1));
            assertThat(a.entwurfFuerTest().planStart()).isEqualTo(LocalDate.of(2027, 2, 1));
            assertThat(a.hatAenderungen()).isTrue();
            start.setValue(HEUTE);
            assertThat(a.hatAenderungen()).isFalse();
        });
    }

    @Test
    void dieQuelltexteSindFreiVonSetStyleUndKopiertenTexten() throws Exception {
        for (String datei : List.of("LernplanAnsicht", "LernplanAssistent", "SchrittAnzeige", "SeitenRahmen")) {
            String quelle = java.nio.file.Files.readString(java.nio.file.Path.of("src/main/java/de/studienplaner/ui/" + datei + ".java"));
            assertThat(quelle).as(datei).doesNotContain("setStyle(").doesNotContain("new Tooltip(").doesNotContain("…");
        }
        String assistent = java.nio.file.Files.readString(java.nio.file.Path.of("src/main/java/de/studienplaner/ui/LernplanAssistent.java"));
        assertThat(assistent).doesNotContain("Das ist zu viel und unrealistisch").doesNotContain("Es fehlen noch")
                .doesNotContain("Reicht die Zeit?").doesNotContain("Das kannst du tun");
    }

    // ---------------------------------------------------------------- Schritt 3 "Speichern"

    private static LernplanAssistent zuSchritt3(List<Spez> module, int[] zurueck, LernplanAssistent.Konflikt antwort) {
        GESPEICHERT.clear();
        vorhanden = java.util.Optional.empty();
        speicherFehler = null;
        LernplanAssistent a = new LernplanAssistent(dienst(module), 1L, () -> zurueck[0]++, z -> { });
        a.dialogeFuerTest(semester -> antwort);
        a.fussFuerTest().weiter().knopf().fire();
        a.fussFuerTest().weiter().knopf().fire();
        return a;
    }

    @Test
    void schritt3ZeigtDenSatzUndPlanSpeichernLegtDenPlanAnUndKehrtZurSeiteZurueck() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            int[] zurueck = {0};
            LernplanAssistent a = zuSchritt3(List.of(new Spez(1, "Mathe", 6, FERN, 60)), zurueck, LernplanAssistent.Konflikt.ABBRECHEN);
            rendern(a);

            assertThat(a.schrittFuerTest()).isEqualTo(2);
            assertThat(texte(a)).contains("Fast fertig",
                    "Es werden 5 Lerneinheiten vom 25.01. bis 01.03. im Kalender angelegt. Dein Plan: 1 Module, Ziel Boss.");
            assertThat(texte(a)).contains("DEIN PLAN");
            assertThat(a.uebersichtFuerTest().getItems()).extracting(LernplanAssistent.UebersichtZeile::intensiv).containsExactly("Ja, ab 28.01.", "");
            assertThat(a.uebersichtFuerTest().getItems()).hasSize(2);
            assertThat(a.fussFuerTest().weiter().knopf().getText()).isEqualTo("Plan speichern");
            assertThat(a.fussFuerTest().weiter().grund()).isNull();
            assertThat(a.schritteFuerTest().knoepfe().get(2).getStyleClass()).contains("import-schritt-aktiv");
            a.fussFuerTest().weiter().knopf().fire();

            assertThat(GESPEICHERT).hasSize(1);
            assertThat(GESPEICHERT.get(0)[0]).isEqualTo("Lernplan WiSe 2026/27");
            assertThat(GESPEICHERT.get(0)[1]).isNull();
            assertThat(zurueck[0]).as("zurück zur Seite Lernplaner").isEqualTo(1);
            assertThat(a.hatAenderungen()).as("nach dem Speichern fragt Verlassen nicht").isFalse();
            keineAuslassungspunkte(a);
            SeitenPruefung.pruefe("Lernplan Speichern", zuSchritt3(List.of(new Spez(1, "Mathe", 6, FERN, 60)), new int[1],
                    LernplanAssistent.Konflikt.ABBRECHEN));
        });
    }

    @Test
    void gibtEsSchonEinenPlanFuerDasSemesterEntscheidetDieRueckfrageBearbeitenNeuOderAbbrechen() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            LernplanPlan alt = new LernplanPlan(5L, "Alter Plan", "WiSe 2026/27", true, 3, List.of());
            for (LernplanAssistent.Konflikt antwort : LernplanAssistent.Konflikt.values()) {
                int[] zurueck = {0};
                LernplanAssistent a = zuSchritt3(List.of(new Spez(1, "Mathe", 6, FERN, 60)), zurueck, antwort);
                List<Long> geoeffnet = new ArrayList<>();
                a.planOeffnerSetzen(geoeffnet::add);
                vorhanden = java.util.Optional.of(alt);
                a.fussFuerTest().weiter().knopf().fire();
                switch (antwort) {
                    case ABBRECHEN -> {
                        assertThat(GESPEICHERT).isEmpty();
                        assertThat(zurueck[0]).isZero();
                    }
                    case BEARBEITEN -> {
                        assertThat(GESPEICHERT).isEmpty();
                        assertThat(geoeffnet).containsExactly(5L);
                        assertThat(a.verlassenErlaubt()).as("der verworfene Entwurf fragt nicht").isTrue();
                    }
                    case NEU -> {
                        assertThat(GESPEICHERT).hasSize(1);
                        assertThat(GESPEICHERT.get(0)[1]).isNull();
                        assertThat(zurueck[0]).isEqualTo(1);
                    }
                }
            }
            assertThat(de.studienplaner.service.LernplanText.konfliktText("WiSe 2026/27"))
                    .isEqualTo("Du hast schon einen Lernplan für WiSe 2026/27. Bearbeiten?").doesNotContain("\u2026");
        });
    }

    @Test
    void einFehlerBeimSpeichernBleibtAufDerSeiteUndOhneNamenGehtEsNichtWeiter() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            int[] zurueck = {0};
            LernplanAssistent a = zuSchritt3(List.of(new Spez(1, "Mathe", 6, FERN, 60)), zurueck, LernplanAssistent.Konflikt.ABBRECHEN);
            speicherFehler = new IllegalArgumentException("Das hat nicht geklappt.");
            a.fussFuerTest().weiter().knopf().fire();
            assertThat(zurueck[0]).isZero();
            assertThat(a.schrittFuerTest()).isEqualTo(2);
            assertThat(GESPEICHERT).isEmpty();

            // Name leer: Plan speichern ist gesperrt mit Grund, auch der Schritt in der Anzeige
            speicherFehler = null;
            a.fussFuerTest().zurueck().knopf().fire();
            a.fussFuerTest().zurueck().knopf().fire();
            a.nameFeldFuerTest().setText(" ");
            assertThat(a.schritteFuerTest().knoepfe().get(2).getTooltip().getText()).isEqualTo("Gib dem Lernplan einen Namen.");
            a.fussFuerTest().weiter().knopf().fire();
            a.fussFuerTest().weiter().knopf().fire();
            assertThat(a.schrittFuerTest()).isLessThan(2);
        });
    }

    @Test
    void zumBearbeitenOeffnetDerAblaufMitDenGespeichertenDaten() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            GESPEICHERT.clear();
            speicherFehler = null;
            vorhanden = java.util.Optional.empty();
            int[] zurueck = {0};
            LernplanAssistent a = new LernplanAssistent(dienst(List.of(new Spez(1, "Mathe", 6, FERN, 60))), 1L, 9L, () -> zurueck[0]++,
                    z -> { });
            rendern(a);
            assertThat(a.nameFeldFuerTest().getText()).isEqualTo("Gespeicherter Plan");
            assertThat(a.entwurfFuerTest().planId()).isEqualTo(9L);
            assertThat(a.hatAenderungen()).isFalse();
            a.fussFuerTest().weiter().knopf().fire();
            a.fussFuerTest().weiter().knopf().fire();
            assertThat(texte(a)).contains(de.studienplaner.service.LernplanText.BEARBEITEN_HINWEIS);
            a.fussFuerTest().weiter().knopf().fire();
            assertThat(GESPEICHERT.get(0)[2]).as("bearbeitet den Plan 9").isEqualTo(9L);
            assertThat(GESPEICHERT.get(0)[1]).isNull();
        });
    }

    // ---------------------------------------------------------------- Stufen-Hilfe, Hinweis, ein Modul pro Plan, Links

    @Test
    void dieStufenHabenEinFragezeichenDerDoppelklickHinweisStehtUnterDerTabelleUndAllesIstGanzLesbar() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            ausgeschlossen = List.of();
            LernplanAssistent a = assistent(List.of(new Spez(1, "Englisch", 6, FERN, 50)));
            rendern(a);
            String erklaerung = "Rookie, Boss und Nerd sind Lernrhythmen. Für ein Modul mit 6 LP: Rookie etwa 40 h, Boss 56 h, Nerd 70 h. "
                    + "Mit deiner Einheitsdauer von 2 h sind das 20, 28 oder 35 Lerneinheiten.";
            assertThat(LernplanText.stufenErklaerung()).isEqualTo(erklaerung);
            // Spaltenkopf und Panel haben je ein ?-Symbol mit diesem Text; der alte Link ist weg
            long symbole = alle(a).stream().filter(n -> n instanceof javafx.scene.control.Label l && l.getTooltip() != null
                    && erklaerung.equals(l.getTooltip().getText())).count();
            assertThat(symbole).as("Kopf der Tabelle und Zeile im Panel").isGreaterThanOrEqualTo(2);
            assertThat(texte(a)).doesNotContain("Welche Stufe passt zu mir? ›").contains("Doppelklick auf einen Eintrag zum Bearbeiten.");
            assertThat(texte(a)).contains("Ziel-Stufe");
            assertThat(alle(a).stream().filter(n -> n instanceof ComboBox<?> c && !c.getItems().isEmpty()
                    && c.getItems().get(0) instanceof Lernstufe)).hasSizeGreaterThanOrEqualTo(2);
            keineAuslassungspunkte(a);
            SeitenPruefung.pruefe("Lernplan Module Stufen", assistent(List.of(new Spez(1, "Englisch", 6, FERN, 50))));
        });
    }

    @Test
    void moduleInEinemAnderenPlanStehenAlsRuhigeZeileMitLinkUndSindSieAlleVergebenStehtDerLeerzustand() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            int[] klausuren = {0};
            java.util.List<Navigationsziel> ziele = new ArrayList<>();
            ausgeschlossen = List.of(new LernplanService.Ausschluss("Recht", 9L, "Mein Plan"));
            try {
            LernplanAssistent a = new LernplanAssistent(dienst(List.of(new Spez(1, "Englisch", 6, FERN, 50))), 1L, null, () -> { },
                    ziele::add, (v, d) -> { });
            rendern(a);
            assertThat(texte(a.ausschlussFuerTest())).contains("Recht ist schon im Lernplan ", "Mein Plan", ".");
            List<Long> geoeffnet = new ArrayList<>();
            a.planOeffnerSetzen(geoeffnet::add);
            alle(a.ausschlussFuerTest()).stream().filter(n -> n instanceof javafx.scene.control.Hyperlink h && h.getText().equals("Mein Plan"))
                    .map(n -> (javafx.scene.control.Hyperlink) n).findFirst().orElseThrow().fire();
            assertThat(geoeffnet).as("ohne Änderungen öffnet der Klick den Plan").containsExactly(9L);

            // alle Module vergeben: Leerzustand mit dem eigenen Satz
            LernplanAssistent leer = new LernplanAssistent(dienst(List.of()), 1L, null, () -> { }, z -> { }, (v, d) -> { });
            rendern(leer);
            assertThat(texte(leer)).contains("Alle Module mit Prüfung sind schon in einem Lernplan.");
            } finally {
                ausgeschlossen = List.of();
            }
        });
    }

    @Test
    void jederLinkInDenLernplanTextenRuftDieNavigationMitDemRichtigenZielUndKontextAuf() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            record Fall(String text, String wort, Navigationsziel ziel, Object kontext) { }
            for (Fall f : List.of(new Fall(LernplanText.ohneModuleErklaerung(3), "Planer", Navigationsziel.PLANER, "3"),
                    new Fall(LernplanText.TERMIN_FEHLT_LINK, "Klausuren", Navigationsziel.KLAUSUREN, null),
                    new Fall(LernplanText.OPTIONEN_HINWEIS, "Optionen", Navigationsziel.OPTIONEN, "Lernplaner"))) {
                List<Object[]> aufrufe = new ArrayList<>();
                javafx.scene.text.TextFlow fluss = VerweisText.bauenMitKontext(f.text(), "lern-hinweis", (z, k) -> aufrufe.add(new Object[] {z, k}));
                rendern(fluss);
                alle(fluss).stream().filter(n -> n instanceof javafx.scene.control.Hyperlink h && h.getText().equals(f.wort()))
                        .map(n -> (javafx.scene.control.Hyperlink) n).findFirst().orElseThrow().fire();
                assertThat(aufrufe).as(f.wort()).hasSize(1);
                assertThat(aufrufe.get(0)[0]).isEqualTo(f.ziel());
                assertThat(aufrufe.get(0)[1]).isEqualTo(f.kontext());
            }
        });
    }

    @Test
    void mitBonusStehtDieZahlAlsPlanPlusBonusMitFragezeichenUndDieListeZeigtDenBonus() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            LernplanPlan plan = new LernplanPlan(3L, "Mein Plan", "WiSe 2026/27", true, 0, List.of(
                    new ModulFortschritt("Mathe", Lernstufe.BOSS, Stufe.NERD, 105 * 60, 105 * 60, 15 * 60),
                    new ModulFortschritt("Info", Lernstufe.BOSS, Stufe.BOSS, 80 * 60, 105 * 60, 0)));
            LernplanAnsicht seite = new LernplanAnsicht(() -> List.of(plan), () -> { }, p -> { }, p -> { }, p -> { });
            rendern(seite);
            seite.tabelleFuerTest().getSelectionModel().select(0);
            rendern(seite);
            assertThat(texte(seite.rechtsFuerTest())).anyMatch(t -> t.equals("105 + 15 h"))
                    .anyMatch(t -> t.equals("80 von 105 h")).contains("?");
            assertThat(alle(seite.rechtsFuerTest()).stream().filter(n -> n instanceof Label l && l.getTooltip() != null
                    && l.getTooltip().getText().equals("105 h waren im Plan. 15 h hast du zusätzlich gelernt."))).hasSize(1);
            assertThat(texte(seite.tabelleFuerTest())).anyMatch(t -> t.startsWith("88 %") && t.endsWith("+ 15 h"));
            keineAuslassungspunkte(seite);
        });
    }

    @Test
    void dieStatistikDesPlansLaeuftBeiLangenNamenNichtUeberUndZeigtJeModulEinenBlock() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            String lang = "Grundlagen der angewandten theoretischen Informatik und ihrer vielen Teilgebiete im Studium";
            LernplanPlan plan = new LernplanPlan(3L, "Lernplan Wintersemester 2026/27 mit sehr langem Namen", "WiSe 2026/27 und später", true, 0,
                    List.of(new ModulFortschritt(lang, Lernstufe.NERD, Stufe.BOSS, 90, 56 * 60),
                            new ModulFortschritt("Info", Lernstufe.BOSS, Stufe.BOSS, 105 * 60, 105 * 60, 15 * 60),
                            new ModulFortschritt("Recht", Lernstufe.BOSS, Stufe.LUECKE, 0, 60 * 20)));
            LernplanAnsicht seite = new LernplanAnsicht(() -> List.of(plan), () -> { }, p -> { }, p -> { }, p -> { });
            rendern(seite);
            seite.tabelleFuerTest().getSelectionModel().select(0);
            assertThat(PanelBreitenPruefung.pruefe("Lernplan-Statistik", seite.rechtsFuerTest())).isEmpty();
            List<String> t = texte(seite.rechtsFuerTest());
            assertThat(t).contains("1,5 von 56 h", "Ziel Nerd", "Der Plan reicht nur für Boss.", "105 + 15 h",
                    "Der Plan reicht noch nicht für Rookie.").doesNotContain("Ziel Nerd · Plan Boss");
        });
    }

    @Test
    void dieZielStufeAendertManNurInDerTabelleOderObenFuerAlleModule() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            LernplanAssistent a = assistent(List.of(new Spez(1, "Englisch", 6, FERN, 50), new Spez(2, "Recht", 6, FERN, 60)));
            rendern(a);
            // Panel: "Ziel  Boss" als Text, ohne Dropdown
            assertThat(texte(a.panelFuerTest())).contains("Ziel", "Boss");
            assertThat(alle(a.panelFuerTest()).stream().filter(n -> n instanceof ComboBox<?>)).isEmpty();
            // oben: "Ziel für alle Module" setzt alle Zeilen
            assertThat(texte(a)).contains("Ziel für alle Module");
            a.zielAlleFuerTest().setValue(Lernstufe.NERD);
            assertThat(a.entwurfFuerTest().ziel(1L)).isEqualTo(Lernstufe.NERD);
            assertThat(a.entwurfFuerTest().ziel(2L)).isEqualTo(Lernstufe.NERD);
            // Einzeländerung in der Tabelle bleibt möglich
            a.entwurfFuerTest().setZiel(2L, Lernstufe.ROOKIE);
            assertThat(a.entwurfFuerTest().ziel(1L)).isEqualTo(Lernstufe.NERD);
            assertThat(a.entwurfFuerTest().ziel(2L)).isEqualTo(Lernstufe.ROOKIE);
            // der Kopf der Spalte ist die einzige Stelle mit Dropdown je Modul
            assertThat(alle(a.tabelleFuerTest()).stream().filter(n -> n instanceof ComboBox<?> c && !c.getItems().isEmpty()
                    && c.getItems().get(0) instanceof Lernstufe)).isNotEmpty();
        });
    }

    @Test
    void inSchritt1UndSchritt2StehtDieZeileZuDenLerneinstellungenMitLinkAufDenReiterLernplaner() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            List<Object[]> aufrufe = new ArrayList<>();
            LernplanAssistent a = assistent(List.of(new Spez(1, "Englisch", 6, FERN, 50)));
            a.navigationMitKontextSetzen((ziel, kontext) -> aufrufe.add(new Object[] {ziel, kontext}));
            rendern(a);
            for (int schritt = 0; schritt < 2; schritt++) {
                assertThat(texte(a)).contains("Lerndauer, Abstände und Tageslimit änderst du in den ");
                alle(a).stream().filter(n -> n instanceof javafx.scene.control.Hyperlink h && h.getText().equals("Optionen"))
                        .map(n -> (javafx.scene.control.Hyperlink) n).findFirst().orElseThrow().fire();
                if (schritt == 0) {
                    a.fussFuerTest().weiter().knopf().fire();
                    rendern(a);
                }
            }
            assertThat(aufrufe).hasSize(2);
            assertThat(aufrufe).allSatisfy(x -> {
                assertThat(x[0]).isEqualTo(Navigationsziel.OPTIONEN);
                assertThat(x[1]).isEqualTo("Lernplaner");
            });
            keineAuslassungspunkte(a);
        });
    }

    @Test
    void derPlanerLinkTraegtDasSemesterDesLernplansAlsKontext() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            List<Object[]> aufrufe = new ArrayList<>();
            LernplanAssistent a = assistent(List.of());
            a.navigationMitKontextSetzen((ziel, kontext) -> aufrufe.add(new Object[] {ziel, kontext}));
            rendern(a);
            alle(a).stream().filter(n -> n instanceof javafx.scene.control.Hyperlink h && h.getText().equals("Planer"))
                    .map(n -> (javafx.scene.control.Hyperlink) n).findFirst().orElseThrow().fire();
            assertThat(aufrufe).hasSize(1);
            assertThat(aufrufe.get(0)[0]).isEqualTo(Navigationsziel.PLANER);
            assertThat(aufrufe.get(0)[1]).isEqualTo(String.valueOf(a.entwurfFuerTest().semester().nummer()));
        });
    }

    // ---------------------------------------------------------------- Entwürfe: Zwischenspeichern und Weitermachen

    private static LernplanAssistent mitEntwurf(List<Spez> module, FakeEntwurfService f) {
        LernplanAssistent a = assistent(module);
        a.entwurfSteuerungSetzen(new EntwurfSteuerung(f, 1L));
        return a;
    }

    private static javafx.scene.control.Button knopf(javafx.scene.control.Alert dialog, javafx.scene.control.ButtonBar.ButtonData art) {
        return dialog.getDialogPane().getButtonTypes().stream().filter(t -> t.getButtonData() == art)
                .map(t -> (javafx.scene.control.Button) dialog.getDialogPane().lookupButton(t)).findFirst().orElseThrow();
    }

    @Test
    void beimVerlassenFragtDerDialogNurBeiAenderungenUndAlleDreiAntwortenWirken() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            FormularAuswahl.Antwort[] antwort = {FormularAuswahl.Antwort.ABBRECHEN};
            int[] gefragt = {0};
            EntwurfDialoge.zwischenFrage = () -> {
                gefragt[0]++;
                return antwort[0];
            };
            try {
                FakeEntwurfService f = new FakeEntwurfService();
                LernplanAssistent a = mitEntwurf(List.of(new Spez(1, "Mathe", 6, FERN, 60)), f);
                rendern(a);
                FormularAuswahl.waechterZuruecksetzen();
                assertThat(a.verlassenErlaubt()).as("ohne Änderungen still").isTrue();
                assertThat(gefragt[0]).isZero();

                a.nameFeldFuerTest().setText("Mein Plan");
                assertThat(a.hatAenderungen()).isTrue();
                FormularAuswahl.waechterZuruecksetzen();
                assertThat(a.verlassenErlaubt()).as("Zurück: bleibt").isFalse();
                assertThat(gefragt[0]).isEqualTo(1);
                assertThat(f.speicherungen).isZero();

                antwort[0] = FormularAuswahl.Antwort.VERWERFEN;
                FormularAuswahl.waechterZuruecksetzen();
                assertThat(a.verlassenErlaubt()).as("Nicht speichern: verlässt").isTrue();
                assertThat(f.speicherungen).isZero();

                a.nameFeldFuerTest().setText("Mein anderer Plan");
                antwort[0] = FormularAuswahl.Antwort.SPEICHERN;
                FormularAuswahl.waechterZuruecksetzen();
                assertThat(a.verlassenErlaubt()).as("Zwischenspeichern: speichert und verlässt").isTrue();
                assertThat(f.speicherungen).isEqualTo(1);
                var gespeichert = f.laden(1L, de.studienplaner.service.EntwurfService.Art.LERNPLAN).orElseThrow();
                assertThat(gespeichert.daten()).contains("Mein anderer Plan");
                assertThat(gespeichert.schritt()).isZero();
                assertThat(gespeichert.beschreibung()).isEqualTo("Mein anderer Plan");
                // danach ist nichts mehr neu: kein erneutes Fragen
                gefragt[0] = 0;
                FormularAuswahl.waechterZuruecksetzen();
                assertThat(a.hatAenderungen()).isFalse();
                assertThat(a.verlassenErlaubt()).isTrue();
                assertThat(gefragt[0]).isZero();
            } finally {
                EntwurfDialoge.zwischenFrage = EntwurfDialoge::zwischenspeichernFragenFuerTest;
                FormularAuswahl.waechterZuruecksetzen();
            }
        });
    }

    @Test
    void derLinkPlanerLoestDenDialogAusUndZurueckBleibtImAblauf() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            int[] gefragt = {0};
            FormularAuswahl.Antwort[] antwort = {FormularAuswahl.Antwort.ABBRECHEN};
            EntwurfDialoge.zwischenFrage = () -> {
                gefragt[0]++;
                return antwort[0];
            };
            List<String> gezeigt = new ArrayList<>();
            FakeEntwurfService f = new FakeEntwurfService();
            LernplanAssistent a = mitEntwurf(List.of(), f);
            NavigationsSteuerung nav = new NavigationsSteuerung(a::verlassenErlaubt, z -> { });
            nav.registrierenMitKontext(Navigationsziel.PLANER, k -> nav.seiteZeigen(Navigationsziel.PLANER, () -> gezeigt.add("Planer " + k)));
            nav.setzeAktuell(Navigationsziel.LERNPLANER);
            a.navigationMitKontextSetzen(nav::geheZu);
            rendern(a);
            a.nameFeldFuerTest().setText("Plan mit Änderung");

            FormularAuswahl.waechterZuruecksetzen();
            alle(a).stream().filter(n -> n instanceof javafx.scene.control.Hyperlink h && h.getText().equals("Planer"))
                    .map(n -> (javafx.scene.control.Hyperlink) n).findFirst().orElseThrow().fire();
            assertThat(gefragt[0]).as("der Link löst den Dialog aus").isEqualTo(1);
            assertThat(gezeigt).as("Zurück: der Planer öffnet nicht").isEmpty();

            antwort[0] = FormularAuswahl.Antwort.SPEICHERN;
            FormularAuswahl.waechterZuruecksetzen();
            alle(a).stream().filter(n -> n instanceof javafx.scene.control.Hyperlink h && h.getText().equals("Planer"))
                    .map(n -> (javafx.scene.control.Hyperlink) n).findFirst().orElseThrow().fire();
            assertThat(gezeigt).as("Zwischenspeichern: der Planer öffnet").hasSize(1);
            assertThat(f.vorhanden(1L, de.studienplaner.service.EntwurfService.Art.LERNPLAN)).isTrue();
            FormularAuswahl.waechterZuruecksetzen();
        });
    }

    @Test
    void dieDialogeHabenDieVerlangtenTexteKnoepfeUndPassenVollstaendigInsFenster() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            javafx.scene.control.Alert zwischen = EntwurfDialoge.zwischenspeichernDialog();
            assertThat(zwischen.getTitle()).isEqualTo("Zwischenspeichern?");
            assertThat(zwischen.getContentText()).isEqualTo("Möchtest du deinen Stand speichern, um später weiterzumachen?");
            assertThat(zwischen.getDialogPane().getButtonTypes()).extracting(javafx.scene.control.ButtonType::getText)
                    .containsExactly("Zwischenspeichern", "Nicht speichern", "Zurück");
            assertThat(knopf(zwischen, javafx.scene.control.ButtonBar.ButtonData.YES).isDefaultButton()).isTrue();

            javafx.scene.control.Alert weiter = EntwurfDialoge.fortsetzenDialog("Lernplan WiSe 2026/27, Schritt 2 von 3, zuletzt bearbeitet gestern.");
            assertThat(weiter.getTitle()).isEqualTo("Weiter machen, wo du zuletzt aufgehört hast?");
            assertThat(weiter.getContentText()).isEqualTo("Lernplan WiSe 2026/27, Schritt 2 von 3, zuletzt bearbeitet gestern.");
            assertThat(weiter.getDialogPane().getButtonTypes()).extracting(javafx.scene.control.ButtonType::getText)
                    .containsExactly("Weitermachen", "Löschen und neu beginnen", "Abbrechen");
            assertThat(knopf(weiter, javafx.scene.control.ButtonBar.ButtonData.YES).isDefaultButton()).isTrue();

            // gerendert: alle Texte vollständig, der Dialog passt ins Fenster (1280 x 820)
            for (javafx.scene.control.Alert dialog : List.of(zwischen, weiter)) {
                javafx.scene.control.DialogPane pane = dialog.getDialogPane();
                pane.getScene().getStylesheets().add(LernplanSeiteTest.class.getResource("/studienplaner.css").toExternalForm());
                for (int i = 0; i < 3; i++) {
                    pane.applyCss();
                    pane.autosize();
                    pane.layout();
                }
                assertThat(pane.getWidth()).isLessThan(1280);
                assertThat(pane.getHeight()).isLessThan(820);
                for (Node n : alle(pane)) {
                    if (n instanceof Labeled l && l.getText() != null && !l.getText().isEmpty()) {
                        assertThat(l.getText()).doesNotContain("…");
                        for (Node t : l.lookupAll(".text")) {
                            if (t instanceof Text text && !text.getText().isEmpty()) {
                                assertThat(text.getText()).doesNotContain("…");
                            }
                        }
                    }
                    if (n.isVisible() && n != pane) {
                        assertThat(n.localToScene(n.getBoundsInLocal()).getMaxX()).isLessThanOrEqualTo(pane.getWidth() + 0.5);
                        assertThat(n.localToScene(n.getBoundsInLocal()).getMaxY()).isLessThanOrEqualTo(pane.getHeight() + 0.5);
                    }
                }
            }

            // simulierte Klicks auf die echten Knöpfe
            for (var fall : List.of(java.util.Map.entry(javafx.scene.control.ButtonBar.ButtonData.YES, FormularAuswahl.Antwort.SPEICHERN),
                    java.util.Map.entry(javafx.scene.control.ButtonBar.ButtonData.NO, FormularAuswahl.Antwort.VERWERFEN),
                    java.util.Map.entry(javafx.scene.control.ButtonBar.ButtonData.CANCEL_CLOSE, FormularAuswahl.Antwort.ABBRECHEN))) {
                javafx.scene.control.Alert d = EntwurfDialoge.zwischenspeichernDialog();
                knopf(d, fall.getKey()).fire();
                assertThat(EntwurfDialoge.antwort(d)).isEqualTo(fall.getValue());
            }
            for (var fall : List.of(java.util.Map.entry(javafx.scene.control.ButtonBar.ButtonData.YES, EntwurfDialoge.Fortsetzen.WEITERMACHEN),
                    java.util.Map.entry(javafx.scene.control.ButtonBar.ButtonData.NO, EntwurfDialoge.Fortsetzen.LOESCHEN),
                    java.util.Map.entry(javafx.scene.control.ButtonBar.ButtonData.CANCEL_CLOSE, EntwurfDialoge.Fortsetzen.ABBRECHEN))) {
                javafx.scene.control.Alert d = EntwurfDialoge.fortsetzenDialog("x");
                knopf(d, fall.getKey()).fire();
                assertThat(EntwurfDialoge.fortsetzen(d)).isEqualTo(fall.getValue());
            }
        });
    }

    @Test
    void beimOeffnenMitEntwurfFragtDerDialogUndAlleDreiAntwortenWirken() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            FakeEntwurfService f = new FakeEntwurfService();
            // erster Ablauf: Eingaben machen, weiter zum Wochenplan, zwischenspeichern
            LernplanAssistent erster = mitEntwurf(List.of(new Spez(1, "Mathe", 6, FERN, 60)), f);
            rendern(erster);
            erster.nameFeldFuerTest().setText("Mein Plan");
            erster.zielAlleFuerTest().setValue(Lernstufe.NERD);
            erster.entwurfFuerTest().setLernfrei(List.of(new de.studienplaner.service.LernfreieZeit.Zeitraum(LocalDate.of(2027, 2, 1),
                    LocalDate.of(2027, 2, 3))));
            erster.fussFuerTest().weiter().knopf().fire();
            assertThat(erster.schrittFuerTest()).isEqualTo(1);
            new EntwurfSteuerung(f, 1L).speichern(erster);

            String[] frage = {null};
            EntwurfDialoge.Fortsetzen[] antwort = {EntwurfDialoge.Fortsetzen.ABBRECHEN};
            EntwurfDialoge.fortsetzenFrage = text -> {
                frage[0] = text;
                return antwort[0];
            };
            try {
                // Abbrechen: der Entwurf bleibt, der Ablauf wird nicht geöffnet
                LernplanAssistent a = mitEntwurf(List.of(new Spez(1, "Mathe", 6, FERN, 60)), f);
                EntwurfSteuerung steuerung = new EntwurfSteuerung(f, 1L);
                assertThat(steuerung.beimOeffnen(a)).isEqualTo(EntwurfSteuerung.Start.ABGEBROCHEN);
                assertThat(frage[0]).isEqualTo("Mein Plan, Schritt 2 von 3, zuletzt bearbeitet gestern.");
                assertThat(f.vorhanden(1L, de.studienplaner.service.EntwurfService.Art.LERNPLAN)).isTrue();

                // Weitermachen: gespeicherter Schritt, gespeicherte Eingaben, keine offene Änderung
                antwort[0] = EntwurfDialoge.Fortsetzen.WEITERMACHEN;
                LernplanAssistent b = mitEntwurf(List.of(new Spez(1, "Mathe", 6, FERN, 60)), f);
                assertThat(steuerung.beimOeffnen(b)).isEqualTo(EntwurfSteuerung.Start.FORTGESETZT);
                rendern(b);
                assertThat(b.schrittFuerTest()).isEqualTo(1);
                assertThat(b.nameFeldFuerTest().getText()).isEqualTo("Mein Plan");
                assertThat(b.entwurfFuerTest().zielStufe()).isEqualTo(Lernstufe.NERD);
                assertThat(b.entwurfFuerTest().lernfrei()).hasSize(1);
                assertThat(b.hatAenderungen()).isFalse();

                // Löschen und neu beginnen: ohne weitere Rückfrage leer
                antwort[0] = EntwurfDialoge.Fortsetzen.LOESCHEN;
                LernplanAssistent c = mitEntwurf(List.of(new Spez(1, "Mathe", 6, FERN, 60)), f);
                assertThat(steuerung.beimOeffnen(c)).isEqualTo(EntwurfSteuerung.Start.BEGONNEN);
                assertThat(f.vorhanden(1L, de.studienplaner.service.EntwurfService.Art.LERNPLAN)).isFalse();
                assertThat(c.schrittFuerTest()).isZero();
                assertThat(c.entwurfFuerTest().lernfrei()).isEmpty();
                // ohne Entwurf fragt nichts
                frage[0] = null;
                assertThat(steuerung.beimOeffnen(c)).isEqualTo(EntwurfSteuerung.Start.BEGONNEN);
                assertThat(frage[0]).isNull();
            } finally {
                EntwurfDialoge.fortsetzenFrage = EntwurfDialoge::fortsetzenFragenFuerTest;
            }
        });
    }

    @Test
    void einUnlesbarerEntwurfWirdVerworfenDerAblaufBeginntLeerOhneAbsturz() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            FakeEntwurfService f = new FakeEntwurfService();
            f.speichern(1L, de.studienplaner.service.EntwurfService.Art.LERNPLAN, 1, "Kaputt", "{kaputt");
            EntwurfDialoge.fortsetzenFrage = text -> EntwurfDialoge.Fortsetzen.WEITERMACHEN;
            try {
                LernplanAssistent a = mitEntwurf(List.of(new Spez(1, "Mathe", 6, FERN, 60)), f);
                assertThat(new EntwurfSteuerung(f, 1L).beimOeffnen(a)).isEqualTo(EntwurfSteuerung.Start.BEGONNEN);
                assertThat(f.vorhanden(1L, de.studienplaner.service.EntwurfService.Art.LERNPLAN)).isFalse();
                rendern(a);
                assertThat(a.schrittFuerTest()).isZero();
            } finally {
                EntwurfDialoge.fortsetzenFrage = EntwurfDialoge::fortsetzenFragenFuerTest;
            }
        });
    }

    @Test
    void nachDemSpeichernDesPlansIstDerEntwurfGeloescht() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            GESPEICHERT.clear();
            speicherFehler = null;
            vorhanden = java.util.Optional.empty();
            FakeEntwurfService f = new FakeEntwurfService();
            f.speichern(1L, de.studienplaner.service.EntwurfService.Art.LERNPLAN, "3", 1, "Plan", "{}"); // Semester des Assistenten
            LernplanAssistent a = mitEntwurf(List.of(new Spez(1, "Mathe", 6, FERN, 60)), f);
            rendern(a);
            a.fussFuerTest().weiter().knopf().fire();
            a.fussFuerTest().weiter().knopf().fire();
            a.fussFuerTest().weiter().knopf().fire();
            assertThat(GESPEICHERT).hasSize(1);
            assertThat(f.vorhanden(1L, de.studienplaner.service.EntwurfService.Art.LERNPLAN)).isFalse();
        });
    }

    // ---------------------------------------------------------------- Entwürfe in der Liste

    private static EntwurfAblauf ablaufFuerSemester(int semester, int schritt, String name) {
        return new EntwurfAblauf() {
            public EntwurfService.Art art() { return EntwurfService.Art.LERNPLAN; }
            public String schluessel() { return String.valueOf(semester); }
            public int schritt() { return schritt; }
            public int schritteGesamt() { return 3; }
            public String beschreibung() { return name; }
            public String entwurfAlsText() { return "{\"semesterNummer\":" + semester + "}"; }
            public void entwurfLaden(String daten, int s) { }
        };
    }

    @Test
    void jedesSemesterHatHoechstensEinenEntwurfUndErsetzenFragtNach() {
        FakeEntwurfService f = new FakeEntwurfService();
        boolean[] ersetzen = {false};
        int[] fragen = {0};
        EntwurfDialoge.ersetzenFrage = () -> {
            fragen[0]++;
            return ersetzen[0];
        };
        try {
            new EntwurfSteuerung(f, 1L).speichern(ablaufFuerSemester(3, 1, "Plan A"));
            new EntwurfSteuerung(f, 1L).speichern(ablaufFuerSemester(4, 0, "Plan B"));
            assertThat(f.liste(1L, EntwurfService.Art.LERNPLAN)).hasSize(2);
            assertThat(fragen[0]).isZero();

            // frischer "Neuer Lernplan" für Semester 3: Behalten lässt den vorhandenen Entwurf stehen
            assertThat(new EntwurfSteuerung(f, 1L).speichern(ablaufFuerSemester(3, 2, "Plan C"))).isFalse();
            assertThat(f.liste(1L, EntwurfService.Art.LERNPLAN)).extracting(EntwurfService.Gespeichert::beschreibung)
                    .containsExactlyInAnyOrder("Plan A", "Plan B");
            // Ersetzen: weiter nur einer je Semester
            ersetzen[0] = true;
            assertThat(new EntwurfSteuerung(f, 1L).speichern(ablaufFuerSemester(3, 2, "Plan C"))).isTrue();
            assertThat(f.liste(1L, EntwurfService.Art.LERNPLAN)).extracting(EntwurfService.Gespeichert::beschreibung)
                    .containsExactlyInAnyOrder("Plan C", "Plan B");
            assertThat(fragen[0]).isEqualTo(2);
        } finally {
            EntwurfDialoge.ersetzenFrage = EntwurfDialoge::ersetzenFragenFuerTest;
        }
    }

    @Test
    void einGeoeffneterEntwurfWirdOhneFrageAktualisiertUndBeiSemesterwechselUmgezogen() {
        FakeEntwurfService f = new FakeEntwurfService();
        EntwurfDialoge.ersetzenFrage = () -> {
            throw new AssertionError("keine Rückfrage erwartet");
        };
        try {
            new EntwurfSteuerung(f, 1L).speichern(ablaufFuerSemester(3, 1, "Plan A"));
            Long id = f.liste(1L, EntwurfService.Art.LERNPLAN).get(0).id();
            EntwurfSteuerung steuerung = new EntwurfSteuerung(f, 1L);
            steuerung.fortsetzen(ablaufFuerSemester(3, 1, "Plan A"), id);
            steuerung.speichern(ablaufFuerSemester(3, 2, "Plan A neu"));
            assertThat(f.liste(1L, EntwurfService.Art.LERNPLAN)).extracting(EntwurfService.Gespeichert::schritt).containsExactly(2);
            steuerung.speichern(ablaufFuerSemester(4, 2, "Plan A in Semester 4"));
            assertThat(f.liste(1L, EntwurfService.Art.LERNPLAN)).extracting(EntwurfService.Gespeichert::schluessel).containsExactly("4");
            // Abschluss räumt nur den eigenen Entwurf weg
            new EntwurfSteuerung(f, 1L).speichern(ablaufFuerSemester(5, 0, "Anderer"));
            steuerung.abgeschlossen(ablaufFuerSemester(4, 2, "x"));
            assertThat(f.liste(1L, EntwurfService.Art.LERNPLAN)).extracting(EntwurfService.Gespeichert::schluessel).containsExactly("5");
        } finally {
            EntwurfDialoge.ersetzenFrage = EntwurfDialoge::ersetzenFragenFuerTest;
        }
    }

    @Test
    void dieListeHatDenEntwurfAlsUnvollstaendigeZeileNachDenPlaenen() {
        FakeEntwurfService f = new FakeEntwurfService();
        LernplanEntwurf e = new LernplanEntwurf(HEUTE, Lernstufe.BOSS, SEMESTER.get(1));
        e.setName("Mein Entwurf");
        f.speichern(1L, EntwurfService.Art.LERNPLAN, "3", 1, "Mein Entwurf", de.studienplaner.service.EntwurfJson.schreiben(e.alsDaten()));
        f.speichern(1L, EntwurfService.Art.LERNPLAN, "4", 0, "Kaputter Entwurf", "{kaputt");
        LernplanService dienst = new LernplanService(null, null, null, null, null, null, null, null) {
            @Override public LocalDate heute() { return HEUTE; }
            @Override public List<LernplanPlan> plaene(Long profilId) { return List.of(new LernplanPlan("Fertig", "SoSe 2026", false, List.of())); }
            @Override public List<Long> modulIds(Long profilId, LernplanEntwurf entwurf) { return List.of(1L, 2L); }
        };
        List<LernplanPlan> liste = dienst.plaeneMitEntwuerfen(1L, f.liste(1L, EntwurfService.Art.LERNPLAN));
        assertThat(liste).hasSize(3);
        assertThat(liste.get(0).istEntwurf()).isFalse();
        LernplanPlan entwurf = liste.stream().filter(p -> "Mein Entwurf".equals(p.name())).findFirst().orElseThrow();
        assertThat(entwurf.semester()).isEqualTo("WiSe 2026/27");
        assertThat(entwurf.aktiv()).isFalse();
        assertThat(entwurf.modulText()).isEqualTo("2");
        assertThat(entwurf.entwurf().status()).isEqualTo("Unvollständig, Schritt 2 von 3, zuletzt bearbeitet gestern.");
        LernplanPlan kaputt = liste.stream().filter(p -> "Kaputter Entwurf".equals(p.name())).findFirst().orElseThrow();
        assertThat(kaputt.modulText()).isEqualTo("–");
        assertThat(kaputt.entwurf().schritt()).isZero();
    }

    private static LernplanPlan entwurfsZeile() {
        return new LernplanPlan(null, "Mein Entwurf", "WiSe 2026/27", false, 0, List.of(), new LernplanPlan.EntwurfInfo(11L, 1, 3, 2,
                "Unvollständig, Schritt 2 von 3, zuletzt bearbeitet gestern."));
    }

    @Test
    void dieListeZeigtEntwurfUndPlanUndDerEntwurfLaesstSichFortsetzen() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            List<LernplanPlan> bearbeitet = new ArrayList<>();
            List<LernplanPlan> geloescht = new ArrayList<>();
            String[] frage = {null};
            LernplanPlan fertig = new LernplanPlan(3L, "Fertiger Plan", "SoSe 2026", true, 0, List.of());
            LernplanAnsicht seite = new LernplanAnsicht(() -> List.of(fertig, entwurfsZeile()), () -> { }, bearbeitet::add, p -> { },
                    geloescht::add, (titel, text, ja) -> {
                        frage[0] = titel + "|" + text;
                        return true;
                    });
            rendern(seite);
            keineAuslassungspunkte(seite);
            assertThat(texte(seite)).contains("Fertiger Plan", "Mein Entwurf", "✓ Aktiv", "Unvollständig", "Schritt 2 von 3", "WiSe 2026/27")
                    .doesNotContain("Du hast einen Lernplan begonnen. ");
            SeitenPruefung.pruefe("Lernplaner mit Entwurf", new LernplanAnsicht(() -> List.of(fertig, entwurfsZeile()), () -> { }, p -> { },
                    p -> { }, p -> { }));

            seite.tabelleFuerTest().getSelectionModel().select(1);
            rendern(seite);
            assertThat(texte(seite)).contains("Unvollständig, Schritt 2 von 3, zuletzt bearbeitet gestern.", "Weitermachen");
            assertThat(seite.aktivFuerTest().grund()).isEqualTo("Der Plan ist noch nicht fertig.");
            Button weiter = alle(seite).stream().filter(n -> n instanceof Button b && "Weitermachen".equals(b.getText()))
                    .map(n -> (Button) n).findFirst().orElseThrow();
            weiter.fire();
            seite.bearbeitenFuerTest().knopf().fire();

            // Doppelklick auf die Entwurfszeile
            javafx.scene.control.TableRow<?> zeile = alle(seite).stream().filter(n -> n instanceof javafx.scene.control.TableRow<?> r
                    && r.getItem() instanceof LernplanPlan p && p.istEntwurf()).map(n -> (javafx.scene.control.TableRow<?>) n).findFirst()
                    .orElseThrow();
            zeile.fireEvent(new javafx.scene.input.MouseEvent(javafx.scene.input.MouseEvent.MOUSE_CLICKED, 1, 1, 1, 1,
                    javafx.scene.input.MouseButton.PRIMARY, 2, false, false, false, false, true, false, false, true, false, false, null));
            assertThat(bearbeitet).hasSize(3).allMatch(LernplanPlan::istEntwurf);

            seite.loeschenFuerTest().knopf().fire();
            assertThat(frage[0]).startsWith("Entwurf löschen|").contains("Mein Entwurf");
            assertThat(geloescht).extracting(LernplanPlan::name).containsExactly("Mein Entwurf");
        });
    }

    @Test
    void einKlickAufDenEntwurfOeffnetDenAblaufImGespeichertenSchrittMitDenEingaben() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            FakeEntwurfService f = new FakeEntwurfService();
            LernplanAssistent erster = mitEntwurf(List.of(new Spez(1, "Mathe", 6, FERN, 60)), f);
            rendern(erster);
            erster.nameFeldFuerTest().setText("Mein Plan");
            erster.fussFuerTest().weiter().knopf().fire();
            assertThat(erster.schrittFuerTest()).isEqualTo(1);
            new EntwurfSteuerung(f, 1L).speichern(erster);
            Long id = f.liste(1L, EntwurfService.Art.LERNPLAN).get(0).id();

            LernplanAssistent[] geoeffnet = {null};
            LernplanPlan zeile = new LernplanPlan(null, "Mein Plan", "WiSe 2026/27", false, 0, List.of(),
                    new LernplanPlan.EntwurfInfo(id, 1, 3, 1, "Unvollständig, Schritt 2 von 3, zuletzt bearbeitet gestern."));
            LernplanAnsicht seite = new LernplanAnsicht(() -> List.of(zeile), () -> { }, plan -> {
                geoeffnet[0] = assistent(List.of(new Spez(1, "Mathe", 6, FERN, 60)));
                new EntwurfSteuerung(f, 1L).fortsetzen(geoeffnet[0], plan.entwurf().entwurfId());
            }, p -> { }, p -> { });
            rendern(seite);
            seite.tabelleFuerTest().getSelectionModel().select(0);
            seite.bearbeitenFuerTest().knopf().fire();
            assertThat(geoeffnet[0].schrittFuerTest()).as("gespeicherter Schritt").isEqualTo(1);
            assertThat(geoeffnet[0].nameFeldFuerTest().getText()).isEqualTo("Mein Plan");
        });
    }

    @Test
    void klickAufDenPlanSpeichertDenEntwurfUndOeffnetDenPlanMitRueckwegUndDerLeerzustandHatLinks() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            ausgeschlossen = List.of(new LernplanService.Ausschluss("Recht", 9L, "Mein Plan"), new LernplanService.Ausschluss("Steuern", 9L, "Mein Plan"));
            try {
                FakeEntwurfService f = new FakeEntwurfService();
                LernplanAssistent a = new LernplanAssistent(dienst(List.of(new Spez(1, "Englisch", 6, FERN, 50))), 1L, null, () -> { },
                        z -> { }, (v, d) -> { });
                a.entwurfSteuerungSetzen(new EntwurfSteuerung(f, 1L));
                List<Long[]> geoeffnet = new ArrayList<>();
                a.planVomEntwurfOeffnerSetzen((plan, entwurf) -> geoeffnet.add(new Long[] {plan, entwurf}));
                rendern(a);
                alle(a.ausschlussFuerTest()).stream().filter(n -> n instanceof javafx.scene.control.Hyperlink h && h.getText().equals("Mein Plan"))
                        .map(n -> (javafx.scene.control.Hyperlink) n).findFirst().orElseThrow().fire();
                assertThat(f.liste(1L, EntwurfService.Art.LERNPLAN)).hasSize(1);
                assertThat(geoeffnet).hasSize(1);
                assertThat(geoeffnet.get(0)[0]).isEqualTo(9L);
                assertThat(geoeffnet.get(0)[1]).isEqualTo(f.liste(1L, EntwurfService.Art.LERNPLAN).get(0).id());
                assertThat(a.hatAenderungen()).as("zwischengespeichert: keine Rückfrage beim Wechsel").isFalse();

                // der geöffnete Plan zeigt den Rückweg zum Entwurf
                boolean[] zurueck = {false};
                LernplanAssistent plan = new LernplanAssistent(dienst(List.of()), 1L, 9L, () -> { }, z -> { }, (v, d) -> { });
                plan.zurueckZumEntwurfSetzen(() -> zurueck[0] = true);
                rendern(plan);
                alle(plan).stream().filter(n -> n instanceof Button b && "Zurück zum vorherigen Lernplan".equals(b.getText()))
                        .map(n -> (Button) n).findFirst().orElseThrow().fire();
                assertThat(zurueck[0]).isTrue();

                // Leerzustand: Link zum Planer und ein Link je Plan (Plan nur einmal, auch bei zwei Modulen)
                LernplanAssistent leer = new LernplanAssistent(dienst(List.of()), 1L, null, () -> { }, z -> { }, (v, d) -> { });
                rendern(leer);
                List<Long> plaene = new ArrayList<>();
                leer.planOeffnerSetzen(plaene::add);
                List<javafx.scene.control.Hyperlink> links = alle(leer.tabelleFuerTest().getPlaceholder()).stream()
                        .filter(n -> n instanceof javafx.scene.control.Hyperlink).map(n -> (javafx.scene.control.Hyperlink) n).toList();
                assertThat(links).extracting(javafx.scene.control.Hyperlink::getText).containsExactly("Planer", "Mein Plan");
                links.get(1).fire();
                assertThat(plaene).containsExactly(9L);
            } finally {
                ausgeschlossen = List.of();
            }
        });
    }

    @Test
    void dieStufenErklaerungIstEinLinkMitPfeilUndKeinInfoSymbol() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            LernplanAssistent a = assistent(List.of(new Spez(1, "Mathe", 6, FERN, 60)));
            rendern(a);
            javafx.scene.control.Hyperlink link = alle(a).stream().filter(n -> n instanceof javafx.scene.control.Hyperlink h
                    && h.getText().startsWith("Was bedeutet Rookie, Boss und Nerd?")).map(n -> (javafx.scene.control.Hyperlink) n)
                    .findFirst().orElseThrow();
            assertThat(link.getText()).isEqualTo("Was bedeutet Rookie, Boss und Nerd? ›");
            assertThat(link.getStyleClass()).contains("text-link");
        });
    }
}
