package de.studienplaner.service;

import de.studienplaner.service.IcsVorschau.Quelle;
import de.studienplaner.service.IcsVorschau.Status;
import de.studienplaner.service.IcsVorschau.Vorhanden;
import de.studienplaner.service.KlausurTerminImportService.ModulWahl;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Die Vorschau (rein, erfundene Daten): Serien, Status, vergangene, Fehlende, Doppelte, Modul-Zuordnung. "Heute" ist Fr 13.11.2026. */
class IcsVorschauTest {

    private static final LocalDate HEUTE = LocalDate.of(2026, 11, 13);

    private static String ereignis(String... zeilen) {
        return "BEGIN:VEVENT\r\n" + String.join("\r\n", zeilen) + "\r\nEND:VEVENT\r\n";
    }

    private static IcsParser.Ergebnis lesen(String... ereignisse) {
        return IcsParser.lesen("BEGIN:VCALENDAR\r\n" + String.join("", ereignisse) + "END:VCALENDAR\r\n", HEUTE);
    }

    private static final List<ModulWahl> MODULE = List.of(new ModulWahl(1L, "Mathematik Eins", "MAT-1", null), new ModulWahl(2L, "Programmieren", "PRG", null),
            new ModulWahl(3L, "Statistik", "STA", null));

    private static IcsVorschau.Plan plan(Quelle q, IcsParser.Ergebnis e, List<Vorhanden> bestand, boolean vergangen) {
        return IcsVorschau.bauen(q, e, bestand, MODULE, HEUTE, vergangen);
    }

    private static String serie(String uid, String titel, String start, String ende, String regel) {
        return ereignis("UID:" + uid, "SUMMARY:" + titel, "DTSTART;TZID=Europe/Berlin:" + start, "DTEND;TZID=Europe/Berlin:" + ende, "RRULE:" + regel);
    }

    /** Der Bestand, wie ihn der Service lesen würde, aus der ersten Vorschau (alle Vorkommen als eingetragen). */
    private static List<Vorhanden> alsBestand(IcsVorschau.Plan p, Quelle q) {
        List<Vorhanden> liste = new ArrayList<>();
        long id = 100;
        for (var z : p.zeilen()) {
            for (var v : z.vorkommen) {
                liste.add(new Vorhanden(id++, q.name(), v.uid, v.datumUrspruenglich, v.titel, v.beginn, v.ende, v.ort, false, null, false));
            }
        }
        return liste;
    }

    @Test
    void eineSerieUeber14WochenIstEineZeileMitAnzahl() {
        var e = lesen(serie("s1", "Programmieren Vorlesung", "20261116T100000", "20261116T113000", "FREQ=WEEKLY;COUNT=14"));
        var p = plan(Quelle.STINE, e, List.of(), false);
        assertThat(p.zeilen()).hasSize(1);
        var z = p.zeilen().get(0);
        assertThat(z.anzahl()).isEqualTo(14);
        assertThat(z.status).isEqualTo(Status.NEU);
        assertThat(z.gewaehlt).isTrue();
        assertThat(z.modulId).as("Name im Titel").isEqualTo(2L);
        assertThat(z.blockiert).isFalse();
        assertThat(z.ersterTag()).isEqualTo(LocalDate.of(2026, 11, 16));
        assertThat(z.letzterTag()).isEqualTo(LocalDate.of(2027, 2, 15));
    }

    @Test
    void einReImportDerselbenDateiIstAllesSchonEingetragen() {
        var e = lesen(serie("s1", "Vorlesung", "20261116T100000", "20261116T113000", "FREQ=WEEKLY;COUNT=14"),
                ereignis("UID:e1", "SUMMARY:Einzel", "DTSTART;TZID=Europe/Berlin:20261120T140000", "DTEND;TZID=Europe/Berlin:20261120T153000", "LOCATION:Raum 2"));
        var erste = plan(Quelle.STINE, e, List.of(), false);
        var zweite = plan(Quelle.STINE, e, alsBestand(erste, Quelle.STINE), false);
        assertThat(zweite.zeilen()).allMatch(z -> z.status == Status.SCHON && !z.gewaehlt);
        assertThat(zweite.zeilen().stream().mapToInt(IcsVorschau.Zeile::anzahl).sum()).isEqualTo(15);
        assertThat(zweite.fehlend()).isEmpty();
    }

