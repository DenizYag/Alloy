package de.studienplaner.service;

import de.studienplaner.model.Semesterlage;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Studienverlauf mit festem "heute" und erfundenen Daten. */
class StudienverlaufTest {

    private static final LocalDate HEUTE = LocalDate.of(2026, 11, 4); // WiSe 26/27

    @Test
    void beginnHeuteIstFachsemesterEins() {
        assertEquals(1, Studienverlauf.fachsemester("2026W", null, HEUTE));
    }

    @Test
    void halbjahreSeitBeginnZaehlenMit() {
        assertEquals(5, Studienverlauf.fachsemester("2024W", null, HEUTE));
        assertEquals(4, Studienverlauf.fachsemester("2025S", null, HEUTE));
    }

    @Test
    void beginnInDerZukunftIstLeer() {
        assertNull(Studienverlauf.fachsemester("2027S", null, HEUTE));
        assertNull(Studienverlauf.fachsemester("2026W", 3, LocalDate.of(2026, 6, 1))); // Beginn erst im Oktober
    }

    @Test
    void leerOderUnlesbarIstLeer() {
        assertNull(Studienverlauf.fachsemester(null, 2, HEUTE));
        assertNull(Studienverlauf.fachsemester("", 2, HEUTE));
        assertNull(Studienverlauf.fachsemester("2024X", 2, HEUTE));
        assertNull(Studienverlauf.fachsemester("24W", 2, HEUTE));
    }

    @Test
    void angerechneteFachsemesterWerdenAddiert() {
        assertEquals(5, Studienverlauf.fachsemester("2024W", null, HEUTE));
        assertEquals(5, Studienverlauf.fachsemester("2024W", 0, HEUTE));
        assertEquals(9, Studienverlauf.fachsemester("2024W", 4, HEUTE));
        assertEquals(5, Studienverlauf.fachsemester("2024W", -3, HEUTE)); // negativ zählt als 0
    }

    @Test
    void semesterWechselAmErstenAprilUndErstenOktober() {
        assertEquals(1, Studienverlauf.fachsemester("2025W", null, LocalDate.of(2026, 3, 31)));
        assertEquals(2, Studienverlauf.fachsemester("2025W", null, LocalDate.of(2026, 4, 1)));
        assertEquals(2, Studienverlauf.fachsemester("2025W", null, LocalDate.of(2026, 9, 30)));
        assertEquals(3, Studienverlauf.fachsemester("2025W", null, LocalDate.of(2026, 10, 1)));
    }

    @Test
    void kappeBeiZwanzig() {
        assertEquals(20, Studienverlauf.fachsemester("2000W", null, HEUTE));
        assertEquals(20, Studienverlauf.fachsemester("2024W", 30, HEUTE));
    }

    @Test
    void lageHeuteAusDemDatum() {
        assertEquals(Semesterlage.WINTER, Studienverlauf.lageHeute(LocalDate.of(2026, 10, 1)));
        assertEquals(Semesterlage.WINTER, Studienverlauf.lageHeute(LocalDate.of(2027, 2, 15)));
        assertEquals(Semesterlage.WINTER, Studienverlauf.lageHeute(LocalDate.of(2027, 3, 31)));
        assertEquals(Semesterlage.SOMMER, Studienverlauf.lageHeute(LocalDate.of(2027, 4, 1)));
        assertEquals(Semesterlage.SOMMER, Studienverlauf.lageHeute(LocalDate.of(2027, 9, 30)));
    }

    @Test
    void lageDesErstenSemestersFolgtDemFachsemesterUndHeute() {
        assertEquals(Semesterlage.WINTER, Studienverlauf.lageErstesSemester(1, HEUTE));
        assertEquals(Semesterlage.WINTER, Studienverlauf.lageErstesSemester(7, HEUTE));
        assertEquals(Semesterlage.SOMMER, Studienverlauf.lageErstesSemester(2, HEUTE));
        assertEquals(Semesterlage.SOMMER, Studienverlauf.lageErstesSemester(1, LocalDate.of(2027, 5, 1)));
        assertEquals(Semesterlage.WINTER, Studienverlauf.lageErstesSemester(4, LocalDate.of(2027, 5, 1)));
    }

