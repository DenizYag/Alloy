package de.studienplaner.ui;

import de.studienplaner.model.Semesterlage;
import de.studienplaner.service.HandbuchErgebnis;
import de.studienplaner.service.HandbuchModul;
import de.studienplaner.service.ImportText;
import de.studienplaner.service.ImportVorschau;
import de.studienplaner.service.LeistungskontoErgebnis;
import de.studienplaner.service.LeistungskontoErgebnis.Bereich;
import de.studienplaner.service.LeistungskontoErgebnis.Modul;
import javafx.scene.Node;
import javafx.scene.control.Label;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static de.studienplaner.ui.ImportAblaufTest.DIREKT;
import static de.studienplaner.ui.ImportAblaufTest.imFx;
import static de.studienplaner.ui.ImportAblaufTest.start;
import static de.studienplaner.ui.ImportAblaufTest.warten;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * A2-B3: Der Import-Ablauf bei 1200 x 700 und 1280 x 820. Jeder gesperrte "Weiter"/"Importieren"-Knopf nennt seinen Grund sichtbar
 * (rot, UNTER den Knöpfen, ganz im Fenster), keine Seite des Ablaufs scrollt als Ganzes, und mit 50 Modulen steht nichts gekürzt da.
 */
@Tag("ui")
class ImportEinheitlichkeitTest {

    private static Modul km(String kuerzel, String titel) {
        return new Modul(kuerzel, titel, false, new BigDecimal("6"), null, false, "Offen", 5);
    }

    private static HandbuchModul hm(String kuerzel, String titel) {
        return new HandbuchModul(kuerzel, titel, HandbuchModul.Typ.PFLICHT, null, new BigDecimal("6"), null, 56, 124, "Keine",
                List.of(), false, null, null, 90, null, null, null, Semesterlage.WINTER, false,
                Map.of(de.studienplaner.model.ModulFeld.SEMESTERLAGE, de.studienplaner.model.Herkunft.PDF), 3);
    }

    /** Fünf Bereiche mit zusammen 50 Modulen (erfundene Namen). */
    static ImportVorschau grosseVorschau() {
        List<Bereich> bereiche = new ArrayList<>();
        List<HandbuchModul> handbuch = new ArrayList<>();
        for (int b = 0; b < 5; b++) {
            List<Modul> module = new ArrayList<>();
            for (int m = 0; m < 10; m++) {
                String kuerzel = "XB-" + b + m;
                module.add(km(kuerzel, "Beispielmodul " + b + m));
                handbuch.add(hm(kuerzel, "Beispielmodul " + b + m));
            }
            bereiche.add(new Bereich("Bereich " + b, new BigDecimal("12"), null, "Offen", module, 2));
        }
        return ImportVorschau.erstellen(new LeistungskontoErgebnis("Beispielkunde", bereiche, null, new BigDecimal("30"), null, List.of()),
                new HandbuchErgebnis("Bachelor Beispielkunde", "01.01.2030", true, handbuch, List.of()));
    }

    /**
     * Fehlerkonzept im Fuß: Weiter ist grau und klickbar, es steht keine Blase da; der Klick zeigt GENAU EINE Blase am Knopf mit dem Grund,
     * ganz im Fenster; ein roter Text unter den Knöpfen gibt es nicht mehr.
     */
    private static void blaseNachKlick(Node wurzel, Formularbausteine.GrundKnopf weiter, String schritt) {
        javafx.scene.layout.StackPane huelle = FehlerkonzeptHilfe.huelle(wurzel);
        huelle.applyCss();
        huelle.layout();
        assertThat(FehlerkonzeptHilfe.grau(weiter.knopf())).as(schritt + ": Weiter grau und klickbar").isTrue();
        assertThat(weiter.grund()).as(schritt + ": Grund am Knopf").isNotBlank();
        assertThat(huelle.lookupAll(".fuss-grund")).as(schritt + ": kein roter Grundtext mehr").isEmpty();
        assertThat(FehlerkonzeptHilfe.blasen(huelle)).as(schritt + ": vor dem Klick keine Blase").isEmpty();
        weiter.knopf().fire();
        List<Label> blasen = huelle.lookupAll(".sprechblase").stream().map(n -> (Label) n).toList();
        assertThat(blasen).as(schritt + ": Blase nach dem Klick").hasSize(1);
        assertThat(blasen.get(0).getText()).as(schritt).isEqualTo(weiter.grund());
        javafx.geometry.Bounds b = blasen.get(0).localToScene(blasen.get(0).getBoundsInLocal());
        assertThat(b.getMinX()).as(schritt + ": Blase ganz im Fenster").isGreaterThanOrEqualTo(0);
        assertThat(b.getMinY()).isGreaterThanOrEqualTo(0);
        assertThat(b.getMaxX()).isLessThanOrEqualTo(huelle.getScene().getWidth());
        assertThat(b.getMaxY()).isLessThanOrEqualTo(huelle.getScene().getHeight());
        Sprechblase.schliessen();
        assertThat(SeitenPruefung.gekuerzt(huelle)).as(schritt + ": gekürzte Texte").isEmpty();
    }

