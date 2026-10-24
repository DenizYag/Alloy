package de.studienplaner.service;

import de.studienplaner.model.ModulFeld;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Die Übersetzung der Handbuch-Formulierungen zur Benotung (alle erfunden, aber in der Form der echten). */
class BenotungAnzeigeTest {

    private static BenotungAnzeige.Art art(String text) {
        return BenotungAnzeige.von(text).art();
    }

    @Test
    void differenziertBenotetIstMitNoteInAllenSchreibweisen() {
        for (String text : List.of("Die Modulprüfung wird differenziert benotet.", "die modulprüfung wird differenziert benotet",
                "DIFFERENZIERT BENOTET", "Differenziert benotet", "Die Prüfung wird benotet.", "Benotet (1,0 bis 5,0)", "Mit Note",
                "  Die Modulprüfung wird differenziert benotet  ", "Wird differenziert benotet;")) {
            assertThat(art(text)).as(text).isEqualTo(BenotungAnzeige.Art.MIT_NOTE);
            assertThat(BenotungAnzeige.von(text).kurz()).isEqualTo("Mit Note");
            assertThat(BenotungAnzeige.von(text).erklaerung())
                    .isEqualTo("Die Prüfung bekommt eine Note von 1,0 bis 5,0. Die Note zählt für deine Gesamtnote.");
        }
    }

    @Test
    void verneinungenSindOhneNoteNieMitNote() {
        for (String text : List.of("Die Modulprüfung wird nicht differenziert benotet.", "wird NICHT differenziert benotet",
                "Nicht differenziert benotet", "Die Prüfung wird nicht benotet.", "unbenotet", "Unbenotet.", "Das Modul ist unbenotet",
                "nur bestanden oder nicht bestanden", "Bestanden / nicht bestanden", "bestanden oder nicht bestanden",
                "Die Leistung wird mit bestanden oder nicht bestanden bewertet.", "Ohne Note", "undifferenziert",
                "Die Prüfung wird nicht mit einer Note bewertet, sie wird nicht differenziert benotet")) {
            assertThat(art(text)).as(text).isEqualTo(BenotungAnzeige.Art.OHNE_NOTE);
            assertThat(BenotungAnzeige.von(text).kurz()).isEqualTo("Ohne Note");
            assertThat(BenotungAnzeige.von(text).erklaerung()).isEqualTo(
                    "Du bekommst nur „bestanden“ oder „nicht bestanden“. Das fließt nicht in deine Gesamtnote ein.");
        }
    }

    @Test
    void unbekannterTextBleibtGekuerztStehenMitDerErklaerungAusDemHandbuch() {
        BenotungAnzeige.Anzeige kurz = BenotungAnzeige.von("Siehe Anlage zur Prüfungsordnung");
        assertThat(kurz.art()).isEqualTo(BenotungAnzeige.Art.UNBEKANNT);
        assertThat(kurz.kurz()).isEqualTo("Siehe Anlage zur Prüfungsordnung");
        assertThat(kurz.erklaerung()).isEqualTo("So steht es im Modulhandbuch.");

        String lang = "Die Bewertung erfolgt nach einem Verfahren, das in der Anlage zur Prüfungsordnung genau beschrieben wird.";
        BenotungAnzeige.Anzeige gekuerzt = BenotungAnzeige.von(lang);
        assertThat(gekuerzt.kurz()).hasSizeLessThanOrEqualTo(BenotungAnzeige.MAX_ZEICHEN + 1).endsWith("…");
        assertThat(lang).startsWith(gekuerzt.kurz().substring(0, gekuerzt.kurz().length() - 1));
    }

    @Test
    void leerOderNullGibtKeineAnzeige() {
        assertThat(BenotungAnzeige.von(null)).isNull();
        assertThat(BenotungAnzeige.von("   ")).isNull();
    }

    @Test
    void alleErklaerungstexteSindEinfachVollstaendigUndOhneAuslassung() {
        for (ModulFeld feld : ModulFeld.values()) {
            String text = ModulInfoText.erklaerung(feld);
            if (feld == ModulFeld.KUERZEL) {
                assertThat(text).isNull();
                continue;
            }
            assertThat(text).as(feld.name()).isNotBlank().endsWith(".").doesNotContain("…").doesNotContain("...").doesNotContain("{LP}");
            assertThat(text.length()).as(feld.name()).isLessThan(260);
        }
        assertThat(ModulInfoText.erklaerung(ModulFeld.UEBUNGS_CP)).contains("LP");
        assertThat(ModulInfoText.EMPFOHLENES_SEMESTER).endsWith(".");
    }
}
