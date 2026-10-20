package de.studienplaner.service;

import de.studienplaner.model.KalenderArt;
import de.studienplaner.model.KalenderTyp;
import de.studienplaner.model.Versuchsergebnis;
import de.studienplaner.service.FristDringlichkeit.Frist;
import de.studienplaner.service.FristDringlichkeit.Stufe;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Dringlichkeit von Fristen und Klausuren sowie die Sortierung in "Mein Tag" und "Anstehend" (reine Logik). */
class FristDringlichkeitTest {

    // Donnerstag, 15.10.2026, 12:00 Uhr
    private static final LocalDateTime JETZT = LocalDateTime.of(2026, 10, 15, 12, 0);

    private static KalenderTermin frist(String titel, LocalDateTime ende) {
        return new KalenderTermin(1L, titel, KalenderArt.HAUSARBEIT, "Hausarbeit", KalenderTyp.EINMALIGE_FRIST, null,
                null, ende, ende, true, 1L, "Frist");
    }

    private static KalenderTermin klausur(LocalDate tag, LocalTime uhrzeit, Versuchsergebnis ergebnis) {
        boolean ganztags = uhrzeit == null;
        LocalDateTime start = ganztags ? tag.atStartOfDay() : tag.atTime(uhrzeit);
        KalenderTermin.KlausurInfo info = new KalenderTermin.KlausurInfo(5L, "1. Termin", 1, 4, ergebnis, ganztags);
        return new KalenderTermin(-5L, "Physik", KalenderArt.KLAUSUR, "Klausur",
                ganztags ? KalenderTyp.EINMALIGE_FRIST : KalenderTyp.FESTER_TERMIN, "Physik", null, start,
                ganztags ? start : start.plusMinutes(120), false, -5L, "", info);
    }

    // ---------- Fristen ----------

    @Test
    void heuteVorDerFristIstDringend() {
        Frist f = FristDringlichkeit.von(frist("Blatt", LocalDateTime.of(2026, 10, 15, 23, 59)), JETZT);
        assertThat(f.stufe()).isEqualTo(Stufe.HEUTE);
        assertThat(f.dringend()).isTrue();
        assertThat(f.etikett()).isEqualTo("⚠ FRIST HEUTE");
    }

    @Test
    void nachDerFristIstEineOffeneAufgabeUeberfaellig() {
        // Heute, aber die Fristzeit (09:00) liegt vor jetzt: nicht mehr "heute", sondern überfällig.
        Frist heuteFrueh = FristDringlichkeit.von(frist("Blatt", LocalDateTime.of(2026, 10, 15, 9, 0)), JETZT);
        assertThat(heuteFrueh.stufe()).isEqualTo(Stufe.UEBERFAELLIG);
        assertThat(heuteFrueh.etikett()).isEqualTo("ÜBERFÄLLIG");
        assertThat(heuteFrueh.ueberfaellig()).isTrue();
        assertThat(heuteFrueh.dringend()).isTrue();
        Frist gestern = FristDringlichkeit.von(frist("Blatt", LocalDateTime.of(2026, 10, 14, 23, 59)), JETZT);
        assertThat(gestern.stufe()).isEqualTo(Stufe.UEBERFAELLIG);
        assertThat(gestern.tage()).isEqualTo(-1);
    }

    @Test
    void erledigteAufgabeHatNieEineDringlichkeit() {
        // erledigt und überfällig: keine Dringlichkeit
        assertThat(FristDringlichkeit.von(frist("Blatt", LocalDateTime.of(2026, 10, 14, 23, 59)).mitErledigt(true),
                JETZT)).isNull();
        // erledigt und noch nicht fällig (heute, morgen, später): ebenfalls keine
        assertThat(FristDringlichkeit.von(frist("Blatt", LocalDateTime.of(2026, 10, 15, 23, 59)).mitErledigt(true),
                JETZT)).isNull();
        assertThat(FristDringlichkeit.von(frist("Blatt", LocalDateTime.of(2026, 10, 30, 23, 59)).mitErledigt(true),
                JETZT)).isNull();
    }

