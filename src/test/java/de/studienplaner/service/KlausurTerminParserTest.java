package de.studienplaner.service;

import de.studienplaner.model.Pruefungsform;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Der Parser liest den mehrzeiligen STiNE-Aufbau; alle Daten sind erfunden (<TAB> steht für einen Tabulator). */
class KlausurTerminParserTest {

    private static final String TABELLE = """
            Nr.<TAB>Veranstaltung/Modul<TAB>Name<TAB>Datum
            99-138<TAB>
            Proseminar Beispielthema
            (INF-PROS Proseminar, INF_PROS Proseminar Informatik)

            Referat und schriftliche Ausarbeitung<TAB>k.Terminbuchung<TAB>Ausgewählt
            99-002.2<TAB>
            Beispielrecht - Z2
            (BWL-BSP-REC Beispielrecht, bwl-bsp-rec Beispielrecht)
            Klausur<TAB>Mo, 1. Feb. 2027 16:15-17:45<TAB>
            Abmelden
            Termin wechseln
            99-801<TAB>
            Grundlagen Beispiel (BSc)
            (BWL-BSP-GRU Grundlagen Beispiel für Studierende, bwl-bsp-gru Grundlagen Beispiel (BSc))
            Klausur<TAB>Mi, 10. Feb. 2027 10:15-11:45<TAB>
            InfB-BSP 1<TAB>
            Beispielentwicklung I
            Klausur<TAB>Mi, 17. Feb. 2027 09:00-10:30<TAB>
            Abmelden
            Termin wechseln
            Kontakt
            Impressum
            """.replace("<TAB>", "\t");

    private static final String GANZE_SEITE = """
            Startseite<TAB>Studium<TAB>Prüfungen<TAB>Meine Prüfungen
            Menü Aktuelles Veranstaltungen Hilfe
            Prüfungen von Erika Beispiel
            Semester:<TAB>WiSe 25/26<TAB>SoSe 26<TAB>WiSe 26/27
            WiSe 26/27
            """.replace("<TAB>", "\t") + TABELLE;

    @Test
    void ganzeSeiteMitMenueLiestAllePruefungenUndDasSemester() {
        var e = KlausurTerminParser.lesen(GANZE_SEITE);
        assertEquals("WiSe 26/27", e.semester());
        assertEquals(4, e.zeilen().size());
        var rec = e.zeilen().get(1);
        assertEquals("99-002.2", rec.nummer());
        assertEquals("Beispielrecht", rec.name()); // das Zusatzkürzel " - Z2" gehört nicht zum Namen
        assertEquals("BWL-BSP-REC", rec.kuerzel());
        assertEquals(Pruefungsform.KLAUSUR, rec.art());
        assertEquals(LocalDate.of(2027, 2, 1), rec.datum());
        assertEquals(LocalTime.of(16, 15), rec.uhrzeit());
    }

    @Test
    void nurTabelleOhneMenueUndOhneBeschriftung() {
        var e = KlausurTerminParser.lesen(TABELLE);
        assertNull(e.beschriftung()); // keine Beschriftung: nur die Prüfdaten (Feb. 2027) nennen ein Semester
        assertEquals("WiSe 26/27", e.semester());
        assertEquals(4, e.zeilen().size());
    }

    @Test
    void zeileOhneDatumIstEinReferatOhneTermin() {
        var z = KlausurTerminParser.lesen(TABELLE).zeilen().get(0);
        assertEquals("99-138", z.nummer());
        assertEquals("Proseminar Beispielthema", z.name());
        assertEquals("INF-PROS", z.kuerzel());
        assertNull(z.datum());
        assertEquals(Pruefungsform.REFERAT_AUSARBEITUNG, z.art());
    }

    @Test
    void nameMitKlammernBleibtErhalten() {
        var z = KlausurTerminParser.lesen(TABELLE).zeilen().get(2);
        assertEquals("Grundlagen Beispiel (BSc)", z.name());
        assertEquals("BWL-BSP-GRU", z.kuerzel());
        assertEquals(LocalDate.of(2027, 2, 10), z.datum());
    }

