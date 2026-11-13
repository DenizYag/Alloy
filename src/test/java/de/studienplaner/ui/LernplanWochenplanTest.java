package de.studienplaner.ui;

import de.studienplaner.model.KalenderArt;
import de.studienplaner.service.KalenderTermin;
import de.studienplaner.service.Lernstufe;
import de.studienplaner.service.Lernstufenbewertung.Stufe;
import de.studienplaner.service.LernOptionen;
import de.studienplaner.service.LernplanAnalyse;
import de.studienplaner.service.LernplanAnalyse.Einheit;
import de.studienplaner.service.LernplanAnalyse.ModulErgebnis;
import de.studienplaner.service.LernplanAnalyse.Zustand;
import de.studienplaner.service.LernplanEntwurf;
import de.studienplaner.service.LernplanSemester;
import de.studienplaner.service.LernplanService;
import de.studienplaner.service.LernplanText;
import de.studienplaner.service.LernplanWochenplan;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Labeled;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static org.assertj.core.api.Assertions.assertThat;

/** Schritt 2 "Wochenplan": Wochenansicht im Kalenderstil bei 1280 x 820 (erfundene Einheiten und Termine, ohne Datenbank). */
@org.junit.jupiter.api.Tag("ui")
class LernplanWochenplanTest {

