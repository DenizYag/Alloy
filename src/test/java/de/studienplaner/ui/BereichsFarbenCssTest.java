package de.studienplaner.ui;

import de.studienplaner.service.BereichsFarbe;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/** Die Palette steht nur im Stylesheet: jede Farbe da, Text lesbar, Farben untereinander und von den Bedeutungsfarben verschieden. */
class BereichsFarbenCssTest {

    private static final String TEXT = "#212121";
    // Farben mit Bedeutung (Orange alt, Blau aktuell, Grün Plus/bestanden, Rot Minus/nicht bestanden).
    private static final List<String> BEDEUTUNG = List.of("#FFE3B8", "#D2E6F9", "#F1F8F2", "#FDF3F1", "#BBDEFB", "#C8E6C9", "#FFCDD2");

    private static String css() throws IOException {
        return Files.readString(Path.of("src/main/resources/studienplaner.css"));
    }

    private static String wert(String css, BereichsFarbe farbe, String name) {
        Matcher m = Pattern.compile("\\." + farbe.cssKlasse() + "\\s*\\{[^}]*" + name + ":\\s*(#[0-9A-Fa-f]{6})").matcher(css);
        assertThat(m.find()).as(farbe.cssKlasse() + " " + name).isTrue();
        return m.group(1);
    }

    private static double abstand(String a, String b) {
        double summe = 0;
        for (int i = 1; i < 7; i += 2) {
            double d = Integer.parseInt(a.substring(i, i + 2), 16) - Integer.parseInt(b.substring(i, i + 2), 16);
            summe += d * d;
        }
        return Math.sqrt(summe);
    }

    @Test
    void jedeFarbeHatGrundUndRandUndDunklerTextLiestSichGut() throws IOException {
        String css = css();
        for (BereichsFarbe farbe : BereichsFarbe.values()) {
            String grund = wert(css, farbe, "-bc-grund");
            String rand = wert(css, farbe, "-bc-rand");
            assertThat(KontrastHilfe.kontrast(TEXT, grund)).as(farbe.name()).isGreaterThanOrEqualTo(4.5);
            assertThat(KontrastHilfe.helligkeit(rand)).as("Rand dunkler als Grund " + farbe).isLessThan(KontrastHilfe.helligkeit(grund));
        }
    }

    @Test
    void dieFarbenSindUntereinanderUndVonDenBedeutungsfarbenVerschieden() throws IOException {
        String css = css();
        List<String> gruende = new ArrayList<>();
        for (BereichsFarbe farbe : BereichsFarbe.values()) {
            gruende.add(wert(css, farbe, "-bc-grund"));
        }
        for (int i = 0; i < gruende.size(); i++) {
            for (int j = i + 1; j < gruende.size(); j++) {
                assertThat(abstand(gruende.get(i), gruende.get(j))).as(gruende.get(i) + " / " + gruende.get(j)).isGreaterThanOrEqualTo(10);
            }
            for (String bedeutung : BEDEUTUNG) {
                assertThat(abstand(gruende.get(i), bedeutung)).as(gruende.get(i) + " / " + bedeutung).isGreaterThanOrEqualTo(10);
            }
        }
    }

    @Test
    void chipUndFarbfeldNutzenNurDieVariablenUndDunklenText() throws IOException {
        String css = css();
        Matcher chip = Pattern.compile("\\.bereich-chip\\s*\\{([^}]*)\\}").matcher(css);
        assertThat(chip.find()).isTrue();
        assertThat(chip.group(1)).contains("-fx-background-color: -bc-grund").contains("-fx-text-fill: -token-text")
                .contains("-fx-background-radius: 6");
        assertThat(css).contains(".farbfeld:selected");
    }

    @Test
    void dieBausteineHabenKeineFarbenUndKeinSetStyleImQuelltext() throws IOException {
        for (String datei : List.of("ui/BereichsChip.java", "ui/BereichsLegende.java", "ui/BereichsFarbWahl.java", "service/BereichsFarbe.java")) {
            String code = Files.readString(Path.of("src/main/java/de/studienplaner", datei));
            assertThat(code).as(datei).doesNotContain("setStyle(").doesNotContainPattern("#[0-9A-Fa-f]{6}");
        }
    }
}
