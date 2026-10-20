package de.studienplaner.service;

import de.studienplaner.model.ArbeitStatus;
import de.studienplaner.model.Verguetung;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Offenes aus früheren Monaten: Auswahl, Reihenfolge der Gruppen, Kopfzeilen (reine Logik). */
class VormonatsOffenTest {

    private static final LocalDate HEUTE = LocalDate.of(2026, 10, 15);
    private static final LocalDate VOR_HEUTE = LocalDate.of(2026, 9, 20);

    /** Ein Einsatz der Anzeige (nur Monat und Datum zählen für die Gruppen). */
    private record E(String name, LocalDate datum) {
        YearMonth monat() {
            return YearMonth.from(datum);
        }
    }

    @Test
    void offenSindGeplantInDerVergangenheitFertigUndAbgeschickt() {
        assertThat(VormonatsOffen.offen(Verguetung.LOHN, ArbeitStatus.GEPLANT, VOR_HEUTE, HEUTE)).isTrue();
        assertThat(VormonatsOffen.offen(Verguetung.LOHN, ArbeitStatus.FERTIG, VOR_HEUTE, HEUTE)).isTrue();
        assertThat(VormonatsOffen.offen(Verguetung.LOHN, ArbeitStatus.ABGESCHICKT, VOR_HEUTE, HEUTE)).isTrue();
    }

    @Test
    void geplantInDerZukunftUndHeuteIstNichtOffen() {
        assertThat(VormonatsOffen.offen(Verguetung.LOHN, ArbeitStatus.GEPLANT, HEUTE, HEUTE)).isFalse();
        assertThat(VormonatsOffen.offen(Verguetung.LOHN, ArbeitStatus.GEPLANT, HEUTE.plusDays(3), HEUTE)).isFalse();
    }

    @Test
    void erhaltenUndAusgefallenSindNieOffen() {
        assertThat(VormonatsOffen.offen(Verguetung.LOHN, ArbeitStatus.ERHALTEN, VOR_HEUTE, HEUTE)).isFalse();
        assertThat(VormonatsOffen.offen(Verguetung.LOHN, ArbeitStatus.AUSGEFALLEN, VOR_HEUTE, HEUTE)).isFalse();
    }

    @Test
    void gehaltUndOhneTaetigkeitSindNieOffen() {
        for (ArbeitStatus status : ArbeitStatus.values()) {
            assertThat(VormonatsOffen.offen(Verguetung.GEHALT, status, VOR_HEUTE, HEUTE)).as("Gehalt " + status)
                    .isFalse();
            assertThat(VormonatsOffen.offen(null, status, VOR_HEUTE, HEUTE)).as("ohne Job-Profil " + status).isFalse();
        }
        // Bei Gehalt gibt es keinen Status pro Einsatz (null).
        assertThat(VormonatsOffen.offen(Verguetung.GEHALT, null, VOR_HEUTE, HEUTE)).isFalse();
    }

    @Test
    void einsatzDerAufErhaltenWechseltFaelltHeraus() {
        assertThat(VormonatsOffen.offen(Verguetung.LOHN, ArbeitStatus.ABGESCHICKT, VOR_HEUTE, HEUTE)).isTrue();
        assertThat(VormonatsOffen.offen(Verguetung.LOHN, ArbeitStatus.ERHALTEN, VOR_HEUTE, HEUTE)).isFalse();
    }

    @Test
    void gruppenStehenAeltesterMonatZuerstDannDerGewaehlte() {
        E august = new E("a", LocalDate.of(2026, 8, 30));
        E septemberSpaet = new E("s2", LocalDate.of(2026, 9, 25));
        E septemberFrueh = new E("s1", LocalDate.of(2026, 9, 3));
        E oktober = new E("o", LocalDate.of(2026, 10, 2));

        List<VormonatsOffen.Gruppe<E>> gruppen = VormonatsOffen.gruppen(YearMonth.of(2026, 10),
                YearMonth.of(2026, 10), List.of(septemberSpaet, august, septemberFrueh), List.of(oktober), E::monat,
                E::datum);

        assertThat(gruppen).extracting(VormonatsOffen.Gruppe::kopfText).containsExactly("August 2026 · noch offen",
                "September 2026 · noch offen", "Oktober 2026 · aktuell");
        assertThat(gruppen.get(1).zeilen()).containsExactly(septemberFrueh, septemberSpaet);
        assertThat(gruppen.get(2).zeilen()).containsExactly(oktober);
        assertThat(gruppen).extracting(VormonatsOffen.Gruppe::frueher).containsExactly(true, true, false);
    }

    @Test
    void ohneOffenesAusFruehherenMonatenGibtEsKeineGruppen() {
        assertThat(VormonatsOffen.gruppen(YearMonth.of(2026, 10), YearMonth.of(2026, 10), List.<E>of(),
                List.of(new E("o", LocalDate.of(2026, 10, 2))), E::monat, E::datum)).isEmpty();
    }

    @Test
    void kopfzeileDesGewaehltenMonatsOhneAktuell() {
        assertThat(VormonatsOffen.kopfText(YearMonth.of(2026, 11), false, false)).isEqualTo("November 2026");
        assertThat(VormonatsOffen.kopfText(YearMonth.of(2026, 10), false, true)).isEqualTo("Oktober 2026 · aktuell");
    }

    @Test
    void summeZaehltNullAlsNull() {
        assertThat(VormonatsOffen.summe(Arrays.asList(new BigDecimal("10.50"), null, new BigDecimal("4.00"))))
                .isEqualByComparingTo("14.50");
        assertThat(VormonatsOffen.summe(List.of())).isEqualByComparingTo("0");
    }
}
