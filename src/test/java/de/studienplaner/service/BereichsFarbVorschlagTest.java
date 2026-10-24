package de.studienplaner.service;

import de.studienplaner.model.Wertung;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class BereichsFarbVorschlagTest {

    @Test
    void jedesSchluesselwortGibtSeineFarbeUndGrossKleinIstEgal() {
        assertThat(BereichsFarbVorschlag.ausSchluesselwort("Wirtschaftsinformatik Pflichtmodule")).isEqualTo(BereichsFarbe.LILA);
        assertThat(BereichsFarbVorschlag.ausSchluesselwort("INFORMATIK Pflicht")).isEqualTo(BereichsFarbe.BLAU);
        assertThat(BereichsFarbVorschlag.ausSchluesselwort("bwl Grundlagen")).isEqualTo(BereichsFarbe.GRUEN);
        assertThat(BereichsFarbVorschlag.ausSchluesselwort("Betriebswirtschaft")).isEqualTo(BereichsFarbe.GRUEN);
        assertThat(BereichsFarbVorschlag.ausSchluesselwort("Mathematik Pflichtmodule")).isEqualTo(BereichsFarbe.GRAU);
        assertThat(BereichsFarbVorschlag.ausSchluesselwort("Rechtswissenschaftliche Module")).isEqualTo(BereichsFarbe.ROT);
        assertThat(BereichsFarbVorschlag.ausSchluesselwort("Proseminar")).isEqualTo(BereichsFarbe.GELB);
        assertThat(BereichsFarbVorschlag.ausSchluesselwort("Praktikum")).isEqualTo(BereichsFarbe.ORANGE);
        assertThat(BereichsFarbVorschlag.ausSchluesselwort("Projekt")).isEqualTo(BereichsFarbe.ORANGE);
        assertThat(BereichsFarbVorschlag.ausSchluesselwort("Abschlussmodul")).isEqualTo(BereichsFarbe.ORANGE);
        assertThat(BereichsFarbVorschlag.ausSchluesselwort("Wahlpflichtbereich")).isEqualTo(BereichsFarbe.TUERKIS);
        assertThat(BereichsFarbVorschlag.ausSchluesselwort("Freier Wahlbereich")).isEqualTo(BereichsFarbe.ROSA);
        assertThat(BereichsFarbVorschlag.ausSchluesselwort("Wahlbereich")).isEqualTo(BereichsFarbe.ROSA);
        assertThat(BereichsFarbVorschlag.ausSchluesselwort("Etwas Anderes")).isNull();
        assertThat(BereichsFarbVorschlag.ausSchluesselwort(null)).isNull();
    }

    @Test
    void wirtschaftswissenschaftIstGruenAberNachWirtschaftsinformatik() {
        assertThat(BereichsFarbVorschlag.fuer(List.of("Wirtschaftswissenschaftliche Pflichtmodule"))).containsExactly(BereichsFarbe.GRUEN);
        assertThat(BereichsFarbVorschlag.fuer(List.of("Wirtschaftsinformatik Pflichtmodule"))).containsExactly(BereichsFarbe.LILA);
    }

    @Test
    void spezifischeresWortGewinnt() {
        assertThat(BereichsFarbVorschlag.ausSchluesselwort("Informatik und Wirtschaftsinformatik")).isEqualTo(BereichsFarbe.LILA);
        assertThat(BereichsFarbVorschlag.ausSchluesselwort("Informatik Wahlpflicht")).isEqualTo(BereichsFarbe.BLAU);
        assertThat(BereichsFarbVorschlag.ausSchluesselwort("Wahlpflicht im Wahlbereich")).isEqualTo(BereichsFarbe.TUERKIS);
    }

    @Test
    void ohneSchluesselwortKommtDieNaechsteFreieFarbeNachDerPalettenreihenfolge() {
        // Bereich 1 und 3 haben Schlüsselwörter (Blau, Türkis); die anderen bekommen die ersten freien Farben der Palette.
        List<BereichsFarbe> farben = BereichsFarbVorschlag.fuer(List.of("Informatik", "Etwas", "Wahlpflicht", "Noch etwas"));

        assertThat(farben).containsExactly(BereichsFarbe.BLAU, BereichsFarbe.LILA, BereichsFarbe.TUERKIS, BereichsFarbe.GRUEN);
    }

    @Test
    void zweiBereicheDuerfenDieselbeFarbeBekommen() {
        assertThat(BereichsFarbVorschlag.fuer(List.of("Informatik A", "Informatik B"))).containsExactly(BereichsFarbe.BLAU, BereichsFarbe.BLAU);
        assertThat(BereichsFarbVorschlag.fuer(List.of())).isEmpty();
    }

    @Test
    void wertungNurBeiBekanntenBereichsnamen() {
        assertThat(WertungsVorschlag.fuerBereich("Freier Wahlbereich")).isEqualTo(Wertung.OHNE);
        assertThat(WertungsVorschlag.fuerBereich("Abschlussmodul")).isEqualTo(Wertung.VIERFACH);
        assertThat(WertungsVorschlag.fuerBereich("Proseminar")).isEqualTo(Wertung.OHNE);
        assertThat(WertungsVorschlag.fuerBereich("Wahlpflichtbereich")).isEqualTo(Wertung.NORMAL);
        assertThat(WertungsVorschlag.fuerBereich("Irgendwas")).isEqualTo(Wertung.NORMAL);
        assertThat(WertungsVorschlag.fuerBereich(null)).isEqualTo(Wertung.NORMAL);
    }
}
