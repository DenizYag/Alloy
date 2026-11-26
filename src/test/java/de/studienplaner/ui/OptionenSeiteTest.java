package de.studienplaner.ui;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.service.EinstellungService;
import de.studienplaner.service.Option;
import de.studienplaner.service.OptionenText;
import de.studienplaner.service.StudiengangService;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.text.Text;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Die Seite Einstellungen im echten Fensterlayout bei 1280 x 820: Leiste bleibt sichtbar, Wochentage und Texte sind lesbar. */
@DataJpaTest
@Import({EinstellungService.class, StudiengangService.class})
@org.junit.jupiter.api.Tag("ui")
class OptionenSeiteTest {

    @Autowired
    private EinstellungService service;
    @Autowired
    private StudiengangService studiengangService;

    private OptionenAnsicht seite() {
        Long id = studiengangService.profilAnlegen("Informatik", Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER).getId();
        return new OptionenAnsicht(service, id);
    }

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

    @Test
    void dieLeisteBleibtSichtbarUndNurDerInhaltScrollt() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            // Ursache: Die Seite ist höher als das Fenster; ohne Rahmen schob sie das Layout über den Fensterrand.
            OptionenAnsicht ohneRahmen = seite();
            Scene messen = new Scene(ohneRahmen, SeitenPruefung.BREITE, SeitenPruefung.HOEHE);
            messen.getStylesheets().add(OptionenSeiteTest.class.getResource("/studienplaner.css").toExternalForm());
            ohneRahmen.applyCss();
            assertThat(ohneRahmen.minHeight(SeitenPruefung.BREITE)).as("Mindesthöhe der Seite").isGreaterThan(0);
            SeitenPruefung.Mass mass = SeitenPruefung.pruefe("Optionen", seite());
            assertThat(mass.leisteY()).isZero();
            assertThat(mass.seiteUnten()).isLessThanOrEqualTo(mass.statusOben() + 0.5);
        });
    }

    @Test
    void automatischZwischenspeichernStehtImReiterAnzeigeStartetAnGiltFuerAlleProfileUndPasstOhneScrollen() throws Exception {
        Long zweitesProfil = studiengangService.profilAnlegen("Mathematik", Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER)
                .getId();
        ImportAnsichtTest.imFxThread(() -> {
            OptionenAnsicht seite = seite();
            SeitenPruefung.Mass mass = SeitenPruefung.pruefeOhneGesamtScroll("Optionen (Anzeige mit Automatisch zwischenspeichern)", seite);
            assertThat(mass.gekuerzt()).isEmpty();
            var schalter = seite.schalterFuerTest(Option.AUTO_SPEICHERN);
            assertThat(seite.auswahlFuerTest(Option.AUTO_SPEICHERN)).as("eine Ein/Aus-Option ist ein Schalter, keine Auswahl").isNull();
            assertThat(schalter.isSelected()).as("Standard: an").isTrue();
            assertThat(schalter.zustandText()).isEqualTo("An");
            assertThat(OptionenText.wert(Option.AUTO_SPEICHERN, 1)).isEqualTo("An");
            assertThat(OptionenText.standard(Option.AUTO_SPEICHERN)).isEqualTo("Standard: An");

            schalter.fire();
            assertThat(schalter.zustandText()).isEqualTo("Aus");

            assertThat(service.global(Option.AUTO_SPEICHERN)).isZero();
            assertThat(service.wert(zweitesProfil, Option.AUTO_SPEICHERN)).as("gilt für alle Profile").isZero();
        });
    }

    @Test
    void jederWochentagKnopfZeigtGenauDasKuerzelOhnePunkteMitVollemNamenImTooltip() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            OptionenAnsicht seite = seite();
            Scene szene = new Scene(seite, SeitenPruefung.BREITE, SeitenPruefung.HOEHE);
            szene.getStylesheets().add(OptionenSeiteTest.class.getResource("/studienplaner.css").toExternalForm());
            for (int i = 0; i < 3; i++) {
                seite.applyCss();
                seite.layout();
            }
            seite.reiterOeffnen("Lern-Planer");
            seite.applyCss();
            seite.layout();
            List<ToggleButton> knoepfe = alle(seite).stream().filter(n -> n instanceof ToggleButton && n.getStyleClass().contains("wochentag-knopf"))
                    .map(n -> (ToggleButton) n).toList();
            assertThat(knoepfe).hasSize(7);
            String[] kurz = {"Mo", "Di", "Mi", "Do", "Fr", "Sa", "So"};
            String[] voll = {"Montag", "Dienstag", "Mittwoch", "Donnerstag", "Freitag", "Samstag", "Sonntag"};
            for (int i = 0; i < 7; i++) {
                ToggleButton knopf = knoepfe.get(i);
                assertThat(knopf.getStyleClass()).contains("wochentag-knopf");
                assertThat(knopf.getTooltip().getText()).isEqualTo(voll[i]);
                Text text = (Text) knopf.lookupAll(".text").stream().findFirst().orElseThrow();
                assertThat(text.getText()).as("angezeigter Text").isEqualTo(kurz[i]).doesNotContain("…");
                assertThat(text.getLayoutBounds().getWidth()).as(kurz[i] + ": Text passt in den Knopf")
                        .isLessThanOrEqualTo(knopf.getWidth());
                assertThat(knopf.getWidth()).isGreaterThanOrEqualTo(44);
            }
        });
    }

    @Test
    void jedeOptionIstNurTitelPlusAuswahlErklaerungUndStandardStehenImTooltip() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            OptionenAnsicht seite = seite();
            Scene szene = new Scene(seite, SeitenPruefung.BREITE, SeitenPruefung.HOEHE);
            szene.getStylesheets().add(OptionenSeiteTest.class.getResource("/studienplaner.css").toExternalForm());
            for (int i = 0; i < 3; i++) {
                seite.applyCss();
                seite.layout();
            }
            for (Option option : Option.values()) {
                seite.reiterOeffnen(OptionenText.gruppe(option.getGruppe()).equals("Speichern") ? "Allgemein" : OptionenText.gruppe(option.getGruppe()));
                seite.applyCss();
                seite.layout();
                Label titel = alle(seite).stream().filter(n -> n instanceof Label l && OptionenText.bezeichnung(option).equals(l.getText()))
                        .map(n -> (Label) n).findFirst().orElseThrow();
                assertThat(titel.getTooltip().getText()).as(option.name())
                        .isEqualTo(OptionenText.erklaerung(option) + "\n" + OptionenText.standard(option));
                // jeder Titel mit Erklärung trägt das kleine "?" dahinter (gerendert: Symbol sichtbar, Text "?")
                javafx.scene.layout.HBox box = (javafx.scene.layout.HBox) titel.getParent();
                assertThat(box.getStyleClass()).contains("erklaertes-label");
                Label symbol = (Label) box.getChildren().get(1);
                assertThat(symbol.getStyleClass()).contains("hilfe-symbol");
                assertThat(symbol.getText()).isEqualTo("?");
                assertThat(symbol.getTooltip().getText()).isEqualTo(titel.getTooltip().getText());
                assertThat(symbol.getWidth()).as(option.name() + ": Symbol sichtbar").isGreaterThan(0);
                assertThat(OptionenText.standard(option)).startsWith("Standard: ");
                assertThat(OptionenText.erklaerung(option)).isNotBlank().doesNotContain("Standard:").doesNotContain("…");
                assertThat(titel.getTooltip().getShowDelay().toMillis()).isEqualTo(500);
            }
            seite.reiterOeffnen("Anzeige");
            seite.applyCss();
            seite.layout();
            // unter den Titeln steht kein Erklärtext: der Reiter Anzeige enthält nur Anzeige-Optionen, also keinen grauen Text (F1, Block C2)
            List<Label> grau = alle(seite).stream().filter(n -> n.getStyleClass().contains("optionen-erklaerung") && n instanceof Label)
                    .map(n -> (Label) n).toList();
            assertThat(grau).isEmpty();
            Label titel = alle(seite).stream().filter(n -> n instanceof Label l && "Anstehend: Zeitraum".equals(l.getText()))
                    .map(n -> (Label) n).findFirst().orElseThrow();
            assertThat(titel.getTooltip().getText()).endsWith("\nStandard: 30 Tage");
        });
    }

    @Test
    void alleOptionenPassenBeiEinsLangEinhundertachtzigUndAchtzigzwanzigOhneScrollleiste() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            SeitenPruefung.Mass mass = SeitenPruefung.pruefe("Optionen", seite());
            assertThat(mass.inhaltMin()).as("Inhaltshöhe gegen sichtbare Höhe").isLessThanOrEqualTo(mass.sichtbar());
        });
    }

    @Test
    void dieOptionenHabenDreiReiterEinerSichtbarStartAufAllgemeinUndEinLinkOeffnetDenRichtigenReiter() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            OptionenAnsicht seite = seite();
            Scene szene = new Scene(seite, SeitenPruefung.BREITE, SeitenPruefung.HOEHE);
            szene.getStylesheets().add(OptionenSeiteTest.class.getResource("/studienplaner.css").toExternalForm());
            seite.applyCss();
            seite.layout();
            List<ToggleButton> reiter = seite.reiterFuerTest().knoepfeFuerTest();
            assertThat(reiter).extracting(ToggleButton::getText).containsExactly("Allgemein", "Stammdaten", "Anzeige", "Lern-Planer") /* Runde 10 (Anforderung geändert): Stammdaten gleich nach Allgemein */; // Runde 10 (Anforderung geändert, 26.11.): Widget entfernt
            assertThat(seite.reiterFuerTest().gewaehlt()).as("immer Allgemein, außer ein Link nennt einen anderen").isZero();
            // Anzeige enthält NUR die Anzeige-Optionen; Speichern, Daten und Ordner stehen in Allgemein
            seite.reiterOeffnen("Anzeige");
            seite.applyCss();
            seite.layout();
            List<String> anzeigeTexte = alle(seite).stream().filter(n -> n instanceof Label).map(n -> ((Label) n).getText()).toList();
            assertThat(anzeigeTexte).contains("Punkte heißen:", "Anstehend: Zeitraum", "Anstehend: Anzahl", "Tipps anzeigen")
                    .doesNotContain("Automatisch zwischenspeichern", OptionenText.GRUPPE_DATEN.toUpperCase(java.util.Locale.GERMAN), OptionenText.GRUPPE_ORDNER.toUpperCase(java.util.Locale.GERMAN), OptionenText.STINE_TITEL);
            seite.reiterOeffnen("Allgemein");
            seite.applyCss();
            seite.layout();
            assertThat(alle(seite).stream().filter(n -> n instanceof Label).map(n -> ((Label) n).getText()).toList())
                    .contains("Automatisch zwischenspeichern", OptionenText.GRUPPE_DATEN.toUpperCase(java.util.Locale.GERMAN), OptionenText.GRUPPE_ORDNER.toUpperCase(java.util.Locale.GERMAN), OptionenText.STINE_TITEL,
                            OptionenText.IMPORT_INFO);
            assertThat(alle(seite).stream().filter(n -> n instanceof Label l && "Lern-Planer".equals(l.getText()))).isEmpty();
            // ein Klick wählt den Reiter, der gewählte lässt sich nicht abwählen
            reiter.get(1).fire();
            assertThat(seite.reiterFuerTest().gewaehlt()).isEqualTo(1);
            reiter.get(1).fire();
            assertThat(seite.reiterFuerTest().gewaehlt()).isEqualTo(1);
            assertThat(alle(seite).stream().filter(n -> n instanceof Label l && "Lern-Planer".equals(l.getText()))).isEmpty();
            // Tastatur: ← wählt den Nachbarn (Umlauf)
            javafx.event.Event.fireEvent(reiter.get(1), new javafx.scene.input.KeyEvent(javafx.scene.input.KeyEvent.KEY_PRESSED, "", "",
                    javafx.scene.input.KeyCode.LEFT, false, false, false, false));
            assertThat(seite.reiterFuerTest().gewaehlt()).isZero();
            // Kontext eines Links
            seite.reiterOeffnen("Lern-Planer"); // Runde 10: Stammdaten ist der zweite Reiter
            assertThat(seite.reiterFuerTest().gewaehlt()).isEqualTo(3);
            seite.reiterOeffnen("Anzeige");
            assertThat(seite.reiterFuerTest().gewaehlt()).isEqualTo(2);
            seite.reiterOeffnen(null);
            assertThat(seite.reiterFuerTest().gewaehlt()).isZero();
            // bei 1280 x 820 ohne Scrollen, in allen drei Reitern
            for (int i = 0; i < 3; i++) {
                OptionenAnsicht frisch = seite();
                frisch.reiterOeffnen(new String[] {"Allgemein", "Anzeige", "Lern-Planer"}[i]);
                SeitenPruefung.Mass mass = SeitenPruefung.pruefe("Optionen Reiter " + i, frisch);
                assertThat(mass.inhaltMin()).isLessThanOrEqualTo(mass.sichtbar());
            }
        });
    }

    @Test
    void modulUndEinheitenProTagStehenImLernplanerReiterDerMindestabstandNicht() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            assertThat(Option.LERN_MAX_MODULE.getErlaubt()).containsExactly(1, 2, 3);
            assertThat(Option.LERN_MAX_MODULE.getStandard()).isEqualTo(2);
            assertThat(Option.LERN_EINHEITEN_MODUL_TAG.getErlaubt()).containsExactly(1, 2, 3, 4, 5);
            assertThat(Option.LERN_EINHEITEN_MODUL_TAG.getStandard()).isEqualTo(2);
            OptionenAnsicht seite = seite();
            Scene szene = new Scene(seite, SeitenPruefung.BREITE, SeitenPruefung.HOEHE);
            szene.getStylesheets().add(OptionenSeiteTest.class.getResource("/studienplaner.css").toExternalForm());
            seite.reiterOeffnen("Lern-Planer");
            seite.applyCss();
            seite.layout();
            List<String> titel = alle(seite).stream().filter(n -> n instanceof Label).map(n -> ((Label) n).getText()).toList();
            assertThat(titel).contains("Höchstens Module pro Tag", "Lerneinheiten pro Modul und Tag")
                    .noneMatch(t -> t != null && t.contains("Mindestabstand"));
            assertThat(java.util.Arrays.stream(Option.values()).map(Enum::name)).noneMatch(n -> n.contains("MINDESTABSTAND"));
        });
    }

    @Test
    void dieEinheitsdauerStehtImLernplanerReiterUndAendertDenTooltipDerZielStufeSofort() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            try {
                assertThat(Option.EINHEITSDAUER.getGruppe()).isEqualTo(Option.Gruppe.LERNPLANER);
                OptionenAnsicht seite = seite();
                Scene szene = new Scene(seite, SeitenPruefung.BREITE, SeitenPruefung.HOEHE);
                szene.getStylesheets().add(OptionenSeiteTest.class.getResource("/studienplaner.css").toExternalForm());
                seite.reiterOeffnen("Anzeige");
                seite.applyCss();
                seite.layout();
                assertThat(alle(seite).stream().anyMatch(n -> n instanceof Label l && "Dauer einer Einheit".equals(l.getText()))).isFalse();
                seite.reiterOeffnen("Lern-Planer");
                seite.applyCss();
                seite.layout();
                assertThat(alle(seite).stream().anyMatch(n -> n instanceof Label l && "Dauer einer Einheit".equals(l.getText()))).isTrue();
                Label ziel = alle(seite).stream().filter(n -> n instanceof Label l && "Standard-Ziel-Stufe".equals(l.getText()))
                        .map(n -> (Label) n).findFirst().orElseThrow();
                String vorher = ziel.getTooltip().getText();
                @SuppressWarnings("unchecked")
                javafx.scene.control.ComboBox<Integer> box = (javafx.scene.control.ComboBox<Integer>) alle(seite).stream()
                        .filter(n -> n instanceof javafx.scene.control.ComboBox<?>).findFirst().orElseThrow();
                box.setValue(60);
                seite.applyCss();
                seite.layout();
                Label neuesZiel = alle(seite).stream().filter(n -> n instanceof Label l && "Standard-Ziel-Stufe".equals(l.getText()))
                        .map(n -> (Label) n).findFirst().orElseThrow();
                assertThat(neuesZiel.getTooltip().getText()).isNotEqualTo(vorher)
                        .isEqualTo(OptionenText.erklaerung(Option.LERN_ZIEL_STUFE) + "\n"
                                + OptionenText.standard(Option.LERN_ZIEL_STUFE));
                javafx.scene.layout.HBox titelBox = (javafx.scene.layout.HBox) neuesZiel.getParent();
                assertThat(((Label) titelBox.getChildren().get(1)).getTooltip().getText()).isEqualTo(neuesZiel.getTooltip().getText());
            } finally {
                de.studienplaner.service.Einheitsdauer.zuruecksetzen();
            }
        });
    }
}
