package de.studienplaner.ui;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Runde 10 (Teil 9): Kontrast aller Text-/Flächen-Paare des dunklen Design-Systems nach WCAG, gelesen aus dem einen {@code .root}-Block
 * von studienplaner.css (ohne JavaFX-Start). Normaler Text mindestens 4,5 : 1.
 */
class DesignKontrastTest {

    /** Text-Token, Flächen-Token. */
    private static final List<String[]> PAARE = List.of(
            new String[] {"-token-text", "-token-flaeche"},
            new String[] {"-token-text-grau", "-token-flaeche"},
            new String[] {"-token-text", "-token-hover"},
            new String[] {"-token-text-grau", "-token-hover"},
            new String[] {"-token-aktiv-text", "-token-flaeche"},
            new String[] {"-token-aktiv-text", "-token-aktiv-grund"},
            new String[] {"-token-hinweis", "-token-flaeche"},
            new String[] {"-token-fehler", "-token-flaeche"},
            new String[] {"-konto-plus", "-token-flaeche"},
            new String[] {"-konto-minus", "-token-flaeche"},
            new String[] {"-token-text", "-zeile-auswahl"},
            new String[] {"-token-text", "-karte-plus"},
            new String[] {"-token-text", "-karte-minus"},
            new String[] {"-gruppe-frueher-text", "-gruppe-frueher-grund"},
            new String[] {"-gruppe-aktuell-text", "-gruppe-aktuell-grund"},
            new String[] {"-gruppe-gewaehlt-text", "-gruppe-gewaehlt-grund"},
            new String[] {"-token-text", "-monat-frueher-grund"},
            new String[] {"-token-text", "-monat-aktuell-grund"},
            new String[] {"-knopf-grau-text", "-knopf-grau-grund"},
            new String[] {"-token-text", "-sprechblase-grund"},
            new String[] {"-token-text-auf-hell", "-token-akzent"},
            new String[] {"-token-text-auf-hell", "-token-fehler"},
            new String[] {"-token-text-auf-hell", "-token-hinweis"},
            new String[] {"-token-text-auf-hell", "-kal-vorlesung"},
            new String[] {"-token-text-auf-hell", "-kal-klausur"},
            new String[] {"-token-text-auf-hell", "-kal-sport"},
            // Runde 13c: Termin-Badge im Menü (Dieses Semester)
            new String[] {"-token-text", "-token-hover"},
            new String[] {"-token-text-grau", "-token-hover"},
            new String[] {"-token-akzent", "-token-hover"},
            // Runde 13c: Rückfragen
            new String[] {"-token-text", "-dialog-grund"},
            new String[] {"-token-text-grau", "-dialog-grund"},
            new String[] {"-token-text", "-dialog-badge-grund"},
            new String[] {"-gefahr-text", "-gefahr-grund"},
            // Phase 2 (Gruppe A): Abzeichen und Wochenrückblick
            new String[] {"-token-text", "-token-aktiv-grund"},
            new String[] {"-konto-plus", "-dialog-grund"},
            new String[] {"-konto-minus", "-dialog-grund"},
            // Runde 15: Stufen der Erfolge (Schrift auf der Fläche, Zahl im Pokal) und Aussehen des Levels
            new String[] {"-stufe-bronze", "-token-flaeche"},
            new String[] {"-stufe-silber", "-token-flaeche"},
            new String[] {"-stufe-gold", "-token-flaeche"},
            new String[] {"-stufe-diamant", "-token-flaeche"},
            new String[] {"-stufe-legende", "-token-flaeche"},
            new String[] {"-token-text-auf-hell", "-stufe-bronze"},
            new String[] {"-token-text-auf-hell", "-stufe-silber"},
            new String[] {"-token-text-auf-hell", "-stufe-gold"},
            new String[] {"-token-text-auf-hell", "-stufe-diamant"},
            new String[] {"-token-text-auf-hell", "-stufe-legende"});

    @Test
    void jedesPaarIstLesbar() {
        for (String[] p : PAARE) {
            double k = KontrastHilfe.kontrast(Tokenfarbe.hex(p[0]), Tokenfarbe.hex(p[1]));
            assertThat(k).as(p[0] + " auf " + p[1]).isGreaterThanOrEqualTo(4.5);
        }
    }

    /** Runde 15d: jede Akzentfarbe (.root.akzent-&lt;name&gt;) bleibt lesbar: Text in Akzent auf Fläche, Hover und Aktiv-Grund, dunkle Schrift auf Akzent. */
    @Test
    void jedeAkzentfarbeIstLesbar() throws java.io.IOException {
        String css = java.nio.file.Files.readString(java.nio.file.Path.of("src/main/resources/studienplaner.css"));
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\.root\\.akzent-(\\w+) \\{([^}]*)\\}").matcher(css);
        int anzahl = 0;
        while (m.find()) {
            anzahl++;
            java.util.Map<String, String> w = new java.util.HashMap<>();
            java.util.regex.Matcher t = java.util.regex.Pattern.compile("(-[a-z-]+):\\s*(#[0-9A-Fa-f]{6});").matcher(m.group(2));
            while (t.find()) {
                w.put(t.group(1), t.group(2));
            }
            String n = m.group(1);
            assertThat(KontrastHilfe.kontrast(w.get("-token-akzent"), Tokenfarbe.hex("-token-flaeche"))).as(n + " Akzent auf Fläche").isGreaterThanOrEqualTo(4.5);
            assertThat(KontrastHilfe.kontrast(w.get("-token-akzent"), Tokenfarbe.hex("-token-hover"))).as(n + " Akzent auf Hover").isGreaterThanOrEqualTo(4.5);
            assertThat(KontrastHilfe.kontrast(w.get("-token-aktiv-text"), Tokenfarbe.hex("-token-flaeche"))).as(n + " Aktiv-Text auf Fläche").isGreaterThanOrEqualTo(4.5);
            assertThat(KontrastHilfe.kontrast(w.get("-token-aktiv-text"), w.get("-token-aktiv-grund"))).as(n + " Aktiv-Text auf Aktiv-Grund").isGreaterThanOrEqualTo(4.5);
            assertThat(KontrastHilfe.kontrast(Tokenfarbe.hex("-token-text"), w.get("-token-aktiv-grund"))).as(n + " Text auf Aktiv-Grund").isGreaterThanOrEqualTo(4.5);
            assertThat(KontrastHilfe.kontrast(Tokenfarbe.hex("-token-text-auf-hell"), w.get("-token-akzent"))).as(n + " dunkle Schrift auf Akzent").isGreaterThanOrEqualTo(4.5);
        }
        assertThat(anzahl).as("eine Variante je Farbe außer Türkis").isEqualTo(de.studienplaner.service.AkzentFarbe.values().length - 1);
    }

    @Test
    void dieFlaecheIstDunkelUndDerTextHell() {
        assertThat(KontrastHilfe.helligkeit(Tokenfarbe.hex("-token-flaeche"))).isLessThan(0.1);
        assertThat(KontrastHilfe.helligkeit(Tokenfarbe.hex("-token-text"))).isGreaterThan(0.8);
    }
}
