package de.studienplaner.service;

import de.studienplaner.service.ErsteSchritte.Punkt;
import de.studienplaner.service.ErsteSchritte.Zeile;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class ErsteSchritteTest {

    @Test
    void leeresProfilHatAllePunkteOffen() {
        List<Zeile> zeilen = ErsteSchritte.auswerten(EnumSet.noneOf(Punkt.class), z -> true);
        assertThat(zeilen).hasSize(Punkt.values().length).noneMatch(Zeile::erledigt);
    }

    @Test
    void vorhandeneDatenMachenPunkteErledigt() {
        List<Zeile> zeilen = ErsteSchritte.auswerten(Set.of(Punkt.MODULE, Punkt.JOB), z -> true);
        assertThat(zeilen).filteredOn(Zeile::erledigt).extracting(Zeile::punkt).containsExactlyInAnyOrder(Punkt.MODULE, Punkt.JOB);
    }

    @Test
    void unsichtbareSeitenFehlenInDerListe() {
        List<Zeile> zeilen = ErsteSchritte.auswerten(EnumSet.noneOf(Punkt.class), z -> z != Navigationsziel.ARBEIT_JOBPROFILE);
        assertThat(zeilen).extracting(Zeile::punkt).doesNotContain(Punkt.JOB).contains(Punkt.MODULE);
    }

    @Test
    void jederPunktHatTitelUndZiel() {
        for (Punkt p : Punkt.values()) {
            assertThat(ErsteSchritteText.titel(p)).isNotBlank();
            assertThat(p.ziel()).isNotNull();
        }
    }

    /** Runde 15b: das Menü zeigt nur die nächsten offenen Schritte, Erledigtes fällt weg. */
    @Test
    void dasMenueZeigtNurDieNaechstenOffenenSchritte() {
        List<Zeile> zeilen = ErsteSchritte.auswerten(Set.of(Punkt.MODULBEREICHE), z -> true);
        assertThat(ErsteSchritte.naechste(zeilen, ErsteSchritte.ANGEZEIGT)).extracting(Zeile::punkt)
                .containsExactly(Punkt.MODULE, Punkt.PRUEFUNG, Punkt.KALENDER);
        assertThat(ErsteSchritte.naechste(ErsteSchritte.auswerten(EnumSet.allOf(Punkt.class), z -> true), 3)).isEmpty();
    }
}
