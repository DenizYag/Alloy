package de.studienplaner.service;

import de.studienplaner.service.VersuchVorschlag.Vorschlag;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class VersuchVorschlagTest {

    @Test
    void nachDemErstenTerminKommtDerZweiteImSelbenSemester() {
        assertThat(VersuchVorschlag.fuer(7L, 3, 1)).isEqualTo(new Vorschlag(7L, 3, 2));
    }

    @Test
    void nachDemZweitenTerminKommtDerErsteImNaechstenSemester() {
        assertThat(VersuchVorschlag.fuer(7L, 3, 2)).isEqualTo(new Vorschlag(7L, 4, 1));
    }

    @Test
    void einVersuchOhneTerminZaehltAlsErsterTermin() {
        assertThat(VersuchVorschlag.fuer(7L, 5, null)).isEqualTo(new Vorschlag(7L, 5, 2));
    }

    @Test
    void keinModulOderKeineZeileBedeutetLeer() {
        assertThat(VersuchVorschlag.fuer(null, 3, 1).leer()).isTrue();
        assertThat(VersuchVorschlag.fuer((KlausurZeile) null).leer()).isTrue();
        assertThat(VersuchVorschlag.LEER.leer()).isTrue();
    }

    @Test
    void ohneSemesterWirdNurDasModulVorbelegt() {
        Vorschlag v = VersuchVorschlag.fuer(7L, null, 1);

        assertThat(v.leer()).isFalse();
        assertThat(v.modulId()).isEqualTo(7L);
        assertThat(v.semester()).isNull();
        assertThat(v.terminNr()).isNull();
    }

    @Test
    void derSemesterwechselZaehltDurchAuchUeberDieJahresgrenze() {
        // Semester 2 (SoSe) 2. Termin → Semester 3 (WiSe) 1. Termin; die Lage prüft das Formular über die Listen des Service.
        assertThat(VersuchVorschlag.fuer(1L, 2, 2)).isEqualTo(new Vorschlag(1L, 3, 1));
        assertThat(VersuchVorschlag.fuer(1L, 9, 2).semester()).isEqualTo(10);
    }

    @Test
    void dieSperreKommtAusEinerReinenRegel() {
        // bestanden → gesperrt; nicht bestanden, offen, geplant → frei; Höchstzahl (nicht bestandene plus geplante) → gesperrt
        assertThat(VersuchVorschlag.sperrgrund(true, 0, 0, 4)).isEqualTo("Dieses Modul ist bereits bestanden.");
        assertThat(VersuchVorschlag.sperrgrund(false, 1, 0, 4)).isNull();
        assertThat(VersuchVorschlag.sperrgrund(false, 0, 0, 4)).isNull();
        assertThat(VersuchVorschlag.sperrgrund(false, 0, 1, 4)).isNull();
        assertThat(VersuchVorschlag.sperrgrund(false, 3, 0, 4)).isNull();
        assertThat(VersuchVorschlag.sperrgrund(false, 4, 0, 4)).isEqualTo("Für dieses Modul sind schon alle 4 Versuche eingetragen.");
        assertThat(VersuchVorschlag.sperrgrund(false, 3, 1, 4)).isEqualTo(VersuchVorschlag.grundHoechstzahl(4));
        assertThat(VersuchVorschlag.sperrgrund(true, 4, 0, 4)).isEqualTo(VersuchVorschlag.GRUND_BESTANDEN);
        assertThat(VersuchVorschlag.GRUND_BESTANDEN).doesNotContain("…");
    }

    @Test
    void fehlendesSemesterWirdAusDemDatumAbgeleitet() {
        // 27.01.2027 liegt im WiSe 2026/27: Ist heute der 15.10.2026 in Semester 1, ist es Semester 1 → 2. Termin im Semester 1.
        var heute = java.time.LocalDate.of(2026, 10, 15);
        Integer semester = SemesterDatum.nummerZuDatum(java.time.LocalDate.of(2027, 1, 27), 1, heute);
        assertThat(semester).isEqualTo(1);
        assertThat(SemesterDatum.nummerZuDatum(java.time.LocalDate.of(2027, 5, 1), 1, heute)).isEqualTo(2);
        assertThat(SemesterDatum.nummerZuDatum(java.time.LocalDate.of(2027, 10, 1), 1, heute)).isEqualTo(3);
        assertThat(SemesterDatum.nummerZuDatum(java.time.LocalDate.of(2025, 1, 10), 1, heute)).isNull();
        // Umkehrung von halbjahr: Hin und zurück ergibt dasselbe Semester.
        for (int n = 1; n <= 8; n++) {
            var phase = SemesterDatum.pruefungsphase(n, 3, heute);
            assertThat(SemesterDatum.nummerZuDatum(phase.von(), 3, heute)).isEqualTo(n);
            assertThat(SemesterDatum.nummerZuDatum(phase.bis(), 3, heute)).isEqualTo(n);
        }
        var zeile = new KlausurZeile(1L, 7L, "test", null, null, null, 1, 4, de.studienplaner.model.Versuchsergebnis.GEPLANT,
                java.time.LocalDate.of(2027, 1, 27), java.time.LocalTime.of(12, 24), null, 100L, "in 100 Tagen",
                java.util.List.of(), null, java.util.List.of());
        assertThat(VersuchVorschlag.fuer(zeile, 1)).isEqualTo(new Vorschlag(7L, 1, 2));
        // Ohne Semester und ohne ableitbares Datum bleibt das Modul trotzdem vorbelegt.
        assertThat(VersuchVorschlag.fuer(zeile, null)).isEqualTo(new Vorschlag(7L, null, null));
    }

    @Test
    void dieKnopfbeschriftungFolgtDerAuswahl() {
        assertThat(VersuchVorschlag.knopfText(false)).isEqualTo("Versuch eintragen");
        assertThat(VersuchVorschlag.knopfText(true)).isEqualTo("Weiteren Versuch eintragen");
        assertThat(VersuchVorschlag.KNOPF_NEU).doesNotContain("…");
        assertThat(VersuchVorschlag.KNOPF_WEITERER).doesNotContain("…");
    }
}
