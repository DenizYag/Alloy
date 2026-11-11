package de.studienplaner.service;

import de.studienplaner.model.ModulStatus;
import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;

import static de.studienplaner.service.Materialtermine.Art.BLAETTER;
import static de.studienplaner.service.Materialtermine.Art.FOLIEN;
import static de.studienplaner.service.Materialtermine.Art.SKRIPT;
import static org.assertj.core.api.Assertions.assertThat;

/** Wann ein Materialplan geöffnet werden darf, die Sätze der Sperre und der Kurzstatus für Listen (erfundene Zahlen). */
class MaterialplanSperreTest {

    @Test
    void nurEinOffenesModulDarfDenMaterialplanOeffnen() {
        assertThat(MaterialplanSperre.erlaubt(ModulStatus.OFFEN)).isTrue();
        assertThat(MaterialplanSperre.erlaubt(ModulStatus.BESTANDEN)).isFalse();
        assertThat(MaterialplanSperre.erlaubt(ModulStatus.NICHT_BESTANDEN)).isFalse();
        assertThat(MaterialplanSperre.erlaubt(null)).as("unbekannter Status wie offen").isTrue();
    }

    @Test
    void dieSperreNenntFuerJedenStatusIhrenGrund() {
        assertThat(MaterialplanSperre.grund(MaterialplanSperre.von(ModulStatus.OFFEN))).isNull();
        assertThat(MaterialplanSperre.grund(MaterialplanSperre.von(ModulStatus.BESTANDEN))).isEqualTo("Modul ist schon bestanden.");
        assertThat(MaterialplanSperre.grund(MaterialplanSperre.von(ModulStatus.NICHT_BESTANDEN))).isEqualTo("Plane zuerst einen neuen Versuch.");
        assertThat(MaterialplanText.VERSUCH_PLANEN).isEqualTo("Versuch planen ›").doesNotContain("…");
    }

    private static Materialtermine.Zeile fest(Materialtermine.Art art, int anzahl) {
        return Materialtermine.Zeile.fest(art, anzahl, DayOfWeek.MONDAY, LocalTime.of(10, 0));
    }

    @Test
    void derKurzstatusNenntNurZeilenMitMaterialUndEinenStrichOhneMaterial() {
        assertThat(MaterialplanText.kurzstatus(List.of(fest(FOLIEN, 6), fest(SKRIPT, 0), fest(BLAETTER, 5)))).isEqualTo("6 Folien, 5 Blätter");
        assertThat(MaterialplanText.kurzstatus(List.of(fest(FOLIEN, 1), fest(SKRIPT, 1), fest(BLAETTER, 1)))).isEqualTo("1 Folie, 1 Skript, 1 Blatt");
        assertThat(MaterialplanText.kurzstatus(List.of(fest(FOLIEN, 0), fest(BLAETTER, 0)))).isEqualTo("–");
        assertThat(MaterialplanText.kurzstatus(List.of())).isEqualTo("–");
        assertThat(MaterialplanText.kurzstatus(List.of(Materialtermine.Zeile.sonstiges("Praktikum", 3, DayOfWeek.FRIDAY, LocalTime.of(9, 0)))))
                .isEqualTo("3 Praktikum");
    }

    @Test
    void dieTexteDerOptionUndDerWarnungenSindZentralOhneAuslassungspunkte() {
        assertThat(MaterialplanText.STOFF).isEqualTo("Stoff einplanen").doesNotContain("…");
        assertThat(MaterialplanText.STOFF_TIPP).isEqualTo("Folien, Skripte und Blätter aus dem Materialplan werden eingeplant und zählen zum Lernfortschritt.")
                .doesNotContain("…");
        assertThat(MaterialplanText.STOFF_OHNE_MATERIAL).doesNotContain("…");
        assertThat(MaterialplanText.keinPlatz("Beispielmodul Alpha", "Blatt 3")).startsWith(MaterialplanText.WARN_PREFIX).contains("Blatt 3").doesNotContain("…");
        java.time.LocalDate tag = java.time.LocalDate.of(2026, 12, 1);
        assertThat(MaterialplanText.vorFreigabe("Blatt 3", tag)).isEqualTo("„Blatt 3“ erscheint erst am 01.12.2026.");
        assertThat(MaterialplanText.nachAbgabe("Blatt 3", tag)).contains("01.12.2026").contains("abzugeben");
        assertThat(MaterialplanText.nachPruefung("Folien 2")).contains("Folien 2").contains("Prüfung");
    }

    @Test
    void derHinweisImFormularSagtDassSofortGespeichertWird() {
        assertThat(MaterialplanText.SOFORT).isEqualTo("Wird sofort gespeichert.");
    }
}
