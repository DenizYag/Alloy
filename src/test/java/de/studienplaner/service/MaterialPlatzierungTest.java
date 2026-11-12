package de.studienplaner.service;

import de.studienplaner.service.LernplanAnalyse.Belegt;
import de.studienplaner.service.LernplanAnalyse.Einheit;
import de.studienplaner.service.MaterialPlatzierung.Stueck;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Der Verteiler für Material-Stücke: Reihenfolge, Grenzen, Regeln und Warnungen (erfundene Stücke und Module, feste Daten). */
class MaterialPlatzierungTest {

    private static final LocalDate HEUTE = LocalDate.of(2026, 11, 9); // Montag
    private static final LernOptionen O = LernOptionen.standard();   // 9 bis 20 Uhr, 2 Module und 2 Einheiten je Modul und Tag, 2 h

    private static Stueck blatt(long modul, String titel, int frei, int abgabe, LocalDate pruefung) {
        return new Stueck(modul, "Beispielmodul " + modul, titel, true, HEUTE.plusDays(frei), HEUTE.plusDays(abgabe), pruefung);
    }

    private static Stueck folien(long modul, String titel, int frei, int bis, LocalDate pruefung) {
        return new Stueck(modul, "Beispielmodul " + modul, titel, false, HEUTE.plusDays(frei), HEUTE.plusDays(bis), pruefung);
    }

    private static MaterialPlatzierung.Ergebnis platziere(List<Belegt> belegt, List<Einheit> vorhandene, List<Stueck> stuecke) {
        return MaterialPlatzierung.platziere(O, belegt, vorhandene, stuecke, HEUTE, HEUTE);
    }

    @Test
    void jedesStueckLiegtImFensterNichtVorDerFreigabeEinBlattVorDerAbgabeNieNachDerPruefung() {
        LocalDate pruefung = HEUTE.plusDays(20);
        List<Stueck> stuecke = List.of(blatt(1, "Blatt 1", 2, 9, pruefung), folien(1, "Folien 1", 3, 10, pruefung), folien(2, "Folien 1", 0, 25, pruefung));

        MaterialPlatzierung.Ergebnis e = platziere(List.of(), List.of(), stuecke);

        assertThat(e.ohnePlatz()).isEmpty();
        assertThat(e.gesetzt()).hasSize(3);
        for (MaterialPlatzierung.Gesetzt g : e.gesetzt()) {
            Stueck s = g.stueck();
            assertThat(g.einheit().datum()).as(s.titel() + ": nicht vor der Freigabe").isAfterOrEqualTo(s.freigabe());
            assertThat(g.einheit().datum()).as(s.titel() + ": nicht vor heute").isAfterOrEqualTo(HEUTE);
            assertThat(g.einheit().datum()).as(s.titel() + ": vor der Prüfung").isBefore(pruefung);
            assertThat(g.einheit().modulId()).isEqualTo(s.modulId());
            assertThat(g.einheit().dauerMinuten()).as("Dauer einer Lerneinheit").isEqualTo(120);
            assertThat(MaterialPlatzierung.fensterSperre(s, g.einheit().datum(), g.einheit().beginn(), g.einheit().dauerMinuten())).as(s.titel()).isEmpty();
        }
        Einheit blatt = e.gesetzt().stream().filter(g -> g.stueck().blatt()).findFirst().orElseThrow().einheit();
        assertThat(blatt.datum()).as("das Blatt vor seiner Abgabe (Tag 9)").isBefore(HEUTE.plusDays(9));
        assertThat(e.gesetzt()).extracting(g -> g.stueck().lernTitel()).containsExactlyInAnyOrder("Blatt 1 bearbeiten", "Folien 1 durcharbeiten", "Folien 1 durcharbeiten");
    }

