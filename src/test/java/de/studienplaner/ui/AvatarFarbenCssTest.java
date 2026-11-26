package de.studienplaner.ui;

import de.studienplaner.service.ProfilAvatar;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Die Farben des Initialen-Kreises stehen nur im Stylesheet: Standardgrau und sechs Töne, weiße Initialen mindestens 4,5 : 1,
 * gedämpft (Sättigung höchstens 45 %), mindestens ΔE 15 zu den Bedeutungsfarben (auch Violett #7E57C2, Indigo #311B92), untereinander
 * mindestens ΔE 20.
 */
class AvatarFarbenCssTest {

    private static final String WEISS = "#FFFFFF";
    private static final List<String> VERBOTEN = List.of("#7E57C2", "#311B92");
    /** Farben mit Bedeutung: Blau, Grün, Orange, Rot, Magenta, Braun (Arbeit), Violett und Indigo. */
    private static final List<String> BEDEUTUNG = List.of("#1565C0", "#1976D2", "#0D47A1", "#3F6FA8", "#90CAF9", "#43A047", "#7CB342",
            "#2E7D32", "#1B5E20", "#00796B", "#FB8C00", "#F4511E", "#E65100", "#EF6C00", "#F57C00", "#D98324", "#E08A2E", "#B26A00",
            "#C62828", "#D32F2F", "#B71C1C", "#C2185B", "#AD1457", "#B4534B", "#B85C5C", "#7E57C2", "#311B92", "#8D6E63", "#6D4C41",
            "#5D4037");

    private static String css() throws IOException {
        return Files.readString(Path.of("src/main/resources/studienplaner.css"));
    }

    /** Die Farben in der Reihenfolge: Standardgrau, dann 0 bis 5. */
    private static List<String> farben() throws IOException {
        String css = css();
        List<String> farben = new ArrayList<>();
        farben.add(farbe(css, ProfilAvatar.farbKlasse(null)));
        for (int i = 0; i < ProfilAvatar.anzahlFarben(); i++) {
            farben.add(farbe(css, ProfilAvatar.farbKlasse(i)));
        }
        return farben;
    }

    private static String farbe(String css, String klasse) {
        Matcher m = Pattern.compile("\\." + klasse + "\\s*\\{\\s*-avatar-farbe:\\s*(#[0-9A-Fa-f]{6})\\s*;").matcher(css);
        assertThat(m.find()).as("Klasse " + klasse + " im Stylesheet").isTrue();
        return m.group(1).toUpperCase();
    }

    @Test
    void esGibtStandardgrauUndSechsTonePlusNichtMehr() throws IOException {
        assertThat(ProfilAvatar.anzahlFarben()).isEqualTo(6);
        assertThat(farben()).hasSize(7).doesNotHaveDuplicates();
        assertThat(Pattern.compile("\\.avatar-(\\d+|standard)\\s*\\{").matcher(css()).results().count()).isEqualTo(7);
    }

    @Test
    void weisseInitialenLesenSichJeFarbeMitMindestens4Komma5() throws IOException {
        // Runde 10 (Anforderung geändert): -token-flaeche ist jetzt dunkel; Weiß auf satten Farben heißt -token-auf-farbe
        assertThat(Tokenfarbe.hex("-token-auf-farbe")).isEqualToIgnoringCase(WEISS);
        for (String farbe : farben()) {
            assertThat(KontrastHilfe.kontrast(WEISS, farbe)).as("Kontrast Weiß auf " + farbe).isGreaterThanOrEqualTo(4.5);
        }
        // Der Kreis und die Punkte schreiben die Initialen bzw. den Haken in -token-auf-farbe (Weiß).
        Matcher kreis = Pattern.compile("\\.avatar\\s*\\{([^}]*)\\}").matcher(css());
        assertThat(kreis.find()).isTrue();
        assertThat(kreis.group(1)).contains("-fx-text-fill: -token-auf-farbe").contains("-fx-background-color: -avatar-farbe");
        Matcher punkt = Pattern.compile("\\.avatar-punkt\\s*\\{([^}]*)\\}").matcher(css());
        assertThat(punkt.find()).isTrue();
        assertThat(punkt.group(1)).contains("-fx-text-fill: -token-auf-farbe");
    }

    @Test
    void dieToeneSindGedaempftUndKeineBedeutungsfarbe() throws IOException {
        for (String farbe : farben()) {
            assertThat(VERBOTEN).as(farbe).doesNotContain(farbe);
            // Sättigung höchstens 45 %: gedämpft, nie ein leuchtendes Orange, Blau, Grün oder Rot.
            assertThat(saettigung(farbe)).as("Sättigung " + farbe).isLessThanOrEqualTo(0.45);
            // Abstand zu jeder Farbe mit Bedeutung (Art-Farben des Kalenders, Status, Arbeit, Violett, Indigo) mindestens ΔE 15.
            for (String bedeutung : BEDEUTUNG) {
                assertThat(abstand(farbe, bedeutung)).as(farbe + " / " + bedeutung).isGreaterThanOrEqualTo(15);
            }
        }
    }

    @Test
    void dieToeneSindUntereinanderUnterscheidbar() throws IOException {
        List<String> farben = farben();
        for (int i = 0; i < farben.size(); i++) {
            for (int j = i + 1; j < farben.size(); j++) {
                assertThat(abstand(farben.get(i), farben.get(j))).as(farben.get(i) + " / " + farben.get(j)).isGreaterThanOrEqualTo(20);
            }
        }
    }

    @Test
    void kreisUndPunkteHabenKeineFarbenUndKeinSetStyleImQuelltext() throws IOException {
        for (String datei : List.of("ui/AvatarKreis.java", "ui/AvatarFarbWahl.java", "service/ProfilAvatar.java")) {
            String code = Files.readString(Path.of("src/main/java/de/studienplaner", datei));
            assertThat(code).as(datei).doesNotContain("setStyle(").doesNotContainPattern("#[0-9A-Fa-f]{6}");
        }
    }

    @Test
    void dieFarbeGiltNurFuerDenKreisNichtFuerDieSeite() throws IOException {
        // Die Variable wird nur von den Klassen des Kreises und der Punkte gelesen.
        String ohneKommentare = css().replaceAll("(?s)/\\*.*?\\*/", "");
        Matcher m = Pattern.compile("([^{}]+)\\{[^}]*-fx-[a-z-]+:\\s*-avatar-farbe[^}]*\\}").matcher(ohneKommentare);
        int treffer = 0;
        while (m.find()) {
            treffer++;
            for (String waehler : m.group(1).split(",")) {
                // Runde 10 (Anforderung geändert): der Ring um das Profilbild (.avatar-mit-bild) gehört zum Kreis
                assertThat(waehler.trim()).matches("(\\.avatar-punkt(:selected(:hover)?)?|\\.avatar|\\.avatar-mit-bild)");
            }
        }
        assertThat(treffer).isGreaterThanOrEqualTo(2);
    }

    private static double saettigung(String hex) {
        double r = Integer.parseInt(hex.substring(1, 3), 16) / 255.0;
        double g = Integer.parseInt(hex.substring(3, 5), 16) / 255.0;
        double b = Integer.parseInt(hex.substring(5, 7), 16) / 255.0;
        double max = Math.max(r, Math.max(g, b)), min = Math.min(r, Math.min(g, b));
        double l = (max + min) / 2;
        return max == min ? 0 : (max - min) / (1 - Math.abs(2 * l - 1));
    }

    /** Farbabstand ΔE (CIE76) in Lab. */
    private static double abstand(String a, String b) {
        double[] la = lab(a), lb = lab(b);
        return Math.sqrt(Math.pow(la[0] - lb[0], 2) + Math.pow(la[1] - lb[1], 2) + Math.pow(la[2] - lb[2], 2));
    }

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
}