    @Test
    void eineGeaenderteUhrzeitOderEinOrtAmSelbenTagIstAktualisieren() {
        var alt = lesen(ereignis("UID:e1", "SUMMARY:Einzel", "DTSTART;TZID=Europe/Berlin:20261120T140000", "DTEND;TZID=Europe/Berlin:20261120T153000", "LOCATION:Raum 2"));
        var bestand = alsBestand(plan(Quelle.STINE, alt, List.of(), false), Quelle.STINE);
        var zeit = lesen(ereignis("UID:e1", "SUMMARY:Einzel", "DTSTART;TZID=Europe/Berlin:20261120T150000", "DTEND;TZID=Europe/Berlin:20261120T163000", "LOCATION:Raum 2"));
        var ort = lesen(ereignis("UID:e1", "SUMMARY:Einzel", "DTSTART;TZID=Europe/Berlin:20261120T140000", "DTEND;TZID=Europe/Berlin:20261120T153000", "LOCATION:Raum 9"));
        assertThat(plan(Quelle.STINE, zeit, bestand, false).zeilen().get(0)).matches(z -> z.status == Status.AKTUALISIEREN && z.gewaehlt);
        assertThat(plan(Quelle.STINE, ort, bestand, false).zeilen().get(0)).matches(z -> z.status == Status.AKTUALISIEREN && z.gewaehlt);
        assertThat(plan(Quelle.STINE, zeit, bestand, false).zeilen().get(0).vorkommen.get(0).vorhandenId).isEqualTo(100L);
    }

    @Test
    void einAufAndereTagVerschobenerTerminIstNeuUndDerAlteFehlt() {
        var alt = lesen(ereignis("UID:e0", "SUMMARY:Frueh", "DTSTART;TZID=Europe/Berlin:20261118T140000", "DTEND;TZID=Europe/Berlin:20261118T153000"),
                ereignis("UID:e1", "SUMMARY:Einzel", "DTSTART;TZID=Europe/Berlin:20261120T140000", "DTEND;TZID=Europe/Berlin:20261120T153000"),
                ereignis("UID:e2", "SUMMARY:Anker", "DTSTART;TZID=Europe/Berlin:20261201T140000", "DTEND;TZID=Europe/Berlin:20261201T153000"));
        var bestand = alsBestand(plan(Quelle.STINE, alt, List.of(), false), Quelle.STINE);
        var neu = lesen(ereignis("UID:e0", "SUMMARY:Frueh", "DTSTART;TZID=Europe/Berlin:20261118T140000", "DTEND;TZID=Europe/Berlin:20261118T153000"),
                ereignis("UID:e1", "SUMMARY:Einzel", "DTSTART;TZID=Europe/Berlin:20261121T140000", "DTEND;TZID=Europe/Berlin:20261121T153000"),
                ereignis("UID:e2", "SUMMARY:Anker", "DTSTART;TZID=Europe/Berlin:20261201T140000", "DTEND;TZID=Europe/Berlin:20261201T153000"));
        var p = plan(Quelle.STINE, neu, bestand, false);
        assertThat(p.zeilen()).filteredOn(z -> z.status == Status.NEU).hasSize(1);
        assertThat(p.fehlend()).extracting(IcsVorschau.Fehlend::datum).containsExactly(LocalDate.of(2026, 11, 20));
    }

    @Test
    void fehlendSindNurKuenftigeNichtErledigteImZeitraumDerDatei() {
        LocalDateTime t = LocalDateTime.of(2026, 12, 1, 10, 0);
        List<Vorhanden> bestand = List.of(
                new Vorhanden(1L, "STINE", "x1", t.toLocalDate(), "Im Zeitraum", t, t.plusHours(1), null, false, null, false),
                new Vorhanden(2L, "STINE", "x2", t.toLocalDate(), "Erledigt", t, t.plusHours(1), null, true, null, false),
                new Vorhanden(3L, "STINE", "x3", LocalDate.of(2026, 11, 2), "Vergangen", LocalDateTime.of(2026, 11, 2, 10, 0), LocalDateTime.of(2026, 11, 2, 11, 0), null, false, null, false),
                new Vorhanden(4L, "STINE", "x4", LocalDate.of(2027, 6, 1), "Ausserhalb", LocalDateTime.of(2027, 6, 1, 10, 0), LocalDateTime.of(2027, 6, 1, 11, 0), null, false, null, false),
                new Vorhanden(5L, "MOODLE", "x5", t.toLocalDate(), "Andere Quelle", t, null, null, false, null, false));
        var kurz = lesen(ereignis("UID:k1", "SUMMARY:Nur dieser", "DTSTART;TZID=Europe/Berlin:20261124T100000", "DTEND;TZID=Europe/Berlin:20261124T110000"),
                ereignis("UID:k2", "SUMMARY:Und der", "DTSTART;TZID=Europe/Berlin:20261215T100000", "DTEND;TZID=Europe/Berlin:20261215T110000"));
        var p = plan(Quelle.STINE, kurz, bestand, false);
        assertThat(p.fehlend()).extracting(IcsVorschau.Fehlend::id).containsExactly(1L);
    }

