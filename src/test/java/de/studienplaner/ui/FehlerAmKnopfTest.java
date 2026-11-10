package de.studienplaner.ui;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.service.DatenOrtText;
import de.studienplaner.service.DatenPfad;
import de.studienplaner.service.FehlversuchService;
import de.studienplaner.service.KalenderService;
import de.studienplaner.service.KlausurService;
import de.studienplaner.service.ModulService;
import de.studienplaner.service.StudiengangService;
import de.studienplaner.service.VersuchZeile;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Fehler gehören ins Formular (Blase am Knopf oder Feld), das Statusband zeigt nur Bestätigungen: die Stellen Datenordner, Versuch löschen
 * und die Quelltexte der umgestellten Dialoge. Erfundene Daten, nur Ordner unter {@code @TempDir}.
 */
@DataJpaTest
@Import({KlausurService.class, KalenderService.class, ModulService.class, FehlversuchService.class, StudiengangService.class})
@Tag("ui")
class FehlerAmKnopfTest {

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
    private ModulService modulService;
    @Autowired
    private StudiengangService studiengangService;
    @Autowired
    private TestEntityManager entityManager;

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

    /** Ein Knopf in einem Fenster mit Blasenebene (wie das Hauptfenster). */
    private static Button knopfImFenster() {
        Button knopf = new Button("Ändern");
        StackPane huelle = new StackPane(knopf, Sprechblase.installieren());
        Scene szene = new Scene(huelle, 600, 300);
        szene.getStylesheets().add(FehlerAmKnopfTest.class.getResource("/studienplaner.css").toExternalForm());
        huelle.applyCss();
        huelle.layout();
        return knopf;
    }

    private static List<String> blasen(Node knoten) {
        return knoten.getScene().getRoot().lookupAll(".sprechblase").stream().map(n -> ((Label) n).getText()).toList();
    }

    @Test
    void scheitertDasVormerkenDesDatenordnersStehtDerFehlerAlsBlaseAmKnopfNichtImStatusband() throws Exception {
        // Die Einstellungsdatei liegt "in" einer Datei: Das Schreiben scheitert.
        Path blockiert = Files.createFile(temp.resolve("keinOrdner"));
        Path datei = blockiert.resolve(DatenPfad.EINSTELLUNGSDATEI);
        Path standard = temp.resolve("standard");
        Path aktuell = temp.resolve("woanders");
        Files.createDirectories(aktuell);
        DatenOrdnerDialog.Angaben angaben = new DatenOrdnerDialog.Angaben(new DatenPfad.Ort(aktuell, null), datei, standard);
        fx(() -> {
            Button knopf = knopfImFenster();
            long still = Statusband.gezaehlt();

            assertThat(DatenOrdnerDialog.datenordnerStandard(angaben, knopf)).isFalse();

            assertThat(blasen(knopf)).containsExactly(DatenOrtText.NICHT_BESCHREIBBAR);
            assertThat(Statusband.gezaehlt()).as("nichts im Statusband").isEqualTo(still);
            Sprechblase.schliessen();
            return null;
        });
    }

    @Test
    void scheitertDasLoeschenEinesVersuchsStehtDerFehlerAlsBlaseAmAnker() throws Exception {
        Long profilId = studiengangService.profilAnlegen("Informatik", Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER).getId();
        Long modul = modulService.modulAnlegen(profilId, "Beispielmodul Alpha", 6, null, null, Semesterlage.BEIDE, false, null).id();
        modulService.einplanen(modul, 1);
        entityManager.flush();
        VersuchZeile versuch = modulService.versuche(modul).get(0);
        assertThat(VersuchDialog.loeschen(modulService, versuch, () -> true)).isTrue();
        entityManager.flush();
        fx(() -> {
            Button anker = knopfImFenster();
            long still = Statusband.gezaehlt();

            // der Versuch ist schon weg: Der Dienst lehnt ab
            assertThat(VersuchDialog.loeschen(modulService, versuch, () -> true, anker)).isFalse();

            assertThat(blasen(anker)).hasSize(1);
            assertThat(Statusband.gezaehlt()).as("nichts im Statusband").isEqualTo(still);
            Sprechblase.schliessen();
            return null;
        });
    }

    @Test
    void indenUmgestelltenDialogenStehtKeinFehlerMehrImStatusband() throws Exception {
        Path ui = Path.of("src", "main", "java", "de", "studienplaner", "ui");
        String fehler = "Statusband.zeigen(MeldungBox.Typ.FEHLER";
        for (String datei : List.of("DoppelteVersucheDialog.java", "DatenOrdnerDialog.java", "OptionenAnsicht.java", "ImportAblauf.java",
                "KlausurTerminImportAnsicht.java")) {
            assertThat(Files.readString(ui.resolve(datei))).as(datei).doesNotContain(fehler);
        }
        // Ausnahme (gemeldet): Beim Öffnen des Fensters "Prüfungsversuch bearbeiten" gibt es noch kein Formular, der Fehler bleibt im Statusband
        // (und beim Löschen ohne Fenster, zum Beispiel im Test, ebenfalls).
        String versuchDialog = Files.readString(ui.resolve("VersuchDialog.java"));
        assertThat(versuchDialog.split(java.util.regex.Pattern.quote(fehler), -1).length - 1).isEqualTo(2);
    }
}
