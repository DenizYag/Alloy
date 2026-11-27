package de.studienplaner.service;

import de.studienplaner.service.StatusDatenFreigabe.Feld;
import de.studienplaner.service.VonBisAbgleich.DatumPaar;
import de.studienplaner.service.VonBisAbgleich.ZeitPaar;
import de.studienplaner.service.VonBisAbgleich.ZeitpunktPaar;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;

/** Von-Bis-Abgleich: Datum, Uhrzeit, Datum plus Uhrzeit und Status-Daten (reine Logik). */
class VonBisAbgleichTest {

    private static LocalDate d(int jahr, int monat, int tag) {
        return LocalDate.of(jahr, monat, tag);
    }

    private static LocalTime t(int h, int m) {
        return LocalTime.of(h, m);
    }

    // ---------- Uhrzeit über Mitternacht (P7, Arbeit) ----------

    @Test
    void nachtschichtBleibtStehenNurGleicheZeitenZiehen() {
        // Ende vor den Beginn gesetzt: eine Nachtschicht (Folgetag), nichts zieht mit
        assertThat(VonBisAbgleich.zeitNachEndeUeberNacht(t(22, 0), t(6, 0), Duration.ofMinutes(120)))
                .isEqualTo(new ZeitPaar(t(22, 0), t(6, 0)));
        // Beginn geändert: die Dauer bleibt, das Ende wandert mit (09–17 mit Beginn 18:00 wird 18–02 am Folgetag, nicht 18–17)
        assertThat(VonBisAbgleich.zeitNachBeginnUeberNacht(t(18, 0), t(17, 0), Duration.ofMinutes(480)))
                .isEqualTo(new ZeitPaar(t(18, 0), t(2, 0)));
        assertThat(VonBisAbgleich.zeitNachBeginnUeberNacht(t(21, 0), t(6, 0), Duration.ofMinutes(480)))
                .isEqualTo(new ZeitPaar(t(21, 0), t(5, 0)));
        assertThat(VonBisAbgleich.zeitNachBeginnUeberNacht(t(23, 0), t(23, 0), Duration.ofMinutes(480)))
                .isEqualTo(new ZeitPaar(t(23, 0), t(7, 0)));
        // ohne bisherige Dauer (vorher gleich oder leer) und ohne Ende
        assertThat(VonBisAbgleich.zeitNachBeginnUeberNacht(t(9, 0), t(12, 0), null)).isEqualTo(new ZeitPaar(t(9, 0), t(12, 0)));
        assertThat(VonBisAbgleich.zeitNachBeginnUeberNacht(t(9, 0), t(9, 0), null)).isEqualTo(new ZeitPaar(t(9, 0), t(10, 0)));
        assertThat(VonBisAbgleich.zeitNachBeginnUeberNacht(t(9, 0), null, Duration.ofMinutes(60))).isEqualTo(new ZeitPaar(t(9, 0), null));
        assertThat(VonBisAbgleich.zeitNachEndeUeberNacht(t(1, 0), t(1, 0), null))
                .isEqualTo(new ZeitPaar(t(0, 0), t(1, 0)));
        assertThat(VonBisAbgleich.zeitNachEndeUeberNacht(t(0, 30), t(0, 30), Duration.ofMinutes(60)))
                .isEqualTo(new ZeitPaar(t(23, 30), t(0, 30)));
    }

    // ---------- Datum ----------

    @Test
    void vonNachBisZiehtBisAufVon() {
        assertThat(VonBisAbgleich.datumNachVon(d(2026, 10, 20), d(2026, 10, 10)))
                .isEqualTo(new DatumPaar(d(2026, 10, 20), d(2026, 10, 20)));
    }

    @Test
    void spaeteresBisBleibt() {
        assertThat(VonBisAbgleich.datumNachVon(d(2026, 10, 20), d(2026, 12, 1)))
                .isEqualTo(new DatumPaar(d(2026, 10, 20), d(2026, 12, 1)));
    }

