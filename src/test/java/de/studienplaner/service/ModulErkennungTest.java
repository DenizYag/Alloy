package de.studienplaner.service;

import de.studienplaner.service.IcsVorschau.Quelle;
import de.studienplaner.service.KlausurTerminImportService.ModulWahl;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * F7 (Block C2): Modul-Zuordnung beim Kalender-Import. Gemessen zuerst über den Rechen-Einstieg der Vorschau (IcsVorschau.bauen): "SE1 Moodle-Aufgabe 4.1
 * closes" bekam kein Modul, wenn das Modul "SE1" heißt (Name = Kürzel, kein eigenes Kürzel) oder das Stine-Kürzel "InfB-SE1" trägt.
 */
class ModulErkennungTest {

    private static IcsVorschau.Zeile einzigeZeile(String titel, String kategorie, List<ModulWahl> module) {
        String text = "BEGIN:VCALENDAR\r\nPRODID:" + IcsBeispiele.MOODLE_PRODID + "\r\nBEGIN:VEVENT\r\nUID:1@x\r\nSUMMARY:" + titel
                + "\r\nDTSTART:20261123T225900Z\r\nDTEND:20261123T225900Z\r\n" + (kategorie == null ? "" : "CATEGORIES:" + kategorie + "\r\n")
                + "END:VEVENT\r\nEND:VCALENDAR\r\n";
        IcsVorschau.Plan p = IcsVorschau.bauen(Quelle.MOODLE, IcsParser.lesen(text, IcsBeispiele.HEUTE), List.of(), module, IcsBeispiele.HEUTE, false);
        assertThat(p.zeilen()).hasSize(1);
        return p.zeilen().get(0);
    }

    @Test
    void se1WirdErkanntWennDasModulSe1HeisstOhneEigenesKuerzel() {
        var z = einzigeZeile("SE1 Moodle-Aufgabe 4.1 closes", null, List.of(new ModulWahl(7L, "SE1", null, null), new ModulWahl(8L, "Mathematik", "MAT", null)));
        assertThat(z.modulId).isEqualTo(7L);
    }

    @Test
    void se1WirdErkanntWennDasModulDasStineKuerzelInfbSe1Traegt() {
        var z = einzigeZeile("SE1 Moodle-Aufgabe 4.1 closes", null,
                List.of(new ModulWahl(7L, "Softwareentwicklung I", "InfB-SE1", null), new ModulWahl(8L, "Mathematik", "MAT", null)));
        assertThat(z.modulId).isEqualTo(7L);
    }

    @Test
    void dieNormalisierungEntferntFuellwoerterZusaetzeSemesterUndNummern() {
        assertThat(ModulErkennung.kern("Vorlesung Beispieltheorie")).isEqualTo("beispieltheorie");
        assertThat(ModulErkennung.kern("Beispieltheorie - Z2")).isEqualTo("beispieltheorie");
        assertThat(ModulErkennung.kern("Datenkunde (Wirtschaftsbeispiel BSc)")).isEqualTo("datenkunde");
        assertThat(ModulErkennung.kern("Vorlesung mit integrierter Übung Musterlehre")).isEqualTo("musterlehre");
        assertThat(ModulErkennung.kern("Rechenkunde I")).isEqualTo("rechenkunde 1");
        assertThat(ModulErkennung.kern("Rechenkunde III")).isEqualTo("rechenkunde 3");
        assertThat(ModulErkennung.kern("SE1 Moodle-Aufgabe 4.1 closes")).isEqualTo("se1 moodle aufgabe");
        assertThat(ModulErkennung.kern("Übungsblatt 3 schließt")).isEqualTo("uebungsblatt 3");
        assertThat(ModulErkennung.kern("SE1 WS 26/27")).isEqualTo("se1");
        assertThat(ModulErkennung.kern("Ökonomie öffnet")).isEqualTo("oekonomie");
        assertThat(ModulErkennung.titelSchluessel("Vorlesung Ü")).as("zu kurz zum Lernen").isNull();
        assertThat(ModulErkennung.kategorieSchluessel("  SE1   WS 26/27 ")).isEqualTo(ModulErkennung.kategorieSchluessel("se1 ws 26/27"))
                .as("nur ein Hash, nie der Text").startsWith("k:").doesNotContain("se1").hasSize(18);
        assertThat(ModulErkennung.kategorieSchluessel("x".repeat(41))).as("über 40 Zeichen nie ein Schlüssel").isNull();
        assertThat(ModulErkennung.kategorieSchluessel("")).isNull();
    }

