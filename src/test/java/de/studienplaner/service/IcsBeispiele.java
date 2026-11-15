package de.studienplaner.service;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Erfundene ICS-Dateien in der STRUKTUR der echten Exporte (Block C2, Fakten vom Nutzer geprüft); alle Titel, Orte, Namen und UIDs sind erfunden.
 * <ul>
 *   <li>Stine (CampusNet): PRODID Datenlotsen, CRLF, Leerzeilen zwischen den Blöcken, VTIMEZONE "CampusNetZeit" mit STANDARD/DAYLIGHT (DTSTART 1601,
 *       RRULE der Zeitzone), Einzeltermine mit eigener UID aus Ziffern, SEQUENCE, DTSTAMP, leeres CATEGORIES, keine RRULE an Terminen.</li>
 *   <li>Moodle: PRODID Moodle, CRLF, keine Leerzeilen, gefaltete Zeilen mit TAB, sehr lange DESCRIPTION mit Escapes, DTSTART = DTEND in UTC (Z), UID mit Domain,
 *       CLASS, LAST-MODIFIED, CATEGORIES mit dem Kurs.</li>
 * </ul>
 * Festes Heute der Rauchtests: Sa 14.11.2026.
 */
final class IcsBeispiele {

    private IcsBeispiele() {
    }

    static final LocalDate HEUTE = LocalDate.of(2026, 11, 14);

    static final String STINE_PRODID = "-//Datenlotsen Informationssysteme GmbH//CampusNet//DE";
    static final String MOODLE_PRODID = "-//Moodle Pty Ltd//NONSGML Moodle Version 2024100700//EN";

    /** Die VTIMEZONE des Stine-Exports (EU-Regel, eigener Name statt IANA). */
    static String campusNetZeitzone() {
        return String.join("\r\n", "BEGIN:VTIMEZONE", "TZID:CampusNetZeit", "BEGIN:STANDARD", "DTSTART:16011028T030000",
                "RRULE:FREQ=YEARLY;BYDAY=-1SU;BYMONTH=10", "TZOFFSETFROM:+0200", "TZOFFSETTO:+0100", "END:STANDARD", "BEGIN:DAYLIGHT",
                "DTSTART:16010325T020000", "RRULE:FREQ=YEARLY;BYDAY=-1SU;BYMONTH=3", "TZOFFSETFROM:+0100", "TZOFFSETTO:+0200", "END:DAYLIGHT", "END:VTIMEZONE") + "\r\n";
    }

    /** Ein Stine-Termin (Einzeltermin, Zeiten in CampusNetZeit). */
    static String stineTermin(String uid, String titel, LocalDate tag, String von, String bis, String ort) {
        String d = String.format("%04d%02d%02d", tag.getYear(), tag.getMonthValue(), tag.getDayOfMonth());
        return String.join("\r\n", "BEGIN:VEVENT", "DTSTART;TZID=CampusNetZeit:" + d + "T" + von.replace(":", "") + "00",
                "DTEND;TZID=CampusNetZeit:" + d + "T" + bis.replace(":", "") + "00", "LOCATION:" + ort, "SEQUENCE:0", "UID:" + uid,
                "DTSTAMP:20261101T120000Z", "SUMMARY:" + titel, "CATEGORIES:", "END:VEVENT") + "\r\n";
    }

    static String stineDatei(List<String> termine) {
        return "BEGIN:VCALENDAR\r\nVERSION:2.0\r\nMETHOD:PUBLISH\r\nPRODID:" + STINE_PRODID + "\r\n\r\n" + campusNetZeitzone() + "\r\n"
                + String.join("\r\n", termine) + "\r\nEND:VCALENDAR\r\n";
    }

    /** Eine Serie der Stine-Datei: Titel, Uhrzeit, Ort und die Tage im November 2026. */
    record Serie(String titel, String von, String bis, String ort, int... tage) {
    }

    /**
     * Die Serien der Stine-Datei November 2026 (P2 a): 33 Termine, davon 16 vor dem 14.11. Ab heute entstehen 9 Zeilen mit 2, 3, 2, 2, 2, 2, 1, 2, 1 Terminen
     * (sortiert nach erstem Tag und Uhrzeit). Die Titel folgen den Mustern der echten Datei.
     */
    static final List<Serie> NOVEMBER = List.of(
            new Serie("Vorlesung Beispieltheorie", "08:15", "09:45", "Hörsaal Süd (Musterstraße 12) - Raum 0.03", 2, 9, 16, 23),
            new Serie("Beispieltheorie - Z2", "12:15", "13:45", "Übungsraum Nord-Flügel (Gebäude Ä) - 1.17", 2, 9, 16, 23, 30),
            new Serie("Datenkunde (Wirtschaftsbeispiel BSc)", "10:15", "11:45", "Seminarraum Lindenhof (Haus Ö) - 2.04", 3, 10, 17, 24),
            new Serie("Vorlesung mit integrierter Übung Musterlehre", "08:15", "09:45", "Hörsaal West (Fächerweg 3) - Raum Ü1", 4, 11, 18, 25),
            new Serie("Rechenkunde I", "14:15", "15:45", "Großer Hörsaal (Zentralgebäude) - E.01", 4, 11, 18, 25),
            new Serie("Erfundene Systeme", "10:15", "11:45", "Rechnerraum Süd-Ost (Haus B) - 3.12", 5, 12, 19, 26),
            new Serie("Probeseminar Ökonomie", "08:15", "09:45", "Kleiner Saal (Mühlenweg 5) - 0.11", 6, 13, 20),
            new Serie("Vorlesung Übungstechnik", "12:15", "13:45", "Hörsaal Ost (Brückenstraße 7) - 1.02", 6, 13, 20, 27),
            new Serie("Tutorium Datenkunde", "16:15", "17:45", "Lernraum Grün (Bibliothek) - 0.05", 27));

