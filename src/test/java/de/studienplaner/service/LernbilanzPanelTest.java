package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Lauf Kalender-Bilanz: Texte und Prozentwerte der Lernbilanz im Seitenpanel (reine Logik). */
class LernbilanzPanelTest {

    @Test
    void stundenKurzAlsXh() {
        assertThat(LernbilanzText.stunden(720)).isEqualTo("12 h");
        assertThat(LernbilanzText.stunden(750)).isEqualTo("12,5 h");
        assertThat(LernbilanzText.stunden(0)).isEqualTo("0 h");
    }

    @Test
    void prozentFuerAlleDreiModelleBeiSechsLp() {
        Lernbilanz b = new Lernbilanz(6, Lernstufe.BOSS, 14 * 120, 0); // 28 h gelernt
        assertThat(LernbilanzText.prozent(b, Lernstufe.ROOKIE)).isEqualTo(70);  // Ziel 40 h
        assertThat(LernbilanzText.prozent(b, Lernstufe.BOSS)).isEqualTo(50);    // Ziel 56 h
        assertThat(LernbilanzText.prozent(b, Lernstufe.NERD)).isEqualTo(40);    // Ziel 70 h
        assertThat(LernbilanzText.zeile1(b)).isEqualTo("Du hast 28 h von 56 h gelernt. Das sind 50 % des erwarteten Werts.");
        assertThat(LernbilanzText.tabelle(b)).extracting(LernbilanzText.Stufenzeile::name, LernbilanzText.Stufenzeile::ziel, LernbilanzText.Stufenzeile::prozent)
                .containsExactly(org.assertj.core.groups.Tuple.tuple("Rookie", "40 h", "70 %"), org.assertj.core.groups.Tuple.tuple("Boss · Standard", "56 h", "50 %"),
                        org.assertj.core.groups.Tuple.tuple("Nerd", "70 h", "40 %"));
    }

    @Test
    void weitereZeilenNurMitDaten() {
        Lernbilanz b = new Lernbilanz(6, Lernstufe.BOSS, 240, 0);
        LernbilanzPanel leer = new LernbilanzPanel(LernbilanzPanel.Zustand.DATEN, b, null, null, 0, null);
        assertThat(LernbilanzText.weitereZeilen(leer)).containsExactly("Einheiten abgehakt: 2 von 28.", "Noch offen: 52 h bis zum Ziel.");
        LernbilanzPanel voll = new LernbilanzPanel(LernbilanzPanel.Zustand.DATEN, b, 2, 5, 3, 40L);
        assertThat(LernbilanzText.weitereZeilen(voll)).contains("Übungsblätter abgegeben: 2 von 5.", "Lerntage bisher: 3.", "Tage bis zur Klausur: 40.");
        assertThat(LernbilanzText.weitereZeilen(voll)).allSatisfy(z -> assertThat(z).doesNotContain("…"));
    }

    @Test
    void festeTexte() {
        assertThat(LernbilanzText.PANEL_KEIN_PLAN).isEqualTo("Noch kein Lern-Plan für dieses Modul.");
        assertThat(LernbilanzText.PANEL_BESTANDEN).isEqualTo("Modul ist schon bestanden.");
    }
}
