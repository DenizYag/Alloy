package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;

import static org.assertj.core.api.Assertions.assertThat;

/** Texte der Einstellungen: vollständig, ohne Auslassungspunkte, ohne doppelte Bezeichnungen. */
class OptionenTextTest {

    @Test
    void festeTexteEnthaltenKeineAuslassungspunkte() throws IllegalAccessException {
        for (Field feld : OptionenText.class.getDeclaredFields()) {
            if (Modifier.isStatic(feld.getModifiers()) && feld.getType() == String.class) {
                assertThat((String) feld.get(null)).as(feld.getName()).doesNotContain("…").doesNotContain("...");
            }
        }
    }

    /** Die Seite heißt nur noch "Einstellungen": der alte Name steht nirgends mehr im Quelltext (Texte, Navigation, Tooltips, CSS). */
    @Test
    void derAlteNameAllgemeineOptionenIstUeberallErsetzt() throws java.io.IOException {
        assertThat(OptionenText.SEITE).isEqualTo("Einstellungen");
        assertThat(Navigationsziel.OPTIONEN.getTitel()).isEqualTo("Einstellungen");
        assertThat(ProfilAktion.OPTIONEN.getTitel()).isEqualTo("Einstellungen");
        try (java.util.stream.Stream<java.nio.file.Path> dateien = java.nio.file.Files.walk(java.nio.file.Path.of("src/main"))) {
            // Runde 10 (Anforderung geändert): Bilder unter src/main (App-Symbol, Startanimation) sind kein Text
            for (java.nio.file.Path datei : dateien.filter(java.nio.file.Files::isRegularFile)
                    .filter(d -> !d.toString().endsWith(".png") && !d.toString().endsWith(".ico")
                            && !d.toString().endsWith(".jpg")).toList()) { // Runde 10 (Anforderung geändert): Bilder der Startanimation
                assertThat(java.nio.file.Files.readString(datei)).as(datei.toString())
                        .doesNotContain("Allgemeine Optionen").doesNotContain("Allgemeinen Optionen");
            }
        }
    }

    /** Runde 15: der Tooltip von „Erinnerungen“ (Einstellungen › Anzeige) sagt, wo die Meldung erscheint und wann. */
    @Test
    void erinnerungenErklaerenWoUndWannDieMeldungKommt() {
        assertThat(Option.ERINNERUNGEN.getGruppe()).isEqualTo(Option.Gruppe.ANZEIGE);
        assertThat(OptionenText.erklaerung(Option.ERINNERUNGEN)).contains("Infobereich", "solange die App läuft", "Klausuren", "Fristen");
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