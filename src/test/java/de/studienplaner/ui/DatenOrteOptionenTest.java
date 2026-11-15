package de.studienplaner.ui;

import de.studienplaner.service.DatenOrtDatei;
import de.studienplaner.service.DatenOrtText;
import de.studienplaner.service.DatenPfad;
import de.studienplaner.service.EinstellungService;
import javafx.application.Platform;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Optionen, Reiter Allgemein, Ordner: Datenordner und Sicherungsordner mit "Ändern" und "Auf Standard zurück", Hinweis "Gilt nach dem Neustart". Gewählt
 * wird nur in einem Ordner-Dialog des Betriebssystems (nicht testbar); getestet sind die Anzeige bei 1280 x 820 ohne Scrollen und ohne
 * Kürzung, "Auf Standard zurück" (schon Standard: nur ein Hinweis, sonst wird der Wunsch vorgemerkt, nie etwas kopiert oder geändert) und die
 * Zeile "Vorgemerkt". Nur Ordner unter {@code @TempDir}.
 */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({EinstellungService.class})
@Tag("ui")
class DatenOrteOptionenTest {

    static {
        try {
            Platform.startup(() -> { });
            Platform.setImplicitExit(false);
        } catch (IllegalStateException schonGestartet) {
            // Toolkit läuft schon (anderer UI-Test)
        }
    }

    @TempDir
    Path temp;

    @Autowired
    private EinstellungService einstellungService;

    private static <T> T fx(Callable<T> aufgabe) throws Exception {
        CompletableFuture<T> ergebnis = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                ergebnis.complete(aufgabe.call());
            } catch (Throwable fehler) {
                ergebnis.completeExceptionally(fehler);
            }
        });
        return ergebnis.get(60, TimeUnit.SECONDS);
    }

    private static Button knopf(OptionenAnsicht ansicht, String text, int nummer) {
        return ansicht.lookupAll(".button").stream().filter(n -> n instanceof Button b && text.equals(b.getText())).map(n -> (Button) n)
                .skip(nummer).findFirst().orElseThrow(() -> new AssertionError("kein Knopf " + text));
    }

    private static List<String> texte(OptionenAnsicht ansicht) {
        return ansicht.lookupAll(".label").stream().map(n -> ((Label) n).getText()).toList();
    }

    private DatenOrdnerDialog.Angaben angaben(Path daten, Path sicherung, Path standard) {
        return new DatenOrdnerDialog.Angaben(new DatenPfad.Ort(daten, sicherung), temp.resolve("Programm").resolve(DatenPfad.EINSTELLUNGSDATEI),
                standard);
    }

    @Test
    void dieZeilenStehenBei1280Mal820OhneScrollenUndOhneKuerzung() throws Exception {
        Path standard = temp.resolve("standard");
        DatenOrdnerDialog.Angaben a = angaben(standard, null, standard);
        fx(() -> {
            OptionenAnsicht ansicht = new OptionenAnsicht(einstellungService, 1L);
            ansicht.datenOrteZeigen(a, standard, "Letzte Sicherung: noch keine");
            SeitenPruefung.Mass mass = SeitenPruefung.pruefeOhneGesamtScroll("Optionen mit Datenordnern", ansicht);
            assertThat(mass.gekuerzt()).isEmpty();
            assertThat(texte(ansicht)).contains(DatenOrtText.DATENORDNER_TITEL, DatenOrtText.SICHERUNGSORDNER_TITEL);
            assertThat(texte(ansicht)).anySatisfy(t -> assertThat(t).contains(standard.toString()).endsWith("(Standard)"));
            assertThat(ansicht.lookupAll(".button").stream().filter(n -> DatenOrtText.AENDERN.equals(((Button) n).getText()))).hasSize(2);
            assertThat(ansicht.lookupAll(".button").stream().filter(n -> DatenOrtText.AUF_STANDARD.equals(((Button) n).getText()))).hasSize(2);
            return null;
        });
    }

    /** F1 (Block C2): Im Reiter Allgemein stehen die Import-Karten nebeneinander, darunter EINE Zeile Datenschutz, darunter die Ordner. */
    @Test
    void dieDatenschutzzeileStehtZwischenDenKartenUndDenOrdnern() throws Exception {
        Path standard = temp.resolve("standard");
        DatenOrdnerDialog.Angaben a = angaben(standard, null, standard);
        fx(() -> {
            OptionenAnsicht ansicht = new OptionenAnsicht(einstellungService, 1L);
            ansicht.klausurImportOeffnerSetzen(() -> { });
            ansicht.datenOrteZeigen(a, standard, "Letzte Sicherung: noch keine");
            SeitenPruefung.Mass mass = SeitenPruefung.pruefeOhneGesamtScroll("Optionen Daten mit Info zwischen den Zeilen", ansicht);
            assertThat(mass.gekuerzt()).as("nichts gekürzt, kein Scrollen bei 1280 x 820").isEmpty();

            double stine = oben(ansicht, de.studienplaner.service.OptionenText.STINE_TITEL);
            double klausur = oben(ansicht, de.studienplaner.service.KlausurTerminText.TITEL);
            double info = oben(ansicht, de.studienplaner.service.OptionenText.IMPORT_INFO);
            double datenordner = oben(ansicht, DatenOrtText.DATENORDNER_TITEL);
            double sicherungsordner = oben(ansicht, DatenOrtText.SICHERUNGSORDNER_TITEL);
            double letzte = oben(ansicht, "Letzte Sicherung: noch keine");
            assertThat(klausur).as("Karten nebeneinander").isEqualTo(stine);
            assertThat(List.of(stine, info, datenordner, sicherungsordner, letzte))
                    .as("Karten, Datenschutzzeile, Datenordner, Sicherungsordner, letzte Sicherung von oben nach unten")
                    .isSorted().doesNotHaveDuplicates();
            return null;
        });
    }

    /** Die Oberkante (in der Szene) des ersten Labels, dessen Text mit dem gesuchten beginnt oder ihn enthält. */
    private static double oben(OptionenAnsicht ansicht, String text) {
        return ansicht.lookupAll(".label").stream().filter(n -> n instanceof Label l && l.getText() != null && l.getText().contains(text))
                .map(n -> n.localToScene(n.getBoundsInLocal()).getMinY()).findFirst()
                .orElseThrow(() -> new AssertionError("kein Text " + text));
    }

    @Test
    void aufStandardZurueckIstBeiSchonStandardNurEinHinweis() throws Exception {
        Path standard = temp.resolve("standard");
        DatenOrdnerDialog.Angaben a = angaben(standard, null, standard);
        fx(() -> {
            OptionenAnsicht ansicht = new OptionenAnsicht(einstellungService, 1L);
            ansicht.datenOrteZeigen(a, standard, "Letzte Sicherung: noch keine");
            long vorher = Statusband.gezaehlt();
            knopf(ansicht, DatenOrtText.AUF_STANDARD, 0).fire();
            knopf(ansicht, DatenOrtText.AUF_STANDARD, 1).fire();
            assertThat(Statusband.gezaehlt()).isEqualTo(vorher + 2);
            assertThat(Statusband.letzterTyp()).isEqualTo(MeldungBox.Typ.HINWEIS);
            assertThat(Statusband.letzterText()).isEqualTo(DatenOrtText.SCHON_STANDARD);
            assertThat(Files.exists(a.datei())).as("nichts vorgemerkt").isFalse();
            return null;
        });
    }

    @Test
    void aufStandardZurueckMerktDenWunschVorUndZeigtGiltNachDemNeustart() throws Exception {
        Path standard = temp.resolve("standard");
        Path eigen = Files.createDirectories(temp.resolve("eigener Ordner"));
        Path eigeneSicherung = Files.createDirectories(temp.resolve("eigene Sicherung"));
        DatenOrdnerDialog.Angaben a = angaben(eigen, eigeneSicherung, standard);
        fx(() -> {
            OptionenAnsicht ansicht = new OptionenAnsicht(einstellungService, 1L);
            ansicht.datenOrteZeigen(a, eigen, "Letzte Sicherung: noch keine");
            assertThat(texte(ansicht)).noneMatch(t -> t.contains("Vorgemerkt"));

            knopf(ansicht, DatenOrtText.AUF_STANDARD, 0).fire(); // Datenordner (kein Ziel-Datenbank, keine eigene Datenbank: keine Rückfrage)
            knopf(ansicht, DatenOrtText.AUF_STANDARD, 1).fire(); // Sicherungsordner
            DatenOrtDatei.Einstellung e = DatenOrtDatei.lesen(a.datei());
            assertThat(e.datenordnerNeu().standard()).isTrue();
            assertThat(e.sicherungsordnerNeu().standard()).isTrue();
            assertThat(e.kopieren()).as("ohne Datenbank nichts zu kopieren").isFalse();
            assertThat(Statusband.letzterTyp()).isEqualTo(MeldungBox.Typ.ERFOLG);
            assertThat(Statusband.letzterText()).contains(DatenOrtText.GILT_NACH_NEUSTART);
            assertThat(texte(ansicht).stream().filter(t -> t.equals(DatenOrtText.VORGEMERKT_STANDARD)).count()).as("beide Zeilen zeigen es").isEqualTo(2);
            assertThat(Files.exists(eigen)).as("nie gelöscht").isTrue();
            return null;
        });
    }
}
