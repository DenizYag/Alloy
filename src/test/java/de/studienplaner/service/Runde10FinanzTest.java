package de.studienplaner.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;

/** Runde 10, Finanzen über dieselben Dienst-Methoden wie die Oberfläche, mit dem Beispielprofil und erfundenen Werten (heute 21.11.2026). */
@DataJpaTest
@Import({BeispielProfil.class, LebenService.class, MaterialplanService.class, NachholenService.class, LernplanService.class, KalenderService.class,
        JobService.class, ModulService.class, FehlversuchService.class, StudiengangService.class, KlausurService.class, EinstellungService.class,
        ModulbereichService.class, Runde10FinanzTest.Uhr.class})
class Runde10FinanzTest {

    @TestConfiguration
    static class Uhr {
        @Bean
        @Primary
        Clock feste() {
            return Clock.fixed(Instant.parse("2026-11-21T10:00:00Z"), ZoneId.of("UTC"));
        }
    }

    @Autowired
    private BeispielProfil beispiel;
    @Autowired
    private LebenService dienst;

    private Long profil;

    @BeforeEach
    void vorbereiten() {
        profil = beispiel.anlegen().profilId();
    }

    private String kategorie(Long id) {
        return dienst.buchungen(profil).stream().filter(b -> b.id().equals(id)).findFirst().orElseThrow().rubrik();
    }

    /** 1.3: Altbestand ohne IBAN-Teil (vor Runde 9 gespeichert, nie abgeglichen) wird beim ersten Öffnen von Finanzen erkannt, einmal. */
    @Test
    void altbestandWirdBeimErstenOeffnenAbgeglichen() {
        // so lagen Buchungen vor Runde 9 in der Datenbank: Kategorie automatisch, kein Abgleich
        Long raus = dienst.buchungSpeichern(profil, null, LocalDate.of(2026, 10, 2), new BigDecimal("300.00"), false, "Sonstiges",
                "Haushalt Beispiel", false, "Giro alt");
        Long rein = dienst.buchungSpeichern(profil, null, LocalDate.of(2026, 10, 3), new BigDecimal("300.00"), true, "Sonstiges",
                "Haushalt Beispiel", false, "Gemeinsam alt");
        Long spar = dienst.buchungSpeichern(profil, null, LocalDate.of(2026, 10, 5), new BigDecimal("50.00"), false, "Job",
                "Sparplan Beispielbroker Depot Gehalt", false, "Giro alt");
        Long hand = dienst.buchungSpeichern(profil, null, LocalDate.of(2026, 10, 6), new BigDecimal("80.00"), false, "Sonstiges",
                "Übertrag Beispiel", false, "Giro alt");
        dienst.kategorieSetzen(profil, hand, "Freizeit");
        BigDecimal vorher = LebenRechnung.monat(dienst.buchungen(profil), YearMonth.of(2026, 10)).ausgaben();

        int geaendert = dienst.finanzenGeoeffnet(profil);

        assertThat(kategorie(raus)).isEqualTo(FinanzKategorien.UMBUCHUNG);
        assertThat(kategorie(rein)).isEqualTo(FinanzKategorien.UMBUCHUNG);
        assertThat(kategorie(spar)).isEqualTo(FinanzKategorien.SPAREN);
        assertThat(kategorie(hand)).as("von Hand bleibt").isEqualTo("Freizeit");
        assertThat(geaendert).isEqualTo(3);
        BigDecimal nachher = LebenRechnung.monat(dienst.buchungen(profil), YearMonth.of(2026, 10)).ausgaben();
        assertThat(vorher.subtract(nachher)).isEqualByComparingTo("350.00");
        assertThat(dienst.finanzenGeoeffnet(profil)).as("nur einmal").isZero();
        assertThat(dienst.bestandAbgleichen(profil)).as("Neu prüfen findet nichts Neues").isZero();
    }

    /** 1.3: Ein alter Auszug noch einmal importiert: die schon vorhandene Zeile mit eigenem Gegenkonto (IBAN-Spalte) wird Umbuchung. */
    @Test
    void erneuterImportErkenntDieUmbuchungInDerVorhandenenZeile() {
        String csv = "Buchungstag;Verwendungszweck;IBAN;Betrag\n02.10.2026;Auf Tagesgeld;DE00123412341234123456;-200,00";
        dienst.kontoauszugImportieren(profil, "Giro neu", KontoauszugLeser.lesen(csv).buchungen());
        Long id = dienst.buchungen(profil).stream().filter(b -> b.betrag().compareTo(new BigDecimal("200.00")) == 0).findFirst().orElseThrow().id();
        assertThat(kategorie(id)).isNotEqualTo(FinanzKategorien.UMBUCHUNG);
        dienst.kontoIbanSetzen(profil, "Tagesgeld", "DE00123412341234123456");
        dienst.kontoauszugImportieren(profil, "Giro neu", KontoauszugLeser.lesen(csv).buchungen());
        assertThat(kategorie(id)).isEqualTo(FinanzKategorien.UMBUCHUNG);
    }
}
