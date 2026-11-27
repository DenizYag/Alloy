package de.studienplaner.service;

import de.studienplaner.model.ArbeitStatus;
import de.studienplaner.model.KalenderArt;
import de.studienplaner.model.KalenderTyp;
import de.studienplaner.model.Versuchsergebnis;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class ErinnerungenTest {

    private static final LocalDateTime JETZT = LocalDateTime.of(2026, 11, 27, 9, 0);

    private static KalenderTermin klausur(long versuch, LocalDateTime start, Versuchsergebnis ergebnis) {
        return new KalenderTermin(null, "Klausur", KalenderArt.KLAUSUR, "Klausur", KalenderTyp.FESTER_TERMIN, "Analysis I", null, start,
                start.plusHours(2), false, null, "", new KalenderTermin.KlausurInfo(versuch, "", 1, 3, ergebnis, false));
    }

    private static KalenderTermin frist(long id, LocalDateTime ende, boolean erledigt) {
        return new KalenderTermin(id, "Blatt 5", KalenderArt.UEBUNGSBLATT, "Übungsblatt", KalenderTyp.WOECHENTLICHE_AUFGABE, "Analysis I", null,
                ende.minusDays(7), ende, true, null, "", null, erledigt, null);
    }

    private static KalenderTermin einsatz(long id, LocalDate tag, ArbeitStatus status) {
        return new KalenderTermin(id, "", KalenderArt.ARBEIT, "Arbeit", KalenderTyp.FESTER_TERMIN, null, null, tag.atTime(10, 0), tag.atTime(14, 0),
                false, null, "", null, false, new ArbeitInfo(1L, "Café", false, status));
    }

    @Test
    void klausurInDreiTagenUndMorgenFristMorgenUndEinsaetzeVonGestern() {
        List<KalenderTermin> termine = List.of(
                klausur(1, JETZT.plusDays(3).withHour(10), Versuchsergebnis.GEPLANT),
                klausur(2, JETZT.plusDays(1).withHour(10), Versuchsergebnis.GEPLANT),
                klausur(3, JETZT.plusDays(2).withHour(10), Versuchsergebnis.GEPLANT), // in 2 Tagen: nichts
                klausur(4, JETZT.plusDays(1).withHour(10), Versuchsergebnis.BESTANDEN), // nicht geplant: nichts
                frist(10, JETZT.plusDays(1).withHour(23), false),
                frist(11, JETZT.plusDays(1).withHour(23), true), // erledigt: nichts
                einsatz(20, JETZT.toLocalDate().minusDays(1), ArbeitStatus.GEPLANT),
                einsatz(21, JETZT.toLocalDate().minusDays(1), ArbeitStatus.GEPLANT),
                einsatz(22, JETZT.toLocalDate().minusDays(1), ArbeitStatus.FERTIG),
                einsatz(23, JETZT.toLocalDate(), ArbeitStatus.GEPLANT)); // heute: noch nicht
        List<Erinnerungen.Erinnerung> e = Erinnerungen.faellige(termine, JETZT, Set.of());
        assertThat(e).extracting(Erinnerungen.Erinnerung::titel)
                .containsExactly("Klausur in 3 Tagen", "Klausur morgen", "Frist morgen", "Einsätze von gestern ohne Status");
        assertThat(e.get(0).text()).isEqualTo("Analysis I, Mo 30.11., 10:00");
        assertThat(e.get(2).text()).startsWith("Blatt 5, ");
        assertThat(e.get(3).text()).startsWith("2 Einsätze brauchen");
    }

    @Test
    void schonGemeldetesKommtNieWiederUndAltesFaelltBeimMerkenWeg() {
        List<KalenderTermin> termine = List.of(klausur(1, JETZT.plusDays(1).withHour(10), Versuchsergebnis.GEPLANT));
        List<Erinnerungen.Erinnerung> erst = Erinnerungen.faellige(termine, JETZT, Set.of());
        assertThat(erst).hasSize(1);
        String merker = Erinnerungen.merken(Set.of("K9-20261101-1", "E-20261126"), erst, JETZT.toLocalDate(), 200);
        assertThat(merker).isEqualTo("E-20261126;" + erst.get(0).schluessel());
        assertThat(Erinnerungen.faellige(termine, JETZT, Erinnerungen.lesen(merker))).isEmpty();
    }

    @Test
    void derMerkerBleibtKurzGenugUndDieAeltestenFallenWeg() {
        List<Erinnerungen.Erinnerung> viele = java.util.stream.IntStream.range(0, 30)
                .mapToObj(i -> new Erinnerungen.Erinnerung("F" + i + "-20261128", "t", "x")).toList();
        String merker = Erinnerungen.merken(Set.of(), viele, JETZT.toLocalDate(), 200);
        assertThat(merker.length()).isLessThanOrEqualTo(200);
        assertThat(merker).endsWith("F29-20261128").doesNotContain("F0-");
    }
}
