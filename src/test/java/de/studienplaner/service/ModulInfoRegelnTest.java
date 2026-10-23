package de.studienplaner.service;

import de.studienplaner.model.Pruefungsform;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ModulInfoRegelnTest {

    private static ModulInfo dauer(Integer von, Integer bis) {
        return new ModulInfo(null, null, null, null, von, bis, null, null, null, null, null, null);
    }

    private static ModulInfo uebung(String cp) {
        return new ModulInfo(null, null, null, null, null, null, null, null, new BigDecimal(cp), null, null, null);
    }

    private static ModulInfo stunden(Integer praesenz, Integer selbst, Integer lern) {
        return new ModulInfo(null, null, null, null, null, null, null, null, null, praesenz, selbst, lern);
    }

    @Test
    void pruefungsdauerVonHoechstensBisBeidePositiv() {
        ModulInfoRegeln.pruefen(dauer(90, null)); // genau diese Dauer
        ModulInfoRegeln.pruefen(dauer(60, 90));
        ModulInfoRegeln.pruefen(dauer(90, 90));
        ModulInfoRegeln.pruefen(dauer(1, 600));
        assertThatThrownBy(() -> ModulInfoRegeln.pruefen(dauer(90, 60)))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("nicht größer sein als 'bis'")
                .hasMessageContaining("lass 'bis' leer");
        assertThatThrownBy(() -> ModulInfoRegeln.pruefen(dauer(0, 60))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ModulInfoRegeln.pruefen(dauer(60, 601))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ModulInfoRegeln.pruefen(dauer(null, 60)))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("bei 'von'");
    }

    @Test
    void uebungsCpNichtNegativHoechstensZweiNachkommastellen() {
        ModulInfoRegeln.pruefen(uebung("0"));
        ModulInfoRegeln.pruefen(uebung("1.5"));
        ModulInfoRegeln.pruefen(uebung("2.25"));
        assertThatThrownBy(() -> ModulInfoRegeln.pruefen(uebung("-0.5"))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ModulInfoRegeln.pruefen(uebung("1.255"))).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void uebungsCpGroesserAlsCpIstNurEineWarnung() {
        ModulInfo zuViel = uebung("7");
        ModulInfoRegeln.pruefen(zuViel); // kein Fehler, nie eine Sperre
        assertThat(ModulInfoRegeln.warnungen(zuViel, 6)).hasSize(1);
        assertThat(ModulInfoRegeln.warnungen(zuViel, 6).get(0)).contains("größer als die CP").doesNotContain("…");
        assertThat(ModulInfoRegeln.warnungen(uebung("6"), 6)).isEmpty();
        assertThat(ModulInfoRegeln.warnungen(ModulInfo.LEER, 6)).isEmpty();
    }

    @Test
    void stundenZwischenNullUndTausend() {
        ModulInfoRegeln.pruefen(stunden(0, 0, 0)); // 0 ist ein echter Wert (Abschlussmodul)
        ModulInfoRegeln.pruefen(stunden(1000, 1000, 1000));
        assertThatThrownBy(() -> ModulInfoRegeln.pruefen(stunden(-1, null, null))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ModulInfoRegeln.pruefen(stunden(null, 1001, null))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ModulInfoRegeln.pruefen(stunden(null, null, 1001))).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void textlaengen() {
        String lang = "x".repeat(501);
        assertThatThrownBy(() -> ModulInfoRegeln.pruefen(new ModulInfo(null, lang, null, null, null, null, null, null,
                null, null, null, null))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ModulInfoRegeln.pruefen(new ModulInfo("K".repeat(31), null, null, null, null, null, null,
                null, null, null, null, null))).hasMessageContaining("30 Zeichen");
        ModulInfoRegeln.pruefen(new ModulInfo("K".repeat(30), "x".repeat(500), null, null, null, null, null, "y".repeat(300),
                null, null, null, null));
    }

    @Test
    void bereinigenLeertTexteUndDenFreitextAusserBeiSonstige() {
        ModulInfo roh = new ModulInfo("  SE1 ", "  ", Pruefungsform.KLAUSUR, "Portfolio", null, null, null, " ", null, 0, null, null);
        ModulInfo sauber = ModulInfoRegeln.bereinigt(roh);

        assertThat(sauber.kuerzel()).isEqualTo("SE1");
        assertThat(sauber.studienleistung()).isNull();
        assertThat(sauber.benotung()).isNull();
        assertThat(sauber.pruefungsformText()).isNull(); // nur bei "Sonstige"
        assertThat(sauber.praesenzStunden()).isZero(); // 0 bleibt ein Wert
        assertThat(ModulInfoRegeln.bereinigt(new ModulInfo(null, null, Pruefungsform.SONSTIGE, " Portfolio ", null, null,
                null, null, null, null, null, null)).pruefungsformText()).isEqualTo("Portfolio");
    }
}
