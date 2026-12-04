package de.studienplaner.service;

import de.studienplaner.model.VertragDanach;
import de.studienplaner.model.VertragKuendigung;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Runde 15 (12): Fristen von Verträgen (reine Logik). */
class VertragsFristTest {

    private static final VertragsFrist.Vertrag HANDY = new VertragsFrist.Vertrag(1L, "Handy", LocalDate.of(2026, 1, 1), 12, 1, 12, null);

    @Test
    void ersteLaufzeitEndetAmVortagUndIstEinenMonatVorherKuendbar() {
        VertragsFrist.Stand s = VertragsFrist.stand(HANDY, LocalDate.of(2026, 6, 1));
        assertThat(s.laufzeitEnde()).isEqualTo(LocalDate.of(2026, 12, 31));
        assertThat(s.kuendbarBis()).isEqualTo(LocalDate.of(2026, 11, 30));
        assertThat(s.bald()).isFalse();
        assertThat(s.text()).isEqualTo("kündbar bis 30.11.");
    }

    @Test
    void innerhalbVonDreissigTagenWarntEs() {
        VertragsFrist.Stand s = VertragsFrist.stand(HANDY, LocalDate.of(2026, 10, 31));
        assertThat(s.tage()).isEqualTo(30);
        assertThat(s.bald()).isTrue();
        assertThat(VertragsFrist.stand(HANDY, LocalDate.of(2026, 10, 30)).bald()).isFalse();
        assertThat(VertragsFrist.stand(HANDY, LocalDate.of(2026, 11, 30)).tage()).isZero();
    }

    @Test
    void nachDerFristVerlaengertSichDerVertrag() {
        VertragsFrist.Stand s = VertragsFrist.stand(HANDY, LocalDate.of(2026, 12, 1));
        assertThat(s.laufzeitEnde()).isEqualTo(LocalDate.of(2027, 12, 31));
        assertThat(s.kuendbarBis()).isEqualTo(LocalDate.of(2027, 11, 30));
        // monatliche Verlängerung (0 zählt wie 1), drei Monate Frist
        VertragsFrist.Vertrag fitness = new VertragsFrist.Vertrag(2L, "Fitness", LocalDate.of(2025, 3, 15), 24, 3, 0, null);
        VertragsFrist.Stand f = VertragsFrist.stand(fitness, LocalDate.of(2027, 1, 20));
        assertThat(f.laufzeitEnde()).isEqualTo(LocalDate.of(2027, 5, 14));
        assertThat(f.kuendbarBis()).isEqualTo(LocalDate.of(2027, 2, 14));
    }

    @Test
    void gekuendigtWarntNieUndStehtHinten() {
        VertragsFrist.Vertrag weg = new VertragsFrist.Vertrag(3L, "Zeitung", LocalDate.of(2026, 1, 1), 12, 0, 1, LocalDate.of(2026, 12, 1));
        LocalDate heute = LocalDate.of(2026, 11, 20);
        assertThat(VertragsFrist.stand(weg, heute).bald()).isFalse();
        assertThat(VertragsFrist.stand(weg, heute).text()).isEqualTo("gekündigt");
        assertThat(VertragsFrist.staende(List.of(weg, HANDY), heute)).extracting(s -> s.vertrag().name()).containsExactly("Handy", "Zeitung");
        assertThat(VertragsFrist.naechsterBald(List.of(weg, HANDY), heute)).get().extracting(s -> s.vertrag().name()).isEqualTo("Handy");
    }

    @Test
    void erinnerungKommtEinmalJeFrist() {
        LocalDate heute = LocalDate.of(2026, 11, 20);
        List<Erinnerungen.Erinnerung> neu = VertragsFrist.erinnerungen(List.of(HANDY), heute, Set.of());
        assertThat(neu).singleElement().satisfies(e -> {
            assertThat(e.schluessel()).isEqualTo("V1-20261130");
            assertThat(e.text()).isEqualTo("Handy: kündbar bis 30.11.2026 (in 10 Tagen)");
        });
        assertThat(VertragsFrist.erinnerungen(List.of(HANDY), heute, Set.of("V1-20261130"))).isEmpty();
        // der Merker behält den Schlüssel bis zur Frist
        String merker = Erinnerungen.merken(Set.of(), neu, heute.plusDays(5), 1000);
        assertThat(Erinnerungen.lesen(merker)).contains("V1-20261130");
    }