    @Test
    void ueberfaelligGiltNichtFuerKlausurenUndFesteTermine() {
        assertThat(FristDringlichkeit.von(klausur(LocalDate.of(2026, 10, 14), LocalTime.of(9, 0),
                Versuchsergebnis.GEPLANT), JETZT)).isNull();
        KalenderTermin fest = new KalenderTermin(2L, "Übung", KalenderArt.UEBUNG, "Übung", KalenderTyp.FESTER_TERMIN,
                null, null, LocalDateTime.of(2026, 10, 14, 15, 0), LocalDateTime.of(2026, 10, 14, 17, 0), false, 2L,
                "15:00–17:00");
        assertThat(FristDringlichkeit.von(fest, JETZT)).isNull();
    }

    @Test
    void morgenBaldUndSpaeter() {
        Frist morgen = FristDringlichkeit.von(frist("Blatt", LocalDateTime.of(2026, 10, 16, 8, 0)), JETZT);
        assertThat(morgen.stufe()).isEqualTo(Stufe.MORGEN);
        assertThat(morgen.etikett()).isEqualTo("FRIST MORGEN");
        assertThat(morgen.dringend()).isTrue();

        Frist drei = FristDringlichkeit.von(frist("Blatt", LocalDateTime.of(2026, 10, 18, 8, 0)), JETZT);
        assertThat(drei.stufe()).isEqualTo(Stufe.BALD);
        assertThat(drei.etikett()).isEqualTo("FRIST IN 3 TAGEN");
        assertThat(drei.dringend()).isFalse();
        assertThat(FristDringlichkeit.von(frist("Blatt", LocalDateTime.of(2026, 10, 17, 8, 0)), JETZT).stufe())
                .isEqualTo(Stufe.BALD); // 2 Tage

        Frist vier = FristDringlichkeit.von(frist("Blatt", LocalDateTime.of(2026, 10, 19, 8, 0)), JETZT);
        assertThat(vier.stufe()).isEqualTo(Stufe.SPAETER);
        assertThat(vier.etikett()).isEqualTo("FRIST");
    }

    // ---------- Klausuren ----------

    @Test
    void geplanteKlausurHatDringlichkeitUndEigenesEtikett() {
        Frist ohneUhrzeit = FristDringlichkeit.von(klausur(LocalDate.of(2026, 10, 15), null, Versuchsergebnis.GEPLANT),
                JETZT);
        assertThat(ohneUhrzeit.stufe()).isEqualTo(Stufe.HEUTE); // ohne Uhrzeit zählt der ganze Tag
        assertThat(ohneUhrzeit.etikett()).isEqualTo("⚠ KLAUSUR HEUTE");

        Frist morgen = FristDringlichkeit.von(klausur(LocalDate.of(2026, 10, 16), LocalTime.of(12, 30),
                Versuchsergebnis.GEPLANT), JETZT);
        assertThat(morgen.etikett()).isEqualTo("KLAUSUR MORGEN");
        // Heute, aber der Beginn (09:00) liegt vor jetzt: keine Dringlichkeit mehr.
        assertThat(FristDringlichkeit.von(klausur(LocalDate.of(2026, 10, 15), LocalTime.of(9, 0),
                Versuchsergebnis.GEPLANT), JETZT)).isNull();
    }

    @Test
    void klausurMitErgebnisHatKeineDringlichkeit() {
        assertThat(FristDringlichkeit.von(klausur(LocalDate.of(2026, 10, 16), null, Versuchsergebnis.BESTANDEN),
                JETZT)).isNull();
        assertThat(FristDringlichkeit.von(klausur(LocalDate.of(2026, 10, 16), null, Versuchsergebnis.NICHT_BESTANDEN),
                JETZT)).isNull();
    }

    // ---------- keine Fristen ----------

