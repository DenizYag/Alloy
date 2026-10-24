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

    /** sRGB-Hex nach CIE-Lab (D65). */
    private static double[] lab(String hex) {
        double[] c = new double[3];
        for (int i = 0; i < 3; i++) {
            double v = Integer.parseInt(hex.substring(1 + 2 * i, 3 + 2 * i), 16) / 255.0;
            c[i] = v <= 0.04045 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
        }
        double x = (0.4124 * c[0] + 0.3576 * c[1] + 0.1805 * c[2]) / 0.95047;
        double y = 0.2126 * c[0] + 0.7152 * c[1] + 0.0722 * c[2];
        double z = (0.0193 * c[0] + 0.1192 * c[1] + 0.9505 * c[2]) / 1.08883;
        double fx = f(x), fy = f(y), fz = f(z);
        return new double[]{116 * fy - 16, 500 * (fx - fy), 200 * (fy - fz)};
    }

    private static double f(double t) {
        return t > 0.008856 ? Math.cbrt(t) : 7.787 * t + 16.0 / 116;
    }

    /** Farbabstand ΔE (CIE76, euklidisch in Lab): um 2 kaum sichtbar, ab etwa 10 sicher unterscheidbar. */
    private static double abstand(String a, String b) {
        double[] la = lab(a), lb = lab(b);
        return Math.sqrt(Math.pow(la[0] - lb[0], 2) + Math.pow(la[1] - lb[1], 2) + Math.pow(la[2] - lb[2], 2));
    }

    /** HSL-Wert 0 bis 1: {Helligkeit, Sättigung}. */
    private static double[] hsl(String hex) {
        double r = Integer.parseInt(hex.substring(1, 3), 16) / 255.0;
        double g = Integer.parseInt(hex.substring(3, 5), 16) / 255.0;
        double b = Integer.parseInt(hex.substring(5, 7), 16) / 255.0;
        double max = Math.max(r, Math.max(g, b)), min = Math.min(r, Math.min(g, b));
        double l = (max + min) / 2;
        double s = max == min ? 0 : (max - min) / (1 - Math.abs(2 * l - 1));
        return new double[]{l, s};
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
                assertThat(abstand(gruende.get(i), bedeutung)).as(gruende.get(i) + " / " + bedeutung).isGreaterThanOrEqualTo(6);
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

    /**
     * Dezent und einheitlich: keine fast weiße oder fast schwarze Farbe (Helligkeit 70 bis 94 %), erkennbar bunt
     * (Sättigung mindestens 8 %, höchstens 90 %), und alle Töne liegen in einem engen Helligkeitsband (höchstens 15 Punkte).
     */
    @Test
    void keinWeissKeinSchwarzUndEinheitlicheHelligkeit() throws IOException {
        String css = css();
        double min = 1, max = 0;
        for (BereichsFarbe farbe : BereichsFarbe.values()) {
            double[] hsl = hsl(wert(css, farbe, "-bc-grund"));
            assertThat(hsl[0]).as("Helligkeit " + farbe).isBetween(0.70, 0.94);
            assertThat(hsl[1]).as("Sättigung " + farbe).isBetween(0.08, 0.90);
            min = Math.min(min, hsl[0]);
            max = Math.max(max, hsl[0]);
        }
        assertThat(max - min).as("Helligkeitsband").isLessThanOrEqualTo(0.15);
    }

    @Test
    void esGibtGenauZehnFarbenMitEigenemSchluesselUndEigenerKlasse() throws IOException {
        assertThat(BereichsFarbe.values()).hasSize(10);
        assertThat(Pattern.compile("\\.bereich-chip-[a-z]+\\s*\\{").matcher(css()).results().count()).isEqualTo(10);
    }
}
