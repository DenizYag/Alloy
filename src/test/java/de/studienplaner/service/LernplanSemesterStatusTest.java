package de.studienplaner.service;

import de.studienplaner.service.LernplanAnalyse.ModulErgebnis;
import de.studienplaner.service.LernplanAnalyse.Zustand;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.TreeMap;

import static org.assertj.core.api.Assertions.assertThat;

/** Die Semester-Auswahl und das Statuswort des Lernplans (rein, erfundene Zahlen). */
class LernplanSemesterStatusTest {

    private static final LocalDate HEUTE = LocalDate.of(2026, 11, 2);

    private static ModulErgebnis modul(Zustand zustand, LocalDate pruefung, long zielMin, long gesamtMin) {
        return new ModulErgebnis(1, "M", 6, pruefung, 10, zielMin, 0, 0, (int) gesamtMin, 0, Lernstufenbewertung.Stufe.BOSS, zustand,
                List.of(), new TreeMap<>());
    }

    @Test
    void dieSemesterAuswahlHatAlleVorkommendenDasAktuelleUndDasNaechsteAufsteigendOhneDoppelte() {
        var optionen = LernplanSemester.optionen(List.of(3, 1, 3, 2), 3, HEUTE);

        assertThat(optionen).extracting(LernplanSemester.Wahl::nummer).containsExactly(1, 2, 3, 4);
        assertThat(optionen.get(2).text()).isEqualTo("WiSe 2026/27");
        assertThat(optionen.get(3).text()).isEqualTo("SoSe 2027");
        assertThat(LernplanSemester.vorbelegung(optionen, 3).nummer()).as("Vorbelegung ist das aktuelle Semester").isEqualTo(3);
        assertThat(LernplanSemester.standardName(optionen.get(2))).isEqualTo("Lernplan WiSe 2026/27");
    }

    @Test
    void ohneVersucheGibtEsAktuellesUndNaechstesSemesterNullenWerdenIgnoriert() {
        var optionen = LernplanSemester.optionen(java.util.Arrays.asList(null, 0), 1, HEUTE);
        assertThat(optionen).extracting(LernplanSemester.Wahl::nummer).containsExactly(1, 2);
        assertThat(LernplanSemester.vorbelegung(optionen, 1).nummer()).isEqualTo(1);
    }

    @Test
    void dieGrenzenDesStatusliegenBeiHundertUndFuenfundachtzigProzentMitGenauenMinuten() {
        long ziel = 150 * 60;
        LocalDate p = LocalDate.of(2027, 3, 1);
        assertThat(LernplanStatus.von(modul(Zustand.AUF_KURS, p, ziel, ziel))).isEqualTo(LernplanStatus.REICHT);
        assertThat(LernplanStatus.von(modul(Zustand.LUECKE, p, ziel, ziel - 1))).as("eine Minute fehlt").isEqualTo(LernplanStatus.KNAPP);
        assertThat(LernplanStatus.von(modul(Zustand.LUECKE, p, ziel, ziel * 85 / 100))).as("genau 85 %").isEqualTo(LernplanStatus.KNAPP);
        assertThat(LernplanStatus.von(modul(Zustand.LUECKE, p, ziel, ziel * 85 / 100 - 1))).as("knapp unter 85 %")
                .isEqualTo(LernplanStatus.REICHT_NICHT);
        assertThat(LernplanStatus.von(modul(Zustand.OHNE_TERMIN, null, 0, 0))).isNull();
        assertThat(LernplanStatus.von(modul(Zustand.OHNE_LP, p, 0, 0))).isNull();
    }

    @Test
    void dieZahlFehlenderStundenIstEineBerechnungMitEinerRundungsregel() {
        assertThat(LernplanText.fehltStunden(9000, 7860)).isEqualTo(19);
        assertThat(LernplanText.fehltStunden(9000, 7861)).as("angefangene Stunde zählt voll").isEqualTo(19);
        assertThat(LernplanText.fehltStunden(9000, 9000)).isZero();
        assertThat(LernplanText.fehltStunden(9000, 9500)).isZero();
        assertThat(LernplanText.moeglich(9000, 7860)).isEqualTo("131 von 150 h möglich");
        assertThat(LernplanText.moeglich(9000, 7861)).as("Tooltip passt zum Satz (150 - 19)").isEqualTo("131 von 150 h möglich");
        assertThat(LernplanText.problemSatz("Englisch", 9000, 7860, Lernstufe.BOSS, false)).isEqualTo("Englisch: Es fehlen noch 19 h bis Boss.");
        assertThat(LernplanText.problemSatz("Recht", 9000, 4800, Lernstufe.BOSS, true))
                .isEqualTo("Recht: Es fehlen noch 70 h bis Boss. Das ist zu viel und unrealistisch.");
        assertThat(LernplanText.wirkung(87, 90)).isEqualTo("von 87 % auf 90 %");
    }
}
