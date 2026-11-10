package de.studienplaner.service;

import de.studienplaner.service.TippText.Tipp;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/** B7: die neue Tipp-Liste (60 bis 80 Tipps, höchstens 110 Zeichen, je ein Link zur Stelle, feste IDs, Handlung und Abdeckung der Funktionen). */
class TippListeTest {

    @Test
    void esGibtZwischenSechzigUndAchtzigTippsOhneDuplikate() {
        assertThat(TippText.ALLE.size()).isBetween(60, 80);
        assertThat(new HashSet<>(TippText.ALLE.stream().map(Tipp::text).map(t -> t.toLowerCase(Locale.GERMAN)).toList())).hasSameSizeAs(TippText.ALLE);
    }

    @Test
    void keinTippIstLaengerAlsHundertzehnZeichen() {
        assertThat(TippText.MAX_ZEICHEN).isEqualTo(110);
        assertThat(TippText.ALLE).allSatisfy(t -> assertThat(t.text().length()).as(t.id() + ": " + t.text()).isLessThanOrEqualTo(110));
    }

    @Test
    void jederTippHatGenauEinenLinkZurStelle() {
        assertThat(TippText.ALLE).allSatisfy(t -> {
            assertThat(t.hatLink()).as(t.id()).isTrue();
            assertThat(t.teile().stream().filter(TippText.Teil::istLink).count()).as(t.id() + ": genau ein Link").isEqualTo(1);
        });
    }

    @Test
    void jederTippHatEineEindeutigeIdUndLaesstSichDamitFinden() {
        Set<String> ids = TippText.ALLE.stream().map(Tipp::id).collect(Collectors.toSet());
        assertThat(ids).hasSameSizeAs(TippText.ALLE);
        assertThat(TippText.ALLE).allSatisfy(t -> {
            assertThat(t.id()).matches("[A-Z][A-Z_]+");
            assertThat(TippText.nachId(t.id())).contains(t);
        });
        assertThat(TippText.nachId("GIBT_ES_NICHT")).isEmpty();
    }

    @Test
    void jederTippNenntEineHandlungUndKeineBlosseTatsache() {
        List<String> keineHandlung = List.of("Das ", "Die ", "Der ", "Ein ", "Eine ", "Jede ", "Jeder ", "Jedes ", "Hier ", "Im ", "Am ", "Beim ");
        assertThat(TippText.ALLE).allSatisfy(t -> {
            assertThat(keineHandlung.stream().anyMatch(t.text()::startsWith)).as(t.id() + " beginnt mit einer Tatsache: " + t.text()).isFalse();
            assertThat(t.text()).as(t.id()).doesNotContain("Jede Gegenmaßnahme").doesNotContain("blätterst du");
        });
    }

    private static boolean enthaelt(String teil) {
        return TippText.ALLE.stream().anyMatch(t -> t.text().toLowerCase(Locale.GERMAN).contains(teil.toLowerCase(Locale.GERMAN)));
    }

    @Test
    void dieNeuenFunktionenHabenTipps() {
        // Profil-Formular, Optionen (Zwischenspeichern, Datenordner), Lage-Dialog, Fehlerblasen, Spalte Lernplan, Neuladen, B1 bis B6
        for (String stichwort : List.of("Gesamtpunkte", "Zwischenspeichern", "Datenordner", "Lage-Dialog", "Blase", "Spalte Lernplan", "lädt sie neu",
                "Sicherung", "SQL-Export", "zweiter Start", "Doppelte Versuche", "Weisheit", "Bilanz", "Materialplan", "Überfälliges nachholen", "ziehe im Wochenplan")) {
            assertThat(enthaelt(stichwort)).as("kein Tipp zu: " + stichwort).isTrue();
        }
        for (String id : List.of("PROFIL_PUNKTE", "PROFIL_LAGE", "OPTION_ZWISCHEN", "OPTION_DATENORDNER", "ALLE_BLASE", "KLAUSUR_LERNPLAN", "ALLE_NEULADEN",
                "ALLE_SICHERUNG", "KLAUSUR_DOPPELT", "MENUE_WEISHEIT", "KLAUSUR_BILANZ", "MODUL_MATERIAL", "LERN_VORSCHAU", "LERN_ZIEHEN")) {
            assertThat(TippText.nachId(id)).as(id).isPresent();
        }
    }

    @Test
    void mindestensDreiTippsJeSeiteUndFuenfUeberall() {
        for (Navigationsziel seite : Navigationsziel.values()) {
            if (seite.istGebaut()) {
                assertThat(TippText.ALLE.stream().filter(t -> t.seite() == seite).count()).as(seite.name()).isGreaterThanOrEqualTo(3);
            }
        }
        assertThat(TippText.ALLE.stream().filter(t -> t.seite() == null).count()).isGreaterThanOrEqualTo(5);
    }

    @Test
    void dieTippsNenneNiePunktwoerterUndKeineNochNichtGebautenFunktionen() {
        assertThat(TippText.ALLE).allSatisfy(t -> assertThat(t.text()).doesNotContain("Semester-Planer").doesNotContain("Semesterplaner").doesNotContain("…"));
    }
}
