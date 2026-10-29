package de.studienplaner.ui;

import de.studienplaner.model.Modul;
import de.studienplaner.model.Modulbereich;
import de.studienplaner.model.Studiengang;
import de.studienplaner.model.Versuch;
import de.studienplaner.model.Versuchsergebnis;
import de.studienplaner.service.BereichFortschritt;
import de.studienplaner.service.DeinStudiumDaten;
import de.studienplaner.service.Statistik;
import de.studienplaner.service.StatistikService;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.layout.VBox;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Die gerenderten rechten Felder der Modulbereiche: "Dein Studium" und der gewählte Bereich (Texte vollständig, Balken aus den Tokens). */
@org.junit.jupiter.api.Tag("ui")
class BereichPanelTest {

    private static void sammeln(Node knoten, List<Node> liste) {
        liste.add(knoten);
        if (knoten instanceof javafx.scene.Parent p) {
            p.getChildrenUnmodifiable().forEach(k -> sammeln(k, liste));
        }
    }

    private static List<Node> rendern(VBox panel) {
        Scene szene = new Scene(panel, 320, 800);
        szene.getStylesheets().add(BereichPanelTest.class.getResource("/studienplaner.css").toExternalForm());
        panel.applyCss();
        panel.layout();
        List<Node> alle = new ArrayList<>();
        sammeln(panel, alle);
        return alle;
    }

    private static List<String> texte(List<Node> alle) {
        return alle.stream().filter(n -> n instanceof Label).map(n -> ((Label) n).getText()).toList();
    }

    private static Modul modul(String name, int cp, Double note) {
        Modul modul = new Modul(name, cp, 1);
        if (note != null) {
            Versuch versuch = new Versuch(1);
            versuch.setErgebnis(Versuchsergebnis.BESTANDEN);
            versuch.setNote(note);
            modul.addVersuch(versuch);
        }
        return modul;
    }

    private static Statistik statistik(Studiengang profil) {
        return new StatistikService(null).berechne(profil);
    }

    @Test
    void deinStudiumZeigtErreichtOffenAbgeschlossenGesamtnoteUndPruefzeileOhneDieAlteSummeAllerModule() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            Studiengang profil = new Studiengang("WI", 180, 6);
            profil.setErreichteCp(63);
            Modulbereich a = new Modulbereich("Pflicht", 100);
            Modulbereich b = new Modulbereich("Wahl", 80);
            profil.addModulbereich(a);
            profil.addModulbereich(b);
            Modul note = modul("Eins", 6, 1.7);
            profil.addModul(note);
            a.addModul(note);

            List<Node> alle = rendern(PanelInhalte.bereichUebersicht(DeinStudiumDaten.von(statistik(profil)), () -> { }));
            List<String> texte = texte(alle);

