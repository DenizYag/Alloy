package de.studienplaner.service;

import de.studienplaner.model.Semesterlage;
import de.studienplaner.service.ImportAbgleich.Art;
import de.studienplaner.service.LeistungskontoErgebnis.Bereich;
import de.studienplaner.service.LeistungskontoErgebnis.Modul;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Erfundene Daten: Konto und Handbuch werden direkt als Modelle gebaut. */
class ImportAbgleichTest {

    private static HandbuchModul hm(String kuerzel, String titel, HandbuchModul.Typ typ, String cp) {
        return new HandbuchModul(kuerzel, titel, typ, null, new BigDecimal(cp), null, null, null, "Keine", List.of(), false,
                null, null, null, null, null, null, Semesterlage.UNBEKANNT, false, Map.of(), 3);
    }

    private static Modul km(String kuerzel, String titel, String cp, String status) {
        return new Modul(kuerzel, titel, false, cp == null ? null : new BigDecimal(cp), null, false, status, 5);
    }

    private static Bereich bereich(String name, Modul... module) {
        return new Bereich(name, new BigDecimal("12"), null, "Offen", List.of(module), 2);
    }

    private static LeistungskontoErgebnis konto(Bereich... bereiche) {
        return new LeistungskontoErgebnis("Beispielkunde", List.of(bereiche), null, null, null, List.of());
    }

    private static HandbuchErgebnis handbuch(HandbuchModul... module) {
        return new HandbuchErgebnis("Bachelor Beispielkunde", "01.01.2030", true, List.of(module), List.of());
    }

    @Test
    void trefferUeberDasNormalisierteKuerzel() {
        var e = ImportAbgleich.abgleichen(
                konto(bereich("Grundlagen", km("QQ-AB 1(J)", "Alpha", "6", "Bestanden"), km("qq-cd/2", "Beta", null, "Offen"))),
                handbuch(hm("QQ-AB1", "Alpha", HandbuchModul.Typ.PFLICHT, "6"), hm("QQ-CD", "Beta", HandbuchModul.Typ.PFLICHT, "6")));

        assertThat(e.eintraege()).extracting(ImportAbgleich.Eintrag::art).containsOnly(Art.TREFFER);
        assertThat(e.eintraege().get(0).handbuch().kuerzel()).isEqualTo("QQ-AB1");
        assertThat(e.nurImHandbuch()).isEmpty();
        assertThat(e.warnungen()).isEmpty();
    }

    @Test
    void schluesselRegeln() {
        assertThat(ImportAbgleich.schluessel("QQ-WI1(J)")).isEqualTo(ImportAbgleich.schluessel("QQ-WI 1"));
        assertThat(ImportAbgleich.schluessel("Inf-SE 1")).isEqualTo(ImportAbgleich.schluessel("Inf-SE1"));
        assertThat(ImportAbgleich.schluessel("Inf-Proj/1")).isEqualTo(ImportAbgleich.schluessel("Inf-Proj"));
        assertThat(ImportAbgleich.schluessel("XY-Inf/DM")).isNotEqualTo(ImportAbgleich.schluessel("XY-Inf"));
        assertThat(ImportAbgleich.schluessel("  ")).isNull();
        assertThat(ImportAbgleich.schluessel(null)).isNull();
    }

    @Test
    void keinTrefferIstEineWarnungAberDasHandbuchModulBleibtUebrig() {
        var e = ImportAbgleich.abgleichen(konto(bereich("Grundlagen", km("QQ-XX", "Unbekannt", "3", "Bestanden"))),
                handbuch(hm("QQ-WP", "Wahl", HandbuchModul.Typ.WAHLPFLICHT, "6"), hm("QQ-PF", "Pflicht", HandbuchModul.Typ.PFLICHT, "6")));

        assertThat(e.eintraege().get(0).art()).isEqualTo(Art.NICHT_IM_HANDBUCH);
        assertThat(e.eintraege().get(0).hatTreffer()).isFalse();
        assertThat(e.nurImHandbuch()).extracting(HandbuchModul::kuerzel).containsExactly("QQ-WP", "QQ-PF");
        assertThat(e.warnungen()).extracting(ImportWarnung::text).anyMatch(t -> t.contains("QQ-XX") && t.contains("nicht im Handbuch"));
        assertThat(e.warnungen()).noneMatch(t -> t.text().contains("QQ-PF")); // ein Pflichtmodul nur im Handbuch wird angelegt, ohne Hinweis
        // Ein fehlendes Wahlpflichtmodul ist der Normalfall.
        assertThat(e.warnungen()).noneMatch(t -> t.text().contains("QQ-WP"));
    }

