package de.studienplaner.ui;

import de.studienplaner.service.ArbeitRechnung;
import javafx.event.ActionEvent;
import javafx.event.Event;
import javafx.scene.control.TextField;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalTime;

import static de.studienplaner.ui.ImportAnsichtTest.imFxThread;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Runde 13b (Handprüfung): Eine Nachtschicht im Einsatzformular. Beginn „22:00“ tippen, dann Ende „6:00“ oder „06:00“: Es muss
 * 22:00–06:00 (+1) entstehen, nie 05:00–06:00. Die Felder sind wie im {@link EinsatzFormular} eingerichtet (Uhrzeitfeld, dann
 * {@link VonBisFelder#zeitPaar} mit Nachtschicht); der Fokus wird wie beim Tabben gesetzt und genommen.
 */
@Tag("ui")
class NachtschichtEingabeTest {

    /** Ein Uhrzeitfeld, dem der Test den Fokus geben und nehmen kann (ohne sichtbares Fenster). */
    static final class Feld extends TextField {
        void fokus(boolean an) {
            setFocused(an);
        }
    }

    private static Feld[] formular(String beginn, String ende) {
        Feld b = new Feld();
        Feld e = new Feld();
        Formularbausteine.uhrzeitFeldEinrichten(b, true);
        Formularbausteine.uhrzeitFeldEinrichten(e, true);
        VonBisFelder.zeitPaar(b, e, "Beginn", "Ende", () -> true, true);
        b.setText(beginn);
        e.setText(ende);
        return new Feld[] {b, e};
    }

    /** Fokus hinein, alles markieren, Zeichen für Zeichen tippen, dann mit Enter oder Tab abschließen. */
    private static void tippen(Feld feld, String text, boolean enter) {
        feld.fokus(true);
        feld.selectAll();
        for (char c : text.toCharArray()) {
            feld.replaceSelection(String.valueOf(c));
        }
        if (enter) {
            Event.fireEvent(feld, new ActionEvent());
        }
        feld.fokus(false);
    }

    private static void pruefe(Feld[] f) {
        LocalTime von = Datumsformat.uhrzeitOptional(f[0].getText());
        LocalTime bis = Datumsformat.uhrzeitOptional(f[1].getText());
        assertThat(ArbeitRechnung.zeitText(von, bis)).isEqualTo("22:00–06:00 (+1)");
    }

    @Test
    void leeresFormularBeginnDannEndeErgibtDieNachtschicht() throws Exception {
        imFxThread(() -> {
            for (String endeText : new String[] {"6:00", "06:00", "6", "600"}) {
                for (boolean enter : new boolean[] {false, true}) {
                    Feld[] f = formular("", "");
                    tippen(f[0], "22:00", enter);
                    tippen(f[1], endeText, enter);
                    pruefe(f);
                }
            }
        });
    }

    @Test
    void vorbelegteZeitenDesJobProfilsBeginnDannEndeErgibtDieNachtschicht() throws Exception {
        imFxThread(() -> {
            for (String endeText : new String[] {"6:00", "06:00"}) {
                Feld[] f = formular("09:00", "17:00");
                tippen(f[0], "22:00", false);
                // die Dauer bleibt: das Ende ist schon 06:00 (Folgetag)
                assertThat(f[1].getText()).isEqualTo("06:00");
                tippen(f[1], endeText, false);
                pruefe(f);
            }
        });
    }

    @Test
    void zellbearbeitungLiestDieNachtschicht() {
        for (String eingabe : new String[] {"22:00–06:00", "22:00-6:00", "22-6", "2200-0600", "22:00–06:00 (+1)"}) {
            assertThat(ArbeitRechnung.zeitBereichLesen(eingabe)).as(eingabe).containsExactly(LocalTime.of(22, 0), LocalTime.of(6, 0));
        }
    }
}
