package de.studienplaner.service;

import de.studienplaner.model.ArbeitStatus;
import de.studienplaner.model.Verguetung;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Die reine Rechnung des Stundenkontos (ohne Datenbank). Heute ist, wenn nichts anderes steht, der 15.10.2026. */
class StundenkontoTest {

    private static final BigDecimal SOLL = new BigDecimal("16");
    private static final BigDecimal WOCHEN = new BigDecimal("4.33");
    private static final LocalDate HEUTE = LocalDate.of(2026, 10, 15);
    private static final YearMonth AUGUST = YearMonth.of(2026, 8);
    private static final YearMonth SEPTEMBER = YearMonth.of(2026, 9);
    private static final YearMonth OKTOBER = YearMonth.of(2026, 10);

    private static ArbeitVorkommen einsatz(LocalDate datum, int minuten) {
        return new ArbeitVorkommen(1L, datum, 1L, Verguetung.GEHALT, null, minuten, null);
    }

    private static Stundenkonto.Monat monat(Stundenkonto.Ergebnis e, YearMonth m) {
        return e.monate().stream().filter(x -> x.monat().equals(m)).findFirst().orElseThrow();
    }

    // ---------- Soll ----------

    @Test
    void sollEinesMonatsIstSollStundenMalWochenMalSechzig() {
        // 16 h × 4,33 = 69,28 h = 4.156,8 Minuten, auf ganze Minuten gerundet
        assertThat(Stundenkonto.sollMinuten(SOLL, WOCHEN)).isEqualTo(4157);
        assertThat(Stundenkonto.stundenText(4157)).isEqualTo("69,28 h");
        // ohne Angabe gelten 4,33 Wochen
        assertThat(Stundenkonto.sollMinuten(SOLL, null)).isEqualTo(4157);
        assertThat(Stundenkonto.sollMinuten(new BigDecimal("12.5"), new BigDecimal("4"))).isEqualTo(3000);
    }

