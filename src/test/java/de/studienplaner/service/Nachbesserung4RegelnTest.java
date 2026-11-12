package de.studienplaner.service;

import de.studienplaner.model.Versuchsergebnis;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Nachbesserung 4, reine Regeln ohne Spring und JavaFX: Q1 Einstieg, Q2/Q3 Texte, Q4 Sperre, Q7 Semesterliste, Q8 Kürzel. Erfundene Daten. */
class Nachbesserung4RegelnTest {

    private static final LocalDate DO = LocalDate.of(2026, 11, 19); // Donnerstag
    private static final LocalDate MI = LocalDate.of(2026, 11, 25); // Mittwoch
    private static final LocalDate PRUEFUNG = LocalDate.of(2027, 2, 10);

    private static MaterialPlatzierung.Stueck blatt() {
        return new MaterialPlatzierung.Stueck(1, "Beispielmodul", "Blatt 3", true, DO, MI, PRUEFUNG, LocalTime.of(10, 0));
    }

    // ---------------------------------------------------------------- Q1

    private static KlausurZeile zeile(long versuch, long modul, Integer semester, int nr, Versuchsergebnis ergebnis, LocalDate datum) {
        return new KlausurZeile(versuch, modul, "Modul " + modul, semester, null, 1, nr, 4, ergebnis, datum, null, null, null, null, List.of(), null, List.of());
    }

    @Test
    void q1_nurEinGeplanterVersuchOhneTerminOeffnetZumBearbeitenSonstHinzufuegen() {
        List<KlausurZeile> zeilen = List.of(
                zeile(10, 1, 4, 1, Versuchsergebnis.NICHT_BESTANDEN, null),
                zeile(11, 1, 5, 2, Versuchsergebnis.GEPLANT, null),
                zeile(12, 1, 4, 3, Versuchsergebnis.GEPLANT, null),
                zeile(13, 2, 4, 1, Versuchsergebnis.GEPLANT, LocalDate.of(2027, 2, 10)),
                zeile(14, 3, null, 1, Versuchsergebnis.GEPLANT, null));

        assertThat(PlanerEinstiegWahl.offenerVersuch(zeilen, 1)).as("das früheste Semester, dann der kleinste Versuch").map(KlausurZeile::versuchId).contains(12L);
        assertThat(PlanerEinstiegWahl.offenerVersuch(zeilen, 2)).as("mit Termin: Versuch hinzufügen").isEmpty();
        assertThat(PlanerEinstiegWahl.offenerVersuch(zeilen, 3)).as("ohne Semester kein Planer-Semester").isEmpty();
        assertThat(PlanerEinstiegWahl.offenerVersuch(zeilen, 99)).as("Modul ohne Versuch").isEmpty();
    }

    // ---------------------------------------------------------------- Q2 und Q3

    @Test
    void q2_derPlatzhalterDerFristNenntDieGrenzeAusDemCode() {
        assertThat(MaterialplanText.fristPlatzhalter()).isEqualTo("Tage, 0–90").doesNotContain("…");
        assertThat(MaterialplanText.fristPlatzhalter()).endsWith(String.valueOf(Materialtermine.MAX_FRIST_TAGE));
    }

    @Test
    void q3_dieOrangeZeileUndDasPanelNennenBeideDenRat() {
        assertThat(MaterialplanText.RAT_KEIN_PLATZ).isEqualTo("Verlängere die Frist oder ändere die lernfreie Zeit.");
        assertThat(MaterialplanText.keinPlatzHinweis(2)).endsWith(MaterialplanText.RAT_KEIN_PLATZ);
        assertThat(MaterialplanText.keinPlatz("Beispielmodul", "Blatt 3")).startsWith(MaterialplanText.WARN_PREFIX).endsWith(MaterialplanText.RAT_KEIN_PLATZ)
                .doesNotContain("…");
    }

    // ---------------------------------------------------------------- Q4

    @Test
    void q4_vorDerFreigabeUndHinterDerAbgabeUndNachDerPruefungIstGesperrtMitDemGrund() {
        MaterialPlatzierung.Stueck blatt = blatt();

        assertThat(MaterialPlatzierung.fensterSperre(blatt, DO.minusDays(1), LocalTime.of(9, 0))).contains("Blatt 3 ist erst ab Do 19.11. um 10:00 Uhr verfügbar.");
        assertThat(MaterialPlatzierung.fensterSperre(blatt, DO, LocalTime.of(9, 0))).as("am Freigabetag vor der Uhrzeit").isPresent();
        assertThat(MaterialPlatzierung.fensterSperre(blatt, DO, LocalTime.of(10, 0))).as("am Freigabetag ab der Uhrzeit").isEmpty();
        assertThat(MaterialPlatzierung.fensterSperre(blatt, MI.minusDays(1), LocalTime.of(20, 0))).isEmpty();
        assertThat(MaterialPlatzierung.fensterSperre(blatt, MI, LocalTime.of(9, 0))).contains("Blatt 3 muss bis Mi 25.11. abgegeben sein.");
        assertThat(MaterialPlatzierung.fensterSperre(blatt, MI.plusDays(30), LocalTime.of(9, 0))).hasValueSatisfying(g -> assertThat(g).contains("abgegeben"));
        MaterialPlatzierung.Stueck ohneFrist = new MaterialPlatzierung.Stueck(1, "Beispielmodul", "Folien 2", false, DO, PRUEFUNG.plusDays(30), PRUEFUNG);
        assertThat(MaterialPlatzierung.fensterSperre(ohneFrist, PRUEFUNG, LocalTime.of(9, 0))).contains("Folien 2 muss vor der Prüfung liegen.");
        MaterialPlatzierung.Stueck folien = new MaterialPlatzierung.Stueck(1, "Beispielmodul", "Folien 2", false, DO, MI, PRUEFUNG);
        assertThat(MaterialPlatzierung.fensterSperre(folien, MI.plusDays(1), LocalTime.of(9, 0))).contains("Folien 2 muss bis Mi 25.11. durchgearbeitet sein.");
        assertThat(MaterialPlatzierung.fensterSperre(folien, MI, LocalTime.of(9, 0))).isEmpty();
    }