    @Test
    void esMussNichtAmFreigabetagLiegenAberAlleVerteilerRegelnGelten() {
        // Am Freigabetag (Tag 2) ist alles durch Termine blockiert, ein Platz weiter hinten genügt
        LocalDate frei = HEUTE.plusDays(2);
        List<Belegt> belegt = List.of(new Belegt(frei, java.time.LocalTime.of(9, 0), java.time.LocalTime.of(20, 0), 0));
        MaterialPlatzierung.Ergebnis e = platziere(belegt, List.of(), List.of(blatt(1, "Blatt 1", 2, 8, HEUTE.plusDays(30))));

        assertThat(e.gesetzt()).hasSize(1);
        assertThat(e.gesetzt().get(0).einheit().datum()).isAfter(frei).isBefore(HEUTE.plusDays(8));

        // lernfreier Tag, Module pro Tag (höchstens 2): ein drittes Modul weicht aus
        LocalDate tag = HEUTE.plusDays(1);
        List<Einheit> voll = List.of(new Einheit(8, tag, 9 * 60, 120), new Einheit(9, tag, 12 * 60, 120));
        MaterialPlatzierung.Ergebnis drittes = platziere(List.of(), voll, List.of(folien(1, "Folien 1", 1, 1, HEUTE.plusDays(30)),
                folien(1, "Skript 1", 1, 4, HEUTE.plusDays(30))));
        assertThat(drittes.gesetzt()).as("Folien 1 hat nur den Tag 1, der schon zwei andere Module hat").extracting(g -> g.stueck().titel()).doesNotContain("Folien 1");
        assertThat(drittes.ohnePlatz()).extracting(o -> o.stueck().titel()).containsExactly("Folien 1");
    }

    @Test
    void passtEtwasNichtHineinKommtEineOrangeWarnungUndNichtsWirdErzwungen() {
        // Das Blatt hat nur den Tag 1 vor der Abgabe (Tag 2); der Tag ist lernfrei
        Belegt lernfrei = Belegt.ganzerTag(HEUTE.plusDays(1));
        MaterialPlatzierung.Ergebnis e = platziere(List.of(lernfrei), List.of(), List.of(blatt(1, "Blatt 7", 1, 2, HEUTE.plusDays(30))));

        assertThat(e.gesetzt()).isEmpty();
        assertThat(e.ohnePlatz()).hasSize(1);
        assertThat(e.ohnePlatz().get(0).warnung()).startsWith(MaterialplanText.WARN_PREFIX).contains("Blatt 7").contains("Beispielmodul 1");
    }

    @Test
    void nieAmOderNachDemPruefungstagUndNieVorDemPlanstart() {
        LocalDate pruefung = HEUTE.plusDays(3);
        // Das Fenster endet vor der Prüfung (Tag 2); ein Folien-Stück mit Frist nach der Prüfung wird gekürzt
        MaterialPlatzierung.Ergebnis e = platziere(List.of(), List.of(), List.of(folien(1, "Folien 3", 0, 40, pruefung)));
        assertThat(e.gesetzt().get(0).einheit().datum()).isBefore(pruefung);

        Stueck spaet = folien(1, "Folien 4", 5, 40, pruefung); // Freigabe nach der Prüfung: kein Fenster
        assertThat(platziere(List.of(), List.of(), List.of(spaet)).ohnePlatz()).hasSize(1);

        // Planstart in einer Woche: auch ein Stück, das heute erscheint, liegt frühestens am Planstart
        MaterialPlatzierung.Ergebnis ab = MaterialPlatzierung.platziere(O, List.of(), List.of(), List.of(folien(1, "Folien 5", 0, 40, HEUTE.plusDays(30))), HEUTE,
                HEUTE.plusDays(7));
        assertThat(ab.gesetzt().get(0).einheit().datum()).isAfterOrEqualTo(HEUTE.plusDays(7));
    }

    @Test
    void dieFensterregelFuerZiehenUndNachholenNenntFreigabeAbgabeUndPruefung() {
        // Lauf Wiederkehr: Die Fensterregel steht nur noch in fensterSperre (die Warnungen nach Datum, fensterVerstoesse, sind entfallen).
        LocalDate pruefung = HEUTE.plusDays(20);
        Stueck blatt = blatt(1, "Blatt 2", 3, 9, pruefung);
        assertThat(MaterialPlatzierung.fensterSperre(blatt, HEUTE.plusDays(5), null)).isEmpty();
        assertThat(MaterialPlatzierung.fensterSperre(blatt, HEUTE.plusDays(1), null)).get().asString().contains("Blatt 2").contains("verfügbar");
        assertThat(MaterialPlatzierung.fensterSperre(blatt, HEUTE.plusDays(9), null)).get().asString().contains("abgegeben");
        assertThat(MaterialPlatzierung.fensterSperre(blatt, HEUTE.plusDays(21), null)).isPresent(); // nach Abgabe und nach der Prüfung
        Stueck folien = folien(1, "Folien 2", 3, 9, pruefung);
        assertThat(MaterialPlatzierung.fensterSperre(folien, HEUTE.plusDays(9), null)).isEmpty();
        assertThat(MaterialPlatzierung.fensterSperre(folien, HEUTE.plusDays(10), null)).isPresent();
    }
}