    @Test
    void ersterUndLetzterMonatZaehlenAnteiligNachTagen() {
        // Oktober hat 31 Tage; Beginn am 16.: 16 Tage; 4.156,8 × 16 ÷ 31 = 2.145,37
        assertThat(Stundenkonto.sollImMonat(SOLL, WOCHEN, OKTOBER, LocalDate.of(2026, 10, 16), null)).isEqualTo(2145);
        // Ende am 10.: 10 Tage; 4.156,8 × 10 ÷ 31 = 1.340,9
        assertThat(Stundenkonto.sollImMonat(SOLL, WOCHEN, OKTOBER, LocalDate.of(2026, 8, 1), LocalDate.of(2026, 10, 10)))
                .isEqualTo(1341);
        // Beginn und Ende im selben Monat: 5. bis 14. = 10 Tage
        assertThat(Stundenkonto.sollImMonat(SOLL, WOCHEN, OKTOBER, LocalDate.of(2026, 10, 5), LocalDate.of(2026, 10, 14)))
                .isEqualTo(1341);
        // ein voller Monat dazwischen ist nicht anteilig
        assertThat(Stundenkonto.sollImMonat(SOLL, WOCHEN, SEPTEMBER, LocalDate.of(2026, 8, 20), null)).isEqualTo(4157);
        // vor dem Beginn und nach dem Ende: 0
        assertThat(Stundenkonto.sollImMonat(SOLL, WOCHEN, AUGUST, LocalDate.of(2026, 9, 1), null)).isZero();
        assertThat(Stundenkonto.sollImMonat(SOLL, WOCHEN, OKTOBER, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 9, 30)))
                .isZero();
        assertThat(Stundenkonto.sollImMonat(SOLL, WOCHEN, OKTOBER, null, null)).isZero();
    }

    @Test
    void schaltjahrUndMonatsgrenzen() {
        // Februar 2028 hat 29 Tage: Beginn am 15. = 15 Tage; 4.156,8 × 15 ÷ 29 = 2.150,07
        assertThat(Stundenkonto.sollImMonat(SOLL, WOCHEN, YearMonth.of(2028, 2), LocalDate.of(2028, 2, 15), null))
                .isEqualTo(2150);
        // Februar 2027 hat 28 Tage: Beginn am 15. = 14 Tage; 4.156,8 × 14 ÷ 28 = 2.078,4
        assertThat(Stundenkonto.sollImMonat(SOLL, WOCHEN, YearMonth.of(2027, 2), LocalDate.of(2027, 2, 15), null))
                .isEqualTo(2078);
        // Beginn am Monatsletzten: genau ein Tag
        assertThat(Stundenkonto.sollImMonat(SOLL, WOCHEN, OKTOBER, LocalDate.of(2026, 10, 31), null)).isEqualTo(134);
        // Beginn am Monatsersten: ganzer Monat
        assertThat(Stundenkonto.sollImMonat(SOLL, WOCHEN, OKTOBER, LocalDate.of(2026, 10, 1), null)).isEqualTo(4157);
    }

    // ---------- Konto ----------

    @Test
    void kontostandZaehltNurAbgeschlosseneMonateMitStartsaldoUndKorrektur() {
        List<ArbeitVorkommen> einsaetze = List.of(
                einsatz(LocalDate.of(2026, 8, 5), 4800),   // 80 h im August
                einsatz(LocalDate.of(2026, 9, 7), 3600),   // 60 h im September
                einsatz(LocalDate.of(2026, 10, 2), 1200),  // 20 h im Oktober bis heute
                einsatz(LocalDate.of(2026, 10, 20), 600)); // 10 h geplant
        Stundenkonto.Ergebnis e = Stundenkonto.berechnen(SOLL, WOCHEN, 600, LocalDate.of(2026, 8, 1), null, HEUTE,
                einsaetze, Map.of(SEPTEMBER, 480));
        assertThat(monat(e, AUGUST).saldoMinuten()).isEqualTo(4800 - 4157);            // +643
        assertThat(monat(e, SEPTEMBER).saldoMinuten()).isEqualTo(3600 - 4157 + 480);   // −77 mit Korrektur
        // Startsaldo 600 + 643 − 77: der laufende Oktober ist nicht dabei
        assertThat(e.kontostandMinuten()).isEqualTo(1166);
        assertThat(monat(e, AUGUST).kontoMinuten()).isEqualTo(600 + 643);
        assertThat(monat(e, SEPTEMBER).kontoMinuten()).isEqualTo(1166);
        // Der laufende Monat steht zuerst und wird getrennt gezeigt.
        assertThat(e.monate()).extracting(Stundenkonto.Monat::monat).containsExactly(OKTOBER, SEPTEMBER, AUGUST);
        Stundenkonto.Monat laufend = e.laufend();
        assertThat(laufend.laufend()).isTrue();
        assertThat(laufend.istMinuten()).isEqualTo(1200);        // Ist bisher
        assertThat(laufend.restMinuten()).isEqualTo(600);        // geplant bis Monatsende
        assertThat(laufend.voraussichtlichMinuten()).isEqualTo(1800 - 4157);
        assertThat(e.kontoVoraussichtlichMinuten()).isEqualTo(1166 + 1800 - 4157);
        assertThat(e.sollProMonatMinuten()).isEqualTo(4157);
    }

    @Test
    void ausgefalleneEinsaetzeZaehlenNicht() {
        ArbeitVorkommen ausgefallen = new ArbeitVorkommen(2L, LocalDate.of(2026, 9, 8), 1L, Verguetung.GEHALT, null, 600,
                ArbeitStatus.AUSGEFALLEN);
        Stundenkonto.Ergebnis e = Stundenkonto.berechnen(SOLL, WOCHEN, 0, LocalDate.of(2026, 9, 1), null, HEUTE,
                List.of(einsatz(LocalDate.of(2026, 9, 7), 3600), ausgefallen), Map.of());
        assertThat(monat(e, SEPTEMBER).istMinuten()).isEqualTo(3600);
    }

    @Test
    void monatOhneEinsaetzeZaehltMitIstNull() {
        Stundenkonto.Ergebnis e = Stundenkonto.berechnen(SOLL, WOCHEN, 0, LocalDate.of(2026, 8, 1), null, HEUTE, List.of(),
                Map.of());
        assertThat(monat(e, AUGUST).istMinuten()).isZero();
        assertThat(monat(e, AUGUST).saldoMinuten()).isEqualTo(-4157);
        assertThat(e.kontostandMinuten()).isEqualTo(-2 * 4157); // August und September; der Oktober läuft noch
    }

    @Test
    void ohneSollStundenGibtEsKeinKonto() {
        assertThat(Stundenkonto.hatKonto(null)).isFalse();
        assertThat(Stundenkonto.hatKonto(BigDecimal.ZERO)).isFalse();
        assertThat(Stundenkonto.hatKonto(new BigDecimal("0.5"))).isTrue();
        assertThat(Stundenkonto.berechnen(null, WOCHEN, 0, LocalDate.of(2026, 8, 1), null, HEUTE, List.of(), Map.of()))
                .isNull();
    }

    @Test
    void zukunftEndeUndFehlenderBeginn() {
        // Beginn erst im November: keine Monate, nur der Startsaldo
        Stundenkonto.Ergebnis spaeter = Stundenkonto.berechnen(SOLL, WOCHEN, -300, LocalDate.of(2026, 11, 1), null, HEUTE,
                List.of(), Map.of());
        assertThat(spaeter.monate()).isEmpty();
        assertThat(spaeter.laufend()).isNull();
        assertThat(spaeter.kontostandMinuten()).isEqualTo(-300);
        assertThat(spaeter.kontoVoraussichtlichMinuten()).isNull();
        // ohne Beginn ebenso
        assertThat(Stundenkonto.berechnen(SOLL, WOCHEN, 0, null, null, HEUTE, List.of(), Map.of()).monate()).isEmpty();
        // Ende im September: der letzte Monat ist anteilig und abgeschlossen, der Oktober fehlt
        Stundenkonto.Ergebnis beendet = Stundenkonto.berechnen(SOLL, WOCHEN, 0, LocalDate.of(2026, 8, 1),
                LocalDate.of(2026, 9, 15), HEUTE, List.of(), Map.of());
        assertThat(beendet.monate()).extracting(Stundenkonto.Monat::monat).containsExactly(SEPTEMBER, AUGUST);
        assertThat(beendet.laufend()).isNull();
        assertThat(monat(beendet, SEPTEMBER).sollMinuten()).isEqualTo(2078); // 15 von 30 Tagen
        assertThat(beendet.kontostandMinuten()).isEqualTo(-4157 - 2078);
    }

    @Test
    void jahreswechselUndErsterMonatLaufend() {
        LocalDate heute = LocalDate.of(2027, 1, 10);
        Stundenkonto.Ergebnis e = Stundenkonto.berechnen(SOLL, WOCHEN, 0, LocalDate.of(2026, 12, 1), null, heute,
                List.of(einsatz(LocalDate.of(2026, 12, 3), 2400)), Map.of());
        assertThat(e.monate()).extracting(Stundenkonto.Monat::monat).containsExactly(YearMonth.of(2027, 1),
                YearMonth.of(2026, 12));
        assertThat(e.kontostandMinuten()).isEqualTo(2400 - 4157);
        // Beginn im laufenden Monat: Der Kontostand bleibt beim Startsaldo, nur der laufende Monat ist da.
        Stundenkonto.Ergebnis neu = Stundenkonto.berechnen(SOLL, WOCHEN, 120, LocalDate.of(2027, 1, 5), null, heute,
                List.of(), Map.of());
        assertThat(neu.kontostandMinuten()).isEqualTo(120);
        assertThat(neu.laufend().sollMinuten()).isEqualTo(Stundenkonto.sollImMonat(SOLL, WOCHEN, YearMonth.of(2027, 1),
                LocalDate.of(2027, 1, 5), null));
    }

    // ---------- Gehalt nach Soll-Stunden, Umrechnungen, Anzeige ----------

    @Test
    void gehaltNachSollStundenIstJedenMonatGleich() {
        // 16 h × 4,33 × 20 € = 1.385,60 €
        assertThat(Stundenkonto.monatsgehaltNachSoll(SOLL, WOCHEN, new BigDecimal("20"))).isEqualByComparingTo("1385.60");
        // ohne Wochen gilt 4,33; Rundung HALF_UP: 10 × 4,33 × 13,33 = 577,189 → 577,19
        assertThat(Stundenkonto.monatsgehaltNachSoll(BigDecimal.TEN, null, new BigDecimal("13.33")))
                .isEqualByComparingTo("577.19");
    }

    @Test
    void stundenWerdenInMinutenUmgerechnet() {
        assertThat(Stundenkonto.minuten(new BigDecimal("2.5"))).isEqualTo(150);
        assertThat(Stundenkonto.minuten(new BigDecimal("-8"))).isEqualTo(-480);
        assertThat(Stundenkonto.minuten(new BigDecimal("0.01"))).isEqualTo(1); // 0,6 Minuten → 1
        assertThat(Stundenkonto.minuten(null)).isZero();
    }

    @Test
    void anzeigeHatVorzeichenMitEchtemMinuszeichen() {
        assertThat(Stundenkonto.vorzeichenText(150)).isEqualTo("+2,50 h");
        assertThat(Stundenkonto.vorzeichenText(-180)).isEqualTo("−3,00 h");
        assertThat(Stundenkonto.vorzeichenText(0)).isEqualTo("0,00 h");
        assertThat(Stundenkonto.vorzeichenZahl(-4157)).isEqualTo("−69,28");
        assertThat(Stundenkonto.vorzeichen(5)).isEqualTo(Stundenkonto.Vorzeichen.PLUS);
        assertThat(Stundenkonto.vorzeichen(-5)).isEqualTo(Stundenkonto.Vorzeichen.MINUS);
        assertThat(Stundenkonto.vorzeichen(0)).isEqualTo(Stundenkonto.Vorzeichen.NULL);
        assertThat(Stundenkonto.stundenText(-90)).isEqualTo("1,50 h");
    }

    @Test
    void zahlenMitVorzeichenWerdenGelesen() {
        assertThat(ArbeitRechnung.zahlLesen("-8", true, "x")).isEqualByComparingTo("-8");
        assertThat(ArbeitRechnung.zahlLesen("−2,5", true, "x")).isEqualByComparingTo("-2.5");
        assertThat(ArbeitRechnung.zahlLesen("+3", true, "x")).isEqualByComparingTo("3");
        assertThat(ArbeitRechnung.zahlLesen("", true, "x")).isNull();
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> ArbeitRechnung.zahlLesen("-8", false, "kein Minus"))
                .hasMessage("kein Minus");
    }

    @Test
    void sollStundenSindPflichtBeiDerBerechnungNachSollStunden() {
        assertThat(JobProfilPflicht.grund("A", "B", true, "20,00", true, "")).isEqualTo("Gib zuerst vereinbarte Stunden ein.");
        assertThat(JobProfilPflicht.grund("", "B", true, "", true, " "))
                .isEqualTo("Gib zuerst Name, Betrag und vereinbarte Stunden ein.");
        assertThat(JobProfilPflicht.grund("A", "B", true, "20,00", true, "16")).isNull();
        // ohne diese Berechnung sind die Soll-Stunden freiwillig
        assertThat(JobProfilPflicht.grund("A", "B", true, "20,00", false, "")).isNull();
    }

    // ---------- Erklärung: Zeile mit Geplant, Konto, anteiliges Soll ----------

    @Test
    void dieZeileDesLaufendenMonatsGehtAufIstPlusGeplantPlusGutschriftenMinusSoll() {
        // Startsaldo +10 h; August und September ohne Einsätze; im Oktober 8 h bis heute, 4 h geplant, 1 h Urlaub
        Stundenkonto.Ergebnis e = Stundenkonto.berechnen(SOLL, WOCHEN, 600, LocalDate.of(2026, 8, 1), null, HEUTE,
                List.of(einsatz(LocalDate.of(2026, 10, 5), 480), einsatz(LocalDate.of(2026, 10, 20), 240)),
                Map.of(OKTOBER, 60));
        Stundenkonto.Monat okt = monat(e, OKTOBER);

        assertThat(okt.laufend()).isTrue();
        assertThat(okt.istMinuten()).isEqualTo(480);
        assertThat(okt.geplantMinuten()).isEqualTo(240);
        assertThat(okt.gutschriftMinuten()).isEqualTo(60);
        // die sichtbare Rechnung: Ist + Geplant + Gutschriften − Soll = Saldo (voraussichtlich)
        assertThat(okt.istMinuten() + okt.geplantMinuten() + okt.gutschriftMinuten() - okt.sollMinuten())
                .isEqualTo(okt.saldoAnzeigeMinuten());
        // Konto = Kontostand der abgeschlossenen Monate + Saldo des Monats (kumuliert mit Startsaldo)
        assertThat(e.kontostandMinuten()).isEqualTo(600 - 4157 - 4157);
        assertThat(okt.kontoMinuten()).isEqualTo(e.kontostandMinuten() + okt.saldoAnzeigeMinuten());
        assertThat(e.kontoVoraussichtlichMinuten()).isEqualTo(okt.kontoMinuten());
        // abgeschlossene Monate haben kein Geplant
        assertThat(monat(e, SEPTEMBER).geplantMinuten()).isZero();
        assertThat(monat(e, SEPTEMBER).saldoAnzeigeMinuten()).isEqualTo(monat(e, SEPTEMBER).saldoMinuten());
        // und ihr Konto ist kumuliert
        assertThat(monat(e, AUGUST).kontoMinuten()).isEqualTo(600 - 4157);
        assertThat(monat(e, SEPTEMBER).kontoMinuten()).isEqualTo(600 - 4157 - 4157);
    }

    @Test
    void dasBeispielGehtAufAngerechnetDifferenzUndStandInMinutenGenau() {
        // Vereinbart 69,28 h; 0,18 h gearbeitet (11 min), 5,93 h geplant (356 min), 9,00 h Gutschrift (540 min);
        // der Stand der abgeschlossenen Monate vorher: −165,57 h (−9.934 min, hier als Startsaldo)
        Stundenkonto.Ergebnis e = Stundenkonto.berechnen(SOLL, WOCHEN, -9934, LocalDate.of(2026, 10, 1), null, HEUTE,
                List.of(einsatz(LocalDate.of(2026, 10, 5), 11), einsatz(LocalDate.of(2026, 10, 20), 356)),
                Map.of(OKTOBER, 540));
        Stundenkonto.Monat okt = monat(e, OKTOBER);

        assertThat(Stundenkonto.stundenText(okt.sollMinuten())).isEqualTo("69,28 h");
        assertThat(Stundenkonto.stundenText(okt.istMinuten())).isEqualTo("0,18 h");
        assertThat(Stundenkonto.stundenText(okt.geplantMinuten())).isEqualTo("5,93 h");
        assertThat(Stundenkonto.stundenText(okt.gutschriftMinuten())).isEqualTo("9,00 h");
        // Angerechnet − Vereinbart = Differenz
        assertThat(okt.angerechnetMinuten()).isEqualTo(11 + 356 + 540);
        assertThat(okt.differenzMinuten()).isEqualTo(okt.angerechnetMinuten() - okt.sollMinuten());
        assertThat(Stundenkonto.vorzeichenText(okt.differenzMinuten())).isEqualTo("−54,17 h");
        // Stand der laufenden Zeile = Stand der abgeschlossenen Monate + Differenz; die Kopfzeile "Voraussichtlich" ist derselbe Wert
        assertThat(e.kontostandMinuten()).isEqualTo(-9934);
        assertThat(Stundenkonto.vorzeichenText(e.kontostandMinuten())).isEqualTo("−165,57 h");
        assertThat(okt.kontoMinuten()).isEqualTo(e.kontostandMinuten() + okt.differenzMinuten());
        assertThat(e.kontoVoraussichtlichMinuten()).isEqualTo(okt.kontoMinuten());
        // Rundungsregel: Gerechnet wird in ganzen Minuten, jeder Wert wird für sich auf zwei Stellen gerundet (HALF_UP).
        // −13.184 min = −219,7333 h, also "−219,73 h"; addiert man die schon gerundeten Anzeigen (−165,57 und −54,17), käme
        // −219,74 heraus - die Minutenrechnung hat Vorrang und ist die konsistente.
        assertThat(okt.kontoMinuten()).isEqualTo(-13184);
        assertThat(Stundenkonto.vorzeichenText(okt.kontoMinuten())).isEqualTo("−219,73 h");
        // Tooltip von "Angerechnet": die Aufteilung
        assertThat(okt.angerechnetText()).isEqualTo("0,18 h gearbeitet + 5,93 h geplant + 9,00 h Gutschriften");
    }

    @Test
    void derKlartextSatzFuerPlusMinusUndNull() {
        assertThat(Stundenkonto.klartext(-9934))
                .isEqualTo("Du bist im Minus: 165,57 Stunden weniger gearbeitet als vereinbart.");
        assertThat(Stundenkonto.klartext(1230)).isEqualTo("Du bist im Plus: 20,50 Stunden mehr gearbeitet als vereinbart.");
        assertThat(Stundenkonto.klartext(0)).isEqualTo("Dein Konto ist ausgeglichen.");
        assertThat(Stundenkonto.endeText(OKTOBER, -13184)).isEqualTo("Voraussichtlich Ende Oktober: −219,73 h");
        assertThat(Stundenkonto.vereinbartText(SOLL, 4157)).isEqualTo("Vereinbart: 16 Std./Woche = 69,28 h pro Monat");
    }

    @Test
    void abgeschlosseneMonateHabenKeinGeplantUndDerStandIstKumuliertMitStartsaldo() {
        Stundenkonto.Ergebnis e = Stundenkonto.berechnen(SOLL, WOCHEN, 600, LocalDate.of(2026, 8, 1), null, HEUTE,
                List.of(einsatz(LocalDate.of(2026, 8, 3), 480)), Map.of(SEPTEMBER, 60));
        Stundenkonto.Monat aug = monat(e, AUGUST);
        Stundenkonto.Monat sep = monat(e, SEPTEMBER);
        assertThat(aug.angerechnetMinuten()).isEqualTo(480);
        assertThat(sep.angerechnetMinuten()).isEqualTo(60);
        assertThat(sep.geplantMinuten()).isZero();
        assertThat(aug.kontoMinuten()).isEqualTo(600 + 480 - 4157);
        assertThat(sep.kontoMinuten()).isEqualTo(aug.kontoMinuten() + 60 - 4157);
        assertThat(e.kontostandMinuten()).isEqualTo(sep.kontoMinuten());
        assertThat(e.sollProWoche()).isEqualByComparingTo("16");
    }

    @Test
    void dasSollImErstenMonatIstAnteiligUndDerTextSagtWie() {
        Stundenkonto.Ergebnis e = Stundenkonto.berechnen(SOLL, WOCHEN, 0, LocalDate.of(2026, 10, 2), null, HEUTE, List.of(),
                Map.of());
        Stundenkonto.Monat okt = monat(e, OKTOBER);
        assertThat(okt.anteil()).isNotNull();
        assertThat(okt.anteil().tage()).isEqualTo(30);
        assertThat(okt.anteil().text()).isEqualTo("Anteilig: 30 von 31 Tagen seit 02.10.");
        assertThat(okt.sollMinuten()).isEqualTo(Math.round(4156.8 * 30 / 31));
    }

    @Test
    void dasSollImLetztenMonatIstAnteiligBisZumEnde() {
        LocalDate bis = LocalDate.of(2026, 9, 15);
        Stundenkonto.Ergebnis e = Stundenkonto.berechnen(SOLL, WOCHEN, 0, LocalDate.of(2026, 8, 1), bis, HEUTE, List.of(),
                Map.of());
        assertThat(monat(e, AUGUST).anteil()).isNull(); // ein ganzer Monat
        assertThat(monat(e, SEPTEMBER).anteil().text()).isEqualTo("Anteilig: 15 von 30 Tagen bis 15.09.");
        // Beginn und Ende im selben Monat
        assertThat(Stundenkonto.anteil(OKTOBER, LocalDate.of(2026, 10, 2), LocalDate.of(2026, 10, 20)).text())
                .isEqualTo("Anteilig: 19 von 31 Tagen vom 02.10. bis 20.10.");
        assertThat(Stundenkonto.anteil(OKTOBER, LocalDate.of(2026, 10, 1), null)).isNull();
    }
}
