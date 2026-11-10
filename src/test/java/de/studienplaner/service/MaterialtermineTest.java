package de.studienplaner.service;

import de.studienplaner.service.LernplanAnalyse.Belegt;
import de.studienplaner.service.LernplanAnalyse.Einheit;
import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** B6 und B5/B3: reine Rechnung der Materialtermine und der Verteiler-Regeln für einzelne Einheiten; ohne Spring und JavaFX. */
class MaterialtermineTest {

    private static final LocalDate MONTAG = LocalDate.of(2027, 2, 1);

    private static final LocalTime ZEHN = LocalTime.of(10, 0);

    /** Die drei festen Zeilen, alle montags um 10 Uhr. */
    private static List<Materialtermine.Zeile> zeilen(int folien, int skript, int blaetter) {
        return new java.util.ArrayList<>(List.of(Materialtermine.Zeile.fest(Materialtermine.Art.FOLIEN, folien, DayOfWeek.MONDAY, ZEHN),
                Materialtermine.Zeile.fest(Materialtermine.Art.SKRIPT, skript, DayOfWeek.MONDAY, ZEHN),
                Materialtermine.Zeile.fest(Materialtermine.Art.BLAETTER, blaetter, DayOfWeek.MONDAY, ZEHN)));
    }

    private static Materialtermine.Eingabe eingabe(int folien, int blaetter, LocalDate erstes, LocalDate letztes, int rhythmus,
                                                   List<LernfreieZeit.Zeitraum> ausfall) {
        return new Materialtermine.Eingabe(erstes, letztes, rhythmus, 7, zeilen(folien, 0, blaetter), ausfall);
    }

    private static List<Materialtermine.Termin> von(List<Materialtermine.Termin> termine, Materialtermine.Art art) {
        return termine.stream().filter(t -> t.zeile().art() == art).toList();
    }

    // ---------- Materialtermine ----------

    @Test
    void jedeWocheAbDemErstenPassendenWochentag() {
        // 1.2.2027 ist ein Montag; "erstes" am Dienstag springt auf den nächsten Montag
        assertThat(Materialtermine.freigaben(eingabe(3, 3, MONTAG.plusDays(1), MONTAG.plusDays(30), 1, List.of()), DayOfWeek.MONDAY))
                .containsExactly(LocalDate.of(2027, 2, 8), LocalDate.of(2027, 2, 15), LocalDate.of(2027, 2, 22), LocalDate.of(2027, 3, 1));
    }

    @Test
    void alleZweiWochenUndDasLetzteDatumGehoertDazu() {
        assertThat(Materialtermine.freigaben(eingabe(3, 0, MONTAG, LocalDate.of(2027, 3, 1), 2, List.of()), DayOfWeek.MONDAY))
                .containsExactly(MONTAG, LocalDate.of(2027, 2, 15), LocalDate.of(2027, 3, 1));
    }

    @Test
    void ausfallwochenSindUebersprungenUndDieZaehlungGehtWeiter() {
        var ausfall = List.of(new LernfreieZeit.Zeitraum(LocalDate.of(2027, 2, 8), LocalDate.of(2027, 2, 14)));
        List<Materialtermine.Termin> termine = Materialtermine.berechne(eingabe(4, 3, MONTAG, LocalDate.of(2027, 3, 1), 1, ausfall));

        List<Materialtermine.Termin> folien = von(termine, Materialtermine.Art.FOLIEN);
        assertThat(folien).extracting(Materialtermine.Termin::freigabe)
                .containsExactly(MONTAG, LocalDate.of(2027, 2, 15), LocalDate.of(2027, 2, 22), LocalDate.of(2027, 3, 1));
        assertThat(folien).extracting(Materialtermine.Termin::nummer).containsExactly(1, 2, 3, 4);
        assertThat(von(termine, Materialtermine.Art.BLAETTER)).extracting(Materialtermine.Termin::nummer).as("3 Blätter").containsExactly(1, 2, 3);
        assertThat(termine).as("nach Freigabe sortiert").isSortedAccordingTo(java.util.Comparator.comparing(Materialtermine.Termin::freigabe));
    }

