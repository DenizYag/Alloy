package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;

/** Erfundener Text im Stine-Format; der Personenname darf in keinem Ergebnis auftauchen. */
class KleingruppenParserTest {

    private static final String TEXT = String.join("\n",
            "Kleingruppe(n)",
            "Die Veranstaltung ist in die folgenden Kleingruppen aufgeteilt: Beispiel",
            "* Übung zu Beispielmodul - 1",
            "Erika Beispiel",
            "Mo, 19. Okt. 2026 [14:00]-Mo, 25. Jan. 2027 [16:00]",
            "Kleingruppe anzeigen",
            "Diese Kleingruppe wird aktuell angezeigt.",
            "* Übung zu Beispielmodul - 2",
            "\tErika Beispiel\t",
            "Di, 20. Okt. 2026 [10:00]-Di, 26. Jan. 2027 [12:00]",
            "14-täglich");

    @Test
    void liestGruppenMitNummerTagUhrzeitUndZeitraumOhnePersonen() {
        KleingruppenParser.Ergebnis e = KleingruppenParser.lesen(TEXT);
        assertThat(e.gruppen()).hasSize(2);
        KleingruppenParser.Gruppe g1 = e.gruppen().get(0);
        assertThat(g1.name()).isEqualTo("Übung zu Beispielmodul - 1");
        assertThat(g1.nummer()).isEqualTo(1);
        Lehrzeit z = g1.zeiten().get(0);
        assertThat(z.wochentag()).isEqualTo(DayOfWeek.MONDAY);
        assertThat(z.von()).isEqualTo(LocalTime.of(14, 0));
        assertThat(z.bis()).isEqualTo(LocalTime.of(16, 0));
        assertThat(z.start()).isEqualTo(LocalDate.of(2026, 10, 19));
        assertThat(z.ende()).isEqualTo(LocalDate.of(2027, 1, 25));
        assertThat(z.intervallWochen()).isEqualTo(1);
        assertThat(e.gruppen().get(1).zeiten().get(0).intervallWochen()).isEqualTo(2);
        assertThat(e.toString()).doesNotContain("Erika").doesNotContain("anzeigen");
        assertThat(e.uebersprungen()).isZero();
    }

    @Test
    void termineLassenFeiertageUndWeihnachtspauseAus() {
        Lehrzeit z = KleingruppenParser.lesen(TEXT).gruppen().get(0).zeiten().get(0);
        assertThat(z.termine()).doesNotContain(LocalDate.of(2026, 12, 28), LocalDate.of(2027, 1, 4))
                .contains(LocalDate.of(2026, 10, 19), LocalDate.of(2027, 1, 25), LocalDate.of(2026, 12, 21));
        assertThat(Vorlesungsfrei.ostersonntag(2027)).isEqualTo(LocalDate.of(2027, 3, 28));
        assertThat(Vorlesungsfrei.istFrei(LocalDate.of(2026, 10, 31))).isTrue();
    }

    @Test
    void zeitraeumeVorDerErstenGruppeSindVorlesungUnbekanntesWirdGezaehlt() {
        KleingruppenParser.Ergebnis e = KleingruppenParser.lesen("Irgendwas\nMi, 21. Okt. 2026 [08:00]-Mi, 27. Jan. 2027 [10:00]\n");
        assertThat(e.plenum()).hasSize(1);
        assertThat(e.gruppen()).isEmpty();
        assertThat(e.uebersprungen()).isEqualTo(1);
    }

    /** So kommt die Übersicht beim Kopieren aus dem Browser an: ohne Aufzählungszeichen, Links als Markdown, Zusatztext davor und danach. */
    @Test
    void uebersichtOhneSternMitLinksUndZusatztextWirdErkannt() {
        String text = String.join("\n",
                "Beispielmodul Seite Startseite Hilfe",
                "Kleingruppe(n)",
                "Die Veranstaltung ist in die folgenden Kleingruppen aufgeteilt: [Plenumsveranstaltung anzeigen](https://example.invalid/a)",
                "   * Übung zu Beispielmodul - Z2 - 1",
                "Erika Beispiel",
                "Mo, 19. Okt. 2026 [14:00]-Mo, 25. Jan. 2027 [16:00]",
                "[Kleingruppe anzeigen](https://example.invalid/b)",
                "   * ",
                "Übung zu Beispielmodul - Z2 - 2",
                "Erika Beispiel",
                "Di, 20. Okt. 2026 [10:00]-Di, 26. Jan. 2027 [12:00]",
                "Diese Kleingruppe wird aktuell angezeigt.",
                "• Übung zu Beispielmodul - Z2 - 3",
                "Erika Beispiel",
                "Di, 20. Okt. 2026 [14:00]-Di, 26. Jan. 2027 [16:00]",
                "Impressum Datenschutz");
        KleingruppenParser.Ergebnis e = KleingruppenParser.lesen(text);
        assertThat(e.gruppen()).extracting(KleingruppenParser.Gruppe::name)
                .containsExactly("Übung zu Beispielmodul - Z2 - 1", "Übung zu Beispielmodul - Z2 - 2", "Übung zu Beispielmodul - Z2 - 3");
        assertThat(e.gruppen()).extracting(KleingruppenParser.Gruppe::nummer).containsExactly(1, 2, 3);
        assertThat(e.gruppen().get(2).zeiten().get(0).von()).isEqualTo(LocalTime.of(14, 0));
        assertThat(e.plenum()).isEmpty();
        assertThat(e.toString()).doesNotContain("Erika").doesNotContain("example");
    }

