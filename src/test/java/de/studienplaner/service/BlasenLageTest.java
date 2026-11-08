package de.studienplaner.service;

import de.studienplaner.service.BlasenLage.Lage;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/** Die Lage der Sprechblase: über dem Feld, unter dem Feld wenn oben kein Platz ist, nie außerhalb der Szene (1280 x 820). */
class BlasenLageTest {

    private static final double B = 1280;
    private static final double H = 820;

    @Test
    void ueberDemFeldInDerMitteMitDemPfeilAmFeld() {
        Lage lage = BlasenLage.berechne(400, 300, 200, 30, 160, 40, B, H);
        assertThat(lage.unten()).isFalse();
        assertThat(lage.x()).isEqualTo(420);
        assertThat(lage.y()).isEqualTo(300 - 40 - BlasenLage.ABSTAND);
        assertThat(lage.pfeilX()).isEqualTo(80);
    }

    @Test
    void obenKeinPlatzDannUnterDemFeld() {
        Lage lage = BlasenLage.berechne(400, 20, 200, 30, 160, 40, B, H);
        assertThat(lage.unten()).isTrue();
        assertThat(lage.y()).isEqualTo(20 + 30 + BlasenLage.ABSTAND);
    }

    @Test
    void amLinkenUndRechtenRandBleibtDieBlaseInDerSzeneUndDerPfeilZeigtZumFeld() {
        Lage links = BlasenLage.berechne(0, 300, 40, 30, 200, 40, B, H);
        assertThat(links.x()).isEqualTo(BlasenLage.RAND);
        assertThat(links.pfeilX()).isEqualTo(BlasenLage.PFEIL_RAND); // das Feld liegt links von der Mitte der Blase: Pfeil ganz links
        Lage rechts = BlasenLage.berechne(B - 40, 300, 40, 30, 200, 40, B, H);
        assertThat(rechts.x()).isEqualTo(B - BlasenLage.RAND - 200);
        assertThat(rechts.pfeilX()).isEqualTo(200 - BlasenLage.PFEIL_RAND);
    }

    @Test
    void ganzUntenBleibtDieBlaseInDerSzene() {
        Lage lage = BlasenLage.berechne(400, 10, 200, 30, 160, 800, B, H); // sehr hohe Blase: weder oben noch unten genug Platz
        assertThat(lage.y()).isBetween(BlasenLage.RAND, Math.max(BlasenLage.RAND, H - BlasenLage.RAND - 800));
    }

    @Test
    void immerInnerhalbDerSzeneOderAmRandBeiZuKleinerSzene() {
        for (double fx = 0; fx <= B; fx += 160) {
            for (double fy = 0; fy <= H; fy += 82) {
                Lage lage = BlasenLage.berechne(fx, fy, 120, 30, 280, 60, B, H);
                assertThat(lage.x()).as("x bei " + fx + "/" + fy).isBetween(BlasenLage.RAND, B - BlasenLage.RAND - 280);
                assertThat(lage.y()).as("y bei " + fx + "/" + fy).isBetween(BlasenLage.RAND, H - BlasenLage.RAND - 60);
                assertThat(lage.pfeilX()).isBetween(BlasenLage.PFEIL_RAND, 280 - BlasenLage.PFEIL_RAND);
            }
        }
    }

    @Test
    void eineSehrSchmaleBlaseHatDenPfeilInDerMitte() {
        Lage lage = BlasenLage.berechne(400, 300, 200, 30, 20, 40, B, H);
        assertThat(lage.pfeilX()).isCloseTo(10, within(0.001));
    }
}