    /** P2 (g): alle Muster aus den echten Dateien werden zugeordnet (erfundene Namen). */
    @Test
    void alleMusterDerEchtenDateienWerdenZugeordnet() {
        List<ModulWahl> module = List.of(new ModulWahl(1L, "Beispieltheorie", "BT", null), new ModulWahl(2L, "Datenkunde", "InfB-DK", null),
                new ModulWahl(3L, "Musterlehre", null, null), new ModulWahl(4L, "Rechenkunde 1", "RK1", null), new ModulWahl(5L, "SE1", null, null),
                new ModulWahl(6L, "Abrechnungswesen", "ABC", null), new ModulWahl(7L, "Erfundene Systeme", "ES", null));
        record Fall(String titel, String kategorie, long modul) {
        }
        for (Fall f : List.of(new Fall("SE1 Moodle-Aufgabe 4.1 closes", null, 5), new Fall("Vorlesung Beispieltheorie", null, 1),
                new Fall("Beispieltheorie - Z2", null, 1), new Fall("Datenkunde (Wirtschaftsbeispiel BSc)", null, 2),
                new Fall("Vorlesung mit integrierter Übung Musterlehre", null, 3), new Fall("Rechenkunde I", null, 4),
                new Fall("Erfundene Systeme", null, 7), new Fall("Übungsblatt 2 endet", "SE1 WS 26/27", 5), new Fall("Übungsblatt 2 endet", "ABC2627", 6))) {
            var t = ModulErkennung.erkennen("MOODLE", f.titel(), f.kategorie(), module, List.of());
            assertThat(t.modulId()).as(f.titel() + " / " + f.kategorie()).isEqualTo(f.modul());
            assertThat(t.mehrdeutig()).isFalse();
        }
        assertThat(ModulErkennung.erkennen("MOODLE", "Übungsblatt 2 endet", "ABC2627", module, List.of()).herkunft()).isEqualTo(ModulErkennung.Herkunft.KURSCODE);
        assertThat(ModulErkennung.erkennen("MOODLE", "SE1 Moodle-Aufgabe 4.1 closes", null, module, List.of()).herkunft())
                .isEqualTo(ModulErkennung.Herkunft.KUERZEL);
        assertThat(ModulErkennung.erkennen("STINE", "Vorlesung Beispieltheorie", null, module, List.of()).herkunft()).isEqualTo(ModulErkennung.Herkunft.NAME);
    }

    @Test
    void zweiGleichGutePassendeModuleGebenKeineVorauswahl() {
        List<ModulWahl> module = List.of(new ModulWahl(1L, "Rechenkunde 1", "WI-RK1", null), new ModulWahl(2L, "Rechenkunde 2", "InfB-RK1", null));
        var t = ModulErkennung.erkennen("STINE", "RK1 Übung", null, module, List.of());
        assertThat(t.modulId()).isNull();
        assertThat(t.mehrdeutig()).isTrue();
        var name = ModulErkennung.erkennen("STINE", "Vorlesung Rechenkunde", null, module, List.of());
        assertThat(name.modulId()).as("Name steckt in zwei Modulen").isNull();
        assertThat(name.mehrdeutig()).isTrue();
    }

