package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Runde 9 (6W): Wishlist: Rate je Artikel, Preisprognose, Preis aus Shop-Daten (feste HTML-Schnipsel, kein Netz). */
class WunschTest {

    private static final LocalDate HEUTE = LocalDate.of(2026, 11, 21);

    @Test
    void rateJeArtikelMitUndOhneDatum() {
        List<WunschRechnung.Plan> p = WunschRechnung.planen(List.of(
                new WunschRechnung.Artikel(1L, "Beispiel-Kopfhörer", new BigDecimal("300"), new BigDecimal("60"), LocalDate.of(2027, 5, 21)),
                new WunschRechnung.Artikel(2L, "Beispiel-Rad", new BigDecimal("400"), null, null)), new BigDecimal("200"), HEUTE);
        assertThat(p.get(0).jeMonat()).isEqualByComparingTo("40.00"); // 240 € in 6 Monaten
        assertThat(p.get(0).satz()).isEqualTo("Leg jeden Monat 40,00 € zur Seite, dann kannst du es am 21.05.2027 kaufen.");
        assertThat(p.get(1).datum()).as("400 € aus 160 € frei: 3 Monate").isEqualTo(HEUTE.plusMonths(3));
        List<WunschRechnung.Plan> knapp = WunschRechnung.planen(List.of(new WunschRechnung.Artikel(1L, "Beispiel", new BigDecimal("1000"), null,
                HEUTE.plusMonths(2))), new BigDecimal("100"), HEUTE);
        assertThat(knapp.get(0).passt()).isFalse();
        assertThat(knapp.get(0).satz()).contains("mehr als frei");
    }

    @Test
    void prognoseAusDemPreisverlauf() {
        List<PreisPrognose.Punkt> fallend = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            fallend.add(new PreisPrognose.Punkt(HEUTE.minusDays(70 - 7L * i), BigDecimal.valueOf(300 - 3 * i)));
        }
        PreisPrognose.Ergebnis e = PreisPrognose.rechnen(fallend, new BigDecimal("250"), HEUTE).orElseThrow();
        assertThat(e.lohntSichAb()).isPresent();
        assertThat(e.satz()).startsWith("Lohnt sich etwa ab");
        PreisPrognose.Ergebnis tief = PreisPrognose.rechnen(List.of(new PreisPrognose.Punkt(HEUTE.minusDays(20), new BigDecimal("300")),
                new PreisPrognose.Punkt(HEUTE.minusDays(10), new BigDecimal("310")), new PreisPrognose.Punkt(HEUTE, new BigDecimal("249"))), null, HEUTE)
                .orElseThrow();
        assertThat(tief.guterPreis()).isTrue();
        assertThat(tief.satz()).startsWith("Jetzt ein guter Preis");
        assertThat(PreisPrognose.rechnen(List.of(), null, HEUTE)).isEmpty();
    }

    @Test
    void preisAusStrukturiertenShopDaten() {
        assertThat(PreisLeser.preis("<script type=\"application/ld+json\">{\"@type\":\"Offer\",\"price\":\"199.99\",\"priceCurrency\":\"EUR\"}</script>"))
                .hasValueSatisfying(b -> assertThat(b).isEqualByComparingTo("199.99"));
        assertThat(PreisLeser.preis("<meta itemprop=\"price\" content=\"49,90\">")).hasValueSatisfying(b -> assertThat(b).isEqualByComparingTo("49.90"));
        assertThat(PreisLeser.preis("<meta property=\"og:price:amount\" content=\"12.5\">")).hasValueSatisfying(b -> assertThat(b).isEqualByComparingTo("12.5"));
        assertThat(PreisLeser.preis("<p>Nur heute 99 €!</p>")).as("kein Raten im Fließtext").isEmpty();
    }
}
