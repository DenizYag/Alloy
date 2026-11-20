package de.studienplaner.service;

import de.studienplaner.service.FinanzPrognose.Kredit;
import de.studienplaner.service.FinanzPrognose.Sparplan;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/** Erfundene Kredite und Sparpläne mit von Hand nachgerechneten Werten (keine echten Finanzdaten). */
class FinanzPrognoseTest {

    @Test
    void zusatzWegErklaertReihenfolgeNachZinsUndFreieRaten() {
        // B ohne Zins: 1200 / 100 = 12 Monate; A mit 0 %: 600 / 50 = 12 Monate; Zusatz 100 € geht an den höheren Zins (B 5 %)
        List<Kredit> k = List.of(new Kredit("A", 600, 0, 50), new Kredit("B", 1200, 5, 100));
        List<String> weg = FinanzPrognose.zusatzWeg(k, 100, LocalDate.of(2026, 11, 1));
        assertThat(weg).hasSize(4);
        assertThat(weg.get(1)).startsWith("Die 100,00 € gehen zusätzlich an B (5,00 %, höchster Zins): getilgt ");
        assertThat(weg.get(2)).startsWith("Danach gehen 200,00 € zusätzlich an A (100,00 € plus die frei gewordene Rate von 100,00 €)");
    }

    @Test
    void kostenMindernDasKapitalAberNichtDieEinzahlung() {
        // ohne Rendite: 12 × (100 − 1) = 1188 angelegt, eingezahlt 1200
        Sparplan mitKauf = new Sparplan("A", null, 0, 0, 100, 1, 0);
        assertThat(FinanzPrognose.kapitalNach(mitKauf, 1)).isEqualTo(1188.0);
        assertThat(FinanzPrognose.eingezahltNach(mitKauf, 1)).isEqualTo(1200.0);
        // laufende Kosten wirken wie weniger Rendite: 6 % minus 6 % = 0
        assertThat(FinanzPrognose.kapitalNach(new Sparplan("B", null, 1000, 6, 0, 0, 6), 1)).isEqualTo(1000.0);
        assertThat(FinanzPrognose.kostenFehler(5, 0, 5)).isPresent();
        assertThat(FinanzPrognose.Anlageart.ETF.laufendeKosten()).isEqualTo(0.2);
    }

    @Test
    void einKreditOhneZinsIstNachRestschuldDurchRateGetilgt() {
        FinanzPrognose.Tilgung t = FinanzPrognose.tilgen(new Kredit("A", 1200, 0, 100));
        assertThat(t.monate()).isEqualTo(12);
        assertThat(t.zinsen()).isZero();
        assertThat(t.verlauf()).hasSize(13).startsWith(1200.0).endsWith(0.0);
    }

    @Test
    void zinsUndTilgungImErstenMonatUndLaufzeitMitZins() {
        Kredit k = new Kredit("A", 10_000, 6, 500);
        assertThat(k.zinsenImMonat()).isEqualTo(50.0);
        assertThat(k.tilgungImMonat()).isEqualTo(450.0);
        // Annuität: n = −ln(1 − 0,005 × 10000 ÷ 500) ÷ ln(1,005) = 21,1 → die 22. Rate ist die letzte
        FinanzPrognose.Tilgung t = FinanzPrognose.tilgen(k);
        assertThat(t.monate()).isEqualTo(22);
        assertThat(t.zinsen()).isBetween(550.0, 600.0);
    }

    @Test
    void eineRateUnterDenZinsenIstEinFehler() {
        assertThat(FinanzPrognose.kreditFehler(10_000, 6, 50)).as("Rate = Zinsen").isPresent();
        assertThat(FinanzPrognose.kreditFehler(10_000, 6, 51)).isEmpty();
        assertThat(FinanzPrognose.kreditFehler(0, 6, 100)).isPresent();
        assertThat(FinanzPrognose.kreditFehler(1000, 31, 100)).isPresent();
    }

    @Test
    void derZusatzGehtAnDenTeurerenKreditUndVerkuerztAlles() {
        List<Kredit> kredite = List.of(new Kredit("Teuer", 5000, 10, 100), new Kredit("Billig", 5000, 2, 100));
        FinanzPrognose.Gesamt ohne = FinanzPrognose.tilgen(kredite, 0);
        assertThat(ohne.monateJeKredit()).containsExactly(65, 53); // je Kredit für sich (Annuitätenformel: 64,95 und 52,25)
        assertThat(ohne.monate()).isEqualTo(65);
        FinanzPrognose.Gesamt mit = FinanzPrognose.tilgen(kredite, 200);
        assertThat(mit.monateJeKredit().get(0)).as("300 € im Monat auf den teuren").isBetween(18, 19);
        assertThat(mit.monateJeKredit().get(0)).isLessThan(mit.monateJeKredit().get(1));
        assertThat(mit.monate()).isLessThan(ohne.monate());
        assertThat(mit.zinsen()).isLessThan(ohne.zinsen());
        assertThat(mit.verlauf().get(0)).isEqualTo(10_000.0);
        assertThat(FinanzPrognose.extraSatz(ohne, mit, 200, java.time.LocalDate.of(2026, 11, 20))).startsWith("Mit 200,00 € mehr im Monat bist du in ").contains("früher").contains("weniger Zinsen");
    }

