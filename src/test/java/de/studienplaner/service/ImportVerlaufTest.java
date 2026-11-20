package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class ImportVerlaufTest {

    private static final LocalDateTime JETZT = LocalDateTime.of(2026, 11, 19, 15, 30);

    @Test
    void jeGruppeDieNeuestenDreiUndLeereGruppenBleiben() {
        java.util.List<ImportVerlauf.Eintrag> alle = new java.util.ArrayList<>();
        for (int i = 0; i < 5; i++) {
            alle.add(new ImportVerlauf.Eintrag(JETZT.minusDays(i), "Laufen", i + " neu"));
        }
        alle.add(new ImportVerlauf.Eintrag(JETZT, "Training", "1 neu"));
        java.util.Map<String, java.util.List<ImportVerlauf.Eintrag>> g = ImportVerlauf.jeGruppe(alle, java.util.Map.of("Laufen", "Strava"),
                java.util.List.of("Strava", "Apple Health"), 3);
        assertThat(g.keySet()).containsExactly("Strava", "Apple Health", ImportVerlauf.WEITERE);
        assertThat(g.get("Strava")).extracting(ImportVerlauf.Eintrag::text).containsExactly("0 neu", "1 neu", "2 neu");
        assertThat(g.get("Apple Health")).isEmpty();
    }

    @Test
    void wannUndZahlen() {
        assertThat(ImportVerlauf.wann(JETZT.minusHours(1), JETZT)).isEqualTo("heute, 14:30");
        assertThat(ImportVerlauf.wann(JETZT.minusDays(1), JETZT)).isEqualTo("gestern, 15:30");
        assertThat(ImportVerlauf.wann(JETZT.minusDays(5), JETZT)).isEqualTo("vor 5 Tagen");
        assertThat(ImportVerlauf.wann(JETZT.minusDays(30), JETZT)).isEqualTo("am 20.10.2026");
        assertThat(ImportVerlauf.zahlenText(0, 4)).isEqualTo("nichts Neues (4 schon vorhanden)");
        assertThat(ImportVerlauf.zahlenText(3, 0)).isEqualTo("3 neu");
    }
}
