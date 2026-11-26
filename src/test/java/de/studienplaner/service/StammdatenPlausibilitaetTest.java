package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

/** Runde 10 (4.7): Warnungen zu den Stammdaten, mit erfundenen Werten. */
class StammdatenPlausibilitaetTest {

    private static final LocalDate HEUTE = LocalDate.of(2026, 11, 21);

    private static Stammdaten s(Stammdaten.Familienstand stand, Integer klasse, Stammdaten.Krankenversicherung kv, Double brutto,
                                Stammdaten.Mehr mehr) {
        return new Stammdaten(LocalDate.of(2000, 1, 1), stand, 0, Stammdaten.Bundesland.HAMBURG, false, klasse, kv, null, null, null, true,
                Stammdaten.Studium.VOLLZEIT, Stammdaten.Studienart.ERST, Stammdaten.Beschaeftigung.TEILZEIT, brutto, null, null, null, null, null,
                null, null, null, null, null, null, mehr);
    }

    @Test
    void steuerklasseMussZumFamilienstandPassen() {
        assertThat(StammdatenPlausibilitaet.warnungen(s(Stammdaten.Familienstand.LEDIG, 3, null, null, null), HEUTE, null, null))
                .anyMatch(w -> w.contains("nur für Verheiratete"));
        assertThat(StammdatenPlausibilitaet.warnungen(s(Stammdaten.Familienstand.LEDIG, 2, null, null, null), HEUTE, null, null))
                .anyMatch(w -> w.contains("nur mit Kind"));
        assertThat(StammdatenPlausibilitaet.warnungen(s(Stammdaten.Familienstand.LEDIG, 1, null, null, null), HEUTE, null, null)).isEmpty();
    }

    @Test
    void familienversichertUeberDerGrenze() {
        assertThat(StammdatenPlausibilitaet.warnungen(s(Stammdaten.Familienstand.LEDIG, 1, Stammdaten.Krankenversicherung.FAMILIE, 9_000.0, null),
                HEUTE, null, null)).anyMatch(w -> w.contains("565"));
        assertThat(StammdatenPlausibilitaet.warnungen(s(Stammdaten.Familienstand.LEDIG, 1, Stammdaten.Krankenversicherung.FAMILIE, 6_000.0, null),
                HEUTE, null, null)).isEmpty();
    }

    @Test
    void bafoegFolgeantragUndHoechstdauer() {
        Stammdaten.Mehr bafoeg = new Stammdaten.Mehr(null, 600.0, LocalDate.of(2027, 1, 10), null, null, null, null, null, null, null, null);
        assertThat(StammdatenPlausibilitaet.warnungen(s(Stammdaten.Familienstand.LEDIG, 1, null, null, bafoeg), HEUTE, 6, 6))
                .anyMatch(w -> w.contains("Folgeantrag")).anyMatch(w -> w.contains("Förderungshöchstdauer (6 Semester)"));
        assertThat(StammdatenPlausibilitaet.warnungen(s(Stammdaten.Familienstand.LEDIG, 1, null, null, bafoeg), HEUTE, 3, 6))
                .noneMatch(w -> w.contains("Förderungshöchstdauer"));
    }

    @Test
    void kindergeldEndetMit25() {
        Stammdaten.Mehr kg = new Stammdaten.Mehr(null, null, null, null, null, null, true, null, null, null, null);
        Stammdaten alt = new Stammdaten(LocalDate.of(2000, 1, 1), null, null, null, null, null, null, null, null, null, null, null, null, null,
                null, null, null, null, null, null, null, null, null, null, null, null, kg);
        assertThat(StammdatenPlausibilitaet.warnungen(alt, HEUTE, null, null)).anyMatch(w -> w.contains("25. Geburtstag"));
    }
}