    @Test
    void fehlendeKlammerzeileNimmtDieNummerAlsKuerzel() {
        var z = KlausurTerminParser.lesen(TABELLE).zeilen().get(3);
        assertEquals("InfB-BSP 1", z.nummer());
        assertEquals("InfB-BSP 1", z.kuerzel());
        assertEquals("Beispielentwicklung I", z.name());
        assertEquals(LocalTime.of(9, 0), z.uhrzeit());
    }

    @Test
    void windowsZeilenendenUndGeschuetzteLeerzeichen() {
        String windows = TABELLE.replace("\n", "\r\n").replace("Beispielthema", "Beispiel thema");
        var e = KlausurTerminParser.lesen(windows);
        assertEquals(4, e.zeilen().size());
        assertEquals("Proseminar Beispiel thema", e.zeilen().get(0).name());
        assertEquals(LocalDate.of(2027, 2, 17), e.zeilen().get(3).datum());
    }

    @Test
    void leereZeilenZwischenDenTeilenStoeren() {
        String luftig = "99-1<TAB>\n\nName Eins\n\n(KUE Name Eins)\n\nKlausur<TAB>Mo, 1. Feb. 2027 09:00<TAB>\n".replace("<TAB>", "\t");
        var z = KlausurTerminParser.lesen(luftig).zeilen();
        assertEquals(1, z.size());
        assertEquals("KUE", z.get(0).kuerzel());
    }

    @Test
    void monateMitUndOhnePunktUndSemesterFormen() {
        for (String monat : new String[] {"1. Feb. 2027", "1 Feb 2027", "1. Februar 2027", "01.02.2027"}) {
            String text = "9-1\t\nName\nKlausur\tMo, " + monat + " 09:00\t\n";
            assertEquals(LocalDate.of(2027, 2, 1), KlausurTerminParser.lesen(text).zeilen().get(0).datum(), monat);
        }
        assertEquals(LocalDate.of(2027, 3, 4), KlausurTerminParser.lesen("9-1\t\nName\nKlausur\t4. März 2027\t\n").zeilen().get(0).datum());
        assertEquals("SoSe 27", KlausurTerminParser.lesen("Semester:\nSommersemester 2027").semester());
        assertEquals("WiSe 26/27", KlausurTerminParser.lesen("Semester:\nWintersemester 2026/2027").semester());
    }

    @Test
    void jedeSchreibweiseDesSemestersWirdErkannt() {
        String[][] formen = {
                {"WiSe 26/27", "WiSe 26/27"}, {"WiSe. 26/27", "WiSe 26/27"}, {"wise 26/27", "WiSe 26/27"}, {"WS 26/27", "WiSe 26/27"},
                {"W.S. 26/27", "WiSe 26/27"}, {"WS. 26/27", "WiSe 26/27"}, {"WiSe 2026/27", "WiSe 26/27"}, {"WiSe 2026/2027", "WiSe 26/27"},
                {"Wintersemester 2026/27", "WiSe 26/27"}, {"WINTERSEMESTER 2026/2027", "WiSe 26/27"},
                {"SoSe 26", "SoSe 26"}, {"SoSe. 26", "SoSe 26"}, {"SS 26", "SoSe 26"}, {"SS. 26", "SoSe 26"}, {"S.S. 26", "SoSe 26"},
                {"sose 2026", "SoSe 26"}, {"SoSe 2026", "SoSe 26"}, {"Sommersemester 2026", "SoSe 26"}, {"sommersemester 26", "SoSe 26"}};
        for (String[] form : formen) {
            assertNull(KlausurTerminParser.lesen(form[0]).semester(), "ohne Beschriftung kein Semester: " + form[0]);
            assertEquals(form[1], KlausurTerminParser.lesen("Semester:\n" + form[0] + "\n").semester(), "Wert darunter: " + form[0]);
            assertEquals(form[1], KlausurTerminParser.lesen("Semester:\n\n" + form[0] + "\n").semester(), "Leerzeile dazwischen: " + form[0]);
            assertEquals(form[1], KlausurTerminParser.lesen("Semester: " + form[0] + "\n").semester(), "Wert in der Zeile: " + form[0]);
            assertNull(KlausurTerminParser.lesen(form[0] + "\nSemester:\n").semester(), "Wert davor zählt nicht: " + form[0]);
        }
    }

