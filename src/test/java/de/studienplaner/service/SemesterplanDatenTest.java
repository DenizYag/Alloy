package de.studienplaner.service;

import de.studienplaner.service.SemesterplanDaten.GruppeDaten;
import de.studienplaner.service.SemesterplanDaten.ModulPlan;
import de.studienplaner.service.SemesterplanDaten.ZeitDaten;
import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Mehrmals einfügen im Gruppen-Fenster ergänzt statt zu ersetzen. */
class SemesterplanDatenTest {

    private static GruppeDaten gruppe(String name, int nummer, int stunde) {
        GruppeDaten g = new GruppeDaten();
        g.name = name;
        g.nummer = nummer;
        g.zeiten.add(ZeitDaten.aus(Lehrzeit.woechentlich(DayOfWeek.TUESDAY, LocalTime.of(stunde, 0), LocalTime.of(stunde + 2, 0))));
        return g;
    }

    @Test
    void gleicherNameErsetztNeueKommenDazuNummernBleibenEindeutig() {
        ModulPlan m = new ModulPlan();
        m.gruppenErgaenzen(List.of(gruppe("Übung Z1 - 1", 1, 8), gruppe("Übung Z1 - 2", 2, 10)));
        m.gruppen.get(0).moeglich = false;
        m.gruppenErgaenzen(List.of(gruppe("Übung Z1 - 1", 1, 14), gruppe("Übung Z2 - 1", 1, 16)));
        assertThat(m.gruppen).extracting(g -> g.name).containsExactly("Übung Z1 - 1", "Übung Z1 - 2", "Übung Z2 - 1");
        assertThat(m.gruppen.get(0).zeiten.get(0).von).isEqualTo("14:00");
        assertThat(m.gruppen.get(0).moeglich).as("Haken bleibt").isFalse();
        assertThat(m.gruppen).extracting(g -> g.nummer).containsExactly(1, 2, 3);
    }

    @Test
    void vorlesungGleicheZeitWirdErsetztAndereErgaenzt() {
        ModulPlan m = new ModulPlan();
        m.vorlesungErgaenzen(List.of(ZeitDaten.aus(Lehrzeit.woechentlich(DayOfWeek.MONDAY, LocalTime.of(8, 15), LocalTime.of(9, 45)))));
        m.vorlesungErgaenzen(List.of(ZeitDaten.aus(Lehrzeit.woechentlich(DayOfWeek.MONDAY, LocalTime.of(8, 15), LocalTime.of(9, 45))),
                ZeitDaten.aus(Lehrzeit.woechentlich(DayOfWeek.THURSDAY, LocalTime.of(14, 0), LocalTime.of(16, 0)))));
        assertThat(m.vorlesung).extracting(z -> z.tag).containsExactly("MONDAY", "THURSDAY");
    }
}
