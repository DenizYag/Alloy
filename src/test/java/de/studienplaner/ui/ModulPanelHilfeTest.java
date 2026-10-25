package de.studienplaner.ui;

import de.studienplaner.model.Herkunft;
import de.studienplaner.model.ModulFeld;
import de.studienplaner.model.ModulStatus;
import de.studienplaner.model.Pruefungsform;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Studiengang;
import de.studienplaner.model.Wertung;
import de.studienplaner.service.ModulDetail;
import de.studienplaner.service.ModulFeldText;
import de.studienplaner.service.ModulInfo;
import de.studienplaner.service.ModulInfoText;
import de.studienplaner.service.ModulZeile;
import de.studienplaner.service.Warnstufe;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Das Modul-Panel mit "Weitere Angaben": Kurzwert der Benotung und ein "?" mit vollständiger Erklärung an jeder Zeile (gerendert). */
class ModulPanelHilfeTest {

    private static ModulZeile zeile() {
        return new ModulZeile(1L, "Alpha", 6, 2, List.of(), Semesterlage.WINTER, null, null, null, ModulStatus.OFFEN, null, 0, 4, false,
                1, Warnstufe.KEINE, "", false, null, 0, null, Wertung.NORMAL, null);
    }

    private static void sammeln(Node knoten, List<Label> liste) {
        if (knoten instanceof Label l) {
            liste.add(l);
        }
        if (knoten instanceof javafx.scene.Parent p) {
            p.getChildrenUnmodifiable().forEach(k -> sammeln(k, liste));
        }
    }

    private static List<Label> labels(VBox panel) {
        Scene szene = new Scene(panel, 320, 900);
        szene.getStylesheets().add(ModulPanelHilfeTest.class.getResource("/studienplaner.css").toExternalForm());
        panel.applyCss();
        panel.layout();
        List<Label> liste = new ArrayList<>();
        sammeln(panel, liste);
        return liste;
    }

    @Test
    void jedeZeileDerWeiterenAngabenHatEinFragezeichenMitVollerErklaerungUndDieBenotungZeigtDenKurzwert() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            ModulInfo info = new ModulInfo("QQ-A", "Übungsblätter", Pruefungsform.KLAUSUR, null, 90, Boolean.TRUE,
                    "Die Modulprüfung wird differenziert benotet.", new BigDecimal("1.5"), 56, 124, 100);
            ModulDetail detail = new ModulDetail(1L, Semesterlage.WINTER, info, Map.of(ModulFeld.PRAESENZ, Herkunft.PDF));
            List<ModulFeldText.Zeile> erwartet = ModulFeldText.zeilen(detail);
            VBox panel = PanelInhalte.modul(zeile(), detail, new Studiengang("WI", 180, 6), () -> { });
            List<Label> alle = labels(panel);

            List<Label> fragezeichen = alle.stream().filter(l -> l.getStyleClass().contains("hilfe-symbol")).toList();
            assertThat(erwartet).hasSize(10);
            assertThat(fragezeichen).as("jede Zeile hat ein ?").hasSize(erwartet.size());
            assertThat(fragezeichen).allSatisfy(l -> {
                assertThat(l.getText()).isEqualTo("?");
                assertThat(l.lookupAll(".text").stream().map(n -> ((javafx.scene.text.Text) n).getText()).findFirst().orElseThrow())
                        .isEqualTo("?");
                assertThat(l.getTooltip()).isNotNull();
                assertThat(l.getTooltip().getShowDelay().toMillis()).isEqualTo(500);
                assertThat(l.getTooltip().isWrapText()).isTrue();
                assertThat(l.getTooltip().getText()).doesNotContain("…").doesNotContain("{LP}").endsWith(".");
            });
            assertThat(fragezeichen.stream().map(l -> l.getTooltip().getText()).toList())
                    .containsExactlyElementsOf(erwartet.stream().map(ModulFeldText.Zeile::erklaerung).toList());
            assertThat(fragezeichen.stream().map(l -> l.getTooltip().getText())).contains(ModulInfoText.ANGEBOTEN,
                    ModulInfoText.PRUEFUNGSDAUER, "Die Prüfung bekommt eine Note von 1,0 bis 5,0. Die Note zählt für deine Gesamtnote.");
            // Kurzwert statt des langen Handbuchsatzes
            List<String> texte = alle.stream().map(Label::getText).toList();
            assertThat(texte).contains("Mit Note").doesNotContain("Die Modulprüfung wird differenziert benotet.");
        });
    }

    @Test
    void offenStehtAlsNoetigeZahlVonGesamtImProfilUndImBereich() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            VBox uebersicht = PanelInhalte.modulUebersicht(new de.studienplaner.service.ModulUebersicht(16, 63, 117, 180, null), () -> { });
            List<String> texte = labels(uebersicht).stream().map(Label::getText).toList();
            assertThat(texte).contains("Offen", "117 von 180 LP").doesNotContain("LP offen");

            de.studienplaner.model.Studiengang profil = new de.studienplaner.model.Studiengang("WI", 180, 6);
            de.studienplaner.model.Modulbereich wahl = new de.studienplaner.model.Modulbereich("Wahlpflicht", 36);
            wahl.setErreichteCp(15);
            profil.addModulbereich(wahl);
            VBox bereich = PanelInhalte.bereich(new de.studienplaner.service.StatistikService(null).berechne(profil).bereiche().stream().filter(b -> b.name().equals("Wahlpflicht")).findFirst().orElseThrow(),
                    () -> { });
            assertThat(labels(bereich).stream().map(Label::getText).toList()).contains("Offen", "21 von 36 LP");

            de.studienplaner.model.Modulbereich ohne = new de.studienplaner.model.Modulbereich("Ohne Angabe", 0);
            profil.addModulbereich(ohne);
            VBox ohneAngabe = PanelInhalte.bereich(new de.studienplaner.service.StatistikService(null).berechne(profil).bereiche().stream().filter(b -> b.name().equals("Ohne Angabe")).findFirst().orElseThrow(),
                    () -> { });
            assertThat(labels(ohneAngabe).stream().map(Label::getText).toList()).contains("Offen", "–");
        });
    }
}
