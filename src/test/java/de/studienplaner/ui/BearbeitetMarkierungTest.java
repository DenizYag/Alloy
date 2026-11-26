package de.studienplaner.ui;

import de.studienplaner.model.KalenderArt;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Die Kennzeichnung des bearbeiteten Eintrags muss auf JEDER Eintragsfarbe erkennbar sein und ihre Farbe darf sonst
 * nirgends vorkommen (reine Rechnung, ohne JavaFX-Fenster).
 */
class BearbeitetMarkierungTest {

    private static double kanal(int wert) {
        double c = wert / 255.0;
        return c <= 0.03928 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }

    /** Relative Helligkeit nach WCAG. */
    private static double helligkeit(String hex) {
        int r = Integer.parseInt(hex.substring(1, 3), 16);
        int g = Integer.parseInt(hex.substring(3, 5), 16);
        int b = Integer.parseInt(hex.substring(5, 7), 16);
        return 0.2126 * kanal(r) + 0.7152 * kanal(g) + 0.0722 * kanal(b);
    }

    private static double kontrast(String a, String b) {
        double ha = helligkeit(a);
        double hb = helligkeit(b);
        return (Math.max(ha, hb) + 0.05) / (Math.min(ha, hb) + 0.05);
    }

    @Test
    void dieMarkierungsfarbeKommtAlsEintragsfarbeNirgendsVor() {
        for (KalenderArt art : KalenderArt.values()) {
            assertThat(KalenderMonatsansicht.farbe(art)).isNotEqualToIgnoringCase(BearbeitetMarkierung.RAND_FARBE);
        }
        assertThat(BearbeitetMarkierung.RAND_FARBE).isNotEqualToIgnoringCase("#7E57C2");
        assertThat(BearbeitetMarkierung.RAND_FARBE).isNotEqualToIgnoringCase(BearbeitetMarkierung.AUSWAHL_FARBE);
        assertThat(BearbeitetMarkierung.RAND_FARBE).isNotEqualToIgnoringCase(BearbeitetMarkierung.LISTE_RAND);
    }

    @Test
    void derRandIstAufDemHellenHintergrundSehrDeutlich() {
        assertThat(kontrast(BearbeitetMarkierung.RAND_FARBE, "#FFFFFF")).isGreaterThan(7.0);
        assertThat(kontrast(BearbeitetMarkierung.RAND_FARBE, "#F4F6F8")).isGreaterThan(7.0);
    }

    @Test
    void derRandUnterscheidetSichVonJederEintragsfarbe() {
        // Der Rand grenzt außen an den hellen Hintergrund, der weiße Zwischenraum trennt ihn von der Kachel; trotzdem
        // soll der Rand auch gegen die Füllfarben selbst klar abgesetzt sein (mindestens 1,8 : 1).
        for (KalenderArt art : KalenderArt.values()) {
            assertThat(kontrast(BearbeitetMarkierung.RAND_FARBE, KalenderMonatsansicht.farbe(art)))
                    .as("Kontrast zu " + art).isGreaterThan(1.8);
        }
    }

    @Test
    void masseStehenEinmalAlsKonstanten() {
        assertThat(BearbeitetMarkierung.RAND_BREITE).isEqualTo(3);
        assertThat(BearbeitetMarkierung.SCHEIN_DECKKRAFT).isEqualTo(0.5);
        assertThat(BearbeitetMarkierung.SCHEIN_RADIUS).isEqualTo(8);
        assertThat(BearbeitetMarkierung.AUSWAHL_BREITE).isEqualTo(2);
        assertThat(BearbeitetMarkierung.AUSWAHL_ABSTAND).isEqualTo(2);
    }

