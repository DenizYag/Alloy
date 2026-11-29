package de.studienplaner.service;

import de.studienplaner.model.Versuchsergebnis;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Runde 14, Gruppe B: reine Logik von Klausur-Bereitschaft, Pomodoro, Semester-Rückblick und Notenbedarf (ohne Spring und JavaFX). */
class Runde14GruppeBLogikTest {

    // ---------- B5 Klausur-Bereitschaft

    @Test
    void bereitschaftHatDreiStufenMitZeichenUndHoechstensHundertProzent() {
        assertThat(new KlausurBereitschaft(39, 100).stufe()).isEqualTo(KlausurBereitschaft.Stufe.WENIG);
        assertThat(new KlausurBereitschaft(40, 100).stufe()).isEqualTo(KlausurBereitschaft.Stufe.MITTEL);
        assertThat(new KlausurBereitschaft(79, 100).stufe()).isEqualTo(KlausurBereitschaft.Stufe.MITTEL);
        assertThat(new KlausurBereitschaft(80, 100).stufe()).isEqualTo(KlausurBereitschaft.Stufe.BEREIT);
        assertThat(new KlausurBereitschaft(500, 100).prozent()).isEqualTo(100);
        assertThat(new KlausurBereitschaft(10, 0).prozent()).isZero();
        assertThat(LernbilanzText.bereitschaft(new KlausurBereitschaft(17 * 60, 20 * 60))).isEqualTo("✓ 85 %");
        assertThat(LernbilanzText.bereitschaft(new KlausurBereitschaft(0, 60))).startsWith("⚠");
        // Runde 15: Tooltip kürzer, „17 von 20 h“ statt „17 h von 20 h“
        assertThat(LernbilanzText.bereitschaftTipp(new KlausurBereitschaft(17 * 60, 20 * 60))).contains("17 von 20 h");
        assertThat(LernbilanzText.bereitschaftTipp(new KlausurBereitschaft(450, 56 * 60)))
                .isEqualTo("Bereit: 13 % – 7,5 von 56 h gelernt. ✓ ab 80 %, ⚠ unter 40 %.");
    }

    // ---------- B6 Pomodoro

    @Test
    void pomodoroWechseltNachJederRundeUndNachVierRundenKommtDieLangePause() {
        Pomodoro p = new Pomodoro(25, 5, 15);
        long runde = 25 * 60_000L;
        assertThat(p.pauseFaellig(runde - 1, 0)).isFalse();
        assertThat(p.pauseFaellig(runde, 0)).isTrue();
        assertThat(p.pauseFaellig(runde + 1000, 1)).as("nach der ersten Pause erst wieder nach Runde 2").isFalse();
        assertThat(p.pauseMillis(1)).isEqualTo(5 * 60_000L);
        assertThat(p.pauseMillis(4)).isEqualTo(15 * 60_000L);
        assertThat(p.pauseMillis(8)).isEqualTo(15 * 60_000L);
        assertThat(p.runde(0)).isEqualTo(1);
        assertThat(p.runde(4 * runde)).as("nach vier Runden beginnt der nächste Block").isEqualTo(1);
        assertThat(p.fokusRestMillis(runde + 60_000)).isEqualTo(24 * 60_000L);
        assertThat(ProduktivText.fokus(2, 12 * 60_000L + 30_000)).isEqualTo("Fokus · Runde 2 von 4 · noch 12:30");
    }

    /** Runde 15: Runden bis zur langen Pause einstellbar (Standard 4). */
    @Test
    void nachDenEingestelltenRundenKommtDieLangePause() {
        Pomodoro p = new Pomodoro(25, 5, 15, 3);
        long runde = 25 * 60_000L;
        assertThat(p.pauseMillis(2)).isEqualTo(5 * 60_000L);
        assertThat(p.pauseMillis(3)).isEqualTo(15 * 60_000L);
        assertThat(p.runde(3 * runde)).isEqualTo(1);
        assertThat(new Pomodoro(25, 5, 15).runden()).isEqualTo(Option.POMODORO_RUNDEN.getStandard());
        assertThat(ProduktivText.fokus(2, 3, 60_000)).isEqualTo("Fokus · Runde 2 von 3 · noch 01:00");
    }