    // ---------- Runde 17: Vertragsfenster

    private static VertragsFrist.Vertrag neu(LocalDate beginn, LocalDate mindestBis, VertragKuendigung k, VertragDanach d) {
        return new VertragsFrist.Vertrag(9L, "Neu", beginn, mindestBis, VertragsFrist.dauer(k), VertragsFrist.monate(d), null);
    }

    @Test
    void mindestlaufzeitAlsDatumMitFristUndVerlaengerung() {
        VertragsFrist.Vertrag v = neu(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31), VertragKuendigung.EIN_MONAT, VertragDanach.ZWOELF_MONATE);
        VertragsFrist.Stand s = VertragsFrist.stand(v, LocalDate.of(2026, 6, 1));
        assertThat(s.kuendbarBis()).isEqualTo(LocalDate.of(2026, 11, 30));
        assertThat(s.naechsteVerlaengerung()).isEqualTo(LocalDate.of(2027, 1, 1));
        // Frist verpasst: 12 Monate weiter
        VertragsFrist.Stand spaeter = VertragsFrist.stand(v, LocalDate.of(2026, 12, 1));
        assertThat(spaeter.kuendbarBis()).isEqualTo(LocalDate.of(2027, 11, 30));
        assertThat(spaeter.naechsteVerlaengerung()).isEqualTo(LocalDate.of(2028, 1, 1));
        // zwei Wochen Frist, danach monatlich kündbar
        VertragsFrist.Vertrag kurz = neu(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31), VertragKuendigung.ZWEI_WOCHEN, VertragDanach.MONATLICH);
        assertThat(VertragsFrist.stand(kurz, LocalDate.of(2026, 6, 1)).kuendbarBis()).isEqualTo(LocalDate.of(2026, 12, 17));
        VertragsFrist.Stand danach = VertragsFrist.stand(kurz, LocalDate.of(2026, 12, 20));
        assertThat(danach.kuendbarBis()).isEqualTo(LocalDate.of(2027, 1, 17));
        assertThat(danach.naechsteVerlaengerung()).isEqualTo(LocalDate.of(2027, 2, 1));
        assertThat(VertragText.frist(VertragsFrist.dauer(VertragKuendigung.ZWEI_WOCHEN))).isEqualTo("Kündigungsfrist 2 Wochen");
    }

    @Test
    void ohneMindestlaufzeitJederzeitKuendbar() {
        VertragsFrist.Vertrag v = neu(LocalDate.of(2026, 3, 15), null, VertragKuendigung.JEDERZEIT, VertragDanach.MONATLICH);
        VertragsFrist.Stand s = VertragsFrist.stand(v, LocalDate.of(2026, 11, 20));
        assertThat(s.kuendbarBis()).isEqualTo(LocalDate.of(2026, 12, 14));
        assertThat(s.naechsteVerlaengerung()).isEqualTo(LocalDate.of(2026, 12, 15));
        assertThat(VertragText.frist(v.frist())).isEqualTo("jederzeit kündbar");
    }

    @Test
    void altdatenWerdenInDieNeueFormUmgerechnet() {
        assertThat(HANDY.mindestBis()).isEqualTo(LocalDate.of(2026, 12, 31));
        assertThat(HANDY.frist()).isEqualTo(java.time.Period.ofMonths(1));
        assertThat(VertragsFrist.kuendigungAus(null)).isEqualTo(VertragKuendigung.JEDERZEIT);
        assertThat(VertragsFrist.kuendigungAus(0)).isEqualTo(VertragKuendigung.JEDERZEIT);
        assertThat(VertragsFrist.kuendigungAus(1)).isEqualTo(VertragKuendigung.EIN_MONAT);
        assertThat(VertragsFrist.kuendigungAus(2)).isEqualTo(VertragKuendigung.DREI_MONATE);
        assertThat(VertragsFrist.kuendigungAus(3)).isEqualTo(VertragKuendigung.DREI_MONATE);
        assertThat(VertragsFrist.danachAus(null)).isEqualTo(VertragDanach.MONATLICH);
        assertThat(VertragsFrist.danachAus(1)).isEqualTo(VertragDanach.MONATLICH);
        assertThat(VertragsFrist.danachAus(12)).isEqualTo(VertragDanach.ZWOELF_MONATE);
        // gleiche Werte in alter und neuer Form: gleiche Frist
        VertragsFrist.Vertrag gleich = neu(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31), VertragKuendigung.EIN_MONAT,
                VertragDanach.ZWOELF_MONATE);
        assertThat(VertragsFrist.stand(gleich, LocalDate.of(2026, 12, 1)).kuendbarBis())
                .isEqualTo(VertragsFrist.stand(HANDY, LocalDate.of(2026, 12, 1)).kuendbarBis());
    }

    @Test
    void rhythmusRechnetMitDemMonatsanteil() {
        assertThat(VertragsFrist.monatsanteil(new BigDecimal("120"), FinanzMuster.Rhythmus.JAEHRLICH)).isEqualByComparingTo("10.00");
        assertThat(VertragsFrist.monatsanteil(new BigDecimal("30"), FinanzMuster.Rhythmus.VIERTELJAEHRLICH)).isEqualByComparingTo("10.00");
        assertThat(VertragsFrist.zahlung(new BigDecimal("10.00"), new BigDecimal("120"), FinanzMuster.Rhythmus.JAEHRLICH)).isEqualByComparingTo("120");
        // in den Finanzen geändert: der gemerkte Betrag passt nicht mehr, es zählt die Buchung
        assertThat(VertragsFrist.zahlung(new BigDecimal("12.00"), new BigDecimal("120"), FinanzMuster.Rhythmus.JAEHRLICH)).isEqualByComparingTo("144");
        assertThat(VertragsFrist.zahlung(new BigDecimal("9.99"), null, FinanzMuster.Rhythmus.MONATLICH)).isEqualByComparingTo("9.99");
        assertThat(VertragsFrist.rhythmus("JAEHRLICH")).isEqualTo(FinanzMuster.Rhythmus.JAEHRLICH);
        assertThat(VertragsFrist.rhythmus(null)).isEqualTo(FinanzMuster.Rhythmus.MONATLICH);
        assertThat(VertragsFrist.rhythmus("WOECHENTLICH")).isEqualTo(FinanzMuster.Rhythmus.MONATLICH);
    }

    @Test
    void fensterWerteWerdenGeprueft() {
        LocalDate beginn = LocalDate.of(2026, 1, 1);
        VertragsFrist.Daten gut = new VertragsFrist.Daten("Handy", new BigDecimal("9.99"), FinanzMuster.Rhythmus.MONATLICH, "Sonstiges", beginn, null,
                VertragKuendigung.EIN_MONAT, VertragDanach.MONATLICH);
        assertThat(VertragsFrist.fehler(gut)).isEmpty();
        assertThat(VertragsFrist.fehler(new VertragsFrist.Daten(" ", gut.betrag(), gut.rhythmus(), "Sonstiges", beginn, null, gut.kuendigung(),
                gut.danach()))).contains(VertragText.NAME_FEHLT);
        assertThat(VertragsFrist.fehler(new VertragsFrist.Daten("Handy", new BigDecimal("0.01"), FinanzMuster.Rhythmus.JAEHRLICH, "Sonstiges", beginn,
                null, gut.kuendigung(), gut.danach()))).contains(VertragText.BETRAG_FEHLT);
        assertThat(VertragsFrist.fehler(new VertragsFrist.Daten("Handy", gut.betrag(), gut.rhythmus(), "Sonstiges", beginn, beginn.minusDays(1),
                gut.kuendigung(), gut.danach()))).contains(VertragText.MINDEST_VOR_BEGINN);
    }

    @Test
    void unmoeglicheWerteWerdenAbgelehnt() {
        assertThatThrownBy(() -> VertragsFrist.pruefen(0, 0, 1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> VertragsFrist.pruefen(12, 12, 1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> VertragsFrist.pruefen(12, 1, -1)).isInstanceOf(IllegalArgumentException.class);
        VertragsFrist.pruefen(24, 3, 1);
    }
}