    @Test
    void beginnTextHinUndZurueck() {
        SemesterDatum.Halbjahr h = Studienverlauf.beginn("2024W");
        assertEquals(new SemesterDatum.Halbjahr(2024, true), h);
        assertEquals("2024W", Studienverlauf.beginnText(h));
        assertEquals("WiSe 24/25", SemesterName.halbjahr(h));
        assertEquals("SoSe 25", SemesterName.halbjahr(Studienverlauf.beginn("2025S")));
        assertNull(Studienverlauf.beginn(null));
    }

    @Test
    void listeBeiRegelstudienzeitSechsUndEinemZusatz() {
        List<Studienverlauf.Eintrag> liste = Studienverlauf.beginnListe(6, 1, HEUTE);
        // Platzhalter, 8 Halbjahre (heute plus 1 bis 6 zurück plus 1 Zusatz), "Ältere anzeigen"
        assertEquals(10, liste.size());
        assertEquals(Studienverlauf.Art.PLATZHALTER, liste.get(0).art());
        assertEquals(ProfilText.BEGINN_PLATZHALTER, liste.get(0).text());
        assertFalse(liste.get(0).waehlbar());
        assertEquals("2027S", liste.get(1).wert());
        assertEquals("SoSe 27", liste.get(1).text());
        assertEquals("2026W", liste.get(2).wert()); // heute
        assertEquals("WiSe 26/27", liste.get(2).text());
        assertEquals("2023W", liste.get(8).wert());
        assertEquals("WiSe 23/24", liste.get(8).text());
        assertEquals(Studienverlauf.Art.AELTERE, liste.get(9).art());
        assertEquals(ProfilText.AELTERE_ANZEIGEN, liste.get(9).text());
        assertFalse(liste.get(9).waehlbar());
        assertTrue(liste.get(1).waehlbar());
    }

    @Test
    void listeEnthaeltDenBeginnEinesStudiumsInDerRegelstudienzeit() {
        // Fachsemester 6 von 6 heute: Beginn liegt 5 Halbjahre zurück (2024S).
        List<String> werte = Studienverlauf.beginnListe(6, 0, HEUTE).stream()
                .filter(Studienverlauf.Eintrag::waehlbar).map(Studienverlauf.Eintrag::wert).toList();
        assertTrue(werte.contains("2024S"));
        assertEquals(6, Studienverlauf.fachsemester("2024S", null, HEUTE));
    }

    @Test
    void listeBeiRegelstudienzeitEins() {
        List<Studienverlauf.Eintrag> liste = Studienverlauf.beginnListe(1, 0, HEUTE);
        assertEquals(4, liste.size()); // Platzhalter, 2027S, 2026W, Ältere
        assertEquals("2026W", liste.get(2).wert());
        assertEquals(liste.size(), Studienverlauf.beginnListe(0, 0, HEUTE).size()); // 0 zählt wie 1
    }

    @Test
    void listeEndetBeiDerKappeOhneAeltere() {
        List<Studienverlauf.Eintrag> liste = Studienverlauf.beginnListe(6, 100, HEUTE);
        Studienverlauf.Eintrag letzter = liste.get(liste.size() - 1);
        assertEquals(Studienverlauf.Art.BEGINN, letzter.art());
        assertEquals(1 + 21, liste.size()); // Platzhalter plus 21 Halbjahre, kein "Ältere anzeigen"
        assertEquals(20, Studienverlauf.fachsemester(letzter.wert(), null, HEUTE)); // älteste Wahl = Kappe
    }

    @Test
    void jedeWahlInDerListeErgibtEinGueltigesFachsemester() {
        for (Studienverlauf.Eintrag e : Studienverlauf.beginnListe(6, 3, HEUTE)) {
            if (e.waehlbar()) {
                Integer fs = Studienverlauf.fachsemester(e.wert(), null, HEUTE);
                // nur der Beginn im kommenden Halbjahr ist noch leer
                assertEquals("2027S".equals(e.wert()), fs == null, e.wert());
            }
        }
    }

    @Test
    void hinweisErstAbUeberschreitung() {
        assertTrue(Studienverlauf.hinweisRegelstudienzeit(5, 6).isEmpty());
        assertTrue(Studienverlauf.hinweisRegelstudienzeit(6, 6).isEmpty());
        assertEquals("Regelstudienzeit überschritten (Semester 7 von 6)",
                Studienverlauf.hinweisRegelstudienzeit(7, 6).orElseThrow());
        assertTrue(Studienverlauf.hinweisRegelstudienzeit(7, 0).isEmpty());
        assertFalse(ProfilText.regelstudienzeitUeberschritten(7, 6).contains("⚠"));
    }
}
