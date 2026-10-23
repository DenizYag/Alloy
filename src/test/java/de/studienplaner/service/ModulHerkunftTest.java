package de.studienplaner.service;

import de.studienplaner.model.Herkunft;
import de.studienplaner.model.ModulFeld;
import de.studienplaner.model.Semesterlage;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ModulHerkunftTest {

    private static ModulInfo mitKuerzelUndBenotung(String kuerzel, String benotung) {
        return new ModulInfo(kuerzel, null, null, null, null, null, null, benotung, null, null, null, null);
    }

    @Test
    void beimAnlegenSindAlleGesetztenFelderManuell() {
        Map<ModulFeld, Herkunft> h = ModulHerkunft.aktualisieren(ModulInfo.LEER.werte(Semesterlage.UNBEKANNT),
                mitKuerzelUndBenotung("SE1", "Note").werte(Semesterlage.WINTER), Map.of(), null);

        assertThat(h).containsOnlyKeys(ModulFeld.KUERZEL, ModulFeld.BENOTUNG, ModulFeld.SEMESTERLAGE)
                .containsValue(Herkunft.MANUELL).doesNotContainValue(Herkunft.PDF);
    }

    @Test
    void nurGeaenderteFelderWerdenManuellUnveraenderteBehaltenIhreHerkunft() {
        ModulInfo alt = mitKuerzelUndBenotung("SE1", "Note");
        Map<ModulFeld, Herkunft> vorher = Map.of(ModulFeld.KUERZEL, Herkunft.PDF, ModulFeld.BENOTUNG, Herkunft.VORSCHLAG);

        Map<ModulFeld, Herkunft> h = ModulHerkunft.aktualisieren(alt.werte(Semesterlage.UNBEKANNT),
                mitKuerzelUndBenotung("SE1", "Andere Note").werte(Semesterlage.UNBEKANNT), vorher, null);

        assertThat(h.get(ModulFeld.KUERZEL)).isEqualTo(Herkunft.PDF);
        assertThat(h.get(ModulFeld.BENOTUNG)).isEqualTo(Herkunft.MANUELL);
    }

    @Test
    void geleertesFeldHatKeineHerkunftMehr() {
        Map<ModulFeld, Herkunft> h = ModulHerkunft.aktualisieren(
                mitKuerzelUndBenotung("SE1", "Note").werte(Semesterlage.UNBEKANNT),
                mitKuerzelUndBenotung(null, "Note").werte(Semesterlage.UNBEKANNT),
                Map.of(ModulFeld.KUERZEL, Herkunft.PDF, ModulFeld.BENOTUNG, Herkunft.PDF), null);

        assertThat(h).containsOnlyKeys(ModulFeld.BENOTUNG);
    }

    @Test
    void vorgeschlageneHerkunftGiltNurFuerGeaenderteFelder() {
        Map<ModulFeld, Herkunft> h = ModulHerkunft.aktualisieren(ModulInfo.LEER.werte(Semesterlage.UNBEKANNT),
                mitKuerzelUndBenotung("SE1", "Note").werte(Semesterlage.SOMMER), Map.of(),
                Map.of(ModulFeld.SEMESTERLAGE, Herkunft.VORSCHLAG));

        assertThat(h.get(ModulFeld.SEMESTERLAGE)).isEqualTo(Herkunft.VORSCHLAG);
        assertThat(h.get(ModulFeld.KUERZEL)).isEqualTo(Herkunft.MANUELL);
    }

    @Test
    void unbekannteSemesterlageIstKeinGesetztesFeld() {
        assertThat(ModulInfo.LEER.werte(Semesterlage.UNBEKANNT)).isEmpty();
        assertThat(ModulInfo.LEER.werte(Semesterlage.BEIDE)).containsKey(ModulFeld.SEMESTERLAGE);
    }

    @Test
    void dezimalwerteMitGleichemWertAberAndererSchreibweiseSindUnveraendert() {
        ModulInfo a = new ModulInfo(null, null, null, null, null, null, null, null, new BigDecimal("1.5"), null, null, null);
        ModulInfo b = new ModulInfo(null, null, null, null, null, null, null, null, new BigDecimal("1.50"), null, null, null);

        Map<ModulFeld, Herkunft> h = ModulHerkunft.aktualisieren(a.werte(Semesterlage.UNBEKANNT),
                b.werte(Semesterlage.UNBEKANNT), Map.of(ModulFeld.UEBUNGS_CP, Herkunft.PDF), null);

        assertThat(h.get(ModulFeld.UEBUNGS_CP)).isEqualTo(Herkunft.PDF);
    }
}
