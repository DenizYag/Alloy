package de.studienplaner.ui;

import de.studienplaner.model.KalenderArt;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Schreibt target/symbol-vorschau.html: alle Art-Symbole in 14 px und 28 px, einmal dunkel auf Weiß (Listen) und einmal in
 * der Schriftfarbe auf der Kachelfarbe (Kalender), dazu die Kandidaten für Übungsblatt und Online-Test. Die Pfade kommen
 * aus {@link KalenderSymbole}, die Vorschau zeigt also genau, was die App zeichnet. target/ ist nicht im Git.
 */
class SymbolVorschauTest {

    private static final Path DATEI = Path.of("target", "symbol-vorschau.html");

    /** Kandidaten (nur für die Vorschau); der gewählte Standard steht in KalenderSymbole. */
    private static final Map<String, String> KANDIDATEN = new LinkedHashMap<>();

    static {
        KANDIDATEN.put("Übungsblatt A: Klemmbrett (Standard)", "M6 5h12v16H6z M9 3h6v4H9z M9 11h6 M9 14.5h6 M9 18h4");
        KANDIDATEN.put("Übungsblatt B: Blatt mit Zeilen und Kästchen",
                "M5 3h14v18H5z M8 7h3v3H8z M13 8.5h3 M8 14h3v3H8z M13 15.5h3");
        KANDIDATEN.put("Übungsblatt C: Blatt mit Zeilen und Stift (ähnlich Klausur)",
                "M5 3h10l4 4v14H5z M15 3v4h4 M8 11h7 M8 15h4 M13 21l1-3 6-6 2 2-6 6z");
        KANDIDATEN.put("Online-Test A: Globus (Standard)",
                "M12 3a9 9 0 1 0 0.01 0z M3 12h18 M12 3c-3.5 3-3.5 15 0 18 M12 3c3.5 3 3.5 15 0 18");
        KANDIDATEN.put("Online-Test B: Laptop mit Haken", "M5 5h14v10H5z M2 19h20 M9.5 10l2 2 3.5-3.5");
        KANDIDATEN.put("Online-Test C: Browserfenster mit Haken (zu nah an Tafel)", "M3 5h18v14H3z M3 9.5h18 M8 14.5l2.5 2.5L16 12");
    }

    private static String svg(String pfad, int px, String farbe) {
        return "<svg width=\"" + px + "\" height=\"" + px + "\" viewBox=\"0 0 24 24\" fill=\"none\" stroke=\"" + farbe
                + "\" stroke-width=\"1.8\" stroke-linecap=\"round\" stroke-linejoin=\"round\"><path d=\"" + pfad
                + "\"/></svg>";
    }

    private static String farbe(String name) {
        return "white".equals(name) ? "#FFFFFF" : name;
    }

    private static String zeile(String name, String pfad, String fuellung, String schrift) {
        StringBuilder sb = new StringBuilder("<tr><td class=name>").append(name).append("</td>");
        for (int px : new int[] {14, 28}) {
            sb.append("<td>").append(svg(pfad, px, "#212121")).append("</td>");
        }
        if (fuellung != null) {
            for (int px : new int[] {14, 28}) {
                sb.append("<td style=\"background:").append(fuellung).append("\">").append(svg(pfad, px, farbe(schrift)))
                        .append("</td>");
            }
        }
        return sb.append("</tr>\n").toString();
    }

    @Test
    void schreibtDieVorschauAllerArtSymbole() throws IOException {
        StringBuilder html = new StringBuilder("<!doctype html><html lang=de><meta charset=utf-8>"
                + "<title>Symbol-Vorschau</title><style>body{font-family:Segoe UI,sans-serif;margin:24px;color:#212121}"
                + "table{border-collapse:collapse;margin-bottom:28px}td,th{border:1px solid #ddd;padding:6px 14px;"
                + "text-align:center}td.name{text-align:left}h2{font-size:16px}</style>\n");
        html.append("<h1>Symbole der Eintragsarten</h1><p>14 px und 28 px; links dunkel auf Weiß (Listen), rechts in der "
                + "Schriftfarbe auf der Kachelfarbe (Kalender).</p>\n<h2>Alle Arten (so zeichnet sie die App)</h2>"
                + "<table><tr><th>Art<th>14 px<th>28 px<th>Kachel 14 px<th>Kachel 28 px</tr>\n");
        for (KalenderArt art : KalenderArt.values()) {
            html.append(zeile(art.getAnzeigename(), KalenderSymbole.pfad(art), KalenderMonatsansicht.farbe(art),
                    KalenderMonatsansicht.textFarbe(art)));
        }
        html.append("</table>\n<h2>Kandidaten für Übungsblatt und Online-Test</h2>"
                + "<table><tr><th>Kandidat<th>14 px<th>28 px</tr>\n");
        KANDIDATEN.forEach((name, pfad) -> html.append(zeile(name, pfad, null, null)));
        html.append("</table></html>\n");

        Files.createDirectories(DATEI.getParent());
        Files.writeString(DATEI, html, StandardCharsets.UTF_8);

        String text = Files.readString(DATEI, StandardCharsets.UTF_8);
        for (KalenderArt art : KalenderArt.values()) {
            assertThat(text).contains(art.getAnzeigename()).contains(KalenderSymbole.pfad(art));
        }
        assertThat(text).contains("width=\"14\"").contains("width=\"28\"");
    }
}