    @Test
    void q4_derTooltipDerMaterialEinheitNenntVerfuegbarAbUndAbgabeBis() {
        String tipp = MaterialplanText.einheitTooltip(blatt(), "Beispielmodul", "09:00–10:30", 90);
        assertThat(tipp).startsWith("Blatt 3 · Beispielmodul").contains("Verfügbar ab Do 19.11.").contains("Abgabe bis Mi 25.11.").doesNotContain("…");
    }

    // ---------------------------------------------------------------- Q5

    @Test
    void q5_dieNachholEinheitGehoertZumBlattUndZaehltNieZusaetzlich() {
        assertThat(MaterialplanText.nachholTitel("Blatt 3")).isEqualTo("Blatt 3 nachholen");
        assertThat(MaterialplanText.stueckTitel("Blatt 3 nachholen")).contains("Blatt 3");
        assertThat(MaterialplanText.stueckTitel("Blatt 3 bearbeiten")).contains("Blatt 3");
        assertThat(MaterialplanText.stueckTitel("nachholen")).isEmpty();
    }

    // ---------------------------------------------------------------- Q7

    @Test
    void q7_jedesSemesterNurWennS1BisZumLetztenAllesDaIst() {
        assertThat(SemesterListeText.jedes(List.of(1, 2, 3, 4, 5, 6), 6)).isTrue();
        assertThat(SemesterListeText.jedes(List.of(1, 2, 3, 4, 5), 6)).as("S6 fehlt").isFalse();
        assertThat(SemesterListeText.jedes(List.of(2, 3, 4, 5, 6), 6)).as("S1 fehlt").isFalse();
        assertThat(SemesterListeText.jedes(List.of(1), 1)).as("ein einziges Semester ist kein Jedes").isFalse();
        assertThat(SemesterListeText.jedes(List.of(1, 2, 3, 4, 5, 6, 7), 6)).as("mehr als der Verlauf: gilt trotzdem").isTrue();
        assertThat(SemesterListeText.JEDES).isEqualTo("Jedes Semester").doesNotContain("…");
        assertThat(SemesterListeText.letztes(6, 3, 8)).as("das höchste geplante Semester zählt").isEqualTo(8);
        assertThat(SemesterListeText.letztes(6, 7, 2)).isEqualTo(7);
        assertThat(SemesterListeText.letztes(6, 3, 99)).as("höchstens 20").isEqualTo(Studienverlauf.MAX_SEMESTER);
    }

    // ---------------------------------------------------------------- Q8

    private static ModulKuerzel.Modul modul(long id, String name, String eigenes) {
        return new ModulKuerzel.Modul(id, name, eigenes);
    }

    @Test
    void q8_einKurzerNameIstSelbstDasKuerzel() {
        Map<Long, String> namen = ModulKuerzel.anzeigeNamen(List.of(modul(1, "DM", null), modul(2, "Se1", null), modul(3, "Bach", null), modul(4, "Physik", null),
                modul(5, "Mathe", null), modul(6, "Beispiel Theorie", null)));

        assertThat(namen).containsEntry(1L, "DM").containsEntry(2L, "Se1").containsEntry(3L, "Bach").containsEntry(5L, "Mathe");
        assertThat(namen.get(4L)).as("sechs Zeichen: wie bisher").isEqualTo("Phy-1");
        assertThat(namen.get(6L)).as("lang: wie bisher").isEqualTo("BT-1");
    }

    @Test
    void q8_dieGrenzeZaehltOhneLeerzeichenUndEigenesKuerzelGehtVor() {
        assertThat(ModulKuerzel.anzeigeNamen(List.of(modul(1, "A B C D E", null))).get(1L)).as("fünf Zeichen ohne Leerzeichen").isEqualTo("A B C D E");
        assertThat(ModulKuerzel.anzeigeNamen(List.of(modul(1, "A B C D E F", null))).get(1L)).as("sechs Zeichen").isNotEqualTo("A B C D E F");
        assertThat(ModulKuerzel.anzeigeNamen(List.of(modul(1, "DM", "Xy"))).get(1L)).as("eigenes Kürzel zuerst").isEqualTo("Xy");
        assertThat(ModulKuerzel.anzeigeNamen(List.of(modul(1, "2026", null))).get(1L)).as("ohne Buchstaben bleibt der Name").isEqualTo("2026");
    }

    @Test
    void q8_dieKollisionsregelBleibt() {
        Map<Long, String> namen = ModulKuerzel.anzeigeNamen(List.of(modul(1, "Alpha", "DM"), modul(2, "DM", null), modul(3, "dm", null)));

        assertThat(namen.get(1L)).isEqualTo("DM");
        assertThat(namen.get(2L)).as("das eigene Kürzel zählt mit").isEqualTo("DMb");
        assertThat(namen.values()).extracting(String::toLowerCase).doesNotHaveDuplicates();
    }
}
