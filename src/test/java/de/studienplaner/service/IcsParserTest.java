package de.studienplaner.service;

import de.studienplaner.service.IcsParser.Grund;
import de.studienplaner.service.IcsParser.Termin;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Der ICS-Parser (rein, nur erfundene Texte): Zeiten, Serien, Datenschutz, Grenzen. Das Datum "heute" ist der 13.11.2026. */
class IcsParserTest {

    private static final LocalDate HEUTE = LocalDate.of(2026, 11, 13);

    private static String kalender(String prodid, String... ereignisse) {
        return "BEGIN:VCALENDAR\r\nVERSION:2.0\r\nPRODID:" + prodid + "\r\n" + String.join("", ereignisse) + "END:VCALENDAR\r\n";
    }

    private static String ereignis(String... zeilen) {
        return "BEGIN:VEVENT\r\n" + String.join("\r\n", zeilen) + "\r\nEND:VEVENT\r\n";
    }

    private static IcsParser.Ergebnis lesen(String... ereignisse) {
        return IcsParser.lesen(kalender("-//Test//DE", ereignisse), HEUTE);
    }

    @Test
    void einTerminMitZeitzoneUndMitUtcWirdNachBerlinGerechnet() {
        var e = lesen(ereignis("UID:a1", "SUMMARY:Alpha", "DTSTART;TZID=Europe/Berlin:20261112T100000", "DTEND;TZID=Europe/Berlin:20261112T113000", "LOCATION:Raum 1"),
                ereignis("UID:a2", "SUMMARY:Beta", "DTSTART:20261112T090000Z", "DTEND:20261112T100000Z"),
                ereignis("UID:a3", "SUMMARY:Gamma", "DTSTART:20260715T090000Z", "DTEND:20260715T100000Z"));
        assertThat(e.termine()).extracting(Termin::beginn).containsExactly(LocalDateTime.of(2026, 11, 12, 10, 0), LocalDateTime.of(2026, 11, 12, 10, 0),
                LocalDateTime.of(2026, 7, 15, 11, 0)); // Winter +1, Sommer +2
        assertThat(e.termine().get(0).ende()).isEqualTo(LocalDateTime.of(2026, 11, 12, 11, 30));
        assertThat(e.termine().get(0).ort()).isEqualTo("Raum 1");
        assertThat(e.erkannt()).isEqualTo(3);
        assertThat(e.uebersprungenGesamt()).isZero();
    }

    @Test
    void ganztaegigUndFehlendesEndeUndZeitzonenloseZeit() {
        var e = lesen(ereignis("UID:g1", "SUMMARY:Frei", "DTSTART;VALUE=DATE:20261120"),
                ereignis("UID:g2", "SUMMARY:Zwei Tage", "DTSTART;VALUE=DATE:20261120", "DTEND;VALUE=DATE:20261122"),
                ereignis("UID:g3", "SUMMARY:Ohne Ende", "DTSTART;TZID=Europe/Berlin:20261120T080000"),
                ereignis("UID:g4", "SUMMARY:Ohne Zone", "DTSTART:20261120T080000"));
        assertThat(e.termine().get(0).ganztaegig()).isTrue();
        assertThat(e.termine().get(0).ende()).isEqualTo(LocalDateTime.of(2026, 11, 21, 0, 0));
        assertThat(e.termine().get(1).ende()).isEqualTo(LocalDateTime.of(2026, 11, 22, 0, 0));
        assertThat(e.termine().get(2).ende()).as("ohne Ende bleibt null").isNull();
        assertThat(e.termine().get(3).beginn()).as("ohne Zone gilt Berlin").isEqualTo(LocalDateTime.of(2026, 11, 20, 8, 0));
    }

