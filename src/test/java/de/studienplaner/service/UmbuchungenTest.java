package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Runde 9: Umbuchungen erkennen, mit erfundenen IBAN-Teilen (DE00…0000) und Beträgen. */
class UmbuchungenTest {

    private static final LocalDate T = LocalDate.of(2026, 11, 10);

    @Test
    void vonDerIbanBleibenNurAchtZeichen() {
        assertThat(Umbuchungen.teil("DE00 1234 5678 9012 3400 00")).hasValue("DE000000");
        assertThat(Umbuchungen.teil("de00…0000")).hasValue("DE000000");
        assertThat(Umbuchungen.teil("DE00 0000")).hasValue("DE000000");
        assertThat(Umbuchungen.teil("Max Muster")).isEmpty();
        assertThat(Umbuchungen.anzeige("DE000000")).isEqualTo("DE00…0000");
        assertThat(Umbuchungen.fehler("")).isEmpty();
        assertThat(Umbuchungen.fehler("123")).isPresent();
    }

    @Test
    void ibanImTextWirdErkanntUndNieGespeichert() {
        String text = "Überweisung Max Muster DE00 1111 2222 3333 4444 99 Miete";
        assertThat(Umbuchungen.teilImText(text)).hasValue("DE004499");
        assertThat(Umbuchungen.ohneIban(text)).isEqualTo("Überweisung Max Muster Miete");
        assertThat(Umbuchungen.eigenes("DE004499", List.of("de004499"))).isTrue();
        assertThat(Umbuchungen.eigenes(null, List.of("DE004499"))).isFalse();
    }

    private static Umbuchungen.Seite s(long id, String konto, int tag, String betrag) {
        return new Umbuchungen.Seite(id, konto, T.plusDays(tag), new BigDecimal(betrag));
    }

    @Test
    void gegenbuchungenWerdenZuPaaren() {
        List<Umbuchungen.Paar> p = Umbuchungen.paare(List.of(s(1, "Giro", 0, "-200"), s(2, "Gemeinsam", 2, "200"), s(3, "Giro", 0, "-50"),
                s(4, "Giro", 1, "50"), s(5, "Gemeinsam", 9, "-30"), s(6, "Giro", 13, "30")));
        assertThat(p).singleElement().satisfies(x -> {
            assertThat(x.raus().id()).isEqualTo(1L);
            assertThat(x.rein().id()).isEqualTo(2L);
            assertThat(x.sicher()).isTrue();
        });
    }

    @Test
    void mehrdeutigIstNurEinVorschlag() {
        List<Umbuchungen.Paar> p = Umbuchungen.paare(List.of(s(1, "Giro", 0, "-100"), s(2, "Gemeinsam", 1, "100"), s(3, "Tagesgeld", 2, "100")));
        assertThat(p).singleElement().satisfies(x -> {
            assertThat(x.rein().id()).as("der nähere Tag").isEqualTo(2L);
            assertThat(x.sicher()).isFalse();
        });
    }

    private static LebenRechnung.Buchung b(long id, int tag, String betrag, boolean ein, String kat, String text) {
        return new LebenRechnung.Buchung(id, T.minusMonths(1).plusDays(tag), new BigDecimal(betrag), ein, kat, text, false);
    }

    /** Eine Regel, ein Ort: jede Summe ruft FinanzKategorien.zaehlt auf; mit Umbuchungen und Sparen kommt überall dasselbe heraus. */
    @Test
    void umbuchungUndSparenZaehlenNirgends() {
        List<LebenRechnung.Buchung> echt = new java.util.ArrayList<>();
        for (int m = 0; m < 4; m++) {
            echt.add(new LebenRechnung.Buchung(10L + m, T.minusMonths(m).withDayOfMonth(1), new BigDecimal("1500"), true, "Job", "Gehalt Beispiel GmbH", false));
            echt.add(new LebenRechnung.Buchung(20L + m, T.minusMonths(m).withDayOfMonth(3), new BigDecimal("800"), false, "Miete", "Miete Beispielhaus", false));
        }
        List<LebenRechnung.Buchung> mit = new java.util.ArrayList<>(echt);
        for (int m = 0; m < 4; m++) {
            mit.add(new LebenRechnung.Buchung(30L + m, T.minusMonths(m).withDayOfMonth(5), new BigDecimal("950"), false, FinanzKategorien.UMBUCHUNG,
                    "Max Muster Haushalt", false));
            mit.add(new LebenRechnung.Buchung(40L + m, T.minusMonths(m).withDayOfMonth(6), new BigDecimal("950"), true, FinanzKategorien.UMBUCHUNG,
                    "Max Muster Haushalt", false));
            mit.add(new LebenRechnung.Buchung(50L + m, T.minusMonths(m).withDayOfMonth(7), new BigDecimal("300"), false, FinanzKategorien.SPAREN,
                    "Sparplan Beispielbroker", false));
        }
        java.time.YearMonth jetzt = java.time.YearMonth.from(T);
        LebenRechnung.Monat a = LebenRechnung.monat(echt, jetzt.minusMonths(1));
        LebenRechnung.Monat b = LebenRechnung.monat(mit, jetzt.minusMonths(1));
        assertThat(b.einnahmen()).isEqualByComparingTo(a.einnahmen());
        assertThat(b.ausgaben()).isEqualByComparingTo(a.ausgaben());
        assertThat(b.ausgabenJeRubrik()).isEqualTo(a.ausgabenJeRubrik());
        assertThat(b.buchungen()).as("bleiben in der Liste sichtbar").hasSize(a.buchungen().size() + 3);
        assertThat(FinanzMuster.schnitt(mit, jetzt, 3)).isEqualTo(FinanzMuster.schnitt(echt, jetzt, 3));
        assertThat(FinanzMuster.bilanz(mit, jetzt, 3, 2).verlauf()).isEqualTo(FinanzMuster.bilanz(echt, jetzt, 3, 2).verlauf());
        assertThat(FinanzMuster.wiederkehrend(mit, T)).isEqualTo(FinanzMuster.wiederkehrend(echt, T));
        assertThat(FinanzMuster.groessteAusgaben(mit, T, 90, 5)).isEqualTo(FinanzMuster.groessteAusgaben(echt, T, 90, 5));
        assertThat(FinanzMuster.zeitraum(mit, jetzt.minusMonths(3), jetzt).saldo()).isEqualByComparingTo(FinanzMuster.zeitraum(echt, jetzt.minusMonths(3), jetzt).saldo());
        assertThat(FinanzFix.posten(mit.stream().filter(x -> !x.einnahme()).toList())).isEqualTo(FinanzFix.posten(echt.stream().filter(x -> !x.einnahme()).toList()));
        assertThat(SteuerRechnung.zuordnen(b(1, 1, "500", false, FinanzKategorien.UMBUCHUNG, "Fachbuch Beispielverlag"), java.util.Map.of())).isEmpty();
        assertThat(FinanzMuster.gespart(mit, jetzt, 3)).isEqualByComparingTo("300");
    }
}
