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
        assertThat(PrognoseText.kartenzeile(bd("1.76"), 2, 12)).isEqualTo("Durchschnitt 1,76 · aus 2 benoteten Modulen (12 LP)");
        assertThat(PrognoseText.kartenzeile(bd("1.30"), 1, 6)).isEqualTo("Durchschnitt 1,30 · aus 1 benotetem Modul (6 LP)");
    }

    @Test
    void kartenTexteOhneNoteUndMitNochNichtAngelegtenCp() {
        assertThat(PrognoseText.KEINE_NOTE).startsWith("Sobald ein Modul bestanden und benotet ist");
        assertThat(PrognoseText.fehlendeCp(144)).isEqualTo("Noch nicht angelegt: 144 LP. Sie sind in der Rechnung nicht enthalten.");
    }

    @Test
    void rechnenPopoverHatVierKurzeSaetzeUndEineGraueZahlenzeile() {
        assertThat(PrognoseText.RECHNEN_LINK).isEqualTo("So wird gerechnet ›");
        assertThat(PrognoseText.rechnenZeilen()).hasSize(4);
        assertThat(PrognoseText.rechnenZeilen().get(0)).isEqualTo("Jedes Modul zählt mit seinen LP.");
        // Wertungen allgemein, nicht an Modulnamen gebunden
        assertThat(PrognoseText.rechnenZeilen().get(1)).contains("„vierfach“").contains("„zählt nicht“")
                .doesNotContain("Bachelorarbeit").doesNotContain("Proseminar");
        assertThat(PrognoseText.rechnenZeilen().get(2)).contains("zwei Nachkommastellen").contains("1,1599 wird 1,15");
        assertThat(PrognoseText.rechnenZeilen().get(3)).isEqualTo("Danach gilt die Notenstufe:");

        PrognoseDaten d = new PrognoseDaten(List.of(), List.of(), 30, 6, 0, List.of(PrognoseText.startwert(5)), 3, 1, "WiSe 2026/27");
        assertThat(PrognoseText.PROFIL_UEBERSCHRIFT).isEqualTo("Deine Wertungen");
        assertThat(PrognoseText.PROFIL_UNTERTITEL).isEqualTo("aus deinem Profil");
        // Reihenfolge: normal, vierfach, nicht, zuletzt das Gesamtgewicht; 0 CP bleibt sichtbar, aber gedimmt
        assertThat(PrognoseText.rechnenProfil(d)).containsExactly(
                new PrognoseText.ProfilZeile("Zählt normal", "30 LP", false),
                new PrognoseText.ProfilZeile("Zählt vierfach", "6 LP", false),
                new PrognoseText.ProfilZeile("Zählt nicht", "0 LP", true),
                new PrognoseText.ProfilZeile("Gesamtgewicht", "54", false));
        assertThat(PrognoseText.gewichtssumme(d)).isEqualTo(30 + 4 * 6);
        assertThat(PrognoseText.rechnenHinweise(d)).contains("5 LP ohne Modul").doesNotContain("Deine Module")
                .doesNotContain("Summe aus LP mal Faktor");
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
    void wennAussageBesserGleichSchlechterJeMitEinemZeichen() {
        Optional<BigDecimal> alt = Optional.of(bd("1.76"));
        assertThat(PrognoseText.wennAussage(alt, bd("1.30"))).isEqualTo("▲ Deine Note würde sich verbessern.");
        assertThat(PrognoseText.wennAussage(alt, bd("1.52"))).isEqualTo("● Deine Note bliebe gleich.");
        assertThat(PrognoseText.wennAussage(alt, bd("2.40"))).isEqualTo("▼ Deine Note würde sich verschlechtern.");
        // ohne bisherige Note: neutral, die neue Note steht in der Aussage
        assertThat(PrognoseText.wennAussage(Optional.empty(), bd("1.37"))).isEqualTo("Deine Gesamtnote wäre dann 1,3 (sehr gut).");
        assertThat(PrognoseText.wennAussage(Optional.empty(), bd("4.50"))).isEqualTo("Deine Gesamtnote wäre dann 5,0.");
    }

    @Test
    void wennBloeckeNennenJedeNoteEinmal() {
        Optional<BigDecimal> alt = Optional.of(bd("1.76"));
        assertThat(PrognoseText.wennJetztNote(alt)).isEqualTo("1,7");
        assertThat(PrognoseText.wennJetztWort(alt)).isEqualTo("gut");
        assertThat(PrognoseText.wennNeuNote(bd("1.37"))).isEqualTo("1,3");
        assertThat(PrognoseText.wennNeuWort(bd("1.37"))).isEqualTo("sehr gut");
        assertThat(PrognoseText.wennJetztNote(Optional.empty())).isEqualTo("–");
        assertThat(PrognoseText.wennJetztWort(Optional.empty())).isEqualTo("noch keine Note");
        assertThat(PrognoseText.WENN_JETZT).isEqualTo("Jetzt");
        assertThat(PrognoseText.WENN_MIT_ANNAHMEN).isEqualTo("Mit deinen Annahmen");
    }

    @Test
    void wennDetailEineZeileOhneZeichenMitSingularUndPlural() {
        Optional<BigDecimal> alt = Optional.of(bd("1.76"));
        assertThat(PrognoseText.wennDetail(alt, bd("1.37"), 4, 0))
                .isEqualTo("Durchschnitt 1,76 → 1,37 · berechnet mit 4 angenommenen Noten");
        assertThat(PrognoseText.wennDetail(alt, bd("1.37"), 1, 0))
                .isEqualTo("Durchschnitt 1,76 → 1,37 · berechnet mit 1 angenommenen Note");
        // gleiche Note, besserer Durchschnitt: nur hier, ohne Zeichen
        assertThat(PrognoseText.wennDetail(alt, bd("1.52"), 2, 0)).doesNotContain("▲").doesNotContain("▼").contains("1,76 → 1,52");
        assertThat(PrognoseText.wennDetail(alt, bd("1.76"), 2, 0)).isEqualTo("Durchschnitt 1,76 · berechnet mit 2 angenommenen Noten");
        assertThat(PrognoseText.wennDetail(Optional.empty(), bd("1.37"), 3, 0))
                .isEqualTo("Durchschnitt 1,37 · berechnet mit 3 angenommenen Noten");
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
    void aufforderungEinmalUndTipps() {
        assertThat(PrognoseText.WENN_AUFFORDERUNG).isEqualTo("Wähle für offene Module eine Note, die du bekommen könntest.");
        assertThat(PrognoseText.WENN_TIPP)
                .isEqualTo("Hier wird nichts gespeichert, deine Annahmen sind beim Verlassen der Seite weg.");
        assertThat(PrognoseText.ZIEL_TIPP).isEqualTo("Die Rechnung gilt für die angelegten Module.");
        assertThat(PrognoseText.WERTUNGEN_TIPP).isEqualTo("Änderungen werden sofort gespeichert.");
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
    void alleTexteNennenDiePunkteSoWieDasProfil() {
        // Alle Texte nennen die Punkte so, wie das Profil sie nennt (Standard LP), nie mit einer anderen Bezeichnung.
        try {
            for (Leistungseinheit.Bezeichnung b : Leistungseinheit.Bezeichnung.values()) {
                Leistungseinheit.setzen(b);
                String alle = PrognoseText.kartenzeile(bd("1.0"), 2, 12) + PrognoseText.fehlendeCp(3)
                        + String.join("", PrognoseText.rechnenZeilen()) + PrognoseText.WENN_AUFFORDERUNG + PrognoseText.cp(6);
                assertThat(alle).as(b.name()).contains(b.kurz());
                for (Leistungseinheit.Bezeichnung andere : Leistungseinheit.Bezeichnung.values()) {
                    if (andere != b && !b.kurz().contains(andere.kurz())) {
                        assertThat(alle).as(b + " ohne " + andere).doesNotContain(andere.kurz());
                    }
                }
            }
        } finally {
            Leistungseinheit.zuruecksetzen();
        }
    }

    @Test
    void stufenTabelleKommtAusDerRechnungMitAllenZehnStufenUndDarueber() {
        List<PrognoseText.StufenZeile> tabelle = PrognoseText.stufenTabelle();
        assertThat(tabelle).hasSize(11);
        assertThat(tabelle.get(0)).isEqualTo(new PrognoseText.StufenZeile("bis 1,15", "1,0"));
        assertThat(tabelle.get(1)).isEqualTo(new PrognoseText.StufenZeile("bis 1,50", "1,3"));
        assertThat(tabelle.get(9)).isEqualTo(new PrognoseText.StufenZeile("bis 4,00", "4,0"));
        assertThat(tabelle.get(10)).isEqualTo(new PrognoseText.StufenZeile("darüber", "5,0"));
        // gleiche Quelle wie die Rechnung: Jede Grenze führt in Notenrechnung.stufe zur genannten Stufe
        for (Notenrechnung.StufenGrenze g : Notenrechnung.stufenGrenzen()) {
            assertThat(Notenrechnung.stufe(g.bis())).isEqualByComparingTo(g.stufe());
        }
        assertThat(Notenrechnung.stufenGrenzen()).extracting(Notenrechnung.StufenGrenze::stufe)
                .containsExactlyElementsOf(Notenrechnung.stufen());
        assertThat(String.join(" ", PrognoseText.rechnenZeilen())).doesNotContain("…").doesNotContain("...");
    }

    @Test
    void detailzeileNenntAnnahmenImAnderenFilter() {
        assertThat(PrognoseText.wennDetail(Optional.of(bd("1.76")), bd("1.37"), 4, 2))
                .isEqualTo("Durchschnitt 1,76 → 1,37 · berechnet mit 4 angenommenen Noten (davon 2 im anderen Filter)");
        assertThat(PrognoseText.filterSemester("WiSe 2026/27")).isEqualTo("Aktuelles Semester (WiSe 2026/27)");
        assertThat(PrognoseText.ANZEIGEN).isEqualTo("Anzeigen:");
    }
}