    @Test
    void bisVorVonZiehtVonAufBis() {
        assertThat(VonBisAbgleich.datumNachBis(d(2026, 10, 20), d(2026, 10, 5)))
                .isEqualTo(new DatumPaar(d(2026, 10, 5), d(2026, 10, 5)));
    }

    @Test
    void gleicherTagIstInOrdnung() {
        assertThat(VonBisAbgleich.datumNachVon(d(2026, 10, 20), d(2026, 10, 20)))
                .isEqualTo(new DatumPaar(d(2026, 10, 20), d(2026, 10, 20)));
        assertThat(VonBisAbgleich.datumNachBis(d(2026, 10, 20), d(2026, 10, 20)))
                .isEqualTo(new DatumPaar(d(2026, 10, 20), d(2026, 10, 20)));
    }

    @Test
    void leereFelderBleibenUnveraendert() {
        assertThat(VonBisAbgleich.datumNachVon(null, d(2026, 10, 1))).isEqualTo(new DatumPaar(null, d(2026, 10, 1)));
        assertThat(VonBisAbgleich.datumNachVon(d(2026, 10, 1), null)).isEqualTo(new DatumPaar(d(2026, 10, 1), null));
        assertThat(VonBisAbgleich.datumNachBis(null, null)).isEqualTo(new DatumPaar(null, null));
    }

    @Test
    void monatsendeUndSchaltjahr() {
        // 29.02.2028 gibt es (Schaltjahr); Bis am 28.02. liegt davor
        assertThat(VonBisAbgleich.datumNachVon(d(2028, 2, 29), d(2028, 2, 28)).bis()).isEqualTo(d(2028, 2, 29));
        // Monatsende: 31.01. bis 01.02. bleibt
        assertThat(VonBisAbgleich.datumNachVon(d(2026, 1, 31), d(2026, 2, 1)).bis()).isEqualTo(d(2026, 2, 1));
        // Jahreswechsel
        assertThat(VonBisAbgleich.datumNachBis(d(2027, 1, 1), d(2026, 12, 31)).von()).isEqualTo(d(2026, 12, 31));
    }

    // ---------- Uhrzeit ----------

    @Test
    void endeVorBeginnNachBeginnAenderungNimmtDieBisherigeDauer() {
        // vorher 09:00-11:00 (2 h); Beginn auf 14:00: Ende wird 16:00
        assertThat(VonBisAbgleich.zeitNachBeginn(t(14, 0), t(11, 0), Duration.ofHours(2)))
                .isEqualTo(new ZeitPaar(t(14, 0), t(16, 0)));
    }

    @Test
    void endeGleichBeginnZaehltAlsUngueltig() {
        assertThat(VonBisAbgleich.zeitNachBeginn(t(11, 0), t(11, 0), Duration.ofMinutes(30)))
                .isEqualTo(new ZeitPaar(t(11, 0), t(11, 30)));
    }

    @Test
    void ohneBisherigeDauerSindEsSechzigMinuten() {
        assertThat(VonBisAbgleich.zeitNachBeginn(t(14, 0), t(11, 0), null).ende()).isEqualTo(t(15, 0));
        assertThat(VonBisAbgleich.zeitNachBeginn(t(14, 0), t(11, 0), Duration.ZERO).ende()).isEqualTo(t(15, 0));
        assertThat(VonBisAbgleich.zeitNachEnde(t(14, 0), t(9, 0), null).beginn()).isEqualTo(t(8, 0));
    }

    @Test
    void endeWirdHoechstens2359() {
        assertThat(VonBisAbgleich.zeitNachBeginn(t(23, 0), t(8, 0), Duration.ofHours(3)).ende()).isEqualTo(t(23, 59));
        // Mitternacht wird nicht überschritten, auch nicht bei 23:59 als Beginn
        assertThat(VonBisAbgleich.zeitNachBeginn(t(23, 59), t(10, 0), Duration.ofHours(1)).ende()).isEqualTo(t(23, 59));
    }

    @Test
    void beginnWirdMindestens0000() {
        assertThat(VonBisAbgleich.zeitNachEnde(t(10, 0), t(1, 0), Duration.ofHours(3)).beginn()).isEqualTo(t(0, 0));
        assertThat(VonBisAbgleich.zeitNachEnde(t(10, 0), t(0, 0), Duration.ofHours(1)).beginn()).isEqualTo(t(0, 0));
    }

