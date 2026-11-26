package de.studienplaner.ui;

import de.studienplaner.service.ProduktivText;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/** Runde 12 (Prüfung 26.11.2026): Regeln per Quelltext, ohne JavaFX. */
class Runde12RegelnTest {

    /** R11-1: ✕ fragt nur „Wirklich beenden?“ (keine Minimieren-Wahl mehr); ungespeicherte Änderungen fragt darfVerlassen danach. */
    @Test
    void schliessenFragtNurNachDemBeenden() throws Exception {
        String fx = Files.readString(Path.of("src/main/java/de/studienplaner/ui/StudienplanerFx.java"));
        String methode = fx.substring(fx.indexOf("private void beendenFragen()"), fx.indexOf("private java.util.concurrent.ScheduledExecutorService preisTakt"));
        assertThat(ProduktivText.BEENDEN_FRAGE).isEqualTo("Wirklich beenden?");
        assertThat(methode).contains("BEENDEN_FRAGE").doesNotContain("zweiWege").doesNotContain("setIconified");
    }
}
