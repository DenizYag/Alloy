package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Reine Logik zum An- und Abwählen von Modulen: Semesterzeitraum, Anzeige in der Spalte "Modul", Entwurf (ohne Spring und JavaFX). */
class LernplanAuswahlLogikTest {

    private static final LocalDate HEUTE = LocalDate.of(2027, 1, 25); // Semester 1 = WiSe 2026/27

    @Test
    void derSemesterzeitraumGiltVonStartBisEndeUndBeideTageGehoerenDazu() {
        SemesterDatum.Zeitraum winter = SemesterDatum.zeitraum(1, 1, HEUTE);
        SemesterDatum.Zeitraum sommer = SemesterDatum.zeitraum(2, 1, HEUTE);
        assertThat(winter.von()).isEqualTo(LocalDate.of(2026, 10, 1));
        assertThat(winter.bis()).isEqualTo(LocalDate.of(2027, 3, 31));
        assertThat(sommer.von()).isEqualTo(LocalDate.of(2027, 4, 1));
        assertThat(sommer.bis()).isEqualTo(LocalDate.of(2027, 9, 30));
        assertThat(winter.enthaelt(LocalDate.of(2027, 3, 31))).isTrue();
        assertThat(winter.enthaelt(LocalDate.of(2027, 4, 1))).isFalse();
        assertThat(sommer.enthaelt(LocalDate.of(2027, 4, 1))).isTrue();
        assertThat(winter.enthaelt(LocalDate.of(2026, 10, 1))).isTrue();
        assertThat(winter.enthaelt(LocalDate.of(2026, 9, 30))).isFalse();
        // aus dem Sommer aus gesehen: Semester 3 ist das nächste Wintersemester
        assertThat(SemesterDatum.zeitraum(3, 2, LocalDate.of(2027, 5, 1)).von()).isEqualTo(LocalDate.of(2027, 10, 1));
    }

    @Test
    void dieModulZelleZeigtDasKuerzelWennEinesDaIstSonstDenNamenUndDerTooltipNenntImmerDenNamen() {
        ModulAnzeige mit = ModulAnzeige.von("Mathematik für Informatiker", "MFI");
        assertThat(mit.text()).isEqualTo("MFI");
        assertThat(mit.name()).isEqualTo("Mathematik für Informatiker");
        ModulAnzeige ohne = ModulAnzeige.von("Mathematik für Informatiker", "Mathematik für Informatiker");
        assertThat(ohne.text()).isEqualTo("Mathematik für Informatiker");
        assertThat(ModulAnzeige.von("Info", null).text()).isEqualTo("Info");
        assertThat(new ModulAnzeige("  ", "Info").text()).as("leeres Kürzel gilt nicht").isEqualTo("Info");
    }

    private static LernplanEntwurf entwurf() {
        return new LernplanEntwurf(HEUTE, Lernstufe.BOSS, new LernplanSemester.Wahl(1, "WiSe 2026/27"));
    }

    @Test
    void derHakenIstStandardmaessigGesetztUndEineAenderungGiltAlsVeraenderung() {
        LernplanEntwurf e = entwurf();
        LernplanEntwurf ausgang = e.kopie();
        assertThat(e.angehakt(5)).isTrue();
        e.setAngehakt(5, false);
        assertThat(e.angehakt(5)).isFalse();
        assertThat(e.veraendert(ausgang)).as("Haken entfernt").isTrue();
        e.setAngehakt(5, true);
        assertThat(e.veraendert(ausgang)).as("wieder gesetzt: wie am Anfang").isFalse();
    }

    @Test
    void abgewaehlteModuleGehenDurchKopieEntwurfDatenUndAltEntwuerfeLesenAlsAlleAngehakt() {
        LernplanEntwurf e = entwurf();
        e.setAngehakt(7, false);
        e.setAngehakt(3, false);
        assertThat(e.kopie().abgewaehlt()).containsExactlyInAnyOrder(3L, 7L);
        LernplanEntwurf geladen = LernplanEntwurf.aus(e.alsDaten());
        assertThat(geladen.abgewaehlt()).containsExactlyInAnyOrder(3L, 7L);

        // ein Entwurf aus der Zeit vor dem Haken kennt das Feld nicht
        LernplanEntwurf.Daten alt = new LernplanEntwurf.Daten("Plan", 1, "WiSe 2026/27", HEUTE.toString(), "BOSS", java.util.Map.of(),
                List.of(), 0, 0, false, null);
        assertThat(LernplanEntwurf.aus(alt).abgewaehlt()).isEmpty();
        assertThat(LernplanEntwurf.aus(alt).angehakt(7)).isTrue();

        // ein anderes Semester setzt die Wahl zurück
        e.setSemester(new LernplanSemester.Wahl(2, "SoSe 2027"));
        assertThat(e.abgewaehlt()).isEmpty();
        LernplanEntwurf andere = entwurf();
        andere.setAngehakt(1, false);
        e.uebernehmenVon(andere);
        assertThat(e.abgewaehlt()).containsExactly(1L);
    }
}
