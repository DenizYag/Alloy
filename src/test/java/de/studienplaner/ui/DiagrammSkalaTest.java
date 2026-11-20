package de.studienplaner.ui;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class DiagrammSkalaTest {

    @Test
    void ersterUndLetzterWertHabenImmerLuftZumRand() {
        // Schlaf: 4 bis 10 Stunden, früher lagen 4 und 10 genau am Rand
        DiagrammSkala.Bereich b = DiagrammSkala.werte(4, 10);
        assertThat(b.schritt()).isEqualTo(2.0);
        assertThat(b.unten()).isLessThan(4 - 0.2 * b.schritt());
        assertThat(b.oben()).isGreaterThan(10 + 0.2 * b.schritt());
        assertThat((b.oben() - b.unten()) / b.schritt()).isLessThanOrEqualTo(7);
        DiagrammSkala.Bereich t = DiagrammSkala.tage(100, 104);
        assertThat(t.unten()).isLessThan(100);
        assertThat(t.oben()).isGreaterThan(104);
    }

    @Test
    void gleicheWerteUndKeineNegativenGrenzen() {
        DiagrammSkala.Bereich b = DiagrammSkala.werte(80, 80);
        assertThat(b.unten()).isLessThan(80);
        assertThat(b.oben()).isGreaterThan(80);
        assertThat(DiagrammSkala.werte(0, 5000).unten()).isZero();
        assertThat(DiagrammSkala.rund(0.37)).isEqualTo(0.5);
        assertThat(DiagrammSkala.rund(120)).isEqualTo(200);
        assertThat(DiagrammSkala.tagSchritt(30)).isEqualTo(7);
        assertThat(DiagrammSkala.grenzeZuNah(new DiagrammSkala.Bereich(0, 23, 7))).isTrue();
        assertThat(DiagrammSkala.grenzeZuNah(new DiagrammSkala.Bereich(0, 26, 7))).isFalse();
        assertThat(DiagrammSkala.grenzeZuNah(new DiagrammSkala.Bereich(0, 21, 7))).isFalse();
    }

    @Test
    void ueberZweiMonateStehenDieStricheAmMonatsanfang() {
        // Runde 7: vorher „28.03., 26.09., 27.03.“ (Striche an beliebigen Tagen)
        java.time.LocalDate von = java.time.LocalDate.of(2025, 3, 28);
        java.time.LocalDate bis = java.time.LocalDate.of(2026, 11, 14);
        DiagrammSkala.Zeitachse a = DiagrammSkala.zeitachse(von, bis);
        assertThat(a.monate()).isTrue();
        assertThat(a.bereich().schritt()).isEqualTo(2); // 21 Monate: alle 2 Monate, höchstens zwölf Striche
        assertThat(a.tag(a.bereich().unten())).isEqualTo(java.time.LocalDate.of(2025, 3, 1));
        assertThat(a.tag(a.bereich().oben())).isEqualTo(java.time.LocalDate.of(2027, 1, 1)); // Striche auf geraden Monaten
        assertThat(a.strich(a.bereich().unten())).isEqualTo("März 25");
        assertThat(a.tag(a.x(bis))).isEqualTo(bis);
        assertThat(a.x(von)).isBetween(a.bereich().unten(), a.bereich().oben());
        assertThat(a.x(java.time.LocalDate.of(2026, 11, 1))).isEqualTo(2026 * 12 + 10.0);
    }

    @Test
    void ueberJahreJahresstricheUndKurzInTagen() {
        DiagrammSkala.Zeitachse jahre = DiagrammSkala.zeitachse(java.time.LocalDate.of(2026, 5, 10), java.time.LocalDate.of(2037, 8, 1));
        assertThat(jahre.bereich().schritt()).isEqualTo(12);
        assertThat(jahre.strich(jahre.bereich().unten())).isEqualTo("2026");
        DiagrammSkala.Zeitachse tage = DiagrammSkala.zeitachse(java.time.LocalDate.of(2026, 11, 1), java.time.LocalDate.of(2026, 11, 14));
        assertThat(tage.monate()).isFalse();
        assertThat(tage.strich(tage.x(java.time.LocalDate.of(2026, 11, 14)))).isEqualTo("14.11.");
    }
}