    @Test
    void eineUnbekannteZeitzoneWirdUebersprungenUndGezaehlt() {
        var e = lesen(ereignis("UID:z1", "SUMMARY:Fremd", "DTSTART;TZID=Mars/Olympus:20261120T080000"),
                ereignis("UID:z2", "SUMMARY:Ohne Beginn"), ereignis("UID:z3", "SUMMARY:Kaputt", "DTSTART:morgen"),
                ereignis("UID:z4", "SUMMARY:Abgesagt", "STATUS:CANCELLED", "DTSTART:20261120T080000Z"));
        assertThat(e.termine()).isEmpty();
        assertThat(e.uebersprungen()).containsEntry(Grund.ZEITZONE, 1).containsEntry(Grund.OHNE_BEGINN, 2).containsEntry(Grund.ABGESAGT, 1);
    }

    @Test
    void faltungEscapesUndVerworfeneFelderBleibenDraussen() {
        String text = kalender("-//Test//DE", "BEGIN:VEVENT\r\nUID:d1\r\nSUMMARY:Lan\r\n gen\\, mit \\n Umbruch\r\nORGANIZER;CN=Erika Beispiel:mailto:erika@example.org\r\n"
                + "ATTENDEE;CN=Erika Beispiel:mailto:erika@example.org\r\nDESCRIPTION:Erika Beispiel schreibt\r\n  hier etwas\r\nCONTACT:Erika Beispiel\r\nURL:http://example.org/erika\r\n"
                + "X-FREI:Erika Beispiel\r\nDTSTART:20261120T080000Z\r\nBEGIN:VALARM\r\nDESCRIPTION:Erika Beispiel\r\nEND:VALARM\r\nEND:VEVENT\r\n");
        var e = IcsParser.lesen(text, HEUTE);
        assertThat(e.termine()).hasSize(1);
        assertThat(e.termine().get(0).titel()).isEqualTo("Langen, mit Umbruch");
        assertThat(e.toString()).doesNotContain("Erika").doesNotContain("erika");
        assertThat(IcsParser.entfalten(text)).noneMatch(z -> z.contains("Erika"));
    }

    @Test
    void eineSerieWirdAufgefaltetMitCountUndAusnahmen() {
        var e = lesen(ereignis("UID:s1", "SUMMARY:Vorlesung", "DTSTART;TZID=Europe/Berlin:20261019T100000", "DTEND;TZID=Europe/Berlin:20261019T113000",
                "RRULE:FREQ=WEEKLY;COUNT=14", "EXDATE;TZID=Europe/Berlin:20261102T100000"));
        assertThat(e.termine()).hasSize(13);
        assertThat(e.termine()).allMatch(t -> "s1".equals(t.uid()) && t.beginn().getHour() == 10 && t.ende().getHour() == 11);
        assertThat(e.termine()).extracting(Termin::vorkommen).doesNotContain(LocalDate.of(2026, 11, 2)).contains(LocalDate.of(2026, 10, 19), LocalDate.of(2027, 1, 18));
    }

    @Test
    void untilUndIntervallUndTaeglich() {
        var woechentlich = lesen(ereignis("UID:u1", "SUMMARY:A", "DTSTART;TZID=Europe/Berlin:20261019T100000", "RRULE:FREQ=WEEKLY;INTERVAL=2;UNTIL=20261231T000000Z"));
        assertThat(woechentlich.termine()).extracting(t -> t.vorkommen().toString()).containsExactly("2026-10-19", "2026-11-02", "2026-11-16", "2026-11-30", "2026-12-14", "2026-12-28");
        var taeglich = lesen(ereignis("UID:u2", "SUMMARY:B", "DTSTART;VALUE=DATE:20261120", "RRULE:FREQ=DAILY;UNTIL=20261123"));
        assertThat(taeglich.termine()).hasSize(4).allMatch(Termin::ganztaegig);
    }

