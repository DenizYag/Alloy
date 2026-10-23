package de.studienplaner.service;

import de.studienplaner.model.Herkunft;
import de.studienplaner.model.ModulFeld;
import de.studienplaner.model.Pruefungsform;
import de.studienplaner.model.Semesterlage;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ModulFeldTextTest {

    private static ModulDetail detail(ModulInfo info, Semesterlage lage, Map<ModulFeld, Herkunft> herkunft) {
        return new ModulDetail(1L, lage, info, herkunft);
    }

    @Test
    void swsUndStundenRechnenMitVierzehn() {
        assertThat(ModulFeldText.swsInStunden(new BigDecimal("4"))).isEqualTo(56);
        assertThat(ModulFeldText.swsInStunden(new BigDecimal("3.5"))).isEqualTo(49);
        assertThat(ModulFeldText.swsInStunden(BigDecimal.ZERO)).isZero();
        assertThat(ModulFeldText.stundenInSws(56)).isEqualTo("4");
        assertThat(ModulFeldText.stundenInSws(49)).isEqualTo("3,5");
        assertThat(ModulFeldText.stundenInSws(0)).isEqualTo("0");
        assertThat(ModulFeldText.praesenzText(56)).isEqualTo("56 h (4 SWS)");
        assertThat(ModulFeldText.praesenzText(49)).isEqualTo("49 h (3,5 SWS)");
    }

    @Test
    void importWertenichtDurchVierzehnTeilbarGehtNichtVerloren() {
        // 45 h ≙ 3,21 SWS; zurück ergibt wieder 45 h.
        String sws = ModulFeldText.stundenInSws(45);
        assertThat(sws).isEqualTo("3,21");
        assertThat(ModulFeldText.swsInStunden(new BigDecimal(sws.replace(',', '.')))).isEqualTo(45);
    }

    @Test
    void zahlenMitKommaOhneUeberfluessigeNullen() {
        assertThat(ModulFeldText.zahl(new BigDecimal("1.50"))).isEqualTo("1,5");
        assertThat(ModulFeldText.zahl(new BigDecimal("3"))).isEqualTo("3");
        assertThat(ModulFeldText.zahl(new BigDecimal("30.0"))).isEqualTo("30");
        assertThat(ModulFeldText.zahl(new BigDecimal("0.25"))).isEqualTo("0,25");
    }

    @Test
    void dauerUndPruefungsformAlsText() {
        assertThat(ModulFeldText.dauerText(90, null)).isEqualTo("90 Minuten");
        assertThat(ModulFeldText.dauerText(90, 90)).isEqualTo("90 Minuten");
        assertThat(ModulFeldText.dauerText(60, 90)).isEqualTo("60 bis 90 Minuten");
        assertThat(ModulFeldText.dauerText(null, null)).isNull();
        assertThat(ModulFeldText.pruefungsformText(Pruefungsform.KLAUSUR, null)).isEqualTo("Klausur");
        assertThat(ModulFeldText.pruefungsformText(Pruefungsform.SONSTIGE, "Portfolio")).isEqualTo("Sonstige: Portfolio");
        assertThat(ModulFeldText.pruefungsformText(null, null)).isNull();
    }

    @Test
    void dieDetailansichtZeigtNurGesetzteFelder() {
        assertThat(ModulFeldText.zeilen(detail(ModulInfo.LEER, Semesterlage.UNBEKANNT, Map.of()))).isEmpty();
        assertThat(ModulFeldText.kuerzelZeile(detail(ModulInfo.LEER, Semesterlage.UNBEKANNT, Map.of()))).isNull();

        ModulInfo info = new ModulInfo("InfB-GDB", null, Pruefungsform.KLAUSUR, null, 90, null, Boolean.FALSE, null,
                new BigDecimal("1.5"), 56, null, 0);
        ModulDetail d = detail(info, Semesterlage.WINTER, Map.of(ModulFeld.SEMESTERLAGE, Herkunft.VORSCHLAG));
        List<ModulFeldText.Zeile> zeilen = ModulFeldText.zeilen(d);

        assertThat(zeilen.stream().map(ModulFeldText.Zeile::name)).containsExactly("Angeboten", "Prüfungsform",
                "Prüfungsdauer", "Mündlich möglich", "Übungs-CP", "Präsenz", "Eigener Lernaufwand");
        assertThat(zeilen.stream().map(ModulFeldText.Zeile::wert)).containsExactly("Wintersemester", "Klausur",
                "90 Minuten", "Nein", "1,5 CP", "56 h (4 SWS)", "0 h");
        assertThat(zeilen.get(0).mitMarke()).isTrue(); // Herkunft Vorschlag
        assertThat(zeilen.stream().skip(1).noneMatch(ModulFeldText.Zeile::mitMarke)).isTrue();
        assertThat(ModulFeldText.kuerzelZeile(d).wert()).isEqualTo("InfB-GDB");
    }

    @Test
    void markeNurBeiVorschlagMitQuelleImTooltip() {
        ModulDetail d = detail(new ModulInfo("A", "Studienleistung", null, null, null, null, null, null, null, null, null, null),
                Semesterlage.UNBEKANNT, Map.of(ModulFeld.KUERZEL, Herkunft.PDF, ModulFeld.STUDIENLEISTUNG, Herkunft.VORSCHLAG));
        assertThat(ModulFeldText.kuerzelZeile(d).mitMarke()).isFalse();
        assertThat(ModulFeldText.zeilen(d).get(0).mitMarke()).isTrue();
        assertThat(ModulFeldText.markeTooltip(Herkunft.PDF)).isEqualTo("Quelle: Modulhandbuch");
        assertThat(ModulFeldText.MARKE_VORSCHLAG).isEqualTo("Vorschlag");
        assertThat(ModulFeldText.MARKE_GESCHAETZT).isEqualTo("geschätzt");
    }

    @Test
    void festeTexteHabenKeineAuslassungspunkte() throws IllegalAccessException {
        for (java.lang.reflect.Field feld : ModulFeldText.class.getFields()) {
            if (feld.getType() == String.class) {
                assertThat((String) feld.get(null)).as(feld.getName()).doesNotContain("…").doesNotContain("...");
            }
        }
    }

    @Test
    void weitereAngabenKlappenAufWennDortEtwasSteht() {
        assertThat(detail(ModulInfo.LEER, Semesterlage.UNBEKANNT, Map.of()).hatWeitereAngaben()).isFalse();
        // Kürzel und Angeboten stehen bei den Hauptfeldern: sie klappen den Bereich nicht auf.
        assertThat(detail(new ModulInfo("A", null, null, null, null, null, null, null, null, null, null, null),
                Semesterlage.WINTER, Map.of()).hatWeitereAngaben()).isFalse();
        assertThat(detail(new ModulInfo(null, null, null, null, null, null, null, null, null, 0, null, null),
                Semesterlage.UNBEKANNT, Map.of()).hatWeitereAngaben()).isTrue();
    }
}
