package de.studienplaner.ui;

import de.studienplaner.ui.FormularSchritte.Feld;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class FormularSchritteTest {

    @Test
    void leerIstAllesGesperrt() {
        assertThat(FormularSchritte.freigegeben(false, false, false, false)).isEmpty();
        assertThat(FormularSchritte.grund(Feld.SEMESTER, false, false, false, false))
                .isEqualTo("Wähle zuerst ein Modul.");
    }

    @Test
    void nurModulGibtSemesterUndKommentarFrei() {
        assertThat(FormularSchritte.freigegeben(true, false, false, false))
                .containsExactlyInAnyOrder(Feld.SEMESTER, Feld.KOMMENTAR);
        assertThat(FormularSchritte.grund(Feld.TERMIN, true, false, false, false))
                .isEqualTo("Wähle zuerst ein Semester.");
    }

    @Test
    void mitSemesterKommtDerTermin() {
        assertThat(FormularSchritte.freigegeben(true, true, false, false))
                .containsExactlyInAnyOrder(Feld.SEMESTER, Feld.KOMMENTAR, Feld.TERMIN);
        assertThat(FormularSchritte.grund(Feld.DATUM, true, true, false, false))
                .isEqualTo("Wähle zuerst Semester und Termin.");
    }

    @Test
    void mitTerminKommenDatumErgebnisUndSpeichern() {
        assertThat(FormularSchritte.freigegeben(true, true, true, false))
                .containsExactlyInAnyOrder(Feld.SEMESTER, Feld.KOMMENTAR, Feld.TERMIN, Feld.DATUM, Feld.ERGEBNIS,
                        Feld.SPEICHERN);
        assertThat(FormularSchritte.grund(Feld.UHRZEIT, true, true, true, false))
                .isEqualTo("Trage zuerst ein Datum ein.");
        assertThat(FormularSchritte.grund(Feld.ORT, true, true, true, false))
                .isEqualTo("Trage zuerst ein Datum ein.");
    }

    @Test
    void mitDatumSindUhrzeitUndOrtFrei() {
        assertThat(FormularSchritte.freigegeben(true, true, true, true)).containsExactlyInAnyOrder(Feld.values());
        assertThat(FormularSchritte.grund(Feld.UHRZEIT, true, true, true, true)).isNull();
    }

    @Test
    void datumGeleertSperrtUhrzeitUndOrtWieder() {
        assertThat(FormularSchritte.freigegeben(true, true, true, false)).doesNotContain(Feld.UHRZEIT, Feld.ORT);
    }

    @Test
    void uhrzeitUndOrtGibtEsNieOhneDatum() {
        assertThat(FormularSchritte.freigegeben(true, true, false, true)).doesNotContain(Feld.UHRZEIT, Feld.ORT);
    }

    @Test
    void zellbearbeitungUhrzeitUndOrtNurMitDatum() {
        assertThat(ZellBearbeitung.bearbeitbar("Datum", false)).isTrue();
        assertThat(ZellBearbeitung.bearbeitbar("Uhrzeit", false)).isFalse();
        assertThat(ZellBearbeitung.bearbeitbar("Ort", false)).isFalse();
        assertThat(ZellBearbeitung.bearbeitbar("Uhrzeit", true)).isTrue();
    }
}
