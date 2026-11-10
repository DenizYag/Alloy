package de.studienplaner.ui;

import de.studienplaner.model.KalenderArt;
import javafx.scene.paint.Color;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Die Kalenderfarben sind sanft (hell, wenig Sättigung), bleiben unterscheidbar und stehen als Tokens in studienplaner.css. */
@Tag("ui")
class KalenderFarbenTest {

    @Test
    void jedeArtHatFlaecheUndStreifenAlsTokenInDerCss() throws Exception {
        String css = java.nio.file.Files.readString(java.nio.file.Path.of("src", "main", "resources", "studienplaner.css"));
        for (KalenderArt art : KalenderArt.values()) {
            String name = KalenderFarben.name(art);
            assertThat(css).as(art.name()).contains("-kal-" + name + ": " + KalenderFarben.flaeche(art) + ";")
                    .containsIgnoringCase("-kal-" + name + "-streifen: " + KalenderFarben.streifen(art) + ";");
        }
    }

    @Test
    void dieFlaechenSindSanftHellMitWenigSaettigung() {
        for (KalenderArt art : KalenderArt.values()) {
            Color c = Color.web(KalenderFarben.flaeche(art));
            assertThat(c.getBrightness()).as("hell: " + art).isGreaterThanOrEqualTo(0.85);
            assertThat(c.getSaturation()).as("sanft: " + art).isLessThanOrEqualTo(0.50);
            // der Streifen ist kräftiger, aber auch kein grelles Volltonrot oder -blau
            Color s = Color.web(KalenderFarben.streifen(art));
            assertThat(s.getBrightness()).as("Streifen dunkler: " + art).isLessThan(c.getBrightness());
            assertThat(s.getSaturation()).as("Streifen nicht grell: " + art).isLessThanOrEqualTo(0.65);
        }
    }

    @Test
    void dieArtenBleibenUntereinanderUnterscheidbar() {
        KalenderArt[] arten = KalenderArt.values();
        for (int i = 0; i < arten.length; i++) {
            for (int j = i + 1; j < arten.length; j++) {
                if (arten[i] == KalenderArt.LERNEINHEIT || arten[j] == KalenderArt.LERNEINHEIT) {
                    continue; // dieselbe Farbe wie das Übungsblatt, anderes Symbol
                }
                Color a = Color.web(KalenderFarben.flaeche(arten[i]));
                Color b = Color.web(KalenderFarben.flaeche(arten[j]));
                double abstand = Math.sqrt(Math.pow(a.getRed() - b.getRed(), 2) + Math.pow(a.getGreen() - b.getGreen(), 2)
                        + Math.pow(a.getBlue() - b.getBlue(), 2)) * 255;
                assertThat(abstand).as(arten[i] + " gegen " + arten[j]).isGreaterThanOrEqualTo(28);
            }
        }
    }
}