    @Test
    void dieSommerzeitUmstellungBleibtInDerOrtszeitRichtig() {
        // 25.10.2026 (Sonntag): Ende der Sommerzeit. Mit Zone bleibt 10:00 Berlin, in UTC (09:00Z) wandert die Ortszeit von 11:00 auf 10:00.
        var zone = lesen(ereignis("UID:w1", "SUMMARY:Zone", "DTSTART;TZID=Europe/Berlin:20261024T100000", "RRULE:FREQ=DAILY;COUNT=3"));
        assertThat(zone.termine()).extracting(t -> t.beginn().toString()).containsExactly("2026-10-24T10:00", "2026-10-25T10:00", "2026-10-26T10:00");
        var utc = lesen(ereignis("UID:w2", "SUMMARY:Utc", "DTSTART:20261024T090000Z", "DTEND:20261024T100000Z", "RRULE:FREQ=DAILY;COUNT=3"));
        assertThat(utc.termine()).extracting(t -> t.beginn().toString()).containsExactly("2026-10-24T11:00", "2026-10-25T10:00", "2026-10-26T10:00");
        assertThat(utc.termine()).extracting(t -> t.ende().toString()).containsExactly("2026-10-24T12:00", "2026-10-25T11:00", "2026-10-26T11:00");
        // 28.03.2027 (Sonntag): Beginn der Sommerzeit
        var fruehling = lesen(ereignis("UID:w3", "SUMMARY:Fruehling", "DTSTART;TZID=Europe/Berlin:20270327T100000", "DTEND;TZID=Europe/Berlin:20270327T110000", "RRULE:FREQ=DAILY;COUNT=3"));
        assertThat(fruehling.termine()).extracting(t -> t.beginn().toString()).containsExactly("2027-03-27T10:00", "2027-03-28T10:00", "2027-03-29T10:00");
        var fruehlingUtc = lesen(ereignis("UID:w4", "SUMMARY:FruehlingUtc", "DTSTART:20270327T090000Z", "RRULE:FREQ=DAILY;COUNT=3"));
        assertThat(fruehlingUtc.termine()).extracting(t -> t.beginn().toString()).containsExactly("2027-03-27T10:00", "2027-03-28T11:00", "2027-03-29T11:00");
    }

    @Test
    void eineSerieOhneEndeGehtNurBis24MonateNachHeute() {
        var e = lesen(ereignis("UID:o1", "SUMMARY:Offen", "DTSTART;TZID=Europe/Berlin:20261113T100000", "RRULE:FREQ=WEEKLY"));
        assertThat(e.termine()).hasSizeBetween(104, 106).allMatch(Termin::begrenzt);
        assertThat(e.termine().get(e.termine().size() - 1).vorkommen()).isBeforeOrEqualTo(HEUTE.plusMonths(24));
    }

    @Test
    void unterstuetzteUndFremdeRegeln() {
        var e = lesen(ereignis("UID:r1", "SUMMARY:Monat", "DTSTART;TZID=Europe/Berlin:20261113T100000", "RRULE:FREQ=MONTHLY;COUNT=3"),
                ereignis("UID:r2", "SUMMARY:Zwei Tage", "DTSTART;TZID=Europe/Berlin:20261113T100000", "RRULE:FREQ=WEEKLY;BYDAY=MO,FR;COUNT=3"),
                ereignis("UID:r3", "SUMMARY:Ein Tag", "DTSTART;TZID=Europe/Berlin:20261113T100000", "RRULE:FREQ=WEEKLY;BYDAY=FR;COUNT=3"),
                ereignis("UID:r4", "SUMMARY:Ueberschrieben", "RECURRENCE-ID;TZID=Europe/Berlin:20261120T100000", "DTSTART;TZID=Europe/Berlin:20261121T100000"));
        assertThat(e.termine()).filteredOn(Termin::regel).extracting(Termin::uid).containsExactly("r1", "r2", "r4");
        assertThat(e.termine()).filteredOn(t -> "r3".equals(t.uid())).hasSize(3);
        assertThat(e.uebersprungen()).containsEntry(Grund.REGEL, 3);
    }

