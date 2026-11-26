package de.studienplaner.ui;

import javafx.scene.paint.Color;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Runde 10 (Teil 9): Farben für Stellen, die keine CSS-Tokens lesen können (Formen per {@code Color.web}, Symbole), aus dem EINEN
 * {@code .root}-Block von {@code studienplaner.css}. So steht jede Farbe weiter nur in der CSS-Datei (wie {@link KalenderFarben}).
 */
final class Tokenfarbe {

    private static final Map<String, String> WERTE = laden();

    private Tokenfarbe() {
    }

    private static Map<String, String> laden() {
        Map<String, String> m = new HashMap<>();
        try (InputStream in = Tokenfarbe.class.getResourceAsStream("/studienplaner.css")) {
            String css = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            String root = css.substring(css.indexOf(".root {"), css.indexOf("\n}", css.indexOf(".root {")));
            Matcher t = Pattern.compile("(-[a-z0-9-]+)\\s*:\\s*([^;]+);").matcher(root);
            while (t.find()) {
                m.put(t.group(1), t.group(2).trim());
            }
        } catch (IOException | RuntimeException fehlt) {
            throw new IllegalStateException("studienplaner.css ist nicht lesbar", fehlt);
        }
        return m;
    }

    /** Der Wert eines Tokens als #RRGGBB (Verweise auf andere Tokens werden aufgelöst). */
    static String hex(String token) {
        String w = WERTE.get(token);
        for (int i = 0; w != null && w.startsWith("-") && i < 5; i++) {
            w = WERTE.get(w);
        }
        if (w == null || !w.startsWith("#")) {
            throw new IllegalArgumentException("Kein Farbtoken: " + token);
        }
        return w;
    }

    static Color von(String token) {
        return Color.web(hex(token));
    }

    /** Ein Hex-Wert oder ein Token-Name (für Bausteine, die beides bekommen). */
    static Color farbe(String hexOderToken) {
        return hexOderToken.startsWith("-") ? von(hexOderToken) : Color.web(hexOderToken);
    }
}
