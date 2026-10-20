package de.studienplaner.service;

import de.studienplaner.service.VorkommenZusammenbau.Abweichung;
import de.studienplaner.service.VorkommenZusammenbau.Werte;
import org.junit.jupiter.api.Test;

import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;

/** Serienwerte plus Ausnahme ergeben die Werte eines Tages (reine Logik, keine Datenbank). */
class VorkommenZusammenbauTest {

    private static final Werte SERIE = new Werte("Schicht", LocalTime.of(9, 0), LocalTime.of(13, 0), "Bar", "Kasse");

    @Test
    void serieOhneAusnahmeLiefertDieSerienwerte() {
        assertThat(VorkommenZusammenbau.zusammenbauen(SERIE, null)).isEqualTo(SERIE);
        assertThat(VorkommenZusammenbau.zusammenbauen(SERIE, new Abweichung(null, null, null, null, null)))
                .isEqualTo(SERIE);
    }

    @Test
    void ausnahmeUeberschreibtNurGesetzteFelder() {
        Werte tag = VorkommenZusammenbau.zusammenbauen(SERIE,
                new Abweichung(null, LocalTime.of(10, 0), LocalTime.of(14, 0), null, null));

        assertThat(tag.beginn()).isEqualTo(LocalTime.of(10, 0));
        assertThat(tag.ende()).isEqualTo(LocalTime.of(14, 0));
        // alles andere kommt aus der Serie
        assertThat(tag.titel()).isEqualTo("Schicht");
        assertThat(tag.ort()).isEqualTo("Bar");
        assertThat(tag.kommentar()).isEqualTo("Kasse");
    }

    @Test
    void leererTextInDerAusnahmeBedeutetAusdruecklichLeer() {
        Werte tag = VorkommenZusammenbau.zusammenbauen(SERIE, new Abweichung(null, null, null, "", null));

        assertThat(tag.ort()).isEmpty();
        assertThat(tag.titel()).isEqualTo("Schicht");
    }

    @Test
    void aendertSichDieSerieBleibtDieAusnahmeBestehen() {
        Abweichung ausnahme = new Abweichung(null, LocalTime.of(10, 0), null, null, null);
        Werte neueSerie = new Werte("Spätschicht", LocalTime.of(17, 0), LocalTime.of(22, 0), "Bar", null);

        Werte tag = VorkommenZusammenbau.zusammenbauen(neueSerie, ausnahme);

        // Der Beginn bleibt die Ausnahme, alles andere folgt der neuen Serie.
        assertThat(tag.beginn()).isEqualTo(LocalTime.of(10, 0));
        assertThat(tag.ende()).isEqualTo(LocalTime.of(22, 0));
        assertThat(tag.titel()).isEqualTo("Spätschicht");
    }

    @Test
    void abweichungVonSetztNurUnterschiedlicheFelder() {
        Werte gewuenscht = new Werte("Schicht", LocalTime.of(10, 0), LocalTime.of(13, 0), "", "Kasse");

        Abweichung a = VorkommenZusammenbau.abweichungVon(SERIE, gewuenscht);

        assertThat(a.titel()).isNull();
        assertThat(a.beginn()).isEqualTo(LocalTime.of(10, 0));
        assertThat(a.ende()).isNull();
        assertThat(a.ort()).isEmpty(); // Ort fällt an diesem Tag weg
        assertThat(a.kommentar()).isNull();
        assertThat(a.leer()).isFalse();
    }

    @Test
    void gleicheWerteErgebenEineLeereAusnahme() {
        // null und leer sowie Leerzeichen am Rand zählen als gleich
        Werte serie = new Werte("Schicht", LocalTime.of(9, 0), LocalTime.of(13, 0), null, null);
        Werte gewuenscht = new Werte(" Schicht ", LocalTime.of(9, 0), LocalTime.of(13, 0), "", "  ");

        assertThat(VorkommenZusammenbau.abweichungVon(serie, gewuenscht).leer()).isTrue();
    }
}