    @Test
    void dasTageszielZeigtMinutenVomZielUndHaktAbWennErreicht() {
        Pomodoro.Tagesziel z = new Pomodoro.Tagesziel(45, 120);
        assertThat(ProduktivText.tagesziel(z)).isEqualTo("45 von 120 min heute");
        assertThat(z.anteil()).isEqualTo(0.375);
        // Runde 15: erreicht heißt es „Tagesziel erreicht ✓ (180 min)“ statt „180 von 120 min“
        assertThat(ProduktivText.tagesziel(new Pomodoro.Tagesziel(180, 120))).isEqualTo("Tagesziel erreicht ✓ (180 min)");
        // Runde 15: ohne Modul nennt die Frage kein „für“
        assertThat(ProduktivText.gelernt(25, "")).isEqualTo("00:25 gelernt. Speichern?");
        assertThat(ProduktivText.gespeichert(25, null)).isEqualTo("00:25 Lernzeit im Kalender gespeichert.");
        assertThat(new Pomodoro.Tagesziel(130, 120).anteil()).isEqualTo(1.0);
        assertThat(new Pomodoro.Tagesziel(10, 0).an()).as("0 = aus").isFalse();
    }

    // ---------- B7 Semester-Rückblick

    @Test
    void derRueckblickZaehltBestandeneLpNoteUndFehlversuche() {
        SemesterRueckblick r = SemesterRueckblick.von(3, List.of(
                new SemesterRueckblick.Ergebnis(1, Versuchsergebnis.BESTANDEN, 1.3, 3, 1),
                new SemesterRueckblick.Ergebnis(2, Versuchsergebnis.BESTANDEN, 2.0, 3, 1),
                new SemesterRueckblick.Ergebnis(3, Versuchsergebnis.NICHT_BESTANDEN, null, 9, 1),
                new SemesterRueckblick.Ergebnis(4, Versuchsergebnis.GEPLANT, null, 6, 1),
                new SemesterRueckblick.Ergebnis(5, Versuchsergebnis.BESTANDEN, null, 6, 1)), 150);
        assertThat(r.bestandene()).isEqualTo(3);
        assertThat(r.lp()).isEqualTo(12);
        assertThat(r.fehlversuche()).isEqualTo(1);
        assertThat(r.schnitt()).as("nur benotete zählen, Notenrechnung").isEqualByComparingTo("1.65");
        DialogFrage frage = SemesterRueckblickText.frage(r, true);
        assertThat(frage.titel()).isEqualTo("Rückblick auf Semester 3");
        assertThat(frage.punkte()).hasSize(3);
        assertThat(frage.text()).contains("3 Module bestanden · 12 " + Leistungseinheit.name() + " · 1 Fehlversuch", "1,7 Ø Note", "2,5 h gelernt");
        assertThat(SemesterRueckblickText.frage(r, false).text()).as("ohne Lern-Planer keine Lernzeit").doesNotContain("gelernt");
        assertThat(SemesterRueckblickText.frage(SemesterRueckblick.von(5, List.of(), 0), true).text()).isEqualTo(SemesterRueckblickText.LEER);
    }

    // ---------- B8 Notenbedarf

    @Test
    void derNotenbedarfKommtAusDemZielrechner() {
        List<Notenrechnung.Eintrag> bestanden = List.of(Notenrechnung.Eintrag.von(1.7, 60, 1));
        List<Notenrechnung.Eintrag> offen = List.of(new Notenrechnung.Eintrag(null, 30, 1), new Notenrechnung.Eintrag(null, 30, 1));
        BigDecimal ziel = new BigDecimal("2.0");
        Notenrechnung.Ziel z = Notenrechnung.ziel(bestanden, offen, ziel);
        assertThat(z.art()).isEqualTo(Notenrechnung.Art.ERREICHBAR);
        assertThat(PrognoseText.notenbedarf(z, ziel)).isEqualTo("Für deine Zielnote 2,0 brauchst du hier höchstens " + PrognoseText.stufe(z.naechsteStufe()) + ".");
        assertThat(PrognoseText.notenbedarf(Notenrechnung.ziel(bestanden, offen, new BigDecimal("4.0")), new BigDecimal("4.0"))).startsWith("✓");
        assertThat(PrognoseText.notenbedarf(Notenrechnung.ziel(List.of(Notenrechnung.Eintrag.von(4.0, 170, 1)), List.of(new Notenrechnung.Eintrag(null, 10, 1)),
                new BigDecimal("1.0")), new BigDecimal("1.0"))).startsWith("✕");
        assertThat(PrognoseText.notenbedarf(Notenrechnung.ziel(bestanden, List.of(), ziel), ziel)).isNull();
    }
}
