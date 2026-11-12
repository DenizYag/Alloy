package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Das berechnete Modul-Kürzel: Einwort, Mehrwort, Füllwörter, Zahl (arabisch, römisch), gleiche Kürzel, eigenes Kürzel, Umlaute. Nur erfundene Namen. */
class ModulKuerzelTest {

    private static ModulKuerzel.Modul modul(long id, String name, String eigenes) {
        return new ModulKuerzel.Modul(id, name, eigenes);
    }

    @Test
    void einHauptwortGibtDieErstenDreiBuchstabenMitGrossemAnfang() {
        assertThat(ModulKuerzel.vorschlag("Physik")).isEqualTo("Phy-1");
        assertThat(ModulKuerzel.vorschlag("PHYSIK")).as("der Rest klein").isEqualTo("Phy-1");
        assertThat(ModulKuerzel.vorschlag("Ki")).as("Nachbesserung 4: ein kurzer Name (höchstens 5 Zeichen) ist selbst das Kürzel").isEqualTo("Ki");
    }

    @Test
    void mehrereHauptwoerterGebenIhreAnfangsbuchstabenHoechstensVier() {
        assertThat(ModulKuerzel.vorschlag("Einführung in die Beispieltheorie Informatik")).isEqualTo("EBI-1");
        assertThat(ModulKuerzel.vorschlag("Alpha Beta Gamma Delta Epsilon")).as("höchstens vier").isEqualTo("ABGD-1");
        assertThat(ModulKuerzel.vorschlag("Alpha Beta")).isEqualTo("AB-1");
    }

    @Test
    void fuellwoerterZaehlenNichtAuchNichtGrossgeschrieben() {
        for (String fuell : ModulKuerzel.FUELLWOERTER) {
            assertThat(ModulKuerzel.vorschlag("Alpha " + fuell + " Beta")).as(fuell).isEqualTo("AB-1");
            assertThat(ModulKuerzel.vorschlag("Alpha " + fuell.toUpperCase(java.util.Locale.GERMAN) + " Beta")).as(fuell + " groß").isEqualTo("AB-1");
        }
        assertThat(ModulKuerzel.vorschlag("Die Beispielkunde")).as("ein Hauptwort bleibt: erste drei Buchstaben").isEqualTo("Bei-1");
        assertThat(ModulKuerzel.vorschlag("In der Mit")).as("nur Füllwörter: kein Kürzel").isNull();
    }

    @Test
    void dieZahlKommtAusDerArabischenZiffernSonstAusDerRoemischenAmEndeSonstEins() {
        assertThat(ModulKuerzel.vorschlag("Stochastik 1 für Beispiele")).as("die Zahl ist kein Hauptwort").isEqualTo("SB-1");
        assertThat(ModulKuerzel.vorschlag("Beispielkunde II")).isEqualTo("Bei-2");
        assertThat(ModulKuerzel.vorschlag("Beispielkunde III")).isEqualTo("Bei-3");
        assertThat(ModulKuerzel.vorschlag("Beispielkunde IV")).isEqualTo("Bei-4");
        assertThat(ModulKuerzel.vorschlag("Beispielkunde V")).isEqualTo("Bei-5");
        assertThat(ModulKuerzel.vorschlag("Beispielkunde I")).isEqualTo("Bei-1");
        assertThat(ModulKuerzel.vorschlag("Beispielkunde 3")).isEqualTo("Bei-3");
        assertThat(ModulKuerzel.vorschlag("Beispielkunde 12")).as("die ganze Zahl").isEqualTo("Bei-12");
        assertThat(ModulKuerzel.vorschlag("Beispielkunde 2 II")).as("arabisch vor römisch").isEqualTo("Bei-2");
        assertThat(ModulKuerzel.vorschlag("Beispielkunde 1 und 2")).as("die erste Zahl").isEqualTo("Bei-1");
        assertThat(ModulKuerzel.vorschlag("Beispiel2")).as("Ziffer direkt am Wort").isEqualTo("Bei-2");
        assertThat(ModulKuerzel.vorschlag("Teil II Beispielkunde")).as("römisch nur am Ende, sonst ein Wort").isEqualTo("TIB-1");
        assertThat(ModulKuerzel.vorschlag("Beispielkunde VI")).as("VI kennt die Regel nicht: ein Wort").isEqualTo("BV-1");
    }