    @Test
    void vergangeneSindAusgeblendetUndEinbeziehbar() {
        var e = lesen(ereignis("UID:a", "SUMMARY:Alt", "DTSTART;TZID=Europe/Berlin:20261110T100000", "DTEND;TZID=Europe/Berlin:20261110T110000"),
                ereignis("UID:b", "SUMMARY:Heute", "DTSTART;TZID=Europe/Berlin:20261113T100000", "DTEND;TZID=Europe/Berlin:20261113T110000"),
                ereignis("UID:c", "SUMMARY:Spaeter", "DTSTART;TZID=Europe/Berlin:20261120T100000", "DTEND;TZID=Europe/Berlin:20261120T110000"));
        var aus = plan(Quelle.STINE, e, List.of(), false);
        assertThat(aus.zeilen()).hasSize(2);
        assertThat(aus.vergangen()).isEqualTo(1);
        assertThat(IcsText.vergangenAusgeblendet(aus.vergangen())).isEqualTo("1 vergangener Termin ausgeblendet");
        var mit = plan(Quelle.STINE, e, List.of(), true);
        assertThat(mit.zeilen()).hasSize(3);
        assertThat(mit.vergangen()).isZero();
    }

    @Test
    void gleicheUidInZweiQuellenSindVerschiedeneSchluessel() {
        var e = lesen(ereignis("UID:gleich", "SUMMARY:Termin", "DTSTART;TZID=Europe/Berlin:20261120T100000", "DTEND;TZID=Europe/Berlin:20261120T110000"));
        var stineBestand = alsBestand(plan(Quelle.STINE, e, List.of(), false), Quelle.STINE);
        assertThat(plan(Quelle.MOODLE, e, stineBestand, false).zeilen().get(0).status).as("Bestand aus Stine zählt nicht für Moodle").isEqualTo(Status.NEU);
        assertThat(plan(Quelle.STINE, e, stineBestand, false).zeilen().get(0).status).isEqualTo(Status.SCHON);
    }

    @Test
    void doppeltInDerDateiWirdNurEinmalGenommen() {
        var e = lesen(ereignis("UID:d", "SUMMARY:Termin", "DTSTART;TZID=Europe/Berlin:20261120T100000", "DTEND;TZID=Europe/Berlin:20261120T110000"),
                ereignis("UID:d", "SUMMARY:Termin", "DTSTART;TZID=Europe/Berlin:20261120T100000", "DTEND;TZID=Europe/Berlin:20261120T110000"));
        var p = plan(Quelle.STINE, e, List.of(), false);
        assertThat(p.zeilen().stream().mapToInt(IcsVorschau.Zeile::anzahl).sum()).isEqualTo(1);
        assertThat(p.extra()).containsEntry(IcsParser.Grund.DOPPELT, 1);
    }

    @Test
    void pruefungenUndRegelZeilenSindNichtGewaehlt() {
        var e = lesen(ereignis("UID:p", "SUMMARY:Klausur Statistik", "DTSTART;TZID=Europe/Berlin:20261120T100000", "DTEND;TZID=Europe/Berlin:20261120T120000"),
                ereignis("UID:r", "SUMMARY:Monatlich", "DTSTART;TZID=Europe/Berlin:20261120T100000", "DTEND;TZID=Europe/Berlin:20261120T110000", "RRULE:FREQ=MONTHLY"));
        var p = plan(Quelle.STINE, e, List.of(), false);
        assertThat(p.zeilen()).extracting(z -> z.status).containsExactlyInAnyOrder(Status.PRUEFUNG, Status.REGEL);
        assertThat(p.zeilen()).noneMatch(z -> z.gewaehlt);
        assertThat(p.zeilen()).filteredOn(z -> z.status == Status.REGEL).noneMatch(IcsVorschau.Zeile::waehlbar);
        assertThat(plan(Quelle.MOODLE, e, List.of(), false).zeilen()).as("Moodle kennt keine Prüfungs-Erkennung").filteredOn(z -> z.status == Status.PRUEFUNG).isEmpty();
    }

