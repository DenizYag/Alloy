package de.studienplaner.ui;

import de.studienplaner.model.KalenderArt;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Die Farben der Kalenderarten in allen Ansichten (Tag, Woche, Monat, Listen, Karten rechts). Die Werte stehen NUR als Tokens in
 * studienplaner.css (Block {@code .root}: {@code -kal-<art>} für die Fläche, {@code -kal-<art>-streifen} für den Streifen); diese Klasse
 * liest sie einmal von dort, damit die Ansichten (und ihre Tests) Hex-Werte bekommen. Die Stärke der Farben ändert man also nur in der CSS-Datei.
 */
final class KalenderFarben {

    private static final Pattern TOKEN = Pattern.compile("-kal-([a-z-]+):\\s*(#[0-9A-Fa-f]{6})\\s*;");
    private static final Map<String, String> TOKENS = laden();

    private KalenderFarben() {
    }

    private static Map<String, String> laden() {
        try (InputStream in = KalenderFarben.class.getResourceAsStream("/studienplaner.css")) {
            String css = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            Map<String, String> karte = new HashMap<>();
            Matcher m = TOKEN.matcher(css);
            while (m.find()) {
                karte.put(m.group(1), m.group(2).toUpperCase());
            }
            return karte;
        } catch (IOException | RuntimeException e) {
            throw new IllegalStateException("Die Kalenderfarben in studienplaner.css sind nicht lesbar.", e);
        }
    }

    /** Der Name im Token: Die Lerneinheit hat dieselbe Farbe wie das Übungsblatt (Entscheidung e), aber ein eigenes Symbol. */
    static String name(KalenderArt art) {
        return switch (art) {
            case LERNEINHEIT -> "uebungsblatt";
            default -> art.name().toLowerCase().replace('_', '-');
        };
    }

    /** Die Fläche (Block, Balken, Kachel) der Art als {@code #RRGGBB}. */
    static String flaeche(KalenderArt art) {
        return wert(name(art));
    }

    /** Der kräftigere Streifen links in Listen und Karten als {@code #RRGGBB}. */
    static String streifen(KalenderArt art) {
        return wert(name(art) + "-streifen");
    }

    private static String wert(String schluessel) {
        String hex = TOKENS.get(schluessel);
        if (hex == null) {
            throw new IllegalStateException("Token -kal-" + schluessel + " fehlt in studienplaner.css.");
        }
        return hex;
    }
}
