package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class OffeneLpTest {

    @Test
    void profilMitGesamtMinusErreicht() {
        assertThat(OffeneLp.profil(180, 63)).isEqualTo(117);
        assertThat(OffeneLp.text(OffeneLp.profil(180, 63), 180)).isEqualTo("117 von 180 LP");
        assertThat(OffeneLp.profil(180, 200)).as("mehr erreicht als nötig").isZero();
        assertThat(OffeneLp.profil(null, 10)).as("fehlende Gesamt-LP").isNull();
        assertThat(OffeneLp.profil(0, 10)).isNull();
        assertThat(OffeneLp.text(null, 0)).isEqualTo("–");
    }

    @Test
    void bereichMitNoetigMinusErreichtOhneAngabeKeineZahl() {
        assertThat(OffeneLp.bereich(36, 15)).isEqualTo(21);
        assertThat(OffeneLp.bereich(36, 40)).isZero();
        assertThat(OffeneLp.bereich(0, 5)).isNull();
        assertThat(OffeneLp.text(OffeneLp.bereich(0, 5), 0)).isEqualTo("–");
        assertThat(OffeneLp.text(OffeneLp.bereich(36, 15), 36)).isEqualTo("21 von 36 LP");
    }

    @Test
    void dieBezeichnungKommtAusDerLeistungseinheit() {
        Leistungseinheit.Bezeichnung vorher = Leistungseinheit.aktuell();
        try {
            Leistungseinheit.setzen(Leistungseinheit.Bezeichnung.CP);
            assertThat(OffeneLp.text(5, 10)).isEqualTo("5 von 10 CP");
        } finally {
            Leistungseinheit.setzen(vorher);
        }
    }
}
