package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Fortschritt eines Moduls im Lernplan: bis zum Ziel zählt alles, darüber ist es Bonus (reine Rechnung). */
class LernFortschrittTest {

    @Test
    void untenZielUndDarueber() {
        LernFortschritt unter = LernFortschritt.von(105 * 60, 80 * 60);
        assertThat(unter.erledigtMin()).isEqualTo(80 * 60);
        assertThat(unter.bonusMin()).isZero();
        assertThat(unter.prozent()).isEqualTo(76);
        assertThat(LernplanText.fortschrittStunden(unter.erledigtMin(), unter.geplantMin(), unter.bonusMin())).isEqualTo("80 von 105 h");

        LernFortschritt genau = LernFortschritt.von(105 * 60, 105 * 60);
        assertThat(genau.prozent()).isEqualTo(100);
        assertThat(genau.hatBonus()).isFalse();

        LernFortschritt ueber = LernFortschritt.von(105 * 60, 120 * 60);
        assertThat(ueber.erledigtMin()).isEqualTo(105 * 60);
        assertThat(ueber.bonusMin()).isEqualTo(15 * 60);
        assertThat(ueber.prozent()).isEqualTo(100);
        assertThat(LernplanText.fortschrittStunden(ueber.erledigtMin(), ueber.geplantMin(), ueber.bonusMin())).isEqualTo("105 + 15 h");
        assertThat(LernplanText.bonusTooltip(ueber.geplantMin(), ueber.bonusMin())).isEqualTo("105 h waren im Plan. 15 h hast du zusätzlich gelernt.");
        assertThat(LernplanText.planFortschritt(100, 15 * 60)).isEqualTo("100 % + 15 h");
        assertThat(LernplanText.planFortschritt(73, 0)).isEqualTo("73 %");
    }

    @Test
    void ohnePlanungUndNegativeWerte() {
        assertThat(LernFortschritt.von(0, 0).prozent()).isZero();
        LernFortschritt nurBonus = LernFortschritt.von(0, 60);
        assertThat(nurBonus.bonusMin()).isEqualTo(60);
        assertThat(LernFortschritt.von(-5, -5)).isEqualTo(new LernFortschritt(0, 0, 0));
    }
}
