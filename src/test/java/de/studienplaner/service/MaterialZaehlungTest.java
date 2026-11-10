package de.studienplaner.service;

import de.studienplaner.model.KalenderArt;
import de.studienplaner.model.KalenderTyp;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Material im Fortschritt: ein Stück zählt einmal, mit der Dauer einer Lerneinheit; die Arbeits-Einheit zählt nie zusätzlich (erfundene Daten). */
class MaterialZaehlungTest {

    private static final LocalDate HEUTE = LocalDate.of(2026, 11, 9);
    private static final int EINHEIT = 120;

    private static KalenderTermin stueck(long id, KalenderArt art, String titel, String modul, LocalDate frei, LocalDate faellig, boolean erledigt) {
        return new KalenderTermin(id, titel, art, art.getAnzeigename(), KalenderTyp.WOECHENTLICHE_AUFGABE, modul, null, frei.atTime(10, 0),
                faellig.atTime(10, 0), true, null, "", null, erledigt, null);
    }

    private static KalenderTermin einheit(long id, String titel, String modul, LocalDate tag, int stunde, boolean erledigt) {
        LocalDateTime start = tag.atTime(stunde, 0);
        return new KalenderTermin(id, titel, KalenderArt.LERNEINHEIT, "Lerneinheit", KalenderTyp.FESTER_TERMIN, modul, null, start, start.plusMinutes(EINHEIT),
                false, null, "", null, erledigt, null);
    }

    private static MaterialZaehlung.Minuten zaehle(List<KalenderTermin> termine, String modul) {
        return MaterialZaehlung.zaehle(termine, modul, HEUTE, tag -> !tag.isBefore(LocalDate.of(2026, 10, 1)) && !tag.isAfter(LocalDate.of(2027, 3, 31)), EINHEIT);
    }

    @Test
    void einAbgehaktesStueckZaehltEineEinheitAuchOhneArbeitsEinheit() {
        List<KalenderTermin> termine = List.of(
                stueck(1, KalenderArt.UEBUNGSBLATT, "Blatt 1", "Beispielmodul Alpha", HEUTE.minusDays(10), HEUTE.minusDays(3), true),
                stueck(2, KalenderArt.FOLIEN, "Folien 1", "Beispielmodul Alpha", HEUTE.minusDays(5), HEUTE.plusDays(2), true),
                stueck(3, KalenderArt.FOLIEN, "Skript 1", "Beispielmodul Alpha", HEUTE.minusDays(5), HEUTE.plusDays(2), false),
                stueck(4, KalenderArt.FOLIEN, "Folien 1", "Beispielmodul Beta", HEUTE.minusDays(5), HEUTE.plusDays(2), true));

        MaterialZaehlung.Minuten alpha = zaehle(termine, "Beispielmodul Alpha");

        assertThat(alpha.erledigt()).as("zwei abgehakte Stücke").isEqualTo(2 * EINHEIT);
        assertThat(alpha.faellig()).as("nur Blatt 1 ist vor heute fällig").isEqualTo(EINHEIT);
        assertThat(zaehle(termine, "Beispielmodul Beta").erledigt()).as("das andere Modul zählt für sich").isEqualTo(EINHEIT);
    }

    @Test
    void dieArbeitsEinheitZaehltNieZusaetzlichUndEinHakenAnEinemVonBeidenReicht() {
        List<KalenderTermin> termine = List.of(
                stueck(1, KalenderArt.UEBUNGSBLATT, "Blatt 1", "Beispielmodul Alpha", HEUTE.minusDays(10), HEUTE.minusDays(3), false),
                einheit(10, "Blatt 1 bearbeiten", "Beispielmodul Alpha", HEUTE.minusDays(6), 9, true),
                stueck(2, KalenderArt.FOLIEN, "Folien 2", "Beispielmodul Alpha", HEUTE.minusDays(5), HEUTE.plusDays(2), true),
                einheit(11, "Folien 2 durcharbeiten", "Beispielmodul Alpha", HEUTE.minusDays(1), 9, true),
                einheit(12, "Freie Wiederholung", "Beispielmodul Alpha", HEUTE.minusDays(2), 9, true));

        MaterialZaehlung.Minuten m = zaehle(termine, "Beispielmodul Alpha");

        assertThat(m.erledigt()).as("Blatt 1 (über die Einheit), Folien 2 (beide abgehakt, einmal), freie Einheit").isEqualTo(3 * EINHEIT);
        assertThat(MaterialZaehlung.stuecke(termine, "Beispielmodul Alpha")).extracting(s -> s.arbeit() != null).containsExactly(true, true);
    }

    @Test
    void eineEinheitOhneStueckZaehltAlsFreieLerneinheitUndDasSemesterBegrenzt() {
        List<KalenderTermin> termine = List.of(
                einheit(10, "Blatt 9 bearbeiten", "Beispielmodul Alpha", HEUTE.minusDays(6), 9, true), // kein Stück dazu
                stueck(1, KalenderArt.UEBUNGSBLATT, "Blatt 1", "Beispielmodul Alpha", LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 8), true), // vor dem Semester
                stueck(2, KalenderArt.UEBUNGSBLATT, "Blatt 2", "Beispielmodul Alpha", HEUTE.minusDays(9), HEUTE.minusDays(2), true));

        MaterialZaehlung.Minuten m = zaehle(termine, "Beispielmodul Alpha");

        assertThat(m.erledigt()).as("freie Einheit plus Blatt 2; Blatt 1 liegt vor dem Semester").isEqualTo(2 * EINHEIT);
        assertThat(m.faellig()).isEqualTo(2 * EINHEIT);
    }

    @Test
    void dieTitelZuordnungKenntBeideEndungen() {
        assertThat(MaterialplanText.arbeitTitel("Folien 3", false)).isEqualTo("Folien 3 durcharbeiten");
        assertThat(MaterialplanText.arbeitTitel("Blatt 4", true)).isEqualTo("Blatt 4 bearbeiten");
        assertThat(MaterialplanText.stueckTitel("Praktikum 2 durcharbeiten")).contains("Praktikum 2");
        assertThat(MaterialplanText.stueckTitel("Blatt 4 bearbeiten")).contains("Blatt 4");
        assertThat(MaterialplanText.stueckTitel("Wiederholung")).isEmpty();
        assertThat(MaterialplanText.stueckTitel(" bearbeiten")).isEmpty();
        assertThat(MaterialplanText.stueckTitel(null)).isEmpty();
    }
}
