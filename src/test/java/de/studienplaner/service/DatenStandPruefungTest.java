package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** Vergleich des gespeicherten mit dem aktuellen Stand, nur mit erfundenen Zahlen. */
class DatenStandPruefungTest {

    private static final DatenStand ALT = new DatenStand(3, 200, 100, Set.of(1L, 2L, 3L));

    private static Optional<String> pruefen(DatenStand aktuell) {
        return DatenStandPruefung.pruefen(Optional.of(ALT), aktuell);
    }

    @Test
    void gleicherStandKeinAlarm() {
        assertThat(pruefen(ALT)).isEmpty();
    }

    @Test
    void mehrDatenKeinAlarm() {
        assertThat(pruefen(new DatenStand(4, 250, 140, Set.of(1L, 2L, 3L, 4L)))).isEmpty();
    }

    @Test
    void achtzigProzentKeinAlarmNeunundsiebzigAlarm() {
        assertThat(pruefen(new DatenStand(3, 160, 100, Set.of(1L, 2L, 3L)))).isEmpty(); // genau 80 %
        assertThat(pruefen(new DatenStand(3, 200, 80, Set.of(1L, 2L, 3L)))).isEmpty();  // Versuche genau 80 %
        assertThat(pruefen(new DatenStand(3, 159, 100, Set.of(1L, 2L, 3L)))).hasValueSatisfying(text ->
                assertThat(text).contains("Module 159 statt 200").doesNotContain("Versuche"));
        assertThat(pruefen(new DatenStand(3, 200, 79, Set.of(1L, 2L, 3L)))).hasValueSatisfying(text ->
                assertThat(text).contains("Versuche 79 statt 100"));
    }

    @Test
    void textMitZahlenUndOrdner() {
        assertThat(pruefen(new DatenStand(3, 56, 100, Set.of(1L, 2L, 3L)))).contains(
                "Es fehlen Daten: Module 56 statt 200. Sicherungen liegen im Sicherungsordner (Optionen, Reiter Allgemein, Ordner).");
    }

    @Test
    void fehlendesProfilAuchBeiVielenDaten() {
        Optional<String> text = pruefen(new DatenStand(2, 200, 100, Set.of(1L, 3L)));
        assertThat(text).hasValueSatisfying(t -> assertThat(t).contains("Profile 2 statt 3"));
    }

    @Test
    void ersetztesProfilGleicheZahlTrotzdemAlarm() {
        Optional<String> text = pruefen(new DatenStand(3, 200, 100, Set.of(1L, 3L, 7L)));
        assertThat(text).hasValueSatisfying(t -> assertThat(t).contains("ein Profil fehlt"));
    }

    @Test
    void profilVonHandGeloeschtUndNeuerStandSpaeterKeinAlarm() {
        DatenStand neu = new DatenStand(2, 150, 80, Set.of(1L, 3L));
        assertThat(DatenStandPruefung.pruefen(Optional.of(neu), neu)).isEmpty();
    }

    @Test
    void ersteInstallationOhneStandKeinAlarm() {
        assertThat(DatenStandPruefung.pruefen(Optional.empty(), new DatenStand(0, 0, 0, Set.of()))).isEmpty();
    }

    @Test
    void gespeicherteNullKeinAlarm() {
        DatenStand leer = new DatenStand(0, 0, 0, Set.of());
        assertThat(DatenStandPruefung.pruefen(Optional.of(leer), leer)).isEmpty();
    }
}