            // 63 Startwert + 6 LP bestandenes Modul = 69 erreicht
            assertThat(texte).contains("DEIN STUDIUM", "Erreicht", "69 von 180 LP", "Offen", "111 LP", "Bereiche abgeschlossen", "0 von 2",
                    "Gesamtnote", "1,70");
            assertThat(texte).as("Summe passt: keine Zeile").noneMatch(t -> t.contains("Verteilt") || t.contains("verlangen"));
            assertThat(texte).doesNotContain("Anzahl Modulbereiche", "Anzahl Module", "LP in Modulen", "Modulbereiche", "Module", "MODULE");
            ProgressBar balken = (ProgressBar) alle.stream().filter(n -> n instanceof ProgressBar).findFirst().orElseThrow();
            assertThat(balken.getStyleClass()).contains("fortschritt-balken");
            assertThat(balken.getProgress()).isEqualTo(69.0 / 180.0);
            assertThat(balken.getStyle()).isEmpty();
            for (Label l : alle.stream().filter(n -> n instanceof Label).map(n -> (Label) n).toList()) {
                assertThat(l.getText()).doesNotContain("…");
            }
        });
    }

    @Test
    void passtDieSummeNichtStehtStattDerPruefzeileEinRuhigerHinweis() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            Studiengang profil = new Studiengang("WI", 180, 6);
            profil.addModulbereich(new Modulbereich("Pflicht", 100));
            profil.addModulbereich(new Modulbereich("Wahl", 73));

            List<String> texte = texte(rendern(PanelInhalte.bereichUebersicht(DeinStudiumDaten.von(statistik(profil)), () -> { })));

            assertThat(texte).contains("Die Bereiche verlangen zusammen 173 von 180 LP. 7 LP sind keinem Bereich zugeordnet.");
            assertThat(texte).doesNotContain("Verteilt auf Bereiche");
            assertThat(texte).contains("Gesamtnote", "–");
        });
    }

    @Test
    void derGewaehlteBereichZeigtFortschrittUndModuleOhneDieSummeDerModulLp() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            Studiengang profil = new Studiengang("WI", 180, 6);
            Modulbereich wahl = new Modulbereich("Wahlpflicht", 36);
            wahl.setErreichteCp(3);
            profil.addModulbereich(wahl);
            for (int i = 0; i < 23; i++) {
                Modul m = modul("W" + i, 6, i < 2 ? 2.0 : null);
                profil.addModul(m);
                wahl.addModul(m);
            }
            BereichFortschritt f = BereichFortschritt.von(statistik(profil).bereiche().get(0));

            List<Node> alle = rendern(PanelInhalte.bereich(f, () -> { }));
            List<String> texte = texte(alle);

            assertThat(texte).contains("MODULBEREICH", "Name", "Wahlpflicht", "Wertung", "FORTSCHRITT", "Erreicht", "15 von 36 LP", "Offen", "21 LP",
                    "Status", "Noch nicht abgeschlossen", "MODULE", "Bestanden", "2 von 23", "Zur Auswahl", "23 Module", "Ø-Note", "Ø 2,00");
            assertThat(texte).noneMatch(t -> t.endsWith(" gesamt") || t.endsWith(" bestanden") || t.endsWith(" offen"));
            assertThat(alle.stream().anyMatch(n -> n instanceof ProgressBar p && p.getStyleClass().contains("fortschritt-balken"))).isTrue();
            assertThat(alle.stream().anyMatch(n -> n.getStyleClass().contains("bereich-chip") || n.getStyleClass().stream()
                    .anyMatch(k -> k.startsWith("bereich-chip-")))).isTrue();
        });
    }

    @Test
    void erreichtUeberNoetigZeigtAbgeschlossenUndOhneNoetigeLpEinenStrichStattOffen() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            Studiengang profil = new Studiengang("WI", 180, 6);
            Modulbereich fertig = new Modulbereich("Fertig", 12);
            fertig.setErreichteCp(15);
            Modulbereich frei = new Modulbereich("Frei", 0);
            profil.addModulbereich(fertig);
            profil.addModulbereich(frei);
            Statistik s = statistik(profil);

            List<String> a = texte(rendern(PanelInhalte.bereich(BereichFortschritt.von(s.bereiche().stream()
                    .filter(b -> b.name().equals("Fertig")).findFirst().orElseThrow()), () -> { })));
            assertThat(a).contains("Offen", "0 LP", "Status", "Abgeschlossen");
            assertThat(a).doesNotContain("Zur Auswahl");

            List<Node> frei2 = rendern(PanelInhalte.bereich(BereichFortschritt.von(s.bereiche().stream()
                    .filter(b -> b.name().equals("Frei")).findFirst().orElseThrow()), () -> { }));
            assertThat(texte(frei2)).contains("Offen", "–").doesNotContain("Status");
            assertThat(frei2.stream().noneMatch(n -> n instanceof ProgressBar)).as("ohne nötige LP kein Balken").isTrue();
        });
    }
}
