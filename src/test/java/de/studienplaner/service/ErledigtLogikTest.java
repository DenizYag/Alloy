package de.studienplaner.service;

import de.studienplaner.model.KalenderArt;
import de.studienplaner.model.KalenderTyp;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Erledigt-Haken, Überfällig, Sortierung in "Anstehend" und "Mein Tag" (reine Logik, ohne Datenbank).
 * Jetzt ist Donnerstag, 15.10.2026, 12:00 Uhr.
 */
class ErledigtLogikTest {

    private static final LocalDateTime JETZT = LocalDateTime.of(2026, 10, 15, 12, 0);

    private static KalenderTermin frist(long id, String titel, LocalDateTime ende, boolean erledigt) {
        return new KalenderTermin(id, titel, KalenderArt.HAUSARBEIT, "Hausarbeit", KalenderTyp.EINMALIGE_FRIST, null,
                null, ende, ende, true, id, "Frist").mitErledigt(erledigt);
    }

    private static KalenderTermin fest(long id, String titel, LocalDateTime start) {
        return new KalenderTermin(id, titel, KalenderArt.UEBUNG, "Übung", KalenderTyp.FESTER_TERMIN, null, null, start,
                start.plusHours(1), false, id, "Zeit");
    }

    /** Ein Vorkommen einer Serie (wöchentliche Aufgabe mit Frist), Beginn montags 08:00, Frist sonntags 23:59. */
    private static KalenderTermin woche(long id, LocalDate montag, boolean erledigt) {
        return new KalenderTermin(id, "Blatt", KalenderArt.UEBUNGSBLATT, "Übungsblatt",
                KalenderTyp.WOECHENTLICHE_AUFGABE, null, null, montag.atTime(8, 0), montag.plusDays(6).atTime(23, 59),
                true, id, "ab 08:00").mitErledigt(erledigt);
    }

    // ---------- erledigt je Vorkommen einer Serie ----------

    @Test
    void erledigtGiltNurFuerDasEineVorkommenDerSerie() {
        KalenderTermin erste = woche(7, LocalDate.of(2026, 10, 12), true);
        KalenderTermin zweite = woche(7, LocalDate.of(2026, 10, 19), false);
        assertThat(erste.abgehakt()).isTrue();
        assertThat(zweite.abgehakt()).isFalse();
        // Die Schlüssel unterscheiden sich im Beginn; derselbe Eintrag, aber ein anderes Vorkommen.
        assertThat(erste.schluessel()).isNotEqualTo(zweite.schluessel());
        assertThat(erste.schluessel()).isEqualTo(7 + "|" + LocalDateTime.of(2026, 10, 12, 8, 0));
    }

    @Test
    void festeTermineUndKlausurenHabenKeinenErledigtHaken() {
        assertThat(fest(1, "Übung", JETZT.plusDays(1)).hatErledigtHaken()).isFalse();
        assertThat(fest(1, "Übung", JETZT.plusDays(1)).mitErledigt(true).abgehakt()).isFalse();
        assertThat(frist(2, "Abgabe", JETZT.plusDays(3), false).hatErledigtHaken()).isTrue();
    }

    @Test
    void umschaltenIstEineReineZustandsaenderung() {
        KalenderTermin offen = frist(2, "Abgabe", JETZT.plusDays(3), false);
        assertThat(offen.mitErledigt(true).abgehakt()).isTrue();
        assertThat(offen.mitErledigt(true).mitErledigt(true).abgehakt()).isTrue(); // idempotent
        assertThat(offen.mitErledigt(true).mitErledigt(false).abgehakt()).isFalse();
    }

    // ---------- Überfällig ----------

    @Test
    void offenUndUeberfaelligHatDieStufeUeberfaelligErledigtKeine() {
        KalenderTermin vorbei = frist(2, "Abgabe", JETZT.minusDays(2), false);
        assertThat(FristDringlichkeit.von(vorbei, JETZT).stufe()).isEqualTo(FristDringlichkeit.Stufe.UEBERFAELLIG);
        assertThat(FristDringlichkeit.von(vorbei.mitErledigt(true), JETZT)).isNull();
    }

    // ---------- Sortierung in "Anstehend" ----------

    @Test
    void ueberfaelligeStehenInAnstehendGanzObenDavonDieAelteste() {
        KalenderTermin vorgestern = frist(2, "Vorgestern fällig", JETZT.minusDays(2), false);
        KalenderTermin gestern = frist(3, "Gestern fällig", JETZT.minusDays(1), false);
        KalenderTermin vormittag = fest(4, "Vorlesung", JETZT.plusDays(1).withHour(9));
        KalenderTermin heuteAbend = frist(5, "Heute Abend", JETZT.withHour(23).withMinute(59), false);
        List<TagesZeilen.TagesZeile> liste = TagesZeilen.anstehend(List.of(vormittag, heuteAbend, gestern, vorgestern),
                JETZT, 30, 20);
        assertThat(liste).extracting(TagesZeilen.TagesZeile::titel)
                .containsExactly("Vorgestern fällig", "Gestern fällig", "Heute Abend", "Vorlesung");
    }

