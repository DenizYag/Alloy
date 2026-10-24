package de.studienplaner.service;

import de.studienplaner.service.ModulPlausibilitaet.Befund;
import de.studienplaner.service.ModulPlausibilitaet.Feld;
import de.studienplaner.service.ModulPlausibilitaet.Schwere;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ModulPlausibilitaetTest {

    private static ModulInfo info(String uebungsCp, Integer dauer, Integer praesenz, Integer selbst, Integer lern) {
        return new ModulInfo(null, null, null, null, dauer, null, null, uebungsCp == null ? null : new BigDecimal(uebungsCp),
                praesenz, selbst, lern);
    }

    private static List<Befund> unmoegliche(ModulInfo e, int cp) {
        return ModulPlausibilitaet.pruefe(e, cp).stream().filter(b -> b.schwere() == Schwere.UNMOEGLICH).toList();
    }

    @Test
    void uebungsCpGroesserAlsCpIstUnmoeglichGleichUndNullSindErlaubt() {
        assertThat(unmoegliche(info("7", null, null, null, null), 6)).singleElement()
                .satisfies(b -> {
                    assertThat(b.feld()).isEqualTo(Feld.UEBUNGS_CP);
                    assertThat(b.text()).isEqualTo("Die Übungen können nicht mehr LP haben als das ganze Modul (6 LP).");
                });
        assertThat(unmoegliche(info("6", null, null, null, null), 6)).isEmpty();
        assertThat(unmoegliche(info("0", null, null, null, null), 6)).isEmpty();
        assertThat(unmoegliche(info("1.5", null, null, null, null), 6)).isEmpty();
        assertThat(unmoegliche(info("6.01", null, null, null, null), 6)).hasSize(1);
    }

    @Test
    void negativeZahlenSindUnmoeglich() {
        assertThat(unmoegliche(info("-1", null, null, null, null), 6)).extracting(Befund::text)
                .containsExactly("Die Übungs-LP dürfen nicht negativ sein.");
        assertThat(unmoegliche(info(null, -5, null, null, null), 6)).extracting(Befund::feld).containsExactly(Feld.PRUEFUNGSDAUER);
        assertThat(unmoegliche(info(null, null, -1, null, null), 6)).extracting(Befund::feld).containsExactly(Feld.PRAESENZ);
        assertThat(unmoegliche(info(null, null, null, -1, null), 6)).extracting(Befund::feld).containsExactly(Feld.SELBSTSTUDIUM);
        assertThat(unmoegliche(info(null, null, null, null, -1), 6)).extracting(Befund::feld)
                .containsExactly(Feld.EIGENER_LERNAUFWAND);
    }

    @Test
    void pruefungsdauerNullOderKleinerIstUnmoeglichBisSechshundertErlaubt() {
        assertThat(unmoegliche(info(null, 0, null, null, null), 6)).hasSize(1);
        assertThat(unmoegliche(info(null, 1, null, null, null), 6)).isEmpty();
        assertThat(unmoegliche(info(null, 600, null, null, null), 6)).isEmpty();
        assertThat(unmoegliche(info(null, 601, null, null, null), 6)).hasSize(1);
        assertThat(unmoegliche(ModulInfo.LEER, 6)).isEmpty();
    }

    @Test
    void ungewoehnlicheWerteSindNurEinHinweisUndKeineSperre() {
        // 6 CP: Eigener Lernaufwand ab 241 h ungewöhnlich, Prüfung über 240 min, Präsenz über 180 h
        ModulInfo hoch = info(null, 300, 200, null, 500);
        List<Befund> befunde = ModulPlausibilitaet.pruefe(hoch, 6);
        assertThat(befunde).extracting(Befund::schwere).containsOnly(Schwere.UNGEWOEHNLICH);
        assertThat(befunde).extracting(Befund::feld).containsExactlyInAnyOrder(Feld.PRUEFUNGSDAUER, Feld.PRAESENZ,
                Feld.EIGENER_LERNAUFWAND);
        assertThat(ModulPlausibilitaet.ersterFehler(hoch, 6)).isNull();
        ModulPlausibilitaet.pruefeOderWirf(hoch, 6); // wirft nicht
        assertThat(ModulPlausibilitaet.pruefe(info(null, 240, 180, null, 240), 6)).isEmpty(); // genau an der Grenze: normal
    }

    @Test
    void derServiceMeldetDenGrundDesErstenUnmoeglichenWerts() {
        assertThatThrownBy(() -> ModulPlausibilitaet.pruefeOderWirf(info("9", 0, null, null, null), 6))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("nicht mehr LP haben als das ganze Modul");
        assertThat(ModulPlausibilitaet.ersterFehler(info("9", null, null, null, null), 6)).contains("(6 LP)");
    }

    @Test
    void festeTexteHabenKeineAuslassungspunkte() {
        for (String text : List.of(ModulPlausibilitaet.uebungenNegativ(), ModulPlausibilitaet.uebungenNachkomma(),
                ModulPlausibilitaet.DAUER_BEREICH, ModulPlausibilitaet.DAUER_LANG, ModulPlausibilitaet.PRAESENZ_HOCH,
                ModulPlausibilitaet.uebungenZuGross(6), ModulPlausibilitaet.lernaufwandHoch(6),
                ModulPlausibilitaet.stundenBereich("Die Präsenz"))) {
            assertThat(text).doesNotContain("…").doesNotContain("...");
        }
        assertThat(ModulPlausibilitaet.lernaufwandHoch(6)).isEqualTo("Das sind mehr als 40 Stunden pro LP (240 h bei 6 LP). Prüfe den Wert.");
    }
}