    @Test
    void moodleFristenHabenDenZeitpunktDesBeginnsUndGanztaegigIst2359() {
        var e = lesen(ereignis("UID:m1", "SUMMARY:Abgabe Blatt 1", "DTSTART:20261120T225900Z", "DTEND:20261120T225900Z"),
                ereignis("UID:m2", "SUMMARY:Test", "DTSTART;VALUE=DATE:20261125"));
        var p = plan(Quelle.MOODLE, e, List.of(), false);
        assertThat(p.zeilen()).hasSize(2);
        assertThat(p.zeilen().get(0).vorkommen.get(0).beginn).isEqualTo(LocalDateTime.of(2026, 11, 20, 23, 59));
        assertThat(p.zeilen().get(1).vorkommen.get(0).beginn).isEqualTo(LocalDateTime.of(2026, 11, 25, 23, 59));
        assertThat(p.zeilen().get(0).vorkommen.get(0).ende).isNull();
        assertThat(p.zeilen()).allMatch(z -> z.art() == de.studienplaner.model.KalenderArt.MOODLE_FRIST);
    }

    @Test
    void lehrveranstaltungenGanztaegigMehrtaegigUndOhneEnde() {
        var e = lesen(ereignis("UID:l1", "SUMMARY:Ganz", "DTSTART;VALUE=DATE:20261125"), ereignis("UID:l2", "SUMMARY:Drei Tage", "DTSTART;VALUE=DATE:20261125", "DTEND;VALUE=DATE:20261128"),
                ereignis("UID:l3", "SUMMARY:Ohne Ende", "DTSTART;TZID=Europe/Berlin:20261125T100000"),
                ereignis("UID:l4", "SUMMARY:Nacht", "DTSTART;TZID=Europe/Berlin:20261125T220000", "DTEND;TZID=Europe/Berlin:20261126T020000"));
        var p = plan(Quelle.STINE, e, List.of(), false);
        assertThat(p.zeilen()).hasSize(2);
        assertThat(p.extra()).containsEntry(IcsParser.Grund.MEHRTAEGIG, 2);
        var ganz = p.zeilen().stream().filter(z -> z.ganztaegig).findFirst().orElseThrow();
        assertThat(ganz.vorkommen.get(0).beginn).isEqualTo(LocalDateTime.of(2026, 11, 25, 0, 0));
        assertThat(ganz.vorkommen.get(0).ende).isEqualTo(LocalDateTime.of(2026, 11, 25, 23, 59));
        var ohne = p.zeilen().stream().filter(z -> !z.ganztaegig).findFirst().orElseThrow();
        assertThat(ohne.vorkommen.get(0).ende).isEqualTo(LocalDateTime.of(2026, 11, 25, 11, 0));
    }

    @Test
    void dieModulZuordnungRaetNie() {
        assertThat(IcsVorschau.modulZu("MAT-1 Vorlesung", MODULE).modulId()).isEqualTo(1L);
        assertThat(IcsVorschau.modulZu("Statistik Übung", MODULE).modulId()).isEqualTo(3L);
        assertThat(IcsVorschau.modulZu("Unbekanntes Fach", MODULE).modulId()).isNull();
        var mehr = IcsVorschau.modulZu("Mathematik Eins und Programmieren", MODULE);
        assertThat(mehr.modulId()).isNull();
        assertThat(mehr.mehrdeutig()).isTrue();
        assertThat(IcsVorschau.modulZu("Programmieren 2", List.of(new ModulWahl(9L, "Programmieren", "KUR", null), new ModulWahl(8L, "Programmieren 2", "KU2", null))).mehrdeutig())
                .as("Name steckt in zwei Modulen").isTrue();
        assertThat(IcsVorschau.modulZu("ab x", List.of(new ModulWahl(7L, "ab", "ab", null))).modulId()).as("zu kurz zum Raten").isNull();
    }

    @Test
    void eineBestehendeZuordnungBleibtBeimReImportErhalten() {
        var e = lesen(ereignis("UID:z", "SUMMARY:Ohne Namen im Titel", "DTSTART;TZID=Europe/Berlin:20261120T100000", "DTEND;TZID=Europe/Berlin:20261120T110000"));
        var erste = plan(Quelle.STINE, e, List.of(), false);
        var v = erste.zeilen().get(0).vorkommen.get(0);
        var bestand = List.of(new Vorhanden(5L, "STINE", "z", v.datumUrspruenglich, v.titel, v.beginn, v.ende, null, false, 3L, true));
        var z = plan(Quelle.STINE, e, bestand, false).zeilen().get(0);
        assertThat(z.modulId).isEqualTo(3L);
        assertThat(z.blockiert).isTrue();
    }
}