    @Test
    void erledigteBleibenInAnstehendAnIhrerStelleBisIhreFristVorbeiIst() {
        KalenderTermin erledigtVorbei = frist(2, "Erledigt und vorbei", JETZT.minusDays(1), true);
        KalenderTermin erledigtBald = frist(3, "Erledigt und bald", JETZT.plusDays(1), true);
        KalenderTermin offen = frist(4, "Offen", JETZT.plusDays(2), false);
        List<TagesZeilen.TagesZeile> liste = TagesZeilen.anstehend(List.of(erledigtVorbei, erledigtBald, offen), JETZT,
                30, 20);
        // Der erledigte Eintrag steht noch an (an seiner Stelle, nach Zeit); der vergangene ist weg, nicht überfällig.
        assertThat(liste).extracting(TagesZeilen.TagesZeile::titel).containsExactly("Erledigt und bald", "Offen");
        assertThat(liste.get(0).abgehakt()).isTrue();
    }

    @Test
    void umschaltenAendertDieReihenfolgeNicht() {
        KalenderTermin a = frist(2, "A", JETZT.plusDays(2), false);
        KalenderTermin b = frist(3, "B", JETZT.plusDays(3), false);
        List<TagesZeilen.TagesZeile> vorher = TagesZeilen.anstehend(List.of(a, b), JETZT, 30, 20);
        List<TagesZeilen.TagesZeile> nachher = TagesZeilen.anstehend(List.of(a.mitErledigt(true), b), JETZT, 30, 20);
        assertThat(nachher).extracting(TagesZeilen.TagesZeile::titel)
                .containsExactlyElementsOf(vorher.stream().map(TagesZeilen.TagesZeile::titel).toList());
        // Die einzelne Zeile lässt sich neu zeichnen, ohne dass sich etwas anderes ändert.
        TagesZeilen.TagesZeile ersetzt = vorher.get(0).mitErledigt(true);
        assertThat(ersetzt.abgehakt()).isTrue();
        assertThat(ersetzt.titel()).isEqualTo(vorher.get(0).titel());
    }

    @Test
    void sehrAlteUeberfaelligeFehlenInAnstehend() {
        KalenderTermin alt = frist(2, "Uralt", JETZT.minusDays(TagesZeilen.UEBERFAELLIG_RUECKBLICK_TAGE + 5), false);
        assertThat(TagesZeilen.anstehend(List.of(alt), JETZT, 30, 20)).isEmpty();
    }

    @Test
    void dasLimitGiltInsgesamtUndUeberfaelligeKommenZuerst() {
        KalenderTermin vorbei = frist(2, "Vorbei", JETZT.minusDays(1), false);
        KalenderTermin spaeter = frist(3, "Später", JETZT.plusDays(5), false);
        List<TagesZeilen.TagesZeile> liste = TagesZeilen.anstehend(List.of(spaeter, vorbei), JETZT, 30, 1);
        assertThat(liste).extracting(TagesZeilen.TagesZeile::titel).containsExactly("Vorbei");
    }

    // ---------- Ausblenden und Reihenfolge in Tag, Aufgabenbereich, "Mein Tag" ----------

    @Test
    void erledigteBleibenInDerTagesListeSichtbarUndAnIhrerStelle() {
        LocalDate tag = LocalDate.of(2026, 10, 16);
        KalenderTermin erledigt = frist(2, "Erledigt", tag.atTime(9, 0), true);
        KalenderTermin offen = frist(3, "Offen", tag.atTime(23, 0), false);
        KalenderTermin fest = fest(4, "Übung", tag.atTime(14, 0));
        List<TagesZeilen.TagesZeile> liste = TagesZeilen.fuerTag(List.of(erledigt, offen, fest), tag, JETZT);
        // Offen ist dringend (morgen) und steht oben; danach nach Uhrzeit, unabhängig vom Erledigt-Status.
        assertThat(liste).extracting(TagesZeilen.TagesZeile::titel).containsExactly("Offen", "Erledigt", "Übung");
        assertThat(liste.get(1).abgehakt()).isTrue();
    }

    @Test
    void imAufgabenbereichZaehltNurDieZeitNichtDerErledigtStatus() {
        LocalDate tag = LocalDate.of(2026, 10, 16);
        KalenderTermin erledigt = frist(2, "Früh erledigt", tag.atTime(8, 0), true);
        KalenderTermin offen = frist(3, "Spät offen", tag.atTime(20, 0), false);
        List<AufgabenTeile.Teil> teile = AufgabenTeile.teileImZeitraum(List.of(erledigt, offen), tag, tag);
        assertThat(teile).extracting(t -> t.termin().titel()).containsExactly("Früh erledigt", "Spät offen");
    }

    @Test
    void tooltipNenntErledigtUndArbeitsangaben() {
        KalenderTermin erledigt = frist(2, "Abgabe", JETZT.plusDays(1), true);
        assertThat(KalenderText.tooltip(erledigt, null)).contains("Erledigt");
        assertThat(KalenderText.tooltip(frist(2, "Abgabe", JETZT.plusDays(1), false), null))
                .doesNotContain("Erledigt");
    }
}
