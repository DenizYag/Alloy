package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.YearMonth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ArbeitsstundenZeitraumTest {

    @Test
    void standardIstDerLetzteMonatAuchUeberDenJahreswechsel() {
        assertEquals(YearMonth.of(2026, 10), ArbeitsstundenZeitraum.standardMonat(LocalDate.of(2026, 11, 15)));
        assertEquals(YearMonth.of(2025, 12), ArbeitsstundenZeitraum.standardMonat(LocalDate.of(2026, 1, 3)));
    }

    @Test
    void monatUndSchaltjahr() {
        ArbeitsstundenZeitraum.Zeitraum z = ArbeitsstundenZeitraum.monat(YearMonth.of(2028, 2));
        assertEquals(LocalDate.of(2028, 2, 1), z.von());
        assertEquals(LocalDate.of(2028, 2, 29), z.bis());
    }

    @Test
    void semesterNimmtDenZeitraumAusSemesterDatum() {
        ArbeitsstundenZeitraum.Zeitraum z = ArbeitsstundenZeitraum.semester(3, 3, LocalDate.of(2026, 11, 15));
        assertEquals(LocalDate.of(2026, 10, 1), z.von());
        assertEquals(LocalDate.of(2027, 3, 31), z.bis());
    }

    @Test
    void pruefungNenntDenGrund() {
        LocalDate tag = LocalDate.of(2026, 10, 5);
        assertTrue(ArbeitsstundenZeitraum.pruefen(tag, tag).isEmpty());
        assertEquals(ArbeitsstundenText.ENDE_VOR_BEGINN, ArbeitsstundenZeitraum.pruefen(tag, tag.minusDays(1)).orElseThrow());
        assertEquals(ArbeitsstundenText.DATUM_FEHLT, ArbeitsstundenZeitraum.pruefen(null, tag).orElseThrow());
        assertEquals(ArbeitsstundenText.DATUM_FEHLT, ArbeitsstundenZeitraum.pruefen(tag, null).orElseThrow());
    }

    @Test
    void dateinameEinJobEinMonat() {
        assertEquals("Arbeitsstunden_CafeMai_11-2026.pdf", ArbeitsstundenZeitraum.dateiname("Cafe Mai", false,
                LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30)));
    }

    @Test
    void dateinameMehrereMonateMitJahreswechsel() {
        assertEquals("Arbeitsstunden_CafeMai_11-2026_bis_02-2027.pdf", ArbeitsstundenZeitraum.dateiname("Cafe Mai", false,
                LocalDate.of(2026, 11, 1), LocalDate.of(2027, 2, 28)));
    }

    @Test
    void dateinameTagesgenauWennKeineGanzenMonate() {
        assertEquals("Arbeitsstunden_Kellner_05-10-2026_bis_31-10-2026.pdf", ArbeitsstundenZeitraum.dateiname("Kellner", false,
                LocalDate.of(2026, 10, 5), LocalDate.of(2026, 10, 31)));
    }

    @Test
    void dateinameAlleJobsNimmtFestenText() {
        assertEquals("Arbeitsstunden_AlleJobs_10-2026.pdf", ArbeitsstundenZeitraum.dateiname("egal", true,
                LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 31)));
    }

    @Test
    void dateinameUmlauteBleibenUnzulaessigesWirdBindestrich() {
        LocalDate von = LocalDate.of(2026, 10, 1);
        LocalDate bis = LocalDate.of(2026, 10, 31);
        assertEquals("Arbeitsstunden_BäckereiMüller_10-2026.pdf", ArbeitsstundenZeitraum.dateiname("Bäckerei Müller", false, von, bis));
        assertEquals("Arbeitsstunden_a-b-c-d-e-f-g-h-i-j_10-2026.pdf",
                ArbeitsstundenZeitraum.dateiname("a\\b/c:d*e?f\"g<h>i|j", false, von, bis));
    }

    @Test
    void dateinameLeererNameEndZeichenUndLaenge() {
        LocalDate von = LocalDate.of(2026, 10, 1);
        LocalDate bis = LocalDate.of(2026, 10, 31);
        assertEquals("Arbeitsstunden_Job_10-2026.pdf", ArbeitsstundenZeitraum.dateiname("", false, von, bis));
        assertEquals("Arbeitsstunden_Job_10-2026.pdf", ArbeitsstundenZeitraum.dateiname(null, false, von, bis));
        assertEquals("Arbeitsstunden_Job_10-2026.pdf", ArbeitsstundenZeitraum.dateiname(" . .", false, von, bis));
        assertEquals("Arbeitsstunden_Cafe_10-2026.pdf", ArbeitsstundenZeitraum.dateiname("Cafe. ", false, von, bis));
        String lang = ArbeitsstundenZeitraum.dateiname("x".repeat(100), false, von, bis);
        assertEquals("Arbeitsstunden_" + "x".repeat(60) + "_10-2026.pdf", lang);
        assertEquals("Arbeitsstunden_" + "x".repeat(59) + "y_10-2026.pdf",
                ArbeitsstundenZeitraum.dateiname("x".repeat(59) + " yyy", false, von, bis), "Leerzeichen entfallen vor dem Kürzen");
    }

    @Test
    void dateinameHatDieEndungNurEinmal() {
        String n = ArbeitsstundenZeitraum.dateiname("Kellner.pdf", false, LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 31));
        assertEquals("Arbeitsstunden_Kellner.pdf_10-2026.pdf", n);
        assertEquals(1, n.split("\\.pdf$", -1).length - 1);
    }
}
