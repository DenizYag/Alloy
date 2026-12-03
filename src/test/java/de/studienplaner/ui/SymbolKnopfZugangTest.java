package de.studienplaner.ui;

import de.studienplaner.service.FensterText;
import javafx.application.Platform;
import javafx.scene.control.Button;
import javafx.stage.Stage;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicReference;

import static de.studienplaner.ui.ImportAblaufTest.imFx;
import static org.assertj.core.api.Assertions.assertThat;

/** Symbolknöpfe tragen einen Namen für Screenreader (aus dem Tooltip-Text). */
@Tag("ui")
class SymbolKnopfZugangTest {

    static {
        try {
            Platform.startup(() -> { });
            Platform.setImplicitExit(false);
        } catch (IllegalStateException schonGestartet) {
            // Toolkit läuft schon
        }
    }

    @Test
    void symbolKnopfHatNamen() throws Exception {
        AtomicReference<String> name = new AtomicReference<>();
        imFx(() -> name.set(Formularbausteine.symbolKnopf("✎", "Bearbeiten", "x").getAccessibleText()));
        assertThat(name.get()).isEqualTo("Bearbeiten");
    }

    @Test
    void fensterLeistenKnoepfeHabenNamen() throws Exception {
        AtomicReference<Button[]> knoepfe = new AtomicReference<>();
        imFx(() -> {
            FensterLeiste leiste = new FensterLeiste(new Stage());
            knoepfe.set(new Button[]{leiste.minimierenFuerTest(), leiste.schliessenFuerTest()});
        });
        assertThat(knoepfe.get()[0].getAccessibleText()).isEqualTo(FensterText.MINIMIEREN);
        assertThat(knoepfe.get()[1].getAccessibleText()).isEqualTo(FensterText.SCHLIESSEN);
    }
}