    @Test
    void mehrAls5000TermineSindEineMeldungMitGrund() {
        assertThatThrownBy(() -> lesen(ereignis("UID:v1", "SUMMARY:Viele", "DTSTART;TZID=Europe/Berlin:20261113T100000", "RRULE:FREQ=DAILY;COUNT=6000")))
                .isInstanceOf(ImportFehler.class).hasMessage(IcsText.ZU_VIELE);
        var genau = lesen(ereignis("UID:v2", "SUMMARY:Genau", "DTSTART;TZID=Europe/Berlin:20261113T100000", "RRULE:FREQ=DAILY;COUNT=5000"));
        assertThat(genau.termine()).hasSize(5000);
    }

    @Test
    void diePruefungWirdUeberTitelUndKategorienErkannt() {
        var e = lesen(ereignis("UID:p1", "SUMMARY:Klausur Alpha", "DTSTART:20261120T080000Z"), ereignis("UID:p2", "SUMMARY:Vorlesung", "CATEGORIES:Prüfung,Test", "DTSTART:20261120T080000Z"),
                ereignis("UID:p3", "SUMMARY:Vorlesung", "DTSTART:20261120T080000Z"));
        assertThat(e.termine()).extracting(Termin::pruefung).containsExactly(true, true, false);
    }

    @Test
    void dieQuelleWirdAusDemProdidUndDenUidsErkannt() {
        assertThat(IcsVorschau.erkennen(IcsParser.lesen(kalender("-//Moodle Pty. Ltd.//Moodle//EN", ereignis("UID:1@moodle.example", "DTSTART:20261120T080000Z")), HEUTE).merkmale()))
                .isEqualTo(IcsVorschau.Quelle.MOODLE);
        assertThat(IcsVorschau.erkennen(IcsParser.lesen(kalender("-//STiNE//Termine//DE", ereignis("UID:1", "DTSTART:20261120T080000Z")), HEUTE).merkmale()))
                .isEqualTo(IcsVorschau.Quelle.STINE);
        assertThat(IcsVorschau.erkennen(IcsParser.lesen(kalender("-//Irgendwer//DE", ereignis("UID:1", "DTSTART:20261120T080000Z")), HEUTE).merkmale())).isNull();
        assertThat(IcsVorschau.erkennen(IcsParser.lesen(kalender("-//Moodle//EN", ereignis("UID:1@stine.example", "DTSTART:20261120T080000Z")), HEUTE).merkmale()))
                .as("gemischte Merkmale: nie raten").isNull();
        assertThat(IcsVorschau.erkennen(IcsParser.lesen(kalender("-//Moodle STiNE//EN", ereignis("UID:1", "DTSTART:20261120T080000Z")), HEUTE).merkmale())).isNull();
    }

    @Test
    void eineLangeUidWirdZumHash() {
        String lang = "x".repeat(300);
        var e = lesen(ereignis("UID:" + lang, "SUMMARY:A", "DTSTART:20261120T080000Z"));
        assertThat(e.termine().get(0).uid()).startsWith("sha256:").hasSizeLessThan(255);
    }

    @Test
    void zeitenAusserhalbDesKalendersWerdenUebersprungen() {
        var e = lesen(ereignis("UID:j1", "SUMMARY:Alt", "DTSTART:19900101T080000Z"));
        assertThat(e.termine()).isEmpty();
        assertThat(e.uebersprungen()).containsEntry(Grund.UNGUELTIG, 1);
    }

    @Test
    void dieMeldungNenntNurZahlen() {
        var e = lesen(ereignis("UID:m1", "SUMMARY:Geheimer Titel", "DTSTART:20261120T080000Z"), ereignis("UID:m2", "SUMMARY:Anderer Titel", "DTSTART;TZID=Mars/X:20261120T080000"));
        String meldung = IcsText.gelesen(e.erkannt(), e.uebersprungen());
        assertThat(meldung).isEqualTo("1 Termin erkannt, 1 übersprungen (1 unbekannte Zeitzone).").doesNotContain("Titel").doesNotContain("m1");
    }

