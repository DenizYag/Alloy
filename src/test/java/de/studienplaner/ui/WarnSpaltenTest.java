package de.studienplaner.ui;

import de.studienplaner.service.WarnFeld;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Jedes Warnfeld hat eine Spalte, in der die Zelle markiert wird (reine Logik). */
class WarnSpaltenTest {

    private static final List<String> ALLE = List.of("Modul", "CP", "Bereich", "Ergebnis", "Termin", "Versuch",
            "Datum", "Uhrzeit", "Semester", "Seit", "Bis", "Job-Profil", "Ist", "Status");

    @Test
    void keinFeldOhneSpalte() {
        for (WarnFeld feld : WarnFeld.values()) {
            assertThat(Formularbausteine.warnSpaltenName(feld, ALLE)).as(feld.name()).isNotNull();
        }
    }

    @Test
    void beispielzuordnungen() {
        assertThat(Formularbausteine.warnSpaltenName(WarnFeld.DATUM, ALLE)).isEqualTo("Datum");
        assertThat(Formularbausteine.warnSpaltenName(WarnFeld.UHRZEIT, ALLE)).isEqualTo("Uhrzeit");
        assertThat(Formularbausteine.warnSpaltenName(WarnFeld.ERGEBNIS, ALLE)).isEqualTo("Ergebnis");
        assertThat(Formularbausteine.warnSpaltenName(WarnFeld.VERSUCH, ALLE)).isEqualTo("Versuch");
        assertThat(Formularbausteine.warnSpaltenName(WarnFeld.SEMESTER, ALLE)).isEqualTo("Semester");
        // Die Erinnerung bei offenen Vormonats-Einsätzen markiert die Status-Zelle
        assertThat(Formularbausteine.warnSpaltenName(WarnFeld.STATUS, ALLE)).isEqualTo("Status");
        assertThat(Formularbausteine.feldName(WarnFeld.STATUS)).isEqualTo("Status");
    }

    @Test
    void semesterProblemStehtOhneSemesterSpalteBeimTermin() {
        // Klausurübersicht und Planer-Semestertabelle haben keine Spalte "Semester".
        List<String> klausur = List.of("Modul", "Termin", "Datum", "Uhrzeit", "Ort", "Versuch", "Ergebnis");
        assertThat(Formularbausteine.warnSpaltenName(WarnFeld.SEMESTER, klausur)).isEqualTo("Termin");
        assertThat(Formularbausteine.warnSpaltenName(WarnFeld.CP, klausur)).isNull();
    }
}