    @Test
    void dieAbgabeGiltNurFuerBlaetterIstStandardSiebenTageUndLaesstSichAbschalten() {
        List<Materialtermine.Termin> termine = Materialtermine.berechne(eingabe(1, 1, MONTAG, MONTAG.plusDays(7), 1, List.of()));
        assertThat(von(termine, Materialtermine.Art.BLAETTER).get(0).abgabe()).isEqualTo(MONTAG.plusDays(7));
        assertThat(von(termine, Materialtermine.Art.FOLIEN).get(0).abgabe()).as("Folien haben keine Frist").isNull();

        var drei = new Materialtermine.Eingabe(MONTAG, MONTAG.plusDays(7), 1, 3, zeilen(1, 1, 1), List.of());
        assertThat(von(Materialtermine.berechne(drei), Materialtermine.Art.BLAETTER).get(0).abgabe()).isEqualTo(MONTAG.plusDays(3));
        assertThat(von(Materialtermine.berechne(drei), Materialtermine.Art.SKRIPT).get(0).abgabe()).as("Skript: keine Frist").isNull();

        var ohne = new Materialtermine.Eingabe(MONTAG, MONTAG.plusDays(7), 1, null, zeilen(1, 1, 1), List.of());
        assertThat(Materialtermine.berechne(ohne)).allSatisfy(t -> assertThat(t.abgabe()).isNull());
    }

    @Test
    void dasZahlenfeldDerFristLeerOderNullIstKeineFristGroesserNullIstEineFristAllesAndereIstEinFeldfehler() {
        assertThat(Materialtermine.fristLesen("7")).isEqualTo(new Materialtermine.Frist(7, null));
        assertThat(Materialtermine.fristLesen(" 90 ")).isEqualTo(new Materialtermine.Frist(90, null));
        assertThat(Materialtermine.fristLesen("1")).isEqualTo(new Materialtermine.Frist(1, null));
        for (String keine : new String[] {"", "   ", null, "0", "00", " 0 "}) {
            assertThat(Materialtermine.fristLesen(keine)).as("keine Frist: '" + keine + "'").isEqualTo(new Materialtermine.Frist(null, null));
        }
        for (String falsch : new String[] {"abc", "-3", "91", "1000", "7 Tage", "3,5", "1.5", "+4", "999999999999"}) {
            Materialtermine.Frist f = Materialtermine.fristLesen(falsch);
            assertThat(f.tage()).as(falsch).isNull();
            assertThat(f.fehler()).as("Feldfehler: " + falsch).contains("1 und 90").contains("0 oder leer");
        }
    }

    @Test
    void nullTageSindDasselbeWieKeineFrist() {
        var e = new Materialtermine.Eingabe(MONTAG, MONTAG.plusDays(7), 1, 0, zeilen(1, 1, 1), List.of());
        assertThat(e.fristTage()).isNull();
        assertThat(Materialtermine.berechne(e)).allSatisfy(t -> assertThat(t.abgabe()).isNull());
    }

    @Test
    void jedeZeileHatIhrenEigenenWochentagUndIhreEigeneUhrzeit() {
        List<Materialtermine.Zeile> zeilen = new java.util.ArrayList<>(List.of(
                Materialtermine.Zeile.fest(Materialtermine.Art.FOLIEN, 2, DayOfWeek.MONDAY, ZEHN),
                Materialtermine.Zeile.fest(Materialtermine.Art.SKRIPT, 2, DayOfWeek.WEDNESDAY, LocalTime.of(14, 30)),
                Materialtermine.Zeile.fest(Materialtermine.Art.BLAETTER, 0, DayOfWeek.FRIDAY, ZEHN)));
        var e = new Materialtermine.Eingabe(MONTAG, MONTAG.plusDays(30), 1, 7, zeilen, List.of());

        List<Materialtermine.Termin> termine = Materialtermine.berechne(e);

        assertThat(von(termine, Materialtermine.Art.FOLIEN)).extracting(Materialtermine.Termin::freigabe).containsExactly(MONTAG, MONTAG.plusDays(7));
        assertThat(von(termine, Materialtermine.Art.SKRIPT)).extracting(Materialtermine.Termin::freigabe)
                .containsExactly(MONTAG.plusDays(2), MONTAG.plusDays(9));
        assertThat(von(termine, Materialtermine.Art.SKRIPT).get(0).zeile().uhrzeit()).isEqualTo(LocalTime.of(14, 30));
        assertThat(von(termine, Materialtermine.Art.BLAETTER)).as("leere Zeile bleibt leer").isEmpty();
    }