    @Test
    void sonderzeichenUndZeichenOhneBuchstabenWerdenIgnoriert() {
        assertThat(ModulKuerzel.vorschlag("Mathematik (Grundlagen)")).isEqualTo("MG-1");
        assertThat(ModulKuerzel.vorschlag("  Physik!?  ")).isEqualTo("Phy-1");
        assertThat(ModulKuerzel.vorschlag("Beispiel-Theorie")).as("der Bindestrich trennt").isEqualTo("BT-1");
        assertThat(ModulKuerzel.vorschlag("(--)")).as("keine Buchstaben").isNull();
        assertThat(ModulKuerzel.vorschlag("")).as("leer").isNull();
        assertThat(ModulKuerzel.vorschlag("  ")).isNull();
        assertThat(ModulKuerzel.vorschlag("2026")).as("nur eine Zahl").isNull();
        assertThat(ModulKuerzel.vorschlag(null)).isNull();
    }

    @Test
    void umlauteSindBuchstaben() {
        assertThat(ModulKuerzel.vorschlag("Ökologie")).isEqualTo("Öko-1");
        assertThat(ModulKuerzel.vorschlag("Übungen")).as("über ist ein Füllwort, Übungen nicht").isEqualTo("Übu-1");
        assertThat(ModulKuerzel.vorschlag("Äußere Ökonomie")).isEqualTo("ÄÖ-1");
        assertThat(ModulKuerzel.vorschlag("Straße")).isEqualTo("Str-1");
    }

    @Test
    void leereNamenBekommenKeinKuerzelSondernBleibenDerName() {
        Map<Long, String> namen = ModulKuerzel.anzeigeNamen(List.of(modul(1, "", null), modul(2, "(--)", null), modul(3, "Physik", null)));
        assertThat(namen).containsEntry(1L, "").containsEntry(2L, "(--)").containsEntry(3L, "Phy-1");
        assertThat(namen.values()).doesNotContain("?-1");
    }

    @Test
    void gleicheKuerzelBekommenBCDDasErsteNachNameBleibt() {
        // Alle vier ergeben "Rin-1"; es zählt der Name, nicht die Reihenfolge der Eingabe
        List<KuerzelFall> faelle = List.of(new KuerzelFall(1, "Rindenlehre"), new KuerzelFall(2, "Ringkunde"), new KuerzelFall(3, "Rindfleisch"),
                new KuerzelFall(4, "Ringelnatter")); // (ein Name mit höchstens 5 Zeichen wäre selbst das Kürzel)
        Map<Long, String> namen = ModulKuerzel.anzeigeNamen(faelle.stream().map(f -> modul(f.id(), f.name(), null)).toList());
        // alphabetisch: Rindenlehre, Rindfleisch, Ringelnatter, Ringkunde
        assertThat(namen).containsEntry(1L, "Rin-1").containsEntry(3L, "Rin-1b").containsEntry(4L, "Rin-1c").containsEntry(2L, "Rin-1d");
        assertThat(namen.values()).doesNotHaveDuplicates();
    }

    private record KuerzelFall(long id, String name) {
    }

