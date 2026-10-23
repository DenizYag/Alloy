package de.studienplaner.service;

import de.studienplaner.service.Voraussetzungen.Gruppe;
import de.studienplaner.service.Voraussetzungen.Teil;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class VoraussetzungenTest {

    // Ids: 1 = SE1, 2 = IKON, 3 = Seminar, 4 = WI 5
    private static final Set<Long> PROFIL = Set.of(1L, 2L, 3L, 4L, 10L);

    @Test
    void igmoBrauchtSe1UndIkon() {
        List<Gruppe> igmo = List.of(new Gruppe(List.of(1L)), new Gruppe(List.of(2L)));

        assertThat(Voraussetzungen.fehlend(igmo, null, Set.of(), 0)).hasSize(2);
        assertThat(Voraussetzungen.fehlend(igmo, null, Set.of(1L), 0)).containsExactly(new Teil(List.of(2L), null, null));
        assertThat(Voraussetzungen.fehlend(igmo, null, Set.of(1L, 2L), 0)).isEmpty();
    }

    @Test
    void innerhalbEinerGruppeGiltOderZwischenGruppenUnd() {
        List<Gruppe> wiBa = List.of(new Gruppe(List.of(3L, 4L)));

        assertThat(Voraussetzungen.fehlend(wiBa, null, Set.of(), 0)).containsExactly(new Teil(List.of(3L, 4L), null, null));
        assertThat(Voraussetzungen.fehlend(wiBa, null, Set.of(4L), 0)).isEmpty(); // eines genügt
        assertThat(Voraussetzungen.fehlend(wiBa, null, Set.of(3L), 0)).isEmpty();
    }

    @Test
    void wiBaMitHundertzwanzigCp() {
        List<Gruppe> wiBa = List.of(new Gruppe(List.of(3L, 4L)));

        List<Teil> fehlt = Voraussetzungen.fehlend(wiBa, 120, Set.of(3L), 63);
        assertThat(fehlt).containsExactly(new Teil(List.of(), 120, 63));
        assertThat(fehlt.get(0).istSchwelle()).isTrue();
        assertThat(Voraussetzungen.fehlend(wiBa, 120, Set.of(3L), 120)).isEmpty(); // genau die Schwelle zählt
        assertThat(Voraussetzungen.fehlend(wiBa, 120, Set.of(), 63)).hasSize(2);
    }

    @Test
    void eineLeereGruppeVerlangtNichts() {
        assertThat(Voraussetzungen.fehlend(List.of(new Gruppe(List.of())), null, Set.of(), 0)).isEmpty();
        assertThat(Voraussetzungen.fehlend(List.of(), null, Set.of(), 0)).isEmpty();
        assertThat(Voraussetzungen.bereinigt(List.of(List.of(), List.of(1L), List.of()))).containsExactly(List.of(1L));
        assertThat(Voraussetzungen.bereinigt(null)).isEmpty();
    }

    @Test
    void selbstverweisDoppelteZieleFremdeModuleUndSchwelleWerdenAbgelehnt() {
        assertThatThrownBy(() -> Voraussetzungen.pruefen(10L, List.of(List.of(1L, 10L)), null, PROFIL))
                .hasMessage("Ein Modul kann nicht sich selbst voraussetzen.");
        assertThatThrownBy(() -> Voraussetzungen.pruefen(10L, List.of(List.of(1L), List.of(1L)), null, PROFIL))
                .hasMessage("Ein Modul steht nur einmal in den Voraussetzungen.");
        assertThatThrownBy(() -> Voraussetzungen.pruefen(10L, List.of(List.of(1L, 1L)), null, PROFIL))
                .hasMessage("Ein Modul steht nur einmal in den Voraussetzungen.");
        assertThatThrownBy(() -> Voraussetzungen.pruefen(10L, List.of(List.of(99L)), null, PROFIL))
                .hasMessage("Voraussetzungen können nur Module dieses Profils sein.");
        assertThatThrownBy(() -> Voraussetzungen.pruefen(10L, List.of(), 0, PROFIL)).hasMessageContaining("zwischen 1 und 1000");
        assertThatThrownBy(() -> Voraussetzungen.pruefen(10L, List.of(), -5, PROFIL)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Voraussetzungen.pruefen(10L, List.of(), 1001, PROFIL)).isInstanceOf(IllegalArgumentException.class);
        // gültig: mehrere Gruppen, Schwelle 120, ein neues Modul (ohne Id)
        Voraussetzungen.pruefen(10L, List.of(List.of(1L), List.of(3L, 4L)), 120, PROFIL);
        Voraussetzungen.pruefen(null, List.of(List.of(1L, 2L)), null, PROFIL);
    }

    @Test
    void einKreisWirdNurGemeldetNieAbgelehnt() {
        // 1 braucht 2, 2 braucht 3: Soll 3 das Modul 1 brauchen, entsteht ein Kreis über zwei Schritte.
        Map<Long, Set<Long>> graph = Map.of(1L, Set.of(2L), 2L, Set.of(3L), 3L, Set.of());

        assertThat(Voraussetzungen.bildetKreis(3L, List.of(1L), graph)).isTrue();
        assertThat(Voraussetzungen.bildetKreis(1L, List.of(2L), graph)).isFalse();
        assertThat(Voraussetzungen.bildetKreis(2L, List.of(1L), graph)).isTrue();
        assertThat(Voraussetzungen.bildetKreis(null, List.of(1L), graph)).isFalse();
        // pruefen lehnt einen Kreis nicht ab
        Voraussetzungen.pruefen(3L, List.of(List.of(1L)), null, PROFIL);
    }

    @Test
    void texteHabenKeineAuslassungspunkteUndDieAnzeigeFolgtDerStruktur() {
        for (String text : List.of(VoraussetzungText.SETZT_VORAUS, VoraussetzungText.TIPP_SETZT_VORAUS, VoraussetzungText.KEINE,
                VoraussetzungText.MINDEST_CP, VoraussetzungText.TIPP_GRUPPEN, VoraussetzungText.KREIS,
                VoraussetzungText.SCHWELLE_BEREICH, VoraussetzungText.SELBSTVERWEIS, VoraussetzungText.DOPPELT)) {
            assertThat(text).doesNotContain("…").doesNotContain("...");
        }
        assertThat(VoraussetzungText.TIPP_SETZT_VORAUS).isEqualTo("Diese Module musst du vorher bestehen.");
        assertThat(VoraussetzungText.SETZT_VORAUS).isEqualTo("Setzt voraus:");
        assertThat(VoraussetzungText.anzeige(List.of(List.of("InfB-SE1"), List.of("InfB-IKON")), null))
                .isEqualTo("InfB-SE1 und InfB-IKON");
        assertThat(VoraussetzungText.anzeige(List.of(List.of("Seminar", "WI 5")), 120))
                .isEqualTo("Seminar oder WI 5 und mindestens 120 CP bestanden");
        assertThat(VoraussetzungText.anzeige(List.of(), null)).isNull();
        assertThat(VoraussetzungText.loeschenHinweis(List.of("Mathe II", "Info 3")))
                .isEqualTo("Dieses Modul ist Voraussetzung für Mathe II, Info 3. Die Voraussetzung wird entfernt.");
        assertThat(VoraussetzungText.loeschenHinweis(List.of())).isNull();
        assertThat(new VoraussetzungenDetail.Ziel(1L, "Softwareentwicklung 1", "InfB-SE1").bezeichnung()).isEqualTo("InfB-SE1");
        assertThat(new VoraussetzungenDetail.Ziel(1L, "Softwareentwicklung 1", null).bezeichnung())
                .isEqualTo("Softwareentwicklung 1");
    }
}
