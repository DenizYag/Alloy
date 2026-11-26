package de.studienplaner.service;

import de.studienplaner.service.ZwischenspeicherRegel.Entscheidung;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;

import static org.assertj.core.api.Assertions.assertThat;

/** Reine Logik: Alle acht Kombinationen der Regel und die Texte der Meldungen. */
class ZwischenspeicherRegelTest {

    @Test
    void ohneAenderungenGibtEsNieEineFrageUndNieEinSpeichern() {
        for (boolean optionAn : new boolean[] {true, false}) {
            for (boolean immerFragen : new boolean[] {true, false}) {
                assertThat(ZwischenspeicherRegel.entscheide(false, optionAn, immerFragen))
                        .as("an=" + optionAn + " immer=" + immerFragen).isEqualTo(Entscheidung.KEINE);
            }
        }
    }

    @Test
    void mitAenderungenUndOptionAnWirdStillGespeichert() {
        assertThat(ZwischenspeicherRegel.entscheide(true, true, false)).isEqualTo(Entscheidung.AUTO);
    }

    @Test
    void mitAenderungenUndOptionAusWirdGefragt() {
        assertThat(ZwischenspeicherRegel.entscheide(true, false, false)).isEqualTo(Entscheidung.FRAGEN);
    }

    @Test
    void wasImmerFragtFragtAuchBeiOptionAn() {
        assertThat(ZwischenspeicherRegel.entscheide(true, true, true)).isEqualTo(Entscheidung.FRAGEN);
        assertThat(ZwischenspeicherRegel.entscheide(true, false, true)).isEqualTo(Entscheidung.FRAGEN);
    }

    @Test
    void dieMeldungenSindKlartextOhneAuslassungspunkte() throws IllegalAccessException {
        assertThat(EntwurfText.AUTO_GESPEICHERT).isEqualTo("Automatisch zwischengespeichert");
        for (Field feld : EntwurfText.class.getDeclaredFields()) {
            if (Modifier.isStatic(feld.getModifiers()) && feld.getType() == String.class) {
                assertThat((String) feld.get(null)).as(feld.getName()).doesNotContain("…").doesNotContain("...");
            }
        }
        assertThat(EntwurfText.AUTO_FEHLER).isNotBlank().endsWith(".");
    }

    @Test
    void dieOptionStehtImmerAufDerAppEbeneUndIstStandardlichAn() {
        assertThat(Option.AUTO_SPEICHERN.istGlobal()).isTrue();
        assertThat(Option.AUTO_SPEICHERN.getStandard()).isEqualTo(1);
        assertThat(Option.AUTO_SPEICHERN.getErlaubt()).containsExactlyInAnyOrder(0, 1);
        assertThat(OptionenText.bezeichnung(Option.AUTO_SPEICHERN)).isEqualTo("Automatisch zwischenspeichern");
        assertThat(OptionenText.wert(Option.AUTO_SPEICHERN, 1)).isEqualTo("An");
        assertThat(OptionenText.wert(Option.AUTO_SPEICHERN, 0)).isEqualTo("Aus");
        for (Option option : Option.values()) {
            // Block G: die Widget-Option gilt auch für die App; Runde 9 (Anforderung geändert): „Preise abrufen“ betrifft die ganze App (Netz)
            // Runde 10 (Anforderung geändert): „Animationen“ ist global (die Startanimation läuft vor dem Laden eines Profils)
            if (option != Option.AUTO_SPEICHERN && option != Option.PREISE_ABRUFEN // Runde 10 (Anforderung geändert, 26.11.): ohne Widget-Option
                   
                    && option != Option.ANIMATION) {
                assertThat(option.istGlobal()).as(option.name()).isFalse();
            }
        }
    }
}