    @Test
    void dasErgebnisIstStabilUndUnabhaengigVonDerReihenfolge() {
        List<KuerzelFall> faelle = List.of(new KuerzelFall(1, "Rindenlehre"), new KuerzelFall(2, "Ringkunde"), new KuerzelFall(3, "Rindfleisch"),
                new KuerzelFall(4, "Ringe"), new KuerzelFall(5, "Physik"), new KuerzelFall(6, "Physik II"));
        Map<Long, String> vorwaerts = ModulKuerzel.anzeigeNamen(faelle.stream().map(f -> modul(f.id(), f.name(), null)).toList());
        Map<Long, String> rueckwaerts = ModulKuerzel.anzeigeNamen(faelle.reversed().stream().map(f -> modul(f.id(), f.name(), null)).toList());
        assertThat(rueckwaerts).as("gleiche Kürzel, egal in welcher Reihenfolge die Module kommen").isEqualTo(vorwaerts);
        assertThat(ModulKuerzel.anzeigeNamen(faelle.stream().map(f -> modul(f.id(), f.name(), null)).toList())).isEqualTo(vorwaerts);
        assertThat(vorwaerts.get(5L)).isEqualTo("Phy-1");
        assertThat(vorwaerts.get(6L)).isEqualTo("Phy-2");
        assertThat(vorwaerts.values()).doesNotHaveDuplicates();
    }

    @Test
    void gleicheNamenWerdenAuchUnterschieden() {
        Map<Long, String> namen = ModulKuerzel.anzeigeNamen(List.of(modul(7, "Physik", null), modul(3, "Physik", null)));
        assertThat(namen).as("bei gleichem Namen entscheidet die Id").containsEntry(3L, "Phy-1").containsEntry(7L, "Phy-1b");
    }

    @Test
    void einEigenesKuerzelHatImmerVorrangUndZaehltBeiDerEindeutigkeitMit() {
        Map<Long, String> namen = ModulKuerzel.anzeigeNamen(List.of(modul(1, "Physik", "PH1"), modul(2, "Physikalische Chemie", "  PC  "),
                modul(3, "Rindenlehre", "Rin-1"), modul(4, "Ringkunde", null), modul(5, "Rindfleisch", "")));
        assertThat(namen).containsEntry(1L, "PH1").containsEntry(2L, "PC").containsEntry(3L, "Rin-1");
        // das eigene Rin-1 ist belegt; von den berechneten (nach Name sortiert) bekommt Rindfleisch b, Ringkunde c
        assertThat(namen.get(5L)).as("ein leeres eigenes Kürzel gilt nicht: berechnet, das erste nach Name bekommt b").isEqualTo("Rin-1b");
        assertThat(namen.get(4L)).isEqualTo("Rin-1c");
        // ein eigenes Kürzel mit anderer Schreibweise belegt es ebenfalls
        Map<Long, String> klein = ModulKuerzel.anzeigeNamen(List.of(modul(1, "Physik", "phy-1"), modul(2, "Physikum", null)));
        assertThat(klein).containsEntry(1L, "phy-1").containsEntry(2L, "Phy-1b");
    }

    @Test
    void nachDemZ_gehtEsMitZ2WeiterUndBleibtEindeutig() {
        List<ModulKuerzel.Modul> viele = new java.util.ArrayList<>();
        for (int i = 0; i < 30; i++) {
            viele.add(modul(i, "Physik" + "x".repeat(i), null)); // alle: Phy-1
        }
        Map<Long, String> namen = ModulKuerzel.anzeigeNamen(viele);
        assertThat(namen.values()).hasSize(30).doesNotHaveDuplicates();
        assertThat(namen.get(0L)).isEqualTo("Phy-1");
        assertThat(namen.get(1L)).isEqualTo("Phy-1b");
        assertThat(namen.get(25L)).isEqualTo("Phy-1z");
        assertThat(namen.get(26L)).isEqualTo("Phy-1z2");
    }

    @Test
    void dieReihenfolgeDerEingabeBleibtImErgebnis() {
        Map<Long, String> namen = ModulKuerzel.anzeigeNamen(List.of(modul(9, "Zebrakunde", null), modul(2, "Alpha", null), modul(5, "Mitte", "MM")));
        assertThat(namen.keySet()).containsExactly(9L, 2L, 5L);
    }
}
