package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/** Runde 10 (4.7): Logikfehler zwischen Stammdaten, NettoRechnung und SteuerRechnung, mit erfundenen Werten. */
class Runde10NettoTest {

    private static final LocalDate HEUTE = LocalDate.of(2026, 11, 21);

    private static Stammdaten person(Stammdaten.Beschaeftigung art, Stammdaten.Bundesland land, Stammdaten.Familienstand stand, double brutto) {
        return new Stammdaten(LocalDate.of(1996, 5, 1), stand, 0, land, false, 1, Stammdaten.Krankenversicherung.GESETZLICH, "Beispielkasse",
                null, null, true, Stammdaten.Studium.VOLLZEIT, Stammdaten.Studienart.ERST, art, brutto, null, null, null, null, null, null, null,
                null, null, null, null);
    }

    @Test
    void werkstudentUnterDerMinijobGrenzeIstEinMinijob() {
        NettoRechnung.Netto n = NettoRechnung.jahr(6_000, person(Stammdaten.Beschaeftigung.WERKSTUDENT, Stammdaten.Bundesland.HAMBURG,
                Stammdaten.Familienstand.LEDIG, 6_000), 2026, HEUTE);
        assertThat(n.rv()).as("3,6 % wie im Minijob").isCloseTo(216, within(0.01));
    }

    @Test
    void werkstudentImUebergangsbereichZahltWenigerRente() {
        NettoRechnung.Netto n = NettoRechnung.jahr(14_400, person(Stammdaten.Beschaeftigung.WERKSTUDENT, Stammdaten.Bundesland.HAMBURG,
                Stammdaten.Familienstand.LEDIG, 14_400), 2026, HEUTE);
        double basis = 2000.0 / (2000 - 603) * (1200 - 603);
        assertThat(n.rv()).isCloseTo(basis * 0.093 * 12, within(0.05));
        assertThat(n.kv() + n.pv() + n.av()).isZero();
    }

    @Test
    void inSachsenTraegtManMehrPflegeversicherung() {
        double hamburg = NettoRechnung.jahr(36_000, person(Stammdaten.Beschaeftigung.VOLLZEIT, Stammdaten.Bundesland.HAMBURG,
                Stammdaten.Familienstand.LEDIG, 36_000), 2026, HEUTE).pv();
        double sachsen = NettoRechnung.jahr(36_000, person(Stammdaten.Beschaeftigung.VOLLZEIT, Stammdaten.Bundesland.SACHSEN,
                Stammdaten.Familienstand.LEDIG, 36_000), 2026, HEUTE).pv();
        assertThat(sachsen - hamburg).isCloseTo(180, within(0.01));
    }

    @Test
    void teilzeitUnterDerGrenzeIstAuchBeiDenSteuernEinMinijob() {
        SteuerRechnung.Ergebnis e = SteuerRechnung.rechnen(2026, person(Stammdaten.Beschaeftigung.TEILZEIT, Stammdaten.Bundesland.HAMBURG,
                Stammdaten.Familienstand.LEDIG, 6_000), List.of());
        assertThat(e.hinweise()).anyMatch(h -> h.contains("pauschal versteuert"));
    }

    @Test
    void verheiratetOhnePartnerEinkommenKeinSplittingAberEinHinweis() {
        Stammdaten ledig = person(Stammdaten.Beschaeftigung.VOLLZEIT, Stammdaten.Bundesland.HAMBURG, Stammdaten.Familienstand.LEDIG, 40_000);
        Stammdaten verheiratet = person(Stammdaten.Beschaeftigung.VOLLZEIT, Stammdaten.Bundesland.HAMBURG, Stammdaten.Familienstand.VERHEIRATET,
                40_000);
        SteuerRechnung.Ergebnis e = SteuerRechnung.rechnen(2026, verheiratet, List.of());
        assertThat(e.erstattung()).isEqualTo(SteuerRechnung.rechnen(2026, ledig, List.of()).erstattung());
        assertThat(e.hinweise()).anyMatch(h -> h.contains("Partner"));
    }
}
