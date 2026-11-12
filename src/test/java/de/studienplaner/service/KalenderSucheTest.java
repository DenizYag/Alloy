package de.studienplaner.service;

import de.studienplaner.model.KalenderArt;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Die Kalender-Suche (reine Logik): ohne Groß- und Kleinschreibung, Felder, Reihenfolge nach Tagen, Grenze von 300 Treffern, Tempo. Erfundene Einträge. */
class KalenderSucheTest {

    private static KalenderTermin termin(long id, String titel, KalenderArt art, String modul, String ort, LocalDateTime start) {
        return new KalenderTermin(id, titel, art, art.getAnzeigename(), art.getTyp(), modul, ort, start, start.plusHours(1), false, null, "", null, false, null);
    }

    private static final Map<String, String> KUERZEL = Map.of("Beispielmodul Alpha", "BMA");

    @Test
    void siehtNichtAufGrossUndKleinschreibungUndFindetInTitelModulKuerzelOrtUndArt() {
        List<KalenderTermin> termine = List.of(
                termin(1, "Blatt 3 loesen", KalenderArt.LERNEINHEIT, "Beispielmodul Alpha", null, LocalDateTime.of(2027, 1, 5, 9, 0)),
                termin(2, "Sprechstunde", KalenderArt.SONSTIGES_TERMIN, null, "Raum Zebra", LocalDateTime.of(2027, 1, 6, 9, 0)),
                termin(3, "Andere Sache", KalenderArt.ARBEIT, null, null, LocalDateTime.of(2027, 1, 7, 9, 0)));

        assertThat(KalenderSuche.suche(termine, "BLATT", KUERZEL).treffer()).as("Titel").isEqualTo(1);
        assertThat(KalenderSuche.suche(termine, "beispielmodul", KUERZEL).treffer()).as("Modul").isEqualTo(1);
        assertThat(KalenderSuche.suche(termine, "bma", KUERZEL).treffer()).as("Kürzel").isEqualTo(1);
        assertThat(KalenderSuche.suche(termine, "zebra", KUERZEL).treffer()).as("Ort").isEqualTo(1);
        assertThat(KalenderSuche.suche(termine, "arbeit", KUERZEL).treffer()).as("Art").isEqualTo(1);
        assertThat(KalenderSuche.suche(termine, "  blatt ", KUERZEL).treffer()).as("Leerzeichen am Rand zählen nicht").isEqualTo(1);
        assertThat(KalenderSuche.suche(termine, "", KUERZEL).leer()).isTrue();
        assertThat(KalenderSuche.suche(termine, "gibtesnicht", KUERZEL).leer()).isTrue();
    }

    @Test
    void trefferKommenNachTagenGetrenntAufsteigendMitVergangenemUndKommendem() {
        List<KalenderTermin> termine = List.of(
                termin(1, "Test spät", KalenderArt.SONSTIGES_TERMIN, null, null, LocalDateTime.of(2027, 3, 1, 9, 0)),
                termin(2, "Test früh", KalenderArt.SONSTIGES_TERMIN, null, null, LocalDateTime.of(2026, 1, 1, 15, 0)),
                termin(3, "Test morgens", KalenderArt.SONSTIGES_TERMIN, null, null, LocalDateTime.of(2026, 1, 1, 8, 0)));

        KalenderSuche.Ergebnis e = KalenderSuche.suche(termine, "test", Map.of());

        assertThat(e.tage()).extracting(KalenderSuche.Tag::datum).containsExactly(LocalDate.of(2026, 1, 1), LocalDate.of(2027, 3, 1));
        assertThat(e.tage().get(0).termine()).extracting(KalenderTermin::titel).containsExactly("Test morgens", "Test früh");
        assertThat(e.gekuerzt()).isFalse();
        assertThat(KalenderText.sucheTag(LocalDate.of(2027, 3, 1))).isEqualTo("Mo 01.03.2027");
    }

    @Test
    void hoechstensDreihundertTrefferDannEinHinweis() {
        List<KalenderTermin> termine = new ArrayList<>();
        for (int i = 0; i < 450; i++) {
            termine.add(termin(i, "Treffer " + i, KalenderArt.SONSTIGES_TERMIN, null, null, LocalDateTime.of(2027, 1, 1, 8, 0).plusHours(i)));
        }

        KalenderSuche.Ergebnis e = KalenderSuche.suche(termine, "treffer", Map.of());

        assertThat(e.treffer()).isEqualTo(300);
        assertThat(e.gekuerzt()).isTrue();
        assertThat(KalenderText.sucheGekuerzt(KalenderSuche.HOECHSTENS)).contains("300").doesNotContain("…");
        assertThat(KalenderText.SUCHE_KEIN_TREFFER).isEqualTo("Keine Einträge gefunden.");
    }

    @Test
    void fuenftausendEintraegeInUnterHundertMillisekunden() {
        List<KalenderTermin> termine = new ArrayList<>();
        for (int i = 0; i < 5000; i++) {
            termine.add(termin(i, "Eintrag Nummer " + i, i % 3 == 0 ? KalenderArt.LERNEINHEIT : KalenderArt.ARBEIT, "Beispielmodul Alpha", "Raum " + i,
                    LocalDateTime.of(2026, 1, 1, 8, 0).plusHours(i)));
        }
        KalenderSuche.suche(termine, "wärmen", KUERZEL); // die JVM aufwärmen
        long start = System.nanoTime();
        KalenderSuche.suche(termine, "nummer 4999", KUERZEL);
        long ms = (System.nanoTime() - start) / 1_000_000;

        assertThat(ms).as("Dauer in ms").isLessThan(100);
    }
}
