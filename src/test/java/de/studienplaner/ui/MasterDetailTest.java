package de.studienplaner.ui;

import de.studienplaner.ui.FormularAuswahl.Folge;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Runde 13c: Master-Detail (einfacher Klick lädt bei offenem Bearbeiten-Formular den anderen Eintrag), reine Logik. */
class MasterDetailTest {

    @Test
    void andereZeileImBearbeitenModusLaedt() {
        assertThat(FormularAuswahl.folgeMitLaden(true, 3L, 4L, false)).isEqualTo(Folge.LADEN);
        assertThat(FormularAuswahl.folgeMitLaden(true, 3L, 4L, true)).isEqualTo(Folge.FRAGEN_UND_LADEN);
    }

    @Test
    void sonstWieBisher() {
        assertThat(FormularAuswahl.folgeMitLaden(false, null, 4L, false)).as("ohne Formular: nur Auswahl").isEqualTo(Folge.NICHTS);
        assertThat(FormularAuswahl.folgeMitLaden(true, 3L, 3L, true)).as("dieselbe Zeile").isEqualTo(Folge.NICHTS);
        assertThat(FormularAuswahl.folgeMitLaden(true, 3L, null, false)).as("Auswahl aufgehoben").isEqualTo(Folge.ZURUECKSETZEN);
        assertThat(FormularAuswahl.folgeMitLaden(true, 3L, null, true)).isEqualTo(Folge.FRAGEN);
        assertThat(FormularAuswahl.folgeMitLaden(true, null, 4L, false)).as("Neu-Modus").isEqualTo(Folge.ZURUECKSETZEN);
        assertThat(FormularAuswahl.folgeMitLaden(true, null, null, true)).isEqualTo(Folge.NICHTS);
    }

    @Test
    void einzelklickLadenFragtNurBeiEinemAnderenBearbeitetenEintrag() {
        int[] gefragt = {0};
        assertThat(FormularAuswahl.einzelklickLaden(null, 4L, false, () -> ++gefragt[0] > 0)).isFalse();
        assertThat(FormularAuswahl.einzelklickLaden(4L, 4L, true, () -> ++gefragt[0] > 0)).isFalse();
        assertThat(gefragt[0]).isZero();
        assertThat(FormularAuswahl.einzelklickLaden(3L, 4L, true, () -> false)).as("Abbrechen in der Rückfrage").isFalse();
        assertThat(FormularAuswahl.einzelklickLaden(3L, 4L, true, () -> true)).isTrue();
    }

    @Test
    void bearbeitenZustandEinzelklickImFormular() {
        BearbeitenZustand<Long> z = new BearbeitenZustand<>();
        assertThat(z.einzelklickImFormular(5L, null, false)).as("nichts bearbeitet: nur auswählen").isEqualTo(BearbeitenZustand.Folge.NICHTS);
        z.geladen(5L);
        assertThat(z.einzelklickImFormular(5L, null, true)).isEqualTo(BearbeitenZustand.Folge.NICHTS);
        assertThat(z.einzelklickImFormular(6L, null, false)).isEqualTo(BearbeitenZustand.Folge.LADEN);
        assertThat(z.einzelklickImFormular(6L, null, true)).isEqualTo(BearbeitenZustand.Folge.FRAGEN_UND_LADEN);
        z.beendet();
        assertThat(z.einzelklickImFormular(6L, null, true)).isEqualTo(BearbeitenZustand.Folge.NICHTS);
    }
}
