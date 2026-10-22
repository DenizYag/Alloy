package de.studienplaner.service;

import de.studienplaner.model.Wertung;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class PrognoseTextTest {

    private static BigDecimal bd(String text) {
        return new BigDecimal(text);
    }

    private static Notenrechnung.Eintrag e(String note, int cp) {
        return new Notenrechnung.Eintrag(note == null ? null : bd(note), cp, 1);
    }

    private static Notenrechnung.Ziel ziel(List<Notenrechnung.Eintrag> best, List<Notenrechnung.Eintrag> offen, String stufe) {
        return Notenrechnung.ziel(best, offen, bd(stufe));
    }

    // ---------- Notenkarte ----------

    @Test
    void zahlenMitKommaNoteUndDurchschnittGetrennt() {
        assertThat(PrognoseText.durchschnitt(bd("1.7"))).isEqualTo("1,70");
        assertThat(PrognoseText.stufe(bd("2.0"))).isEqualTo("2,0");
        assertThat(PrognoseText.note(bd("1.76"))).isEqualTo("1,7");   // 1,76 gehört zur Stufe 1,7
        assertThat(PrognoseText.praedikat(bd("1.76"))).isEqualTo("gut");
        assertThat(PrognoseText.praedikat(bd("4.20"))).isEmpty();
    }

    @Test
    void kartenzeileMitSingularUndPlural() {
        assertThat(PrognoseText.kartenzeile(bd("1.76"), 2, 12)).isEqualTo("Durchschnitt 1,76 · aus 2 benoteten Modulen (12 CP)");
        assertThat(PrognoseText.kartenzeile(bd("1.30"), 1, 6)).isEqualTo("Durchschnitt 1,30 · aus 1 benotetem Modul (6 CP)");
    }

    @Test
    void kartenTexteOhneNoteUndMitNochNichtAngelegtenCp() {
        assertThat(PrognoseText.KEINE_NOTE).startsWith("Sobald ein Modul bestanden und benotet ist");
        assertThat(PrognoseText.fehlendeCp(144)).isEqualTo("Noch nicht angelegt: 144 CP. Sie sind in der Rechnung nicht enthalten.");
    }

    @Test
    void rechnenPopoverHatVierKurzeSaetzeUndEineGraueZahlenzeile() {
        assertThat(PrognoseText.RECHNEN_LINK).isEqualTo("So wird gerechnet ›");
        assertThat(PrognoseText.RECHNEN_ZEILEN).hasSize(4);
        assertThat(PrognoseText.RECHNEN_ZEILEN.get(0)).isEqualTo("Jedes Modul zählt mit seinen CP.");
        // Wertungen allgemein, nicht an Modulnamen gebunden
        assertThat(PrognoseText.RECHNEN_ZEILEN.get(1)).contains("„vierfach“").contains("„zählt nicht“")
                .doesNotContain("Bachelorarbeit").doesNotContain("Proseminar");
        assertThat(PrognoseText.RECHNEN_ZEILEN.get(2)).contains("zwei Nachkommastellen").contains("1,1599 wird 1,15");
        assertThat(PrognoseText.RECHNEN_ZEILEN.get(3)).contains("bis 1,15 → 1,0").contains("bis 1,50 → 1,3");

        PrognoseDaten d = new PrognoseDaten(List.of(), List.of(), 156, 12, 12, List.of(PrognoseText.startwert(5)), 3);
        String zahlen = PrognoseText.rechnenZahlen(d);
        assertThat(zahlen).contains("156 CP").contains("12 CP").contains("204").contains("5 CP ohne Modul")
                .doesNotContain("LP").doesNotContain("Noch nicht angelegt");
        assertThat(PrognoseText.gewichtssumme(d)).isEqualTo(156 + 4 * 12);
    }

    // ---------- Zielnote ----------

    @Test
    void zielErreichbarMitBeispielzeileDieSchlechtesteReichendeStufe() {
        Notenrechnung.Ziel z = ziel(List.of(e("2.0", 100)), List.of(e(null, 100)), "2.0");
        assertThat(PrognoseText.antwort(z, bd("2.0"))).isEqualTo("In den restlichen Modulen brauchst du im Schnitt 2,31 oder besser.");
        // größte Stufe höchstens gleich dem nötigen Schnitt (2,31) ist 2,3
        assertThat(PrognoseText.beispiel(z)).isEqualTo("Beispiel: Mit einer 2,3 in allen restlichen Modulen schaffst du das.");
        assertThat(PrognoseText.antwortKlasse(z)).isEqualTo(PrognoseText.KLASSE_NEUTRAL);
    }

    @Test
    void zielSicherNichtErreichbarKeinRestKeineNote() {
        Notenrechnung.Ziel sicher = ziel(List.of(e("1.0", 100)), List.of(e(null, 10)), "2.0");
        assertThat(PrognoseText.antwort(sicher, bd("2.0")))
                .isEqualTo("✓ Das erreichst du schon sicher, auch wenn die restlichen Module nur mit 4,0 bestanden werden.");
        assertThat(PrognoseText.beispiel(sicher)).isEmpty();

        Notenrechnung.Ziel unerreichbar = ziel(List.of(e("4.0", 100)), List.of(e(null, 10)), "1.0");
        assertThat(PrognoseText.antwort(unerreichbar, bd("1.0")))
                .isEqualTo("✕ Das ist nicht mehr erreichbar. Die beste mögliche Gesamtnote ist 3,7.");
        assertThat(PrognoseText.beispiel(unerreichbar)).as("nicht erreichbar: kein Beispiel").isEmpty();

        Notenrechnung.Ziel keinRest = ziel(List.of(e("2.0", 10)), List.of(), "2.0");
        assertThat(PrognoseText.antwort(keinRest, bd("2.0")))
                .isEqualTo("✓ Es sind keine Module mehr offen. Deine Note steht fest: 2,0 (Ziel erreicht).");
        assertThat(PrognoseText.antwort(ziel(List.of(e("2.0", 10)), List.of(), "1.7"), bd("1.7")))
                .startsWith("✕").endsWith("(Ziel nicht erreicht).");

        assertThat(PrognoseText.antwort(ziel(List.of(), List.of(), "2.0"), bd("2.0")))
                .isEqualTo("Es sind keine Module mehr offen und es gibt noch keine Note.");
    }

    @Test
    void zielFallGehoertZuEinerFarbklasse() {
        assertThat(PrognoseText.antwortKlasse(ziel(List.of(e("1.0", 100)), List.of(e(null, 10)), "2.0")))
                .isEqualTo(PrognoseText.KLASSE_GUT);                                              // sicher
        assertThat(PrognoseText.antwortKlasse(ziel(List.of(e("4.0", 100)), List.of(e(null, 10)), "1.0")))
                .isEqualTo(PrognoseText.KLASSE_SCHLECHT);                                         // nicht erreichbar
        assertThat(PrognoseText.antwortKlasse(ziel(List.of(e("2.0", 100)), List.of(e(null, 100)), "2.0")))
                .isEqualTo(PrognoseText.KLASSE_NEUTRAL);                                          // normaler Fall
        assertThat(PrognoseText.antwortKlasse(ziel(List.of(e("2.0", 10)), List.of(), "2.0")))
                .isEqualTo(PrognoseText.KLASSE_GUT);                                              // Rest leer, erreicht
        assertThat(PrognoseText.antwortKlasse(ziel(List.of(e("2.0", 10)), List.of(), "1.7")))
                .isEqualTo(PrognoseText.KLASSE_SCHLECHT);                                         // Rest leer, verfehlt
        assertThat(PrognoseText.antwortKlasse(ziel(List.of(), List.of(), "2.0"))).isEqualTo(PrognoseText.KLASSE_NEUTRAL);
    }

    // ---------- Was wäre wenn ----------

    @Test
    void wennBesserGleichSchlechterMitZeichen() {
        Optional<BigDecimal> alt = Optional.of(bd("1.76"));
        assertThat(PrognoseText.wennNote(alt, bd("1.52"))).isEqualTo("Deine Note wäre dann 1,7 (gut). Sie bleibt gleich.");
        assertThat(PrognoseText.wennNote(alt, bd("1.30")))
                .isEqualTo("Deine Note wäre dann 1,3 (sehr gut). ▲ Sie wird besser: von 1,7 auf 1,3.");
        assertThat(PrognoseText.wennNote(alt, bd("2.40")))
                .isEqualTo("Deine Note wäre dann 2,3 (gut). ▼ Sie wird schlechter: von 1,7 auf 2,3.");
        assertThat(PrognoseText.wennNote(Optional.empty(), bd("1.70"))).isEqualTo("Deine Note wäre dann 1,7 (gut).");
    }

    @Test
    void wennFallGehoertZuEinerFarbklasse() {
        Optional<BigDecimal> alt = Optional.of(bd("1.76"));
        assertThat(PrognoseText.wennKlasse(alt, bd("1.30"))).isEqualTo(PrognoseText.KLASSE_GUT);
        assertThat(PrognoseText.wennKlasse(alt, bd("2.40"))).isEqualTo(PrognoseText.KLASSE_SCHLECHT);
        assertThat(PrognoseText.wennKlasse(alt, bd("1.52"))).isEqualTo(PrognoseText.KLASSE_NEUTRAL);
        assertThat(PrognoseText.wennKlasse(Optional.empty(), bd("1.70"))).isEqualTo(PrognoseText.KLASSE_NEUTRAL);
    }

    @Test
    void wennDurchschnittMitPfeilen() {
        Optional<BigDecimal> alt = Optional.of(bd("1.76"));
        assertThat(PrognoseText.wennDurchschnitt(alt, bd("1.52"))).isEqualTo("Durchschnitt 1,76 → 1,52 ▲");
        assertThat(PrognoseText.wennDurchschnitt(alt, bd("2.00"))).isEqualTo("Durchschnitt 1,76 → 2,00 ▼");
        assertThat(PrognoseText.wennDurchschnitt(alt, bd("1.76"))).isEqualTo("Durchschnitt 1,76 → 1,76");
        assertThat(PrognoseText.wennDurchschnitt(Optional.empty(), bd("1.70"))).isEqualTo("Durchschnitt 1,70");
    }

    @Test
    void aufforderungEinmalTippUndBasis() {
        assertThat(PrognoseText.WENN_AUFFORDERUNG).isEqualTo("Wähle für offene Module eine Note, die du bekommen könntest.");
        assertThat(PrognoseText.WENN_TIPP)
                .isEqualTo("Hier wird nichts gespeichert, deine Annahmen sind beim Verlassen der Seite weg.");
        assertThat(PrognoseText.ZIEL_TIPP).isEqualTo("Die Rechnung gilt für die angelegten Module.");
        assertThat(PrognoseText.WERTUNGEN_TIPP).isEqualTo("Änderungen werden sofort gespeichert.");
        assertThat(PrognoseText.basis(1)).isEqualTo("Mit 1 angenommenen Note.");
        assertThat(PrognoseText.basis(4)).isEqualTo("Mit 4 angenommenen Noten.");
    }

    // ---------- Wertungen ----------

    @Test
    void modulDropdownZeigtDenWirksamenWertDesBereichs() {
        assertThat(PrognoseText.modulWertung(null, Wertung.NORMAL)).isEqualTo("Wie der Bereich (zählt normal)");
        assertThat(PrognoseText.modulWertung(null, Wertung.VIERFACH)).isEqualTo("Wie der Bereich (zählt vierfach)");
        assertThat(PrognoseText.modulWertung(null, Wertung.OHNE)).isEqualTo("Wie der Bereich (zählt nicht)");
        assertThat(PrognoseText.modulWertung(Wertung.OHNE, Wertung.VIERFACH)).isEqualTo("Zählt nicht");
    }

    @Test
    void alleTexteSagenCpNieLp() {
        String alle = PrognoseText.kartenzeile(bd("1.0"), 2, 12) + PrognoseText.fehlendeCp(3) + String.join("", PrognoseText.RECHNEN_ZEILEN)
                + PrognoseText.WENN_AUFFORDERUNG + PrognoseText.cp(6);
        assertThat(alle).contains("CP").doesNotContain("LP");
    }
}