    @Test
    void freierWahlbereichStehtNichtImHandbuchUndIstKeineWarnung() {
        var e = ImportAbgleich.abgleichen(
                konto(bereich("Freier Wahlbereich", km("FF-1", "Fremdes Fach", "3", "Bestanden"), km(null, "Ohne Kürzel", "3", "Offen")),
                        bereich("Wahlpflichtbereich", km("QQ-ZZ", "Nirgends", null, "Offen"))),
                handbuch(hm("QQ-A", "A", HandbuchModul.Typ.WAHLPFLICHT, "6")));

        assertThat(e.eintraege()).extracting(ImportAbgleich.Eintrag::art)
                .containsExactly(Art.FREIER_WAHLBEREICH, Art.FREIER_WAHLBEREICH, Art.NICHT_IM_HANDBUCH);
        assertThat(e.warnungen()).hasSize(1);
        assertThat(e.warnungen().get(0).text()).contains("QQ-ZZ");
    }

    @Test
    void ohneKuerzelAnerkennungUndKuerzelUeberDenTitel() {
        var e = ImportAbgleich.abgleichen(
                konto(bereich("Grundlagen", km(null, "Ohne Kürzel", "3", "Offen"), km("QQ-ANE", "Etwas", "3", "Anerkannt"),
                        km("QQ-ALT", "Gamma Grundlagen", "6", "Offen"))),
                handbuch(hm("QQ-NEU", "Gamma  Grundlagen", HandbuchModul.Typ.PFLICHT, "6")));

        assertThat(e.eintraege()).extracting(ImportAbgleich.Eintrag::art)
                .containsExactly(Art.OHNE_KUERZEL, Art.ANERKENNUNG, Art.TREFFER_UEBER_TITEL);
        assertThat(e.eintraege().get(2).handbuch().kuerzel()).isEqualTo("QQ-NEU");
        assertThat(e.warnungen()).extracting(ImportWarnung::text).anyMatch(t -> t.contains("kein Kürzel"))
                .anyMatch(t -> t.contains("über den Titel") && t.contains("QQ-NEU"));
        assertThat(e.warnungen()).noneMatch(t -> t.text().contains("QQ-ANE"));
    }

    @Test
    void doppelteKuerzelUndAbweichendeTitelUndPunkte() {
        var e = ImportAbgleich.abgleichen(
                konto(bereich("Grundlagen", km("QQ-A", "Anderer Name", "3", "Bestanden"), km("qq-a", "Anderer Name", "3", "Offen"))),
                handbuch(hm("QQ-A", "Richtiger Name", HandbuchModul.Typ.PFLICHT, "6")));

        assertThat(e.warnungen()).extracting(ImportWarnung::text)
                .anyMatch(t -> t.contains("mehrfach"))
                .anyMatch(t -> t.contains("Anderer Name") && t.contains("Richtiger Name"))
                .anyMatch(t -> t.contains("3 ") && t.contains("6 ") && t.contains("Handbuch"));
        assertThat(e.eintraege()).allMatch(ImportAbgleich.Eintrag::hatTreffer);
    }

    @Test
    void anderesHandbuchIstEineWarnungUndLeereEingabenGehen() {
        var anders = ImportAbgleich.abgleichen(konto(), new HandbuchErgebnis("Master Ganz Anderes", null, false, List.of(), List.of()));
        assertThat(anders.warnungen()).extracting(ImportWarnung::text).anyMatch(t -> t.contains("anderen Studiengang"));

        var leer = ImportAbgleich.abgleichen(konto(), handbuch());
        assertThat(leer.eintraege()).isEmpty();
        assertThat(leer.nurImHandbuch()).isEmpty();
    }

    @Test
    void ohneHandbuchGibtEsKeineTrefferUndKeineWarnungen() {
        var e = ImportAbgleich.abgleichen(konto(bereich("Grundlagen", km("QQ-A", "A", "3", "Bestanden"))), null);

        assertThat(e.eintraege()).extracting(ImportAbgleich.Eintrag::art).containsExactly(Art.NICHT_IM_HANDBUCH);
        assertThat(e.warnungen()).isEmpty();
    }
}