    @Test
    void eigeneZeilenHabenIhrenNamenUndEineLerneinheitWieFolien() {
        List<Materialtermine.Zeile> zeilen = zeilen(0, 0, 0);
        zeilen.add(Materialtermine.Zeile.sonstiges("  Praktikum ", 2, DayOfWeek.THURSDAY, ZEHN));
        var e = new Materialtermine.Eingabe(MONTAG, MONTAG.plusDays(30), 1, 7, zeilen, List.of());

        List<Materialtermine.Termin> termine = Materialtermine.berechne(e);

        assertThat(termine).extracting(t -> t.zeile().titel(t.nummer())).containsExactly("Praktikum 1", "Praktikum 2");
        assertThat(termine.get(0).zeile().lernTitel(1)).isEqualTo("Praktikum 1 durcharbeiten");
        assertThat(Materialtermine.Zeile.fest(Materialtermine.Art.SKRIPT, 1, DayOfWeek.MONDAY, ZEHN).lernTitel(3)).isEqualTo("Skript 3 durcharbeiten");
        assertThat(Materialtermine.Zeile.fest(Materialtermine.Art.BLAETTER, 1, DayOfWeek.MONDAY, ZEHN).lernTitel(3)).isEqualTo("Blatt 3 bearbeiten");
        assertThat(termine.get(0).abgabe()).as("keine Frist für eigene Zeilen").isNull();
    }

