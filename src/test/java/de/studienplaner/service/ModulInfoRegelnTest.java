package de.studienplaner.service;

import de.studienplaner.model.Pruefungsform;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ModulInfoRegelnTest {

    private static ModulInfo dauer(Integer minuten) {
        return new ModulInfo(null, null, null, null, minuten, null, null, null, null, null, null);
    }

    private static ModulInfo uebung(String cp) {
        return new ModulInfo(null, null, null, null, null, null, null, new BigDecimal(cp), null, null, null);
    }

    private static ModulInfo stunden(Integer praesenz, Integer selbst, Integer lern) {
        return new ModulInfo(null, null, null, null, null, null, null, null, praesenz, selbst, lern);
    }

    @Test
    void pruefungsdauerIstEinPositiverWertHoechstensSechshundert() {
        ModulInfoRegeln.pruefen(dauer(null)); // keine Angabe
        ModulInfoRegeln.pruefen(dauer(90));
        ModulInfoRegeln.pruefen(dauer(1));
        ModulInfoRegeln.pruefen(dauer(600));
        assertThatThrownBy(() -> ModulInfoRegeln.pruefen(dauer(0)))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("zwischen 1 und 600 Minuten");
        assertThatThrownBy(() -> ModulInfoRegeln.pruefen(dauer(-30))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ModulInfoRegeln.pruefen(dauer(601))).isInstanceOf(IllegalArgumentException.class);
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
    void uebungsCpGroesserAlsCpWirdAbgelehnt() {
        ModulInfo zuViel = uebung("7");
        ModulInfoRegeln.pruefen(zuViel); // ohne die CP des Moduls lässt sich das nicht beurteilen
        assertThatThrownBy(() -> ModulInfoRegeln.pruefen(zuViel, 6)).isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Die Übungen können nicht mehr LP haben als das ganze Modul (6 LP).");
        ModulInfoRegeln.pruefen(uebung("6"), 6); // gleich viele CP ist erlaubt
        ModulInfoRegeln.pruefen(uebung("0"), 6);
        ModulInfoRegeln.pruefen(ModulInfo.LEER, 6);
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
        assertThatThrownBy(() -> ModulInfoRegeln.pruefen(new ModulInfo(null, lang, null, null, null, null, null,
                null, null, null, null))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ModulInfoRegeln.pruefen(new ModulInfo("K".repeat(31), null, null, null, null, null,
                null, null, null, null, null))).hasMessageContaining("30 Zeichen");
        ModulInfoRegeln.pruefen(new ModulInfo("K".repeat(30), "x".repeat(500), null, null, null, null, "y".repeat(300),
                null, null, null, null));
    }

    @Test
    void bereinigenLeertTexteUndDenFreitextAusserBeiSonstige() {
        ModulInfo roh = new ModulInfo("  ZME ", "  ", Pruefungsform.KLAUSUR, "Portfolio", null, null, " ", null, 0, null, null);
        ModulInfo sauber = ModulInfoRegeln.bereinigt(roh);

        assertThat(sauber.kuerzel()).isEqualTo("ZME");
        assertThat(sauber.studienleistung()).isNull();
        assertThat(sauber.benotung()).isNull();
        assertThat(sauber.pruefungsformText()).isNull(); // nur bei "Sonstige"
        assertThat(sauber.praesenzStunden()).isZero(); // 0 bleibt ein Wert
        assertThat(ModulInfoRegeln.bereinigt(new ModulInfo(null, null, Pruefungsform.SONSTIGE, " Portfolio ", null,
                null, null, null, null, null, null)).pruefungsformText()).isEqualTo("Portfolio");
    }
}
