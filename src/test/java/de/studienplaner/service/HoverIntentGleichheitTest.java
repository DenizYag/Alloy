package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Block E: Die Gruppen der Leiste sind Werte (Record). Gemessene Ursache der roten Navigationstests: {@code LeistenListe.von} gab für
 * dieselbe Gruppe neue Objekte zurück, verglichen wurde mit ==. Jetzt: dieselbe Gruppe = dasselbe Objekt, und HoverIntent vergleicht
 * mit equals.
 */
class HoverIntentGleichheitTest {

    @Test
    void dieselbeGruppeErgibtDieselbeListe() {
        assertThat(LeistenListe.von(new NavigationsGruppe("Studium"))).isSameAs(LeistenListe.STUDIUM);
        assertThat(LeistenListe.von(NavigationsGruppe.ARBEIT)).isSameAs(LeistenListe.ARBEIT);
        assertThat(LeistenListe.von(new NavigationsGruppe("Leben"))).isSameAs(LeistenListe.von(new NavigationsGruppe("Leben")));
    }

    @Test
    void hoverIntentVergleichtMitEquals() {
        HoverIntent<NavigationsGruppe> hover = new HoverIntent<>();
        NavigationsGruppe a = new NavigationsGruppe("Leben");
        NavigationsGruppe b = new NavigationsGruppe("Leben");
        assertThat(a).isEqualTo(b).isNotSameAs(b);

        hover.klick(a);
        assertThat(hover.offen()).isEqualTo(a);
        hover.klick(b); // zweiter Klick auf dieselbe Gruppe schließt sie
        assertThat(hover.offen()).isNull();

        hover.betritt(a, 0);
        assertThat(hover.wartezeit(0)).isNotNull();
        hover.betritt(b, 10); // dieselbe Pille: das Warten läuft weiter
        hover.tick(10_000);
        assertThat(hover.offen()).isEqualTo(a);
    }
}