    @Test
    void festeTermineUndFoliendOhneFristHabenKeine() {
        KalenderTermin fest = new KalenderTermin(2L, "Übung", KalenderArt.UEBUNG, "Übung", KalenderTyp.FESTER_TERMIN,
                null, null, LocalDateTime.of(2026, 10, 15, 15, 0), LocalDateTime.of(2026, 10, 15, 17, 0), false, 2L,
                "15:00–17:00");
        assertThat(FristDringlichkeit.von(fest, JETZT)).isNull();
        KalenderTermin folien = new KalenderTermin(3L, "Folien", KalenderArt.FOLIEN, "Folien",
                KalenderTyp.WOECHENTLICHE_AUFGABE, null, null, LocalDateTime.of(2026, 10, 16, 8, 0), null, false, 3L,
                "ab 08:00");
        assertThat(FristDringlichkeit.von(folien, JETZT)).isNull();
    }

    // ---------- Sortierung ----------

    @Test
    void dringendeStehenInnerhalbDesTagesOben() {
        LocalDate tag = LocalDate.of(2026, 10, 15);
        KalenderTermin fruehTermin = new KalenderTermin(2L, "Früh", KalenderArt.UEBUNG, "Übung",
                KalenderTyp.FESTER_TERMIN, null, null, tag.atTime(13, 0), tag.atTime(14, 0), false, 2L, "13:00–14:00");
        KalenderTermin frist = frist("Abgabe", tag.atTime(23, 59));
        List<TagesZeilen.TagesZeile> mitFrist = TagesZeilen.fuerTag(List.of(fruehTermin, frist), tag, JETZT);
        assertThat(mitFrist).extracting(TagesZeilen.TagesZeile::titel).containsExactly("Abgabe", "Früh");
        // Ohne Dringlichkeit entscheidet die Uhrzeit.
        List<TagesZeilen.TagesZeile> spaeter = TagesZeilen.fuerTag(List.of(fruehTermin,
                frist("Spät", tag.plusDays(6).atTime(23, 59))), tag, JETZT);
        assertThat(spaeter).extracting(TagesZeilen.TagesZeile::titel).containsExactly("Früh");
    }

    @Test
    void anstehendSortiertDringendeInnerhalbDesTagesVorn() {
        LocalDate morgen = LocalDate.of(2026, 10, 16);
        KalenderTermin vormittag = new KalenderTermin(2L, "Vormittag", KalenderArt.UEBUNG, "Übung",
                KalenderTyp.FESTER_TERMIN, null, null, morgen.atTime(9, 0), morgen.atTime(10, 0), false, 2L,
                "09:00–10:00");
        KalenderTermin abgabe = frist("Abgabe morgen", morgen.atTime(23, 59));
        List<TagesZeilen.TagesZeile> liste = TagesZeilen.anstehend(List.of(vormittag, abgabe), JETZT, 30, 20);
        assertThat(liste).extracting(TagesZeilen.TagesZeile::titel).containsExactly("Abgabe morgen", "Vormittag");
    }

    @Test
    void derStartEinerAufgabeHatKeineDringlichkeitDasEndeSchon() {
        LocalDateTime start = LocalDateTime.of(2026, 10, 15, 14, 0);
        LocalDateTime ende = LocalDateTime.of(2026, 10, 16, 23, 59);
        KalenderTermin blatt = new KalenderTermin(4L, "Blatt", KalenderArt.UEBUNGSBLATT, "Übungsblatt",
                KalenderTyp.WOECHENTLICHE_AUFGABE, null, null, start, ende, true, 4L, "ab 14:00, Frist Fr 23:59");
        List<TagesZeilen.TagesZeile> zeilen = TagesZeilen.zeilen(List.of(blatt), start.toLocalDate(), ende.toLocalDate());
        assertThat(zeilen).hasSize(2);
        TagesZeilen.TagesZeile startZeile = zeilen.stream().filter(z -> z.zeit().startsWith("ab")).findFirst().orElseThrow();
        TagesZeilen.TagesZeile endeZeile = zeilen.stream().filter(z -> z.zeit().startsWith("bis")).findFirst().orElseThrow();
        assertThat(startZeile.frist(JETZT)).isNull();
        assertThat(endeZeile.frist(JETZT).stufe()).isEqualTo(Stufe.MORGEN);
    }
}
