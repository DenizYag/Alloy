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

    private static Materialtermine.Eingabe eingabe(int folien, int blaetter, LocalDate erstes, LocalDate letztes, int rhythmus,
                                                   List<LernfreieZeit.Zeitraum> ausfall) {
        return new Materialtermine.Eingabe(folien, blaetter, erstes, letztes, DayOfWeek.MONDAY, LocalTime.of(10, 0), rhythmus, 7, ausfall);
    }

    // ---------- Materialtermine ----------

    @Test
    void jedeWocheAbDemErstenPassendenWochentag() {
        // 1.2.2027 ist ein Montag; "erstes" am Dienstag springt auf den nächsten Montag
        assertThat(Materialtermine.freigaben(eingabe(3, 3, MONTAG.plusDays(1), MONTAG.plusDays(30), 1, List.of())))
                .containsExactly(LocalDate.of(2027, 2, 8), LocalDate.of(2027, 2, 15), LocalDate.of(2027, 2, 22), LocalDate.of(2027, 3, 1));
    }

    @Test
    void alleZweiWochenUndDasLetzteDatumGehoertDazu() {
        assertThat(Materialtermine.freigaben(eingabe(3, 0, MONTAG, LocalDate.of(2027, 3, 1), 2, List.of())))
                .containsExactly(MONTAG, LocalDate.of(2027, 2, 15), LocalDate.of(2027, 3, 1));
    }

    @Test
    void ausfallwochenSindUebersprungenUndDieZaehlungGehtWeiter() {
        var ausfall = List.of(new LernfreieZeit.Zeitraum(LocalDate.of(2027, 2, 8), LocalDate.of(2027, 2, 14)));
        List<Materialtermine.Termin> termine = Materialtermine.berechne(eingabe(4, 3, MONTAG, LocalDate.of(2027, 3, 1), 1, ausfall));

        assertThat(termine).extracting(Materialtermine.Termin::freigabe)
                .containsExactly(MONTAG, LocalDate.of(2027, 2, 15), LocalDate.of(2027, 2, 22), LocalDate.of(2027, 3, 1));
        assertThat(termine).extracting(Materialtermine.Termin::nummer).containsExactly(1, 2, 3, 4);
        assertThat(termine).extracting(Materialtermine.Termin::folie).containsExactly(true, true, true, true);
        assertThat(termine).extracting(Materialtermine.Termin::blatt).as("3 Blätter, das 4. Termin hat keins").containsExactly(true, true, true, false);
    }

    @Test
    void dieAbgabeIstStandardSiebenTageNachDerFreigabe() {
        Materialtermine.Termin erster = Materialtermine.berechne(eingabe(1, 1, MONTAG, MONTAG.plusDays(7), 1, List.of())).get(0);
        assertThat(erster.abgabe()).isEqualTo(MONTAG.plusDays(7));
        var drei = new Materialtermine.Eingabe(1, 1, MONTAG, MONTAG.plusDays(7), DayOfWeek.MONDAY, LocalTime.of(10, 0), 1, 3, List.of());
        assertThat(Materialtermine.berechne(drei).get(0).abgabe()).isEqualTo(MONTAG.plusDays(3));
    }

    @Test
    void zuWenigeTermineSindEinKlarerFehlerUndNichtsWirdBerechnet() {
        assertThat(Materialtermine.fehler(eingabe(12, 0, MONTAG, MONTAG.plusDays(30), 1, List.of()))).hasValueSatisfying(
                satz -> assertThat(satz).contains("Nur 5 Freigabetermine möglich").contains("12"));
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
        assertThat(Materialtermine.fehler(new Materialtermine.Eingabe(1, 0, MONTAG, MONTAG, DayOfWeek.MONDAY, LocalTime.NOON, 1, 0, List.of())))
                .hasValueSatisfying(s -> assertThat(s).contains("1 und 60"));
        assertThat(Materialtermine.fehler(eingabe(1, 1, MONTAG, MONTAG, 1, List.of()))).isEmpty();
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
