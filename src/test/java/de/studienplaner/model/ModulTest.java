package de.studienplaner.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Reine Unit-Tests ohne Spring: Wie leitet Modul Status, Note und Fehlversuche
 * aus seinen Versuchen ab?
 */
class ModulTest {

    /** Hilfsmethode: hängt einen Versuch mit Ergebnis (und optional Note) an. */
    private static Versuch versuch(Modul modul, int semester, Versuchsergebnis ergebnis, Double note) {
        Versuch versuch = new Versuch(semester);
        versuch.setErgebnis(ergebnis);
        versuch.setNote(note);
        modul.addVersuch(versuch);
        return versuch;
    }

    @Test
    void ohneVersucheOffenUndKeineFehlversuche() {
        Modul modul = new Modul("Mathe 1", 8, 1);

        assertThat(modul.getStatus()).isEqualTo(ModulStatus.OFFEN);
        assertThat(modul.getFehlversuche()).isZero();
        assertThat(modul.getNote()).isNull();
    }

    @Test
    void nurGeplanterVersuchIstOffen() {
        Modul modul = new Modul("Mathe 1", 8, 1);
        versuch(modul, 1, Versuchsergebnis.GEPLANT, null);

        assertThat(modul.getStatus()).isEqualTo(ModulStatus.OFFEN);
        assertThat(modul.getFehlversuche()).isZero();
        assertThat(modul.getGeplanterVersuch()).isNotNull();
    }

    @Test
    void einFehlversuchIstNichtBestanden() {
        Modul modul = new Modul("Mathe 1", 8, 1);
        versuch(modul, 1, Versuchsergebnis.NICHT_BESTANDEN, null);

        assertThat(modul.getStatus()).isEqualTo(ModulStatus.NICHT_BESTANDEN);
        assertThat(modul.getFehlversuche()).isEqualTo(1);
    }

    @Test
    void fehlversuchUndDannBestandenIstBestandenMitNote() {
        Modul modul = new Modul("Mathe 1", 8, 1);
        versuch(modul, 1, Versuchsergebnis.NICHT_BESTANDEN, null);
        versuch(modul, 2, Versuchsergebnis.BESTANDEN, 2.7);

        assertThat(modul.getStatus()).isEqualTo(ModulStatus.BESTANDEN);
        assertThat(modul.getFehlversuche()).isEqualTo(1);
        assertThat(modul.getNote()).isEqualTo(2.7);
        // Bei bestandenem Modul gibt es keine Warnung mehr.
        assertThat(modul.isLetzterVersuch()).isFalse();
        assertThat(modul.isVersucheAufgebraucht()).isFalse();
    }

    @Test
    void dreiFehlversucheBedeutenLetztenVersuch() {
        Modul modul = new Modul("Mathe 1", 8, 1); // maxVersuche ist standardmäßig 4
        for (int semester = 1; semester <= 3; semester++) {
            versuch(modul, semester, Versuchsergebnis.NICHT_BESTANDEN, null);
        }

        assertThat(modul.isLetzterVersuch()).isTrue();
        assertThat(modul.isVersucheAufgebraucht()).isFalse();
    }

    @Test
    void vierFehlversucheSindAufgebraucht() {
        Modul modul = new Modul("Mathe 1", 8, 1);
        for (int semester = 1; semester <= 4; semester++) {
            versuch(modul, semester, Versuchsergebnis.NICHT_BESTANDEN, null);
        }

        assertThat(modul.getFehlversuche()).isEqualTo(4);
        assertThat(modul.isVersucheAufgebraucht()).isTrue();
        assertThat(modul.isLetzterVersuch()).isFalse();
    }
}