    @Test
    void arbeitHatEineEigeneFarbeMitLesbarerDunklerSchrift() {
        String arbeit = KalenderMonatsansicht.farbe(KalenderArt.ARBEIT);
        assertThat(arbeit).isEqualTo(KalenderMonatsansicht.ARBEIT_FARBE);
        // kein anderer Eintragstyp nutzt dieselbe Farbe
        for (KalenderArt art : KalenderArt.values()) {
            if (art != KalenderArt.ARBEIT) {
                assertThat(KalenderMonatsansicht.farbe(art)).as(art.name()).isNotEqualToIgnoringCase(arbeit);
            }
        }
        // Runde 10 (Anforderung geändert): dunkle Schrift auf Pastell ist jetzt das Token -token-text-auf-hell statt #212121
        String dunkel = Tokenfarbe.hex("-token-text-auf-hell");
        assertThat(helligkeit(dunkel)).isLessThan(0.05);
        assertThat(KalenderMonatsansicht.textFarbe(KalenderArt.ARBEIT)).isEqualTo(dunkel);
        assertThat(kontrast(dunkel, arbeit)).isGreaterThanOrEqualTo(4.5);
        // Streifen in Listen: dunkler als die Kachel
        assertThat(KalenderMonatsansicht.streifenFarbe(KalenderArt.ARBEIT)).isEqualTo(KalenderMonatsansicht.ARBEIT_STREIFEN);
        assertThat(helligkeit(KalenderMonatsansicht.ARBEIT_STREIFEN)).isLessThan(helligkeit(arbeit));
        // seit den sanften Flächen hat jede Art einen kräftigeren Streifen (eigenes Token), nie hellere
        assertThat(helligkeit(KalenderMonatsansicht.streifenFarbe(KalenderArt.VORLESUNG)))
                .isLessThan(helligkeit(KalenderMonatsansicht.farbe(KalenderArt.VORLESUNG)));
    }

    @Test
    void alleEintragsfarbenSindVerschieden() {
        java.util.Set<String> farben = new java.util.HashSet<>();
        for (KalenderArt art : KalenderArt.values()) {
            if (art == KalenderArt.LERNEINHEIT) {
                // Die Lerneinheit hat bewusst dieselbe Farbe wie das Übungsblatt (Entscheidung e), aber ein eigenes Symbol.
                assertThat(KalenderMonatsansicht.farbe(art)).isEqualToIgnoringCase(KalenderMonatsansicht.farbe(KalenderArt.UEBUNGSBLATT));
                continue;
            }
            assertThat(farben.add(KalenderMonatsansicht.farbe(art).toUpperCase())).as(art.name()).isTrue();
        }
    }

    @Test
    void dasAbzeichenIstEinWeisserKreisMitIndigoStift() {
        assertThat(BearbeitetAbzeichen.GROESSE).isEqualTo(14);
        assertThat(kontrast(BearbeitetMarkierung.RAND_FARBE, "#FFFFFF")).isGreaterThan(7.0);
    }

    @Test
    void derAeussereRingIstImDunklenDesignDeutlich() {
        // Runde 10 (Teil 9): Der Grund ist dunkel; außen liegt der weiße Ring, innen der Indigo-Ring trennt ihn von der hellen Kachel.
        for (boolean gewaehlt : new boolean[] {false, true}) {
            javafx.scene.effect.DropShadow aussen = (javafx.scene.effect.DropShadow) BearbeitetMarkierung.effekt(gewaehlt);
            javafx.scene.effect.DropShadow weiss = (javafx.scene.effect.DropShadow) aussen.getInput();
            assertThat(weiss.getColor()).as("weißer Ring direkt um den Indigo-Ring").isEqualTo(javafx.scene.paint.Color.WHITE);
            javafx.scene.effect.DropShadow indigo = (javafx.scene.effect.DropShadow) weiss.getInput();
            assertThat(indigo.getColor()).isEqualTo(javafx.scene.paint.Color.web(BearbeitetMarkierung.RAND_FARBE));
            assertThat(indigo.getInput()).as("Indigo liegt direkt an der Kachel").isNull();
        }
        assertThat(kontrast("#FFFFFF", Tokenfarbe.hex("-token-flaeche"))).isGreaterThan(7.0);
    }
}