    @Test
    void zuWenigeTermineSindEinKlarerFehlerUndNichtsWirdBerechnet() {
        assertThat(Materialtermine.fehler(eingabe(12, 0, MONTAG, MONTAG.plusDays(30), 1, List.of()))).hasValueSatisfying(
                satz -> assertThat(satz).startsWith("Folien: ").contains("Nur 5 Freigabetermine möglich").contains("12"));
        assertThatThrownBy(() -> Materialtermine.berechne(eingabe(12, 0, MONTAG, MONTAG.plusDays(30), 1, List.of())))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void falscheEingabenHabenJeEinenSatz() {
        assertThat(Materialtermine.fehler(eingabe(0, 0, MONTAG, MONTAG, 1, List.of()))).contains(MaterialplanText.NICHTS);
        assertThat(Materialtermine.fehler(eingabe(61, 0, MONTAG, MONTAG, 1, List.of()))).hasValueSatisfying(s -> assertThat(s).contains("0 und 60"));
        assertThat(Materialtermine.fehler(eingabe(1, 0, null, MONTAG, 1, List.of()))).contains(MaterialplanText.DATUM_FEHLT);
        assertThat(Materialtermine.fehler(eingabe(1, 0, MONTAG.plusDays(3), MONTAG, 1, List.of()))).contains(MaterialplanText.LETZTES_VOR_ERSTEM);
        assertThat(Materialtermine.fehler(eingabe(1, 0, MONTAG, MONTAG, 3, List.of()))).contains(MaterialplanText.RHYTHMUS_FALSCH);
        assertThat(Materialtermine.fehler(new Materialtermine.Eingabe(MONTAG, MONTAG, 1, -1, zeilen(1, 0, 0), List.of())))
                .hasValueSatisfying(s -> assertThat(s).contains("1 und 90"));
        assertThat(Materialtermine.fehler(new Materialtermine.Eingabe(MONTAG, MONTAG, 1, 91, zeilen(1, 0, 0), List.of()))).isPresent();
        assertThat(Materialtermine.fehler(new Materialtermine.Eingabe(MONTAG, MONTAG, 1, 90, zeilen(1, 0, 0), List.of()))).isEmpty();
        assertThat(Materialtermine.fehler(new Materialtermine.Eingabe(MONTAG, MONTAG, 1, 0, zeilen(1, 0, 0), List.of()))).as("0 = keine Frist").isEmpty();
        assertThat(Materialtermine.fehler(eingabe(1, 1, MONTAG, MONTAG, 1, List.of()))).isEmpty();
        List<Materialtermine.Zeile> ohneUhrzeit = zeilen(1, 0, 0);
        ohneUhrzeit.set(0, Materialtermine.Zeile.fest(Materialtermine.Art.FOLIEN, 1, null, null));
        assertThat(Materialtermine.fehler(new Materialtermine.Eingabe(MONTAG, MONTAG, 1, 7, ohneUhrzeit, List.of())))
                .hasValueSatisfying(s -> assertThat(s).startsWith("Folien: "));
    }

    @Test
    void derNameEinerEigenenZeileIstPflichtHoechstensDreissigZeichenUndNieDoppelt() {
        java.util.function.Function<String, java.util.Optional<String>> fehler = name -> {
            List<Materialtermine.Zeile> z = zeilen(1, 0, 0);
            z.add(Materialtermine.Zeile.sonstiges(name, 0, DayOfWeek.MONDAY, ZEHN));
            return Materialtermine.fehler(new Materialtermine.Eingabe(MONTAG, MONTAG.plusDays(30), 1, 7, z, List.of()));
        };
        assertThat(fehler.apply("  ")).contains(MaterialplanText.NAME_FEHLT);
        assertThat(fehler.apply("x".repeat(30))).isEmpty();
        assertThat(fehler.apply("x".repeat(31))).hasValueSatisfying(s -> assertThat(s).contains("höchstens 30"));
        assertThat(fehler.apply("Folien")).as("wie eine feste Zeile").hasValueSatisfying(s -> assertThat(s).contains("gibt es schon"));
        assertThat(fehler.apply("skript")).hasValueSatisfying(s -> assertThat(s).contains("gibt es schon"));
        assertThat(fehler.apply("Praktikum")).isEmpty();
        assertThat(fehler.apply("a\tb")).contains(MaterialplanText.NAME_ZEICHEN);

        List<Materialtermine.Zeile> doppelt = zeilen(1, 0, 0);
        doppelt.add(Materialtermine.Zeile.sonstiges("Labor", 0, DayOfWeek.MONDAY, ZEHN));
        doppelt.add(Materialtermine.Zeile.sonstiges("labor", 0, DayOfWeek.MONDAY, ZEHN));
        assertThat(Materialtermine.fehler(new Materialtermine.Eingabe(MONTAG, MONTAG.plusDays(30), 1, 7, doppelt, List.of())))
                .hasValueSatisfying(s -> assertThat(s).contains("gibt es schon"));
    }

    // ---------- Verteilerregeln ----------

    private static final LernOptionen O = new LernOptionen(4, 6, 2, 8, 20, 0, Lernstufe.BOSS, 120, 1);
    private static final LocalDate TAG = LocalDate.of(2027, 2, 2);

    private static Einheit einheit(long modul, int stunde, int minute) {
        return new Einheit(modul, TAG, stunde * 60 + minute, 120);
    }

    @Test
    void freierPlatzHatKeinenVerstoss() {
        assertThat(Verteilerregeln.verstoesse(O, List.of(), List.of(), einheit(1, 9, 0))).isEmpty();
    }

    @Test
    void ausserhalbDesFensterUndAnLernfreienTagenIstEinVerstoss() {
        assertThat(Verteilerregeln.verstoesse(O, List.of(), List.of(), einheit(1, 19, 0))).containsExactly(VerteilerText.fenster(8, 20));
        assertThat(Verteilerregeln.verstoesse(O, List.of(Belegt.ganzerTag(TAG)), List.of(), einheit(1, 9, 0))).contains(VerteilerText.LERNFREI);
        LernOptionen ohneDienstag = new LernOptionen(4, 6, 2, 8, 20, 0b0000010, Lernstufe.BOSS, 120, 1);
        assertThat(Verteilerregeln.verstoesse(ohneDienstag, List.of(), List.of(), einheit(1, 9, 0))).contains(VerteilerText.LERNFREI);
    }

    @Test
    void arbeitsabstandUndUeberschneidungMitTerminen() {
        Belegt arbeit = new Belegt(TAG, LocalTime.of(11, 0), LocalTime.of(15, 0), 0, true, false);
        assertThat(Verteilerregeln.verstoesse(O, List.of(arbeit), List.of(), einheit(1, 8, 0))).as("genau 60 Minuten davor ist erlaubt").isEmpty();
        assertThat(Verteilerregeln.verstoesse(O, List.of(arbeit), List.of(), einheit(1, 9, 0))).containsExactly(VerteilerText.arbeitsabstand(60));
        assertThat(Verteilerregeln.verstoesse(O, List.of(arbeit), List.of(), einheit(1, 10, 0))).contains(VerteilerText.TERMIN);
        Belegt vorlesung = new Belegt(TAG, LocalTime.of(10, 0), LocalTime.of(12, 0), 0, false, false);
        assertThat(Verteilerregeln.verstoesse(O, List.of(vorlesung), List.of(), einheit(1, 12, 0))).as("direkt danach ist ohne Abstand erlaubt").isEmpty();
        Belegt langerWeg = new Belegt(TAG, LocalTime.of(15, 0), LocalTime.of(18, 0), 90, true, false);
        assertThat(Verteilerregeln.verstoesse(O, List.of(langerWeg), List.of(), einheit(1, 12, 0))).as("Weg 90 gilt statt 60").contains(VerteilerText.arbeitsabstand(60));
    }

    @Test
    void pausenZwischenEinheitenGleichesZweitesUndDrittesModul() {
        Einheit andere = einheit(1, 9, 0); // 9:00 bis 11:00
        assertThat(Verteilerregeln.verstoesse(O, List.of(), List.of(andere), einheit(1, 11, 0))).contains(VerteilerText.pausen(30, 60, 180)).contains(VerteilerText.einheitenProModul(1));
        assertThat(Verteilerregeln.verstoesse(new LernOptionen(4, 6, 2, 8, 20, 0, Lernstufe.BOSS, 120, 2), List.of(), List.of(andere), einheit(1, 11, 30)))
                .as("gleiches Modul: 30 Minuten genügen").isEmpty();
        assertThat(Verteilerregeln.verstoesse(O, List.of(), List.of(andere), einheit(2, 11, 30))).as("2. Modul braucht 60").containsExactly(VerteilerText.pausen(30, 60, 180));
        assertThat(Verteilerregeln.verstoesse(O, List.of(), List.of(andere), einheit(2, 12, 0))).isEmpty();
        assertThat(Verteilerregeln.verstoesse(O, List.of(), List.of(andere), einheit(2, 10, 0))).contains(VerteilerText.EINHEIT);
    }

    @Test
    void moduleProTagEinheitenProModulUndTageslimit() {
        List<Einheit> zwei = List.of(einheit(1, 8, 0), einheit(2, 11, 0));
        assertThat(Verteilerregeln.verstoesse(O, List.of(), zwei, einheit(3, 15, 0))).contains(VerteilerText.moduleProTag(2));
        assertThat(Verteilerregeln.verstoesse(O, List.of(), List.of(einheit(1, 8, 0)), einheit(1, 15, 0))).containsExactly(VerteilerText.einheitenProModul(1));
        LernOptionen zweiStunden = new LernOptionen(4, 2, 3, 8, 20, 0, Lernstufe.BOSS, 120, 3);
        assertThat(Verteilerregeln.verstoesse(zweiStunden, List.of(), List.of(einheit(1, 8, 0)), einheit(1, 15, 0))).containsExactly(VerteilerText.tageslimit(2));
    }

    @Test
    void ersterPlatzSuchtVorwaertsSpaetZuerstUndUeberspringtVolleTage() {
        List<Einheit> voll = List.of(einheit(1, 8, 0));
        var vorwaerts = Verteilerregeln.ersterPlatz(O, List.of(), voll, 1, 120, TAG, TAG.plusDays(3), false).orElseThrow();
        assertThat(vorwaerts.datum()).as("ein Modul höchstens 1 Einheit pro Tag: erst der nächste Tag").isEqualTo(TAG.plusDays(1));
        var rueckwaerts = Verteilerregeln.ersterPlatz(O, List.of(), List.of(), 1, 120, TAG, TAG.plusDays(3), true).orElseThrow();
        assertThat(rueckwaerts.datum()).isEqualTo(TAG.plusDays(3));
        assertThat(Verteilerregeln.ersterPlatz(O, List.of(Belegt.ganzerTag(TAG)), List.of(), 1, 120, TAG, TAG, false)).isEmpty();
        assertThat(Verteilerregeln.ersterPlatz(O, List.of(), List.of(), 1, 120, TAG, TAG.minusDays(1), false)).isEmpty();
        // jeder gefundene Platz hält die Regeln
        assertThat(Verteilerregeln.verstoesse(O, List.of(), voll, Verteilerregeln.ersterPlatz(O, List.of(), voll, 2, 120, TAG, TAG, false).orElseThrow())).isEmpty();
    }
}