    @Test
    void eineDateiOhneTermineIstLeer() {
        assertThat(IcsParser.lesen(kalender("-//Test//DE"), HEUTE).termine()).isEmpty();
        assertThat(IcsParser.lesen(kalender("-//Test//DE"), HEUTE).fruehestes()).isNull();
    }

    // ---------- Block C2: Struktur der echten Exporte (erfundene Inhalte) ----------

    /** F6: Die Stine-artige Datei wird ganz gelesen; die VTIMEZONE (mit STANDARD/DAYLIGHT, DTSTART 1601 und RRULE) zählt weder als Termin noch als Regel. */
    @Test
    void dieStineArtigeDateiWirdGanzGelesenUndAlsStineErkannt() {
        IcsParser.Ergebnis e = IcsParser.lesen(IcsBeispiele.stineNovember(), IcsBeispiele.HEUTE);
        assertThat(e.erkannt()).isEqualTo(33);
        assertThat(e.uebersprungen()).isEmpty();
        assertThat(e.merkmale().prodidStine()).isTrue();
        assertThat(e.merkmale().prodidMoodle()).isFalse();
        assertThat(e.termine()).allSatisfy(t -> {
            assertThat(t.kategorie()).as("leeres CATEGORIES: keine Kategorie").isNull();
            assertThat(t.regel()).isFalse();
        });
        Termin erster = e.termine().get(0);
        assertThat(erster.beginn()).isEqualTo(LocalDateTime.of(2026, 11, 2, 8, 15));
        assertThat(erster.ende()).isEqualTo(LocalDateTime.of(2026, 11, 2, 9, 45));
        assertThat(erster.ort()).isEqualTo("Hörsaal Süd (Musterstraße 12) - Raum 0.03");
        assertThat(erster.toString()).as("nie Titel oder UID in einer Ausgabe").doesNotContain("Beispieltheorie").doesNotContain("4877");
    }

    /** F6: an den Umstelltagen gilt CampusNetZeit wie Europe/Berlin; mit Z wird umgerechnet. */
    @Test
    void campusNetZeitAnDenUmstelltagenWieBerlin() {
        for (String zone : new String[] {"CampusNetZeit", "Europe/Berlin"}) {
            String text = IcsBeispiele.stineDatei(java.util.List.of(
                    "BEGIN:VEVENT\r\nUID:1\r\nSUMMARY:Vor\r\nDTSTART;TZID=" + zone + ":20261025T013000\r\nDTEND;TZID=" + zone + ":20261025T040000\r\nEND:VEVENT\r\n",
                    "BEGIN:VEVENT\r\nUID:2\r\nSUMMARY:Nach\r\nDTSTART;TZID=" + zone + ":20270328T013000\r\nDTEND;TZID=" + zone + ":20270328T040000\r\nEND:VEVENT\r\n"));
            IcsParser.Ergebnis e = IcsParser.lesen(text, HEUTE);
            assertThat(e.erkannt()).as(zone).isEqualTo(2);
            assertThat(e.termine().get(0).beginn()).isEqualTo(LocalDateTime.of(2026, 10, 25, 1, 30));
            assertThat(e.termine().get(0).ende()).isEqualTo(LocalDateTime.of(2026, 10, 25, 4, 0));
            assertThat(e.termine().get(1).beginn()).isEqualTo(LocalDateTime.of(2027, 3, 28, 1, 30));
        }
        // mit Z: 00:30 UTC am 25.10. ist noch Sommerzeit (02:30), 02:30 UTC schon Winterzeit (03:30); 28.03.: 00:30 UTC = 01:30, 01:30 UTC = 03:30
        var e = lesen(ereignis("UID:z1", "SUMMARY:A", "DTSTART:20261025T003000Z"), ereignis("UID:z2", "SUMMARY:B", "DTSTART:20261025T023000Z"),
                ereignis("UID:z3", "SUMMARY:C", "DTSTART:20270328T003000Z"), ereignis("UID:z4", "SUMMARY:D", "DTSTART:20270328T013000Z"));
        assertThat(e.termine()).extracting(Termin::beginn).containsExactly(LocalDateTime.of(2026, 10, 25, 2, 30), LocalDateTime.of(2026, 10, 25, 3, 30),
                LocalDateTime.of(2027, 3, 28, 1, 30), LocalDateTime.of(2027, 3, 28, 3, 30));
    }