    private static final LocalDate HEUTE = LocalDate.of(2027, 1, 25); // ein Montag, KW 4
    private static final LocalDate PRUEFUNG = LocalDate.of(2027, 2, 17); // ein Mittwoch, KW 7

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
        Scene szene = new Scene(new javafx.scene.layout.BorderPane(seite), SeitenPruefung.BREITE, SeitenPruefung.HOEHE);
        szene.getStylesheets().add(LernplanWochenplanTest.class.getResource("/studienplaner.css").toExternalForm());
        for (int i = 0; i < 3; i++) {
            szene.getRoot().applyCss();
            szene.getRoot().layout();
        }
    }

    private static LernplanAnalyse.Ergebnis ergebnis(List<Einheit> einheiten) {
        ModulErgebnis m = new ModulErgebnis(1, "Mathematik", 6, PRUEFUNG, 3, 150 * 60L, 0, 0, einheiten.stream().mapToInt(Einheit::dauerMinuten).sum(),
                0, Stufe.LUECKE, Zustand.LUECKE, List.of(), new TreeMap<>());
        return new LernplanAnalyse.Ergebnis(List.of(m), new LernplanAnalyse.Bericht(150 * 60L, m.planbarMin(), 0, 0, 0, List.of()), einheiten);
    }

    private static List<Einheit> einheiten() {
        return List.of(new Einheit(1, LocalDate.of(2027, 1, 26), 9 * 60, 60), new Einheit(1, LocalDate.of(2027, 1, 28), 10 * 60, 90));
    }

    private static List<KalenderTermin> belegt() {
        return List.of(new KalenderTermin(100L, "Vorlesung Informatik", KalenderArt.VORLESUNG, "Vorlesung",
                KalenderArt.VORLESUNG.getTyp(), null, null, LocalDateTime.of(2027, 1, 25, 10, 0), LocalDateTime.of(2027, 1, 25, 12, 0),
                false, 100L, ""));
    }

    private static LernplanWochenplanAnsicht ansicht(LernplanAnalyse.Ergebnis e, int[] neu) {
        return new LernplanWochenplanAnsicht(e, Map.of(1L, "MA"), belegt(), java.util.List.of(), HEUTE, HEUTE, () -> neu[0]++);
    }

    @Test
    void dieErsteWocheZeigtEinheitenUndGraueTermineMitTitelSummeUndBalken() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            int[] neu = {0};
            LernplanWochenplanAnsicht a = ansicht(ergebnis(einheiten()), neu);
            rendern(a);

            assertThat(a.titelFuerTest().getText()).isEqualTo("KW 4, 25.–31.01.");
            assertThat(a.montagFuerTest()).isEqualTo(HEUTE);
            assertThat(texte(a)).contains("Mo 25", "Di 26", "So 31", "Vorlesung Informatik", "MA", "2,5 h in dieser Woche", "Dein Wochenplan",
                    "2,5 von 150 h");
            assertThat(alle(a).stream().filter(n -> n instanceof KalenderZeitansicht.BlockKnoten)).as("zwei Lerneinheiten").hasSize(2);
            assertThat(alle(a).stream().filter(n -> n.getStyleClass().contains("wochenplan-belegt"))).as("ein grauer Termin").hasSize(1);
            assertThat(alle(a).stream().filter(n -> n instanceof javafx.scene.control.ProgressBar)).hasSize(1);
            // Zeitachse und Blöcke gehören zum Kalenderraster: 24 Stundenmarken, jeder Block liegt in seiner Tagesspalte
            assertThat(alle(a).stream().filter(n -> n instanceof KalenderZeitansicht.StundenSpalte)).hasSize(1);
            assertThat(alle(a).stream().filter(n -> n instanceof KalenderZeitansicht.TagesSpalte)).hasSize(7);
            // Tooltips der Blöcke nennen Modul, Uhrzeit und Dauer
            var block = alle(a).stream().filter(n -> n instanceof KalenderZeitansicht.BlockKnoten).map(n -> (KalenderZeitansicht.BlockKnoten) n)
                    .toList();
            assertThat(block).hasSize(2);
            assertThat(texte(a)).doesNotContain("Reicht die Zeit?");
            // die Blöcke liegen in ihrer Tagesspalte, ohne die Spalte zu verlassen
            for (var b : block) {
                var spalte = (KalenderZeitansicht.TagesSpalte) b.getParent();
                assertThat(b.getBoundsInParent().getMinX()).isGreaterThanOrEqualTo(0);
                assertThat(b.getBoundsInParent().getMaxX()).isLessThanOrEqualTo(spalte.getWidth() + 0.5);
                assertThat(b.getBoundsInParent().getMaxY()).isLessThanOrEqualTo(spalte.getHeight() + 0.5);
            }
            // Blockhöhe 1 h = Stundenhöhe, 1,5 h = 1,5-fach (gleiche Zeitachse)
            assertThat(block.get(1).getHeight()).isGreaterThan(block.get(0).getHeight());
            assertThat(a.zurueckFuerTest().isDisabled()).as("erste Woche").isTrue();
            keineAuslassungspunkte(a);
        });
    }

    private static void keineAuslassungspunkte(Node seite) {
        for (Node n : alle(seite)) {
            if (n instanceof Labeled l && l.getText() != null) {
                assertThat(l.getText()).doesNotContain("…").doesNotContain("...");
            }
        }
    }

    @Test
    void blaetternZeigtLeereWocheUndMarkiertDenPruefungstag() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            LernplanWochenplanAnsicht a = ansicht(ergebnis(einheiten()), new int[1]);
            rendern(a);
            a.weiterFuerTest().fire();
            rendern(a);
            assertThat(a.titelFuerTest().getText()).isEqualTo("KW 5, 01.–07.02.");
            assertThat(texte(a)).contains("Keine Lerneinheiten in dieser Woche.");
            assertThat(alle(a).stream().filter(n -> n instanceof KalenderZeitansicht.BlockKnoten)).isEmpty();
            assertThat(a.zurueckFuerTest().isDisabled()).isFalse();

            // bis zur Prüfungswoche: der Prüfungstag ist im Kopf und in der Spalte markiert, weiter ist dort gesperrt
            a.weiterFuerTest().fire();
            a.weiterFuerTest().fire();
            rendern(a);
            assertThat(a.titelFuerTest().getText()).isEqualTo("KW 7, 15.–21.02.");
            assertThat(a.montagFuerTest()).isEqualTo(a.letzteFuerTest());
            assertThat(texte(a)).contains("Prüfung MA");
            assertThat(alle(a).stream().filter(n -> n.getStyleClass().contains("wochenplan-tag-pruefung"))).hasSize(1);
            assertThat(a.weiterFuerTest().isDisabled()).isTrue();
            a.zurueckFuerTest().fire();
            a.zurueckFuerTest().fire();
            a.zurueckFuerTest().fire();
            assertThat(a.montagFuerTest()).isEqualTo(a.ersteFuerTest());
            keineAuslassungspunkte(a);
        });
    }

    @Test
    void neuBerechnenRuftDenRueckrufUndDieWocheBleibtImFensterMitSichtbarerLeiste() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            int[] neu = {0};
            LernplanWochenplanAnsicht a = ansicht(ergebnis(einheiten()), neu);
            var knopf = alle(a).stream().filter(n -> n instanceof javafx.scene.control.Button b && "Neu berechnen".equals(b.getText()))
                    .map(n -> (javafx.scene.control.Button) n).findFirst().orElseThrow();
            knopf.fire();
            assertThat(neu[0]).isEqualTo(1);
            SeitenPruefung.pruefe("Wochenplan", ansicht(ergebnis(einheiten()), new int[1]));
        });
    }

    @Test
    void diePureWochenRechnungHatDieRichtigenGrenzenUndTexte() {
        assertThat(LernplanWochenplan.montag(LocalDate.of(2027, 1, 31))).isEqualTo(LocalDate.of(2027, 1, 25));
        assertThat(LernplanWochenplan.titel(LocalDate.of(2026, 11, 30))).isEqualTo("KW 49, 30.11.–06.12.");
        assertThat(LernplanWochenplan.titel(LocalDate.of(2026, 11, 9))).isEqualTo("KW 46, 09.–15.11.");
        assertThat(LernplanWochenplan.minutenInWoche(einheiten(), LocalDate.of(2027, 1, 25))).isEqualTo(150);
        assertThat(LernplanWochenplan.minutenInWoche(einheiten(), LocalDate.of(2027, 2, 1))).isZero();
        assertThat(LernplanWochenplan.stundenText(150)).isEqualTo("2,5 h");
        assertThat(LernplanWochenplan.stundenText(720)).isEqualTo("12 h");
        assertThat(LernplanWochenplan.ersteWoche(LocalDate.of(2027, 1, 20), HEUTE)).as("nie vor heute").isEqualTo(HEUTE);
        assertThat(LernplanWochenplan.letzteWoche(HEUTE, einheiten(), ergebnis(einheiten()).module())).isEqualTo(LocalDate.of(2027, 2, 15));
        assertThat(LernplanText.inDieserWoche("12 h")).isEqualTo("12 h in dieser Woche");
    }

    @Test
    void imAblaufFuehrtWeiterZumWochenplanMitDerEchtenAnalyseOhneVerdraengteLeiste() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            LernplanService dienst = new LernplanService(null, null, null, null, null, null, null, null) {
            @Override // Lauf Regeln-Anzeigen: Schritt 2 zeigt die Termine ohne die ersetzten Einheiten; der Stub hat keine Datenbank
            public java.util.List<de.studienplaner.service.KalenderTermin> belegteTermine(Long profilId, de.studienplaner.service.LernplanEntwurf entwurf,
                                                                                   java.time.LocalDate von, java.time.LocalDate bis) {
                return belegteTermine(profilId, von, bis);
            }

                @Override
                public LocalDate heute() {
                    return HEUTE;
                }

                @Override
                public boolean materialVerwenden(Long profilId, LernplanEntwurf entwurf) {
                    return false;
                }

                @Override
                public List<de.studienplaner.service.MaterialPlatzierung.Stueck> materialOhnePlatz(Long profilId, LernplanEntwurf entwurf) {
                    return List.of();
                }

                @Override
                public java.util.Map<LernplanAnalyse.Einheit, de.studienplaner.service.MaterialPlatzierung.Stueck> materialStuecke(Long profilId, LernplanEntwurf entwurf) {
                    return java.util.Map.of(); // kein Material in diesem Aufbau (der Dienst hat hier keine Datenbank)
                }

                @Override
                public List<Ausschluss> ausschluesse(Long profilId, LernplanEntwurf entwurf) {
                    return List.of();
                }

                @Override
                public PruefungInfo pruefungsInfo(Long profilId, LernplanEntwurf entwurf, long modulId) {
                    return null;
                }

                @Override
                public List<LernplanSemester.Wahl> semesterOptionen(Long profilId) {
                    return List.of(new LernplanSemester.Wahl(3, "WiSe 2026/27"));
                }

                @Override
                public LernplanEntwurf neuerEntwurf(Long profilId) {
                    return new LernplanEntwurf(HEUTE, Lernstufe.BOSS, semesterOptionen(1L).get(0));
                }

                @Override
                public Map<Long, Integer> terminNummern(Long profilId, LernplanEntwurf entwurf) {
                    return Map.of();
                }

                @Override
                public Map<Long, String> anzeigeNamen(Long profilId) {
                    return Map.of(1L, "MA", 2L, "IN");
                }

                @Override
                public List<KalenderTermin> belegteTermine(Long profilId, LocalDate von, LocalDate bis) {
                    return belegt();
                }

                @Override
                public Wirkung zielWirkung(Long profilId, LernplanEntwurf entwurf, long modulId) {
                    return null;
                }

                @Override
                public Wirkung intensivWirkung(Long profilId, LernplanEntwurf entwurf, long modulId) {
                    return null;
                }

                @Override
                public LernplanAnalyse.Ergebnis analyse(Long profilId, LernplanEntwurf entwurf) {
                    return LernplanAnalyse.analysiere(new LernplanAnalyse.Eingabe(HEUTE, entwurf.planStart(), List.of(
                            new LernplanAnalyse.ModulEingabe(1, "Mathematik", 6, PRUEFUNG, true, null, entwurf.ziel(1L), 0, 0),
                            new LernplanAnalyse.ModulEingabe(2, "Informatik", 6, PRUEFUNG.plusDays(3), true, null, entwurf.ziel(2L), 0, 0)),
                            belegt().stream().map(t -> new LernplanAnalyse.Belegt(t.start().toLocalDate(), t.start().toLocalTime(),
                                    t.ende().toLocalTime())).toList(), entwurf.angewendet(de.studienplaner.service.LernOptionen.standard())));
                }
            };
            LernplanAssistent assistent = new LernplanAssistent(dienst, 1L, () -> { }, z -> { });
            rendern(assistent);
            assistent.fussFuerTest().weiter().knopf().fire();
            assertThat(assistent.schrittFuerTest()).isEqualTo(1);
            assertThat(assistent.schritteFuerTest().knoepfe().get(1).getStyleClass()).contains("import-schritt-aktiv");
            rendern(assistent);

            LernplanWochenplanAnsicht woche = assistent.wochenplanFuerTest();
            assertThat(woche.titelFuerTest().getText()).isEqualTo("KW 4, 25.–31.01.");
            assertThat(texte(woche)).contains("MA", "IN");
            // die Summe der Einheiten je Modul im Plan entspricht der Analyse
            for (ModulErgebnis m : assistent.ergebnisFuerTest().module()) {
                int summe = assistent.ergebnisFuerTest().einheiten().stream().filter(e -> e.modulId() == m.id()).mapToInt(Einheit::dauerMinuten).sum();
                assertThat(summe).isEqualTo(m.planbarMin());
            }
            // Weiter führt zu Schritt 3 "Speichern"
            assertThat(assistent.fussFuerTest().weiter().grund()).isNull();
            assertThat(assistent.schritteFuerTest().knoepfe().get(2).getStyleClass()).doesNotContain("import-schritt-gesperrt");
            LernplanAssistent zweiter = new LernplanAssistent(dienst, 1L, () -> { }, z -> { });
            zweiter.fussFuerTest().weiter().knopf().fire();
            SeitenPruefung.pruefe("Lernplan Wochenplan im Ablauf", zweiter);
        });
    }

    @Test
    void imWochenplanBeruehrtKeinBlockEinenAnderenUndDerMindestabstandIstEingehalten() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            LernOptionen o = LernOptionen.standard(); // 2 h Einheiten, 30 Minuten Abstand
            List<KalenderTermin> termine = new ArrayList<>(belegt());
            termine.add(new KalenderTermin(101L, "Übung", KalenderArt.UEBUNG, "Übung", KalenderArt.UEBUNG.getTyp(), null, null,
                    LocalDateTime.of(2027, 1, 26, 11, 0), LocalDateTime.of(2027, 1, 26, 12, 0), false, 101L, ""));
            List<LernplanAnalyse.Belegt> sperren = termine.stream().map(t -> new LernplanAnalyse.Belegt(t.start().toLocalDate(),
                    t.start().toLocalTime(), t.ende().toLocalTime())).toList();
            LernplanAnalyse.Ergebnis e = LernplanAnalyse.analysiere(new LernplanAnalyse.Eingabe(HEUTE, HEUTE, List.of(
                    new LernplanAnalyse.ModulEingabe(1, "Mathematik", 6, PRUEFUNG, true, null, Lernstufe.BOSS, 0, 0)), sperren, o));
            LernplanWochenplanAnsicht a = new LernplanWochenplanAnsicht(e, Map.of(1L, "MA"), termine, List.of(), HEUTE, HEUTE, () -> { });
            rendern(a);
            int geprueft = 0;
            for (int woche = 0; woche < 4; woche++) {
                for (Node n : alle(a)) {
                    if (!(n instanceof KalenderZeitansicht.TagesSpalte spalte)) {
                        continue;
                    }
                    List<javafx.geometry.Bounds> bloecke = new ArrayList<>();
                    for (Node k : spalte.getChildren()) {
                        if (k instanceof KalenderZeitansicht.BlockKnoten || k.getStyleClass().contains("wochenplan-belegt")) {
                            bloecke.add(k.getBoundsInParent());
                        }
                    }
                    bloecke.sort(java.util.Comparator.comparingDouble(javafx.geometry.Bounds::getMinY));
                    for (int i = 1; i < bloecke.size(); i++) {
                        double luecke = bloecke.get(i).getMinY() - bloecke.get(i - 1).getMaxY();
                        assertThat(luecke).as("Abstand zwischen zwei Blöcken (30 Minuten = 10 px)").isGreaterThanOrEqualTo(8.0);
                        geprueft++;
                    }
                }
                if (a.weiterFuerTest().isDisabled()) {
                    break;
                }
                a.weiterFuerTest().fire();
                rendern(a);
            }
            assertThat(geprueft).as("es gab Blöcke nebeneinander zu prüfen").isGreaterThan(0);
        });
    }
}