    @Test
    void beiMehrerenSemesternZaehltDasBeiDenPruefungszeilen() {
        // Auswahlliste oben (drei Semester in einer Zeile), das gewählte Semester steht allein direkt über der Tabelle
        String text = "Semester:\tWiSe 25/26\tSoSe 26\tWiSe 26/27\nWS 25/26\nlanger Text dazwischen\n\n\n\nSemester:\nSS 26\n" + TABELLE;
        assertEquals("SoSe 26", KlausurTerminParser.lesen(text).semester());
        // ein Semester hinter der Tabelle (Fußzeile) zählt weniger als das davor
        assertEquals("WiSe 26/27", KlausurTerminParser.lesen("Semester:\nWS 26/27\n" + TABELLE + "SoSe 27\nWiSe 30/31\n").semester());
        // nur eine Auswahlliste hinter der Beschriftung: sie wird ignoriert, es gelten die Prüfdaten (Feb. 2027 = WiSe 26/27)
        var liste = KlausurTerminParser.lesen("Semester:\tWiSe 25/26\tSoSe 26\n" + TABELLE);
        assertNull(liste.beschriftung());
        assertEquals("WiSe 26/27", liste.semester());
    }

    private static final String MENUE = """
            Vorlesungsverzeichnis
            WiSe 26/27
            SoSe 26
            WiSe 25/26
            SoSe 25
            Extracurriculare Veranstaltungen
            WiSe 26/27
            SoSe 26
            WiSe 25/26
            SoSe 25
            """;
    private static final String SOSE_26 = "99-1	\nName Eins\n(KUE Name Eins)\nKlausur	Mo, 6. Juli 2026 09:00-10:30	\n";
    private static final String LABEL_SOSE_26 = "Wählen Sie ein Semester\nSemester:\n\nSoSe 26\nAnmeldung zu Prüfungen\n";

    @Test
    void dasMenueMitVielenSemesterZeilenWirdIgnoriertNurDieBeschriftungZaehlt() {
        // Menü davor, dazwischen und dahinter: immer SoSe 26 (die Zeile direkt nach "Semester:")
        assertEquals("SoSe 26", KlausurTerminParser.lesen(MENUE + LABEL_SOSE_26 + SOSE_26).semester());
        assertEquals("SoSe 26", KlausurTerminParser.lesen(LABEL_SOSE_26 + SOSE_26 + MENUE).semester());
        assertEquals("SoSe 26", KlausurTerminParser.lesen(LABEL_SOSE_26 + MENUE + SOSE_26).semester());
        assertEquals("SoSe 26", KlausurTerminParser.lesen(MENUE + LABEL_SOSE_26 + MENUE + SOSE_26 + MENUE).beschriftung());
    }

    @Test
    void ohneBeschriftungGewinntDasSemesterDerPruefdaten() {
        // Menü ohne "Semester:": die Menüzeilen zählen nie; Juli 2026 = SoSe 26
        var e = KlausurTerminParser.lesen(MENUE + SOSE_26);
        assertNull(e.beschriftung());
        assertEquals("SoSe 26", e.semester());
        assertEquals("WiSe 26/27", KlausurTerminParser.lesen("99-1	\nN\nKlausur	15. Jan. 2027	\n").semester()); // Jan-Mär = WiSe des Vorjahres
        assertEquals("WiSe 26/27", KlausurTerminParser.lesen("99-1	\nN\nKlausur	1. Okt. 2026	\n").semester());
        assertEquals("SoSe 26", KlausurTerminParser.lesen("99-1	\nN\nKlausur	1. Apr. 2026	\n").semester());
        assertEquals("SoSe 26", KlausurTerminParser.lesen("99-1	\nN\nKlausur	30. Sep. 2026	\n").semester());
        // ohne Beschriftung und ohne Daten gibt es kein Textsemester
        assertNull(KlausurTerminParser.lesen(MENUE).semester());
        assertNull(KlausurTerminParser.lesen("99-1	\nN\nKlausur	k.Terminbuchung	\n" + MENUE).semester());
    }

