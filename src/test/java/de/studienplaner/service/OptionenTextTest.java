package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;

import static org.assertj.core.api.Assertions.assertThat;

/** Texte der Allgemeinen Optionen: vollständig, ohne Auslassungspunkte, ohne doppelte Bezeichnungen. */
class OptionenTextTest {

    @Test
    void festeTexteEnthaltenKeineAuslassungspunkte() throws IllegalAccessException {
        for (Field feld : OptionenText.class.getDeclaredFields()) {
            if (Modifier.isStatic(feld.getModifiers()) && feld.getType() == String.class) {
                assertThat((String) feld.get(null)).as(feld.getName()).doesNotContain("…").doesNotContain("...");
            }
        }
    }

    @Test
    void jedeOptionHatBezeichnungErklaerungUndWerttexte() {
        for (Option option : Option.values()) {
            assertThat(OptionenText.bezeichnung(option)).as(option.name()).isNotBlank().doesNotContain("…");
            assertThat(OptionenText.erklaerung(option)).as(option.name()).isNotBlank().doesNotContain("…").endsWith(".");
            for (int wert : option.getErlaubt()) {
                assertThat(OptionenText.wert(option, wert)).as(option.name() + " " + wert).isNotBlank().doesNotContain("…");
            }
        }
    }

    @Test
    void werteSindLesbarFormuliert() {
        assertThat(OptionenText.wert(Option.EINHEITSDAUER, 60)).isEqualTo("1 Stunde");
        assertThat(OptionenText.wert(Option.EINHEITSDAUER, 90)).isEqualTo("1,5 Stunden");
        assertThat(OptionenText.wert(Option.EINHEITSDAUER, 120)).isEqualTo("2 Stunden");
        assertThat(OptionenText.wert(Option.ANSTEHEND_TAGE, 30)).isEqualTo("30 Tage");
        assertThat(OptionenText.wert(Option.ANSTEHEND_ANZAHL, 20)).isEqualTo("20 Einträge");
        assertThat(OptionenText.standard(Option.EINHEITSDAUER)).isEqualTo("Standard: 2 Stunden");
    }

    @Test
    void jederAbschnittHatEineUeberschriftUndBezeichnungenSindVerschieden() {
        for (Option.Gruppe gruppe : Option.Gruppe.values()) {
            assertThat(OptionenText.gruppe(gruppe)).isNotBlank();
        }
        java.util.Set<String> namen = new java.util.HashSet<>();
        for (Option option : Option.values()) {
            assertThat(namen.add(OptionenText.bezeichnung(option))).as(option.name()).isTrue();
        }
    }

    @Test
    void dieOptionPunkteHeissenHatDieVorgegebenenTexte() {
        assertThat(OptionenText.bezeichnung(Option.EINHEIT_BEZEICHNUNG)).isEqualTo("Punkte heißen:");
        assertThat(OptionenText.erklaerung(Option.EINHEIT_BEZEICHNUNG))
                .isEqualTo("So nennt die App die Punkte für Module. Wähle, was bei dir an der Uni üblich ist.");
        assertThat(OptionenText.wert(Option.EINHEIT_BEZEICHNUNG, 0)).isEqualTo("LP (Leistungspunkte)");
        assertThat(OptionenText.wert(Option.EINHEIT_BEZEICHNUNG, 1)).isEqualTo("CP (Credit Points)");
        assertThat(OptionenText.wert(Option.EINHEIT_BEZEICHNUNG, 2)).isEqualTo("ECTS");
        assertThat(OptionenText.wert(Option.EINHEIT_BEZEICHNUNG, 3)).isEqualTo("Credits");
        assertThat(OptionenText.standard(Option.EINHEIT_BEZEICHNUNG)).isEqualTo("Standard: LP (Leistungspunkte)");
    }
}