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

    // ---------- Semester-Liste (Dropdown "Aktuelles Semester") ----------

    private static List<String> texte(List<Studienverlauf.Eintrag> liste) {
        return liste.stream().map(Studienverlauf.Eintrag::text).toList();
    }

    @Test
    void semesterListeMitWinterlageNenntS1DasHeutigeSemester() {
        List<Studienverlauf.Eintrag> liste = Studienverlauf.semesterListe(Semesterlage.WINTER, 6, 0, HEUTE, null);
        // S1 bis Regelstudienzeit plus 4, zuletzt "Weitere anzeigen"
        assertEquals(11, liste.size());
        assertEquals("S1 WiSe 26/27 (aktuell)", liste.get(0).text());
        assertEquals("S2 SoSe 27", liste.get(1).text());
        assertEquals("S3 WiSe 27/28", liste.get(2).text());
        assertEquals("1", liste.get(0).wert());
        assertEquals("10", liste.get(9).wert());
        assertEquals(1, texte(liste).stream().filter(s -> s.endsWith("(aktuell)")).count());
        assertEquals(Studienverlauf.Art.AELTERE, liste.get(10).art());
        assertEquals("Weitere anzeigen", liste.get(10).text());
        assertFalse(liste.get(10).waehlbar());
        assertTrue(liste.get(0).waehlbar());
    }

    @Test
    void semesterListeMitSommerlageNenntS2DasHeutigeSemester() {
        List<Studienverlauf.Eintrag> liste = Studienverlauf.semesterListe(Semesterlage.SOMMER, 6, 0, HEUTE, null);
        assertEquals("S1 SoSe 26", liste.get(0).text());
        assertEquals("S2 WiSe 26/27 (aktuell)", liste.get(1).text());
        assertEquals("S3 SoSe 27", liste.get(2).text());
        assertEquals(1, texte(liste).stream().filter(s -> s.endsWith("(aktuell)")).count());
    }

    @Test
    void semesterListeImSommerFolgtDemHeutigenDatum() {
        LocalDate sommer = LocalDate.of(2027, 5, 10); // SoSe 27
        List<Studienverlauf.Eintrag> sommerLage = Studienverlauf.semesterListe(Semesterlage.SOMMER, 6, 0, sommer, null);
        assertEquals("S1 SoSe 27 (aktuell)", sommerLage.get(0).text());
        assertEquals("S2 WiSe 27/28", sommerLage.get(1).text());
        List<Studienverlauf.Eintrag> winterLage = Studienverlauf.semesterListe(Semesterlage.WINTER, 6, 0, sommer, null);
        assertEquals("S1 WiSe 26/27", winterLage.get(0).text());
        assertEquals("S2 SoSe 27 (aktuell)", winterLage.get(1).text());
    }

    @Test
    void semesterListeWaechstUmDenZusatzBisZurObergrenze() {
        assertEquals(6 + 4 + 4 + 1, Studienverlauf.semesterListe(Semesterlage.WINTER, 6, 4, HEUTE, null).size());
        List<Studienverlauf.Eintrag> voll = Studienverlauf.semesterListe(Semesterlage.WINTER, 6, 20, HEUTE, null);
        assertEquals(Studienverlauf.MAX_SEMESTER, voll.size());
        assertTrue(voll.stream().allMatch(Studienverlauf.Eintrag::waehlbar), "bei der Obergrenze fehlt \"Weitere anzeigen\"");
        assertEquals(Studienverlauf.MAX_SEMESTER, Studienverlauf.semesterListe(Semesterlage.WINTER, 20, 0, HEUTE, null).size());
        assertEquals(5 + 1, Studienverlauf.semesterListe(Semesterlage.WINTER, 1, 0, HEUTE, null).size());
        assertEquals(5 + 1, Studienverlauf.semesterListe(Semesterlage.WINTER, 0, 0, HEUTE, null).size());
    }

    @Test
    void einMitgefuehrterWertAusserhalbDerListeStehtAlsEigenerEintrag() {
        List<Studienverlauf.Eintrag> liste = Studienverlauf.semesterListe(Semesterlage.WINTER, 6, 0, HEUTE, "15");
        assertEquals(12, liste.size());
        assertEquals("15", liste.get(10).wert());
        assertEquals("S15 WiSe 33/34", liste.get(10).text());
        assertEquals(Studienverlauf.Art.AELTERE, liste.get(11).art());
        // in der Liste, unlesbar oder über der Obergrenze: kein zusätzlicher Eintrag
        assertEquals(11, Studienverlauf.semesterListe(Semesterlage.WINTER, 6, 0, HEUTE, "3").size());
        assertEquals(11, Studienverlauf.semesterListe(Semesterlage.WINTER, 6, 0, HEUTE, "abc").size());
        assertEquals(11, Studienverlauf.semesterListe(Semesterlage.WINTER, 6, 0, HEUTE, "21").size());
    }
}