    @Test
    void jederGraueWeiterKnopfZeigtNachDemKlickEineBlaseMitSeinemGrund() throws Exception {
        ImportAblaufTest.Umgebung u = start(DIREKT);
        // Schritt 1 Modulhandbuch: noch keine Datei
        imFx(() -> blaseNachKlick(u.ablauf, u.ablauf.handbuchWeiterFuerTest(), "Modulhandbuch"));
        ImportAblaufTest.bis(u, 1);
        // Schritt 2 Leistungskonto: Text, der sich nicht lesen lässt
        imFx(() -> u.ablauf.kontoTextFuerTest().setText("Das ist ein Satz.\nNoch ein Satz.\nUnd ein dritter Satz"));
        for (int i = 0; i < 200 && u.ablauf.kontoKarteFuerTest().angezeigtFuerTest() != de.studienplaner.service.EinleseZustand.Art.FEHLER;
             i++) {
            Thread.sleep(20);
            imFx(() -> u.ablauf.kontoKarteFuerTest().aktualisieren());
        }
        imFx(() -> blaseNachKlick(u.ablauf, u.ablauf.kontoWeiterFuerTest(), "Leistungskonto"));
        imFx(() -> u.ablauf.kontoTextFuerTest().clear());
        imFx(() -> u.ablauf.kontoWeiterFuerTest().knopf().fire());
        warten();
        // Schritt 3 Ziel: bestehendes Profil gewählt, aber keins ausgesucht; und neues Profil ohne Namen
        imFx(() -> {
            assertThat(u.ablauf.schrittFuerTest()).isEqualTo(2);
            u.ablauf.zielBestehendFuerTest().setSelected(true);
            blaseNachKlick(u.ablauf, u.ablauf.fussFuerTest().weiter(), "Ziel (kein Profil gewählt)");
            u.ablauf.zielNeuFuerTest().setSelected(true);
            u.ablauf.profilFormularFuerTest().lookupAll(".text-field").stream().map(n -> (javafx.scene.control.TextField) n)
                    .forEach(f -> f.setText(""));
            blaseNachKlick(u.ablauf, u.ablauf.fussFuerTest().weiter(), "Ziel (neues Profil ohne Namen)");
        });
        imFx(() -> {
            ImportVorschauAnsicht a = ImportAnsichtTest.ansicht(ImportAnsichtTest.vorschau(), new ArrayList<>());
            a.bereichZeilenFuerTest().forEach(z -> ImportAnsichtTest.haken(z).setSelected(false));
            blaseNachKlick(a, a.importierenFuerTest(), "Vorschau");
        });
    }

    @Test
    void dieVorschauMitFuenfzigModulenScrolltNurInSichUndKuerztNichts() throws Exception {
        imFx(() -> {
            ImportVorschauAnsicht a = ImportAnsichtTest.ansicht(grosseVorschau(), new ArrayList<>());
            SeitenPruefung.Mass mass = SeitenPruefung.pruefeOhneGesamtScroll("Import Vorschau 50 Module", a);
            // Namen und Kürzel sind erfunden und kurz: Es darf nichts mit "…" gekürzt sein.
            assertThat(mass.gekuerzt()).as("Import Vorschau 50 Module: gekürzte Texte").isEmpty();
        });
    }

    @Test
    void keinSchrittDesAblaufsScrolltAlsGanzesBei1280Mal820() throws Exception {
        ImportAblaufTest.Umgebung u = start(DIREKT);
        for (int schritt = 0; schritt <= 2; schritt++) {
            int s = schritt;
            if (s > 0) {
                ImportAblaufTest.Umgebung neu = start(DIREKT);
                ImportAblaufTest.bis(neu, s);
                u = neu;
            }
            ImportAblaufTest.Umgebung aktuell = u;
            imFx(() -> {
                aktuell.ablauf.getScene().setRoot(new javafx.scene.Group());
                SeitenPruefung.pruefeOhneGesamtScroll("Import Schritt " + (s + 1), aktuell.ablauf);
            });
        }
    }
}