    @Test
    void endeVorBeginnZiehtBeginnAufEndeMinusDauer() {
        assertThat(VonBisAbgleich.zeitNachEnde(t(14, 0), t(10, 0), Duration.ofMinutes(90)))
                .isEqualTo(new ZeitPaar(t(8, 30), t(10, 0)));
    }

    @Test
    void stimmtDasPaarBleibtEsUnveraendert() {
        assertThat(VonBisAbgleich.zeitNachBeginn(t(9, 0), t(10, 0), Duration.ofHours(5)))
                .isEqualTo(new ZeitPaar(t(9, 0), t(10, 0)));
        assertThat(VonBisAbgleich.zeitNachEnde(t(9, 0), t(10, 0), Duration.ofHours(5)))
                .isEqualTo(new ZeitPaar(t(9, 0), t(10, 0)));
    }

    @Test
    void leereUhrzeitenBleibenUnveraendert() {
        assertThat(VonBisAbgleich.zeitNachBeginn(null, t(10, 0), null)).isEqualTo(new ZeitPaar(null, t(10, 0)));
        assertThat(VonBisAbgleich.zeitNachBeginn(t(10, 0), null, null)).isEqualTo(new ZeitPaar(t(10, 0), null));
        assertThat(VonBisAbgleich.zeitNachEnde(null, null, null)).isEqualTo(new ZeitPaar(null, null));
    }

    @Test
    void dauerAusZweiUhrzeiten() {
        assertThat(VonBisAbgleich.dauer(t(9, 0), t(10, 30))).isEqualTo(Duration.ofMinutes(90));
        assertThat(VonBisAbgleich.dauer(t(10, 0), t(9, 0))).isNull();
        assertThat(VonBisAbgleich.dauer(null, t(9, 0))).isNull();
    }

    // ---------- Datum und Uhrzeit ----------

    @Test
    void gesamtzeitpunktNachVonZiehtDasEndeMitAuchUeberMitternacht() {
        LocalDateTime von = LocalDateTime.of(2026, 10, 25, 23, 0);
        LocalDateTime bis = LocalDateTime.of(2026, 10, 25, 20, 0);

        ZeitpunktPaar paar = VonBisAbgleich.zeitpunktNachVon(von, bis, Duration.ofHours(2));

        assertThat(paar.bis()).isEqualTo(LocalDateTime.of(2026, 10, 26, 1, 0));
        assertThat(paar.von()).isEqualTo(von);
    }

    @Test
    void gesamtzeitpunktNachBisZiehtDenBeginnMit() {
        LocalDateTime von = LocalDateTime.of(2026, 10, 25, 8, 0);
        LocalDateTime bis = LocalDateTime.of(2026, 10, 20, 12, 0); // ein früherer TAG

        ZeitpunktPaar paar = VonBisAbgleich.zeitpunktNachBis(von, bis, null);

        assertThat(paar.von()).isEqualTo(LocalDateTime.of(2026, 10, 20, 11, 0));
        assertThat(paar.bis()).isEqualTo(bis);
    }

    @Test
    void gesamtzeitpunktMitSpaeteremEndeBleibtUndLeereBleiben() {
        LocalDateTime von = LocalDateTime.of(2026, 10, 19, 8, 0);
        LocalDateTime bis = LocalDateTime.of(2026, 10, 25, 23, 59);
        assertThat(VonBisAbgleich.zeitpunktNachVon(von, bis, null)).isEqualTo(new ZeitpunktPaar(von, bis));
        assertThat(VonBisAbgleich.zeitpunktNachBis(von, null, null)).isEqualTo(new ZeitpunktPaar(von, null));
        assertThat(VonBisAbgleich.dauer(von, bis)).isEqualTo(Duration.between(von, bis));
        assertThat(VonBisAbgleich.dauer(bis, von)).isNull();
    }