    /** F6: Eine VTIMEZONE, die nicht der EU-Regel entspricht, ist unbekannt: die Termine zählen als "Zeitzone", nie geraten. */
    @Test
    void eineFremdeVtimezoneWirdNichtGeraten() {
        String fremd = IcsBeispiele.campusNetZeitzone().replace("BYMONTH=10", "BYMONTH=11");
        String text = "BEGIN:VCALENDAR\r\nPRODID:" + IcsBeispiele.STINE_PRODID + "\r\n" + fremd
                + "BEGIN:VEVENT\r\nUID:1\r\nSUMMARY:X\r\nDTSTART;TZID=CampusNetZeit:20261120T081500\r\nEND:VEVENT\r\nEND:VCALENDAR\r\n";
        IcsParser.Ergebnis e = IcsParser.lesen(text, HEUTE);
        assertThat(e.erkannt()).isZero();
        assertThat(e.uebersprungen()).containsEntry(Grund.ZEITZONE, 1).doesNotContainKey(Grund.REGEL);
    }

    /** F6: Moodle-artig: TAB-Faltung, lange DESCRIPTION wird übersprungen, DTSTART = DTEND (Länge 0), Kategorie gelesen, 22:59Z = 23:59 Berlin. */
    @Test
    void dieMoodleArtigeDateiMitLaengeNullUndKategorie() {
        IcsParser.Ergebnis e = IcsParser.lesen(IcsBeispiele.moodleNovember(), IcsBeispiele.HEUTE);
        assertThat(e.erkannt()).isEqualTo(11);
        assertThat(e.uebersprungen()).isEmpty();
        assertThat(e.merkmale().prodidMoodle()).isTrue();
        assertThat(e.merkmale().prodidStine()).isFalse();
        Termin t = e.termine().get(1);
        assertThat(t.beginn()).isEqualTo(LocalDateTime.of(2026, 11, 4, 23, 59));
        assertThat(t.ende()).as("Länge 0: kein Ende").isNull();
        assertThat(t.kategorie()).isEqualTo("SE1 WS 26/27");
        assertThat(e.termine().get(2).beginn()).isEqualTo(LocalDateTime.of(2026, 11, 6, 20, 0));
        assertThat(e.termine().get(2).kategorie()).isEqualTo("ABC2627");
        // die DESCRIPTION kommt nie in eine Zeile: das Entfalten wirft sie samt aller TAB-Fortsetzungen weg
        assertThat(IcsParser.entfalten(IcsBeispiele.moodleNovember())).noneMatch(z -> z.contains("Erika") || z.contains("Zeile 5 mit"));
    }

    @Test
    void eineFaltungMitTabUndMitLeerzeichenIstGleich() {
        var tab = lesen(ereignis("UID:f1", "SUMMARY:Lange\r\n\t Vorlesung", "DTSTART:20261120T080000Z"));
        var leer = lesen(ereignis("UID:f1", "SUMMARY:Lange\r\n  Vorlesung", "DTSTART:20261120T080000Z"));
        assertThat(tab.termine().get(0).titel()).isEqualTo("Lange Vorlesung").isEqualTo(leer.termine().get(0).titel());
    }
}
