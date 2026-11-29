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

    @Test
    void dieFlaecheIstDunkelUndDerTextHell() {
        assertThat(KontrastHilfe.helligkeit(Tokenfarbe.hex("-token-flaeche"))).isLessThan(0.1);
        assertThat(KontrastHilfe.helligkeit(Tokenfarbe.hex("-token-text"))).isGreaterThan(0.8);
    }
}