    @Test
    void eineGelernteRegelGehtVorUndEineRegelAufEinFremdesModulZaehltNicht() {
        List<ModulWahl> module = List.of(new ModulWahl(1L, "Beispieltheorie", "BT", null), new ModulWahl(2L, "Mathematik", "MAT", null));
        var regel = new ModulErkennung.Regel("MOODLE", ModulErkennung.KATEGORIE, ModulErkennung.kategorieSchluessel("ProSem CV 26/27"), 2L);
        assertThat(ModulErkennung.erkennen("MOODLE", "Beispieltheorie Abgabe", "ProSem CV 26/27", module, List.of(regel)).modulId()).isEqualTo(2L);
        assertThat(ModulErkennung.erkennen("STINE", "Beispieltheorie Abgabe", "ProSem CV 26/27", module, List.of(regel)).modulId())
                .as("Regeln gelten je Quelle").isEqualTo(1L);
        var geloescht = new ModulErkennung.Regel("MOODLE", ModulErkennung.KATEGORIE, ModulErkennung.kategorieSchluessel("ProSem CV 26/27"), 99L);
        assertThat(ModulErkennung.erkennen("MOODLE", "Etwas", "ProSem CV 26/27", module, List.of(geloescht)).modulId()).isNull();
    }

    /** P2 (h): Wählen in der Vorschau verteilt das Modul sofort auf alle gleichen Zeilen; "Keinem Modul" wird nie verteilt und nie gelernt. */
    @Test
    void waehlenVerteiltSofortUndNurDieWahlWirdGelernt() {
        IcsVorschau.Plan p = IcsVorschau.bauen(Quelle.MOODLE, IcsParser.lesen(IcsBeispiele.moodleNovember(), IcsBeispiele.HEUTE), List.of(),
                List.of(new ModulWahl(1L, "Abrechnungswesen", "XYZ", null), new ModulWahl(2L, "Probekurs", "PK", null)), IcsBeispiele.HEUTE, false);
        assertThat(p.zeilen()).hasSize(6);
        var blatt = p.zeilen().stream().filter(z -> z.titel.startsWith("Übungsblatt")).toList();
        assertThat(blatt).hasSize(2).allSatisfy(z -> assertThat(z.modulId).isNull());
        int verteilt = IcsVorschau.waehlen(p, blatt.get(0), 1L, false);
        assertThat(verteilt).isEqualTo(1);
        assertThat(blatt.get(1).modulId).isEqualTo(1L);
        assertThat(blatt.get(1).herkunft).isEqualTo(ModulErkennung.Herkunft.GELERNT);
        String abc = ModulErkennung.kategorieSchluessel("ABC2627");
        assertThat(IcsVorschau.neueRegeln(p)).containsExactly(new ModulErkennung.Regel("MOODLE", ModulErkennung.KATEGORIE, abc, 1L));
        // eine eigene Wahl in der zweiten Zeile bleibt, auch wenn die erste danach neu gewählt wird
        IcsVorschau.waehlen(p, blatt.get(1), 2L, false);
        IcsVorschau.waehlen(p, blatt.get(0), 1L, false);
        assertThat(blatt.get(1).modulId).isEqualTo(2L);
        assertThat(IcsVorschau.neueRegeln(p)).as("die neuere Wahl gewinnt").containsExactly(new ModulErkennung.Regel("MOODLE", ModulErkennung.KATEGORIE, abc, 1L));
        // "Keinem Modul" wird nicht verteilt und nicht gelernt
        var probe = p.zeilen().stream().filter(z -> z.titel.startsWith("Probeklausur")).findFirst().orElseThrow();
        assertThat(IcsVorschau.waehlen(p, probe, null, true)).isZero();
        assertThat(IcsVorschau.neueRegeln(p)).noneMatch(r -> r.schluessel().equals(ModulErkennung.kategorieSchluessel("ProSem CV 26/27")));
    }
}
