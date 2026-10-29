package de.studienplaner.service;

import de.studienplaner.model.ModulFeld;
import de.studienplaner.model.Wertung;
import de.studienplaner.service.Leistungseinheit.Bezeichnung;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Die Bezeichnung der Punkte: Standard LP, vier Werte, Vorlagen mit Platzhalter und alle zentralen Textklassen. */
class LeistungseinheitTest {

    @AfterEach
    void zuruecksetzen() {
        Leistungseinheit.zuruecksetzen();
    }

    @Test
    void derStandardIstLpUndEsGibtVierBezeichnungen() {
        assertThat(Leistungseinheit.name()).isEqualTo("LP");
        assertThat(Leistungseinheit.aktuell()).isEqualTo(Bezeichnung.LP);
        assertThat(List.of(Bezeichnung.values())).extracting(Bezeichnung::kurz).containsExactly("LP", "CP", "ECTS", "Credits");
        assertThat(List.of(Bezeichnung.values())).extracting(Bezeichnung::auswahl)
                .containsExactly("LP (Leistungspunkte)", "CP (Credit Points)", "ECTS", "Credits");
        assertThat(Option.EINHEIT_BEZEICHNUNG.getStandard()).isEqualTo(Bezeichnung.LP.wert());
        assertThat(Option.EINHEIT_BEZEICHNUNG.getErlaubt()).containsExactly(0, 1, 2, 3);
    }

    @Test
    void gespeicherteWerteWerdenZurBezeichnungUndUnbekanntesIstLp() {
        for (Bezeichnung b : Bezeichnung.values()) {
            assertThat(Bezeichnung.von(b.wert())).isEqualTo(b);
        }
        assertThat(Bezeichnung.von(-1)).isEqualTo(Bezeichnung.LP);
        assertThat(Bezeichnung.von(99)).isEqualTo(Bezeichnung.LP);
    }

    @Test
    void eineVorlageNimmtDieBezeichnungDesProfils() {
        assertThat(Leistungseinheit.text("Mindest-{LP} und Gesamt-{LP}")).isEqualTo("Mindest-LP und Gesamt-LP");
        Leistungseinheit.setzen(Bezeichnung.ECTS);
        assertThat(Leistungseinheit.text("Mindest-{LP}")).isEqualTo("Mindest-ECTS");
        assertThat(Leistungseinheit.text("Mindest-{LP}", Bezeichnung.CREDITS)).isEqualTo("Mindest-Credits");
        assertThat(Leistungseinheit.name()).isEqualTo("ECTS"); // die zweite Form ändert nichts
        assertThat(Leistungseinheit.text(null)).isNull();
        Leistungseinheit.setzen(null);
        assertThat(Leistungseinheit.name()).isEqualTo("LP");
    }

    @Test
    void alleTextklassenFolgenDerBezeichnungMitAllenVierWerten() {
        for (Bezeichnung b : Bezeichnung.values()) {
            Leistungseinheit.setzen(b);
            String w = b.kurz();
            assertThat(PanelTexte.cp(12)).as(b.name()).isEqualTo("12 " + w);
            assertThat(PrognoseText.cp(6)).isEqualTo("6 " + w);
            assertThat(PrognoseText.fehlendeCp(3)).contains("3 " + w + ".");
            assertThat(PrognoseText.rechnenZeilen().get(0)).isEqualTo("Jedes Modul zählt mit seinen " + w + ".");
            assertThat(ModulFeldText.uebungsCp()).isEqualTo("Übungs-" + w);
            assertThat(ModulFeldText.tippUebungsCp()).contains("Wie viele " + w + " auf die Übungen");
            assertThat(ModulPlausibilitaet.uebungenZuGross(6)).isEqualTo(
                    "Die Übungen können nicht mehr " + w + " haben als das ganze Modul (6 " + w + ").");
            assertThat(ModulPlausibilitaet.uebungenNegativ()).isEqualTo("Die Übungs-" + w + " dürfen nicht negativ sein.");
            assertThat(ModulPlausibilitaet.lernaufwandHoch(6)).isEqualTo(
                    "Das sind mehr als 40 Stunden pro " + w + " (240 h bei 6 " + w + "). Prüfe den Wert.");
            assertThat(VoraussetzungText.mindestCp()).isEqualTo("Mindestens bestandene " + w);
            assertThat(VoraussetzungText.schwelleBereich()).isEqualTo("Die Mindest-" + w + " müssen zwischen 1 und 1000 liegen.");
            assertThat(VoraussetzungText.anzeige(List.of(List.of("A")), 60)).isEqualTo("A und mind. 60 " + w);
            assertThat(AufwandText.stufeTooltip(Lernstufe.ROOKIE)).isEqualTo("Rookie: entspannt, etwa 40 h bei 6 " + w + ".");
            var aufwand = Aufwandsrechnung.berechne(6, ModulInfo.LEER);
            assertThat(AufwandText.rechnenSaetze(aufwand).get(0)).isEqualTo("Rookie, Boss und Nerd sind Lernrhythmen. Bei 6 " + w
                    + " sind das etwa 40 h, 56 h oder 70 h. Mit deiner Einheitsdauer von 2 h sind das 20, 28 oder 35 Lerneinheiten. "
                    + "Größere Module brauchen mehr, kleinere weniger.");
            assertThat(AufwandText.rechnenSaetze(aufwand).get(2)).isEqualTo("Bei diesem Modul: 6 " + w + " mit Boss ergeben 56 h.");
            // Vorlagen der Modelle: Wertung und Modulfeld tragen den Platzhalter, die Anzeige ersetzt ihn
            assertThat(Wertung.NORMAL.getErklaerung()).contains(Leistungseinheit.PLATZHALTER);
            assertThat(Leistungseinheit.text(Wertung.NORMAL.getErklaerung())).contains("den " + w + " des Moduls");
            assertThat(Leistungseinheit.text(ModulFeld.UEBUNGS_CP.getBezeichnung())).isEqualTo("Übungs-" + w);
            // Einstellung: Name und Auswahltext
            assertThat(OptionenText.wert(Option.EINHEIT_BEZEICHNUNG, b.wert())).isEqualTo(b.auswahl());
        }
    }

    @Test
    void feststehendeTexteHabenKeinFestesCpWort() {
        // Die Standardtexte (LP) enthalten das Wort CP nirgends; nur die Auswahl der Optionen nennt es.
        String alle = PanelTexte.cp(5) + PrognoseText.kartenzeile(BigDecimal.ONE, 2, 12) + ModulFeldText.uebungsCp()
                + VoraussetzungText.mindestCp() + AufwandText.rechnenSaetze(Aufwandsrechnung.berechne(6, ModulInfo.LEER)) + ModulPlausibilitaet.lernaufwandHoch(6);
        assertThat(alle).doesNotContain("CP").contains("LP");
    }
}
