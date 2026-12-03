package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Runde 15 (12): Fristen von Verträgen (reine Logik). */
class VertragsFristTest {

    private static final VertragsFrist.Vertrag HANDY = new VertragsFrist.Vertrag(1L, "Handy", LocalDate.of(2026, 1, 1), 12, 1, 12, null);

    @Test
    void ersteLaufzeitEndetAmVortagUndIstEinenMonatVorherKuendbar() {
        VertragsFrist.Stand s = VertragsFrist.stand(HANDY, LocalDate.of(2026, 6, 1));
        assertThat(s.laufzeitEnde()).isEqualTo(LocalDate.of(2026, 12, 31));
        assertThat(s.kuendbarBis()).isEqualTo(LocalDate.of(2026, 11, 30));
        assertThat(s.bald()).isFalse();
        assertThat(s.text()).isEqualTo("kündbar bis 30.11.");
    }

    @Test
    void innerhalbVonDreissigTagenWarntEs() {
        VertragsFrist.Stand s = VertragsFrist.stand(HANDY, LocalDate.of(2026, 10, 31));
        assertThat(s.tage()).isEqualTo(30);
        assertThat(s.bald()).isTrue();
        assertThat(VertragsFrist.stand(HANDY, LocalDate.of(2026, 10, 30)).bald()).isFalse();
        assertThat(VertragsFrist.stand(HANDY, LocalDate.of(2026, 11, 30)).tage()).isZero();
    }

    @Test
    void nachDerFristVerlaengertSichDerVertrag() {
        VertragsFrist.Stand s = VertragsFrist.stand(HANDY, LocalDate.of(2026, 12, 1));
        assertThat(s.laufzeitEnde()).isEqualTo(LocalDate.of(2027, 12, 31));
        assertThat(s.kuendbarBis()).isEqualTo(LocalDate.of(2027, 11, 30));
        // monatliche Verlängerung (0 zählt wie 1), drei Monate Frist
        VertragsFrist.Vertrag fitness = new VertragsFrist.Vertrag(2L, "Fitness", LocalDate.of(2025, 3, 15), 24, 3, 0, null);
        VertragsFrist.Stand f = VertragsFrist.stand(fitness, LocalDate.of(2027, 1, 20));
        assertThat(f.laufzeitEnde()).isEqualTo(LocalDate.of(2027, 5, 14));
        assertThat(f.kuendbarBis()).isEqualTo(LocalDate.of(2027, 2, 14));
    }

    @Test
    void gekuendigtWarntNieUndStehtHinten() {
        VertragsFrist.Vertrag weg = new VertragsFrist.Vertrag(3L, "Zeitung", LocalDate.of(2026, 1, 1), 12, 0, 1, LocalDate.of(2026, 12, 1));
        LocalDate heute = LocalDate.of(2026, 11, 20);
        assertThat(VertragsFrist.stand(weg, heute).bald()).isFalse();
        assertThat(VertragsFrist.stand(weg, heute).text()).isEqualTo("gekündigt");
        assertThat(VertragsFrist.staende(List.of(weg, HANDY), heute)).extracting(s -> s.vertrag().name()).containsExactly("Handy", "Zeitung");
        assertThat(VertragsFrist.naechsterBald(List.of(weg, HANDY), heute)).get().extracting(s -> s.vertrag().name()).isEqualTo("Handy");
    }

    @Test
    void erinnerungKommtEinmalJeFrist() {
        LocalDate heute = LocalDate.of(2026, 11, 20);
        List<Erinnerungen.Erinnerung> neu = VertragsFrist.erinnerungen(List.of(HANDY), heute, Set.of());
        assertThat(neu).singleElement().satisfies(e -> {
            assertThat(e.schluessel()).isEqualTo("V1-20261130");
            assertThat(e.text()).isEqualTo("Handy: kündbar bis 30.11.2026 (in 10 Tagen)");
        });
        assertThat(VertragsFrist.erinnerungen(List.of(HANDY), heute, Set.of("V1-20261130"))).isEmpty();
        // der Merker behält den Schlüssel bis zur Frist
        String merker = Erinnerungen.merken(Set.of(), neu, heute.plusDays(5), 1000);
        assertThat(Erinnerungen.lesen(merker)).contains("V1-20261130");
    }

    @Test
    void unmoeglicheWerteWerdenAbgelehnt() {
        assertThatThrownBy(() -> VertragsFrist.pruefen(0, 0, 1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> VertragsFrist.pruefen(12, 12, 1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> VertragsFrist.pruefen(12, 1, -1)).isInstanceOf(IllegalArgumentException.class);
        VertragsFrist.pruefen(24, 3, 1);
    }
}