    @Test
    void widersprechenSichBeschriftungUndPruefdatenGewinntDieBeschriftung() {
        var e = KlausurTerminParser.lesen("Semester:\nWiSe 26/27\n" + SOSE_26); // Juli 2026 gehört zu SoSe 26
        assertEquals("WiSe 26/27", e.semester());
        assertEquals("WiSe 26/27", e.beschriftung());
        assertEquals("SoSe 26", e.daten());
        assertTrue(e.widerspruch());
        assertFalse(KlausurTerminParser.lesen(LABEL_SOSE_26 + SOSE_26).widerspruch());
        assertFalse(KlausurTerminParser.lesen(SOSE_26).widerspruch());
    }

    @Test
    void artenWerdenOhneRuecksichtAufGrossUndKleinschreibungErkanntUnbekanntesIstSonstige() {
        String[][] arten = {{"Online tests", "SONSTIGE"}, {"ONLINE TESTS", "SONSTIGE"}, {"Referat und Mündliche Prüfung", "REFERAT_MUENDLICH"},
                {"REFERAT UND MÜNDLICHE PRÜFUNG", "REFERAT_MUENDLICH"}, {"referat und mündliche prüfung", "REFERAT_MUENDLICH"},
                {"Mündliche Prüfung", "MUENDLICH"}, {"Klausur", "KLAUSUR"}, {"KLAUSUR", "KLAUSUR"}, {"klausur", "KLAUSUR"}};
        for (String[] a : arten) {
            String text = "99-1	\nName\n" + a[0] + "	Mo, 1. Feb. 2027 09:00-10:30	\n";
            assertEquals(Pruefungsform.valueOf(a[1]), KlausurTerminParser.lesen(text).zeilen().get(0).art(), a[0]);
        }
        // eine Art, die die App nicht kennt, wird "Sonstige"
        assertEquals(Pruefungsform.SONSTIGE, KlausurTerminParser.lesen("99-1	\nName\nIrgendwas Neues	Mo, 1. Feb. 2027 09:00	\n").zeilen().get(0).art());
    }

    @Test
    void zeileMitAusgewaehltStattAbmeldenUndNummerMitLeerzeichenWirdGelesen() {
        String text = "InfB-SE 2	\nSoftware Engineering\n(INF-SE Software Engineering)\nKlausur	Mi, 3. Feb. 2027 10:00-11:30	Ausgewählt\n"
                + "99-5	\nAndere\nKlausur	Mi, 3. Feb. 2027 12:00	\nAbmelden\nTermin wechseln\n";
        var e = KlausurTerminParser.lesen(text);
        assertEquals(2, e.zeilen().size());
        assertEquals("InfB-SE 2", e.zeilen().get(0).nummer());
        assertEquals("INF-SE", e.zeilen().get(0).kuerzel());
        assertEquals(LocalTime.of(10, 0), e.zeilen().get(0).uhrzeit());
        assertEquals("InfB-SE 2", KlausurTerminParser.lesen("InfB-SE 2	\nSoftware Engineering\nKlausur	Mi, 3. Feb. 2027 10:00	Ausgewählt\n").zeilen().get(0).kuerzel());
    }

    @Test
    void woerterMitSsOderWsGeltenNichtAlsSemester() {
        assertNull(KlausurTerminParser.lesen("Bonus 2026\nAssessment 26\nNews 2026/27\n").semester());
    }

    @Test
    void derNameImKopfTauchtNirgendwoAuf() {
        var e = KlausurTerminParser.lesen(GANZE_SEITE);
        assertFalse(e.toString().contains("Erika"));
        assertFalse(e.toString().contains("Beispiel für Erika"));
        assertTrue(KlausurTerminParser.lesen("Prüfungen von Erika Beispiel\n").zeilen().isEmpty());
    }

    @Test
    void menueUndUnsinnErgebenKeinePruefung() {
        assertTrue(KlausurTerminParser.lesen("Menü\n2027 ist ein Jahr\nKlausur\tohne Datum\n").zeilen().isEmpty());
        assertTrue(KlausurTerminParser.lesen(null).zeilen().isEmpty());
        assertTrue(KlausurTerminParser.lesen("9-1\t\nName\nKlausur\t31. Feb. 2027\t\n").zeilen().isEmpty());
    }
}