    @Test
    void gleicherTagGleicheUhrzeitZaehltAlsUngueltig() {
        LocalDateTime zeit = LocalDateTime.of(2026, 2, 28, 12, 0);
        assertThat(VonBisAbgleich.zeitpunktNachVon(zeit, zeit, Duration.ofMinutes(30)).bis())
                .isEqualTo(zeit.plusMinutes(30));
    }

    @Test
    void ungueltigesDatumIstNullUndAendertNichts() {
        // Ein Datum, das es nicht gibt, wird im Formular zu null gelesen: nichts wird angepasst.
        assertThat(VonBisAbgleich.datumNachBis(d(2026, 10, 20), null)).isEqualTo(new DatumPaar(d(2026, 10, 20), null));
        assertThat(VonBisAbgleich.zeitpunktNachVon(null, LocalDateTime.of(2026, 1, 1, 1, 0), null).bis())
                .isEqualTo(LocalDateTime.of(2026, 1, 1, 1, 0));
    }

    // ---------- Status-Daten ----------

    @Test
    void einFrueheresDatumHinterEinSpaeteresZiehtDasSpaetereMit() {
        StatusDaten daten = new StatusDaten(d(2026, 10, 20), d(2026, 10, 10), d(2026, 10, 15));

        StatusDaten neu = VonBisAbgleich.statusNachAenderung(daten, Feld.FERTIG);

        assertThat(neu).isEqualTo(new StatusDaten(d(2026, 10, 20), d(2026, 10, 20), d(2026, 10, 20)));
    }

    @Test
    void nurDieGesetztenFelderWerdenAngepasst() {
        // Abgeschickt ist leer und bleibt leer; Erhalten zieht trotzdem mit
        StatusDaten daten = new StatusDaten(d(2026, 10, 20), null, d(2026, 10, 15));

        assertThat(VonBisAbgleich.statusNachAenderung(daten, Feld.FERTIG))
                .isEqualTo(new StatusDaten(d(2026, 10, 20), null, d(2026, 10, 20)));
    }

    @Test
    void einSpaeteresDatumVorEinFrueheresZiehtDasFruehereMit() {
        StatusDaten daten = new StatusDaten(d(2026, 10, 10), d(2026, 10, 12), d(2026, 10, 5));

        assertThat(VonBisAbgleich.statusNachAenderung(daten, Feld.ERHALTEN))
                .isEqualTo(new StatusDaten(d(2026, 10, 5), d(2026, 10, 5), d(2026, 10, 5)));
    }

    @Test
    void stimmtDieReihenfolgeBleibtAllesUndEinLeeresGeaendertesFeldTutNichts() {
        StatusDaten ok = new StatusDaten(d(2026, 10, 1), d(2026, 10, 2), d(2026, 10, 3));
        assertThat(VonBisAbgleich.statusNachAenderung(ok, Feld.ABGESCHICKT)).isEqualTo(ok);
        StatusDaten luecke = new StatusDaten(null, d(2026, 10, 2), null);
        assertThat(VonBisAbgleich.statusNachAenderung(luecke, Feld.FERTIG)).isEqualTo(luecke);
        assertThat(VonBisAbgleich.statusNachAenderung(StatusDaten.LEER, Feld.ERHALTEN)).isEqualTo(StatusDaten.LEER);
    }

    @Test
    void gleicheTageSindInOrdnung() {
        StatusDaten gleich = new StatusDaten(d(2026, 10, 3), d(2026, 10, 3), d(2026, 10, 3));
        assertThat(VonBisAbgleich.statusNachAenderung(gleich, Feld.FERTIG)).isEqualTo(gleich);
    }

    @Test
    void hinweisNenntWasAngepasstWurde() {
        assertThat(VonBisAbgleich.hinweis(java.util.List.of("Bis"))).isEqualTo("Bis wurde angepasst.");
        assertThat(VonBisAbgleich.hinweis(java.util.List.of("Abgeschickt am", "Erhalten am")))
                .isEqualTo("Abgeschickt am und Erhalten am wurden angepasst.");
        assertThat(VonBisAbgleich.hinweis(java.util.List.of("A", "B", "C"))).isEqualTo("A, B und C wurden angepasst.");
    }
}