    /** Die Termine-Tabelle einer Vorlesung: je Spalte eine Zeile; daraus werden Wochentermine, 14-täglich aus dem Abstand. */
    @Test
    void termineTabelleWirdZuWochenterminenMitAbstand() {
        String text = String.join("\n", "Termine", "Datum\tVon\tBis\tRaum\tLehrende",
                "1", "Mo, 12. Okt. 2026", "08:15", "09:45", "[Hörsaal Beispiel](https://example.invalid/r)", "Erika Beispiel",
                "2", "Do, 15. Okt. 2026", "12:15", "13:45", "Hörsaal Beispiel", "Erika Beispiel",
                "3", "Mo, 19. Okt. 2026", "08:15", "09:45", "Hörsaal Beispiel", "Erika Beispiel",
                "4", "Do, 22. Okt. 2026", "12:15", "13:45", "Hörsaal Beispiel", "Erika Beispiel",
                "5", "Fr, 23. Okt. 2026", "10:15", "11:45", "Hörsaal Zwei", "Erika Beispiel",
                "6", "Mo, 26. Okt. 2026", "08:15", "09:45", "Hörsaal Beispiel", "Erika Beispiel",
                "7", "Fr, 6. Nov. 2026", "10:15", "11:45", "Hörsaal Zwei", "Erika Beispiel",
                // eine Zeile mit Tabs (so kopiert es manch ein Browser)
                "8\tFr, 20. Nov. 2026\t10:15\t11:45\tHörsaal Zwei\tErika Beispiel");
        KleingruppenParser.Ergebnis e = KleingruppenParser.lesen(text);
        assertThat(e.gruppen()).isEmpty();
        assertThat(e.plenum()).hasSize(3);
        Lehrzeit mo = e.plenum().get(0);
        assertThat(mo.wochentag()).isEqualTo(DayOfWeek.MONDAY);
        assertThat(mo.von()).isEqualTo(LocalTime.of(8, 15));
        assertThat(mo.start()).isEqualTo(LocalDate.of(2026, 10, 12));
        assertThat(mo.ende()).isEqualTo(LocalDate.of(2026, 10, 26));
        assertThat(mo.intervallWochen()).isEqualTo(1);
        Lehrzeit fr = e.plenum().get(2);
        assertThat(fr.wochentag()).isEqualTo(DayOfWeek.FRIDAY);
        assertThat(fr.intervallWochen()).isEqualTo(2);
        assertThat(fr.ende()).isEqualTo(LocalDate.of(2026, 11, 20));
        assertThat(e.toString()).doesNotContain("Erika").doesNotContain("Hörsaal");
    }

    /** Die Seite einer Kleingruppe: Kopf mit Name, darunter alle Termine; mit „*“ markierte Termine gehören der ganzen Veranstaltung. */
    @Test
    void seiteEinerKleingruppeTrenntEigeneTermineVomPlenum() {
        String text = String.join("\n",
                "Übung zu Beispielmodul - Z2 - 2", "Erika Beispiel", "Di, 20. Okt. 2026 [10:00]-Di, 26. Jan. 2027 [12:00]",
                "Diese Kleingruppe wird aktuell angezeigt.",
                "Termine", "Datum\tVon\tBis\tRaum\tLehrende",
                "1", "Do, 15. Okt. 2026*", "14:00", "16:00", "Hörsaal Beispiel", "Erika Beispiel",
                "2", "Di, 20. Okt. 2026", "10:00", "12:00", "Raum Beispiel 1", "Erika Beispiel",
                "3", "Do, 22. Okt. 2026*", "14:00", "16:00", "Hörsaal Beispiel", "Erika Beispiel",
                "4", "Di, 27. Okt. 2026", "10:00", "12:00", "Raum Beispiel 1", "Erika Beispiel",
                "5", "Di, 3. Nov. 2026", "10:00", "12:00", "Raum Beispiel 1", "Erika Beispiel");
        KleingruppenParser.Ergebnis e = KleingruppenParser.lesen(text);
        assertThat(e.gruppen()).hasSize(1);
        KleingruppenParser.Gruppe g = e.gruppen().get(0);
        assertThat(g.nummer()).isEqualTo(2);
        assertThat(g.zeiten()).hasSize(1);
        assertThat(g.zeiten().get(0).wochentag()).isEqualTo(DayOfWeek.TUESDAY);
        assertThat(g.zeiten().get(0).ende()).isEqualTo(LocalDate.of(2026, 11, 3));
        assertThat(e.plenum()).hasSize(1);
        assertThat(e.plenum().get(0).wochentag()).isEqualTo(DayOfWeek.THURSDAY);
        assertThat(e.plenum().get(0).von()).isEqualTo(LocalTime.of(14, 0));
    }

    @Test
    void falscherWochentagOderUnmoeglichesDatumWirdNichtGelesen() {
        assertThat(KleingruppenParser.zeitraum("Di, 19. Okt. 2026 [14:00]-Mo, 25. Jan. 2027 [16:00]")).isNull();
        assertThat(KleingruppenParser.zeitraum("Mo, 31. Feb. 2026 [14:00]-Mo, 25. Jan. 2027 [16:00]")).isNull();
    }
}