    /** Die Stine-Datei eines Monats aus Serien (Tage im Monat {@code monat} 2026), UIDs fortlaufend ab {@code ersteUid}. */
    static String stine(int jahr, int monat, List<Serie> serien, long ersteUid) {
        List<String> termine = new ArrayList<>();
        long uid = ersteUid;
        for (Serie s : serien) {
            for (int tag : s.tage()) {
                termine.add(stineTermin(String.valueOf(uid++), s.titel(), LocalDate.of(jahr, monat, tag), s.von(), s.bis(), s.ort()));
            }
        }
        return stineDatei(termine);
    }

    /** P2 (a): die Stine-artige Datei November 2026 (33 Einzeltermine, 9 bis 10 KB). */
    static String stineNovember() {
        return stine(2026, 11, NOVEMBER, 487707455860100L);
    }

    // ---------- Moodle ----------

    /** Eine lange DESCRIPTION (über 100 gefaltete Zeilen mit Links, \n und \, Escapes), gefaltet mit TAB. */
    static String langeBeschreibung() {
        StringBuilder s = new StringBuilder("DESCRIPTION:Erika Beispiel schreibt: Bitte reicht die Lösung ein\\, siehe https://moodle.example.org/mod/assign/view.php?id=1\\n");
        for (int i = 0; i < 120; i++) {
            s.append("\r\n\tZeile ").append(i).append(" mit Text\\, Link https://moodle.example.org/x?").append(i).append("\\n und mehr Inhalt ohne Bedeutung");
        }
        return s.toString();
    }

    static String moodleTermin(String uid, String titel, String zeitUtc, String kurs) {
        return String.join("\r\n", "BEGIN:VEVENT", "UID:" + uid, "SUMMARY:" + titel, langeBeschreibung(), "CLASS:PUBLIC", "LAST-MODIFIED:20261101T080000Z",
                "DTSTAMP:20261101T080000Z", "DTSTART:" + zeitUtc, "DTEND:" + zeitUtc, "CATEGORIES:" + kurs, "END:VEVENT") + "\r\n";
    }

    static String moodleDatei(List<String> termine) {
        return "BEGIN:VCALENDAR\r\nMETHOD:PUBLISH\r\nPRODID:" + MOODLE_PRODID + "\r\nVERSION:2.0\r\n" + String.join("", termine) + "END:VCALENDAR\r\n";
    }

    /**
     * P2 (c): 11 Fristen im November 2026, 5 davon vor dem 14.11.; jede künftige Frist ist eine eigene Zeile (6). 22:59Z im Winter = 23:59 Berlin,
     * 19:00Z = 20:00 Berlin. Kurse: Kurscode "ABC2627" und Text "SE1 WS 26/27".
     */
    static String moodleNovember() {
        List<String> t = new ArrayList<>();
        t.add(moodleTermin("1001@lernplattform.beispiel-uni.test", "SE1 Moodle-Aufgabe 1.1 closes", "20261102T225900Z", "SE1 WS 26/27"));
        t.add(moodleTermin("1002@lernplattform.beispiel-uni.test", "SE1 Moodle-Aufgabe 1.2 closes", "20261104T225900Z", "SE1 WS 26/27"));
        t.add(moodleTermin("1003@lernplattform.beispiel-uni.test", "Übungsblatt 2 endet", "20261106T190000Z", "ABC2627"));
        t.add(moodleTermin("1004@lernplattform.beispiel-uni.test", "SE1 Moodle-Aufgabe 2.1 closes", "20261109T225900Z", "SE1 WS 26/27"));
        t.add(moodleTermin("1005@lernplattform.beispiel-uni.test", "Übungsblatt 3 endet", "20261113T190000Z", "ABC2627"));
        t.add(moodleTermin("1006@lernplattform.beispiel-uni.test", "SE1 Moodle-Aufgabe 3.1 closes", "20261116T225900Z", "SE1 WS 26/27"));
        t.add(moodleTermin("1007@lernplattform.beispiel-uni.test", "Übungsblatt 4 endet", "20261120T190000Z", "ABC2627"));
        t.add(moodleTermin("1008@lernplattform.beispiel-uni.test", "SE1 Moodle-Aufgabe 4.1 closes", "20261123T225900Z", "SE1 WS 26/27"));
        t.add(moodleTermin("1009@lernplattform.beispiel-uni.test", "Übungsblatt 5 endet", "20261127T190000Z", "ABC2627"));
        t.add(moodleTermin("1010@lernplattform.beispiel-uni.test", "SE1 Moodle-Aufgabe 4.2 closes", "20261130T225900Z", "SE1 WS 26/27"));
        t.add(moodleTermin("1011@lernplattform.beispiel-uni.test", "Probeklausur beginnt", "20261125T080000Z", "ProSem CV 26/27"));
        return moodleDatei(t);
    }

    static byte[] bytes(String text, Charset codierung) {
        return text.getBytes(codierung);
    }

    static byte[] utf8MitBom(String text) {
        byte[] t = text.getBytes(StandardCharsets.UTF_8);
        byte[] b = new byte[t.length + 3];
        b[0] = (byte) 0xEF;
        b[1] = (byte) 0xBB;
        b[2] = (byte) 0xBF;
        System.arraycopy(t, 0, b, 3, t.length);
        return b;
    }

    /** UTF-16 mit BOM (LE oder BE). */
    static byte[] utf16(String text, boolean littleEndian) {
        return (littleEndian ? "﻿" + text : "﻿" + text).getBytes(littleEndian ? StandardCharsets.UTF_16LE : StandardCharsets.UTF_16BE);
    }
}