    @Test
    void sparenMitZielOhneZielUndUnerreichbar() {
        FinanzPrognose.Sparergebnis ohneZins = FinanzPrognose.sparen(new Sparplan("Rad", 1200.0, 0, 0, 100), 0);
        assertThat(ohneZins.monate()).contains(12);
        assertThat(ohneZins.eingezahlt()).isEqualTo(1200.0);
        assertThat(ohneZins.ertrag()).isZero();
        // 100 € am Monatsende bei 6 % im Jahr: 100 × (1,005^12 − 1) ÷ 0,005 = 1233,56
        assertThat(FinanzPrognose.kapitalNach(new Sparplan("Depot", null, 0, 6, 100), 1)).isCloseTo(1233.56, within(0.05));
        assertThat(FinanzPrognose.sparen(new Sparplan("Schon da", 1500.0, 2000, 0, 0), 0).monate()).contains(0);
        assertThat(FinanzPrognose.sparen(new Sparplan("Nie", 1000.0, 100, 0, 0), 0).monate()).isEmpty();
        assertThat(FinanzPrognose.sparFehler(null, 0, 5, 0)).isPresent();
        assertThat(FinanzPrognose.sparFehler(1000.0, 0, 5, 50)).isEmpty();
        assertThat(FinanzPrognose.sparen(new Sparplan("Depot", null, 1000, 5, 50), 10).verlauf()).hasSize(11);
    }

    @Test
    void dauerUndMonatAlsText() {
        assertThat(FinanzPrognose.dauer(50)).isEqualTo("4 Jahre 2 Monate");
        assertThat(FinanzPrognose.dauer(12)).isEqualTo("1 Jahr");
        assertThat(FinanzPrognose.dauer(1)).isEqualTo("1 Monat");
        assertThat(FinanzPrognose.dauer(0)).isEqualTo("sofort");
        assertThat(FinanzPrognose.dauerIn(50)).isEqualTo("in 4 Jahren 2 Monaten");
        assertThat(FinanzPrognose.dauerIn(13)).isEqualTo("in 1 Jahr 1 Monat");
        assertThat(FinanzPrognose.dauerIn(0)).isEqualTo("sofort");
        assertThat(FinanzPrognose.monatText(LocalDate.of(2026, 11, 13), 4)).isEqualTo("März 2027");
    }

    @Test
    void rateFuerZieldatumUndZinsAusZweiRestschuldenSchaetzen() {
        // 10.000 € bei 6 % in 24 Monaten: 10.000 · 0,005 ÷ (1 − 1,005^−24) = 443,21 €
        assertThat(FinanzPrognose.rateFuer(10_000, 6, 24)).contains(443.21);
        assertThat(FinanzPrognose.rateFuer(1_200, 0, 12)).contains(100.0);
        assertThat(FinanzPrognose.rateFuer(1_200, 5, 0)).isEmpty();
        // Gegenprobe: mit der Rate ist der Kredit nach 24 Monaten getilgt
        assertThat(FinanzPrognose.tilgen(new FinanzPrognose.Kredit("Beispiel", 10_000, 6, 443.21)).monate()).isEqualTo(24);
        // Zins zurückrechnen: 10.000 € vor 12 Monaten, Rate 443,21 €, Restschuld danach bei 6 %
        double nach12 = 10_000 * Math.pow(1.005, 12) - 443.21 * (Math.pow(1.005, 12) - 1) / 0.005;
        assertThat(FinanzPrognose.zinsSchaetzen(10_000, nach12, 443.21, 12)).hasValueSatisfying(z -> assertThat(z).isCloseTo(6.0,
                org.assertj.core.data.Offset.offset(0.01)));
        assertThat(FinanzPrognose.zinsSchaetzen(10_000, 4_000, 100, 12)).as("mehr getilgt als gezahlt").isEmpty();
        assertThat(FinanzPrognose.Anlageart.ETF.rendite()).isEqualTo(6.0);
        assertThat(FinanzPrognose.Anlageart.KRYPTO.hinweis()).isPresent();
    }
}
