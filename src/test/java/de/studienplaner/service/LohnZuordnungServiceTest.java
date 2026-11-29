package de.studienplaner.service;

import de.studienplaner.model.ArbeitStatus;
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
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Runde 13b: Lohn-Einnahme einem Job-Profil zuordnen und offene Posten abgleichen, über dieselben Dienst-Methoden wie die Oberfläche. Beispielprofil
 * (heute 21.11.2026): „Beispielcafé“ (Lohn, Mo und Mi je 4 h zu 13,50 € = 54 €, alles Geplant) und „Beispielhilfskraft“ (Gehalt), Gehalt 1.200 € am
 * 1.9. und 1.10. Erfundene Beträge.
 */
@DataJpaTest
@Import({BeispielProfil.class, LebenService.class, MaterialplanService.class, NachholenService.class, LernplanService.class, KalenderService.class,
        JobService.class, ModulService.class, FehlversuchService.class, StudiengangService.class, KlausurService.class, EinstellungService.class,
        ModulbereichService.class, LohnZuordnungServiceTest.Uhr.class})
class LohnZuordnungServiceTest {

    private static final YearMonth SEPTEMBER = YearMonth.of(2026, 9);
    private static final String CAFE_TEXT = "Café Beispiel Lohn Oktober";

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
    @Autowired
    private JobService jobs;

    private Long profil;

    @BeforeEach
    void vorbereiten() {
        profil = beispiel.anlegenMitFinanzen().profilId();
    }

    private Long job(String name) {
        return jobs.jobsListe(profil).stream().filter(j -> j.name().equals(name)).findFirst().orElseThrow().id();
    }

    /** Runde 13c: Die ersten {@code n} Café-Einsätze im Oktober als Fertig markieren (gearbeitet, noch nicht bezahlt). */
    private List<JobService.TerminZeile> oktoberFertig(int n) {
        List<JobService.TerminZeile> zeilen = jobs.termineImMonat(profil, YearMonth.of(2026, 10), JobFilter.job(job("Beispielcafé"))).stream()
                .filter(z -> !z.monatsZeile()).limit(n).toList();
        zeilen.forEach(z -> jobs.statusMitDatenSetzen(z.eintragId(), z.ursprung(), ArbeitStatus.FERTIG, new StatusDaten(z.datum(), null, null)));
        return zeilen;
    }

    private Long lohnEingang(LocalDate tag, String betrag) {
        return dienst.buchungSpeichern(profil, null, tag, new BigDecimal(betrag), true, LohnAbgleich.KATEGORIE, CAFE_TEXT, false);
    }

    @Test
    void lohnZuordnenSchlaegtDieOffenenPostenVorUndUebernehmenSetztErhaltenMitDemBuchungsdatum() {
        // Runde 13c: das Beispielprofil bringt drei offene Café-Posten (23., 28. und 30.9.) und am 10.10. 108 € vom Café ohne Job-Profil mit
        Long cafe = job("Beispielcafé");
        Long id = dienst.buchungen(profil).stream().filter(b -> BeispielProfil.CAFE_LOHN_TEXT.equals(b.notiz())).findFirst().orElseThrow().id();
        LocalDate tag = LocalDate.of(2026, 10, 10);
        assertThat(dienst.jobVon(profil, id)).as("noch ohne Job-Profil").isNull();
        assertThat(dienst.lohnOffen(profil)).isEmpty();

        dienst.jobZuordnen(profil, id, cafe);

        assertThat(dienst.jobVon(profil, id)).isEqualTo(cafe);
        assertThat(dienst.lohnOffen(profil)).containsExactly(id);
        LohnTeilsumme.Vorschlag v = dienst.lohnVorschlag(profil, id).orElseThrow();
        assertThat(v.offen()).hasSize(3).allSatisfy(p -> {
            assertThat(p.betrag()).isEqualByComparingTo("54.00");
            assertThat(p.datum()).isBeforeOrEqualTo(tag);
        });
        assertThat(v.gewaehlt()).as("108 € = die zwei ältesten (Abgeschickt) zu 54 €").containsExactlyElementsOf(v.offen().subList(0, 2));
        assertThat(v.offen()).extracting(LohnTeilsumme.Posten::datum)
                .containsExactly(LocalDate.of(2026, 9, 23), LocalDate.of(2026, 9, 28), LocalDate.of(2026, 9, 30));

        assertThat(dienst.lohnUebernehmen(profil, id, v.gewaehlt())).isEqualTo(2);

        for (LohnTeilsumme.Posten p : v.gewaehlt()) {
            assertThat(jobs.statusAm(p.eintragId(), p.vorkommen())).isEqualTo(ArbeitStatus.ERHALTEN);
            assertThat(jobs.statusDatenAm(p.eintragId(), p.vorkommen()).erhaltenAm()).isEqualTo(tag);
        }
        assertThat(jobs.statusAm(v.offen().get(2).eintragId(), v.offen().get(2).vorkommen())).as("nicht gewählt bleibt offen")
                .isNotEqualTo(ArbeitStatus.ERHALTEN);
        assertThat(dienst.lohnOffen(profil)).as("nach „Übernehmen“ fragt die App nie wieder").isEmpty();
        assertThat(dienst.lohnVorschlag(profil, id)).isEmpty();
    }

    @Test
    void ohnePassendeTeilmengeIstNichtsVorgewaehltUndGehoertNichtDazuBeendetDieFrage() {
        oktoberFertig(2);
        Long id = lohnEingang(LocalDate.of(2026, 11, 10), "30.00");
        dienst.jobZuordnen(profil, id, job("Beispielcafé"));

        LohnTeilsumme.Vorschlag v = dienst.lohnVorschlag(profil, id).orElseThrow();
        assertThat(v.gewaehlt()).isEmpty();
        assertThat(v.offen()).isNotEmpty();
        assertThatThrownBy(() -> dienst.lohnUebernehmen(profil, id, List.of())).hasMessage(LohnBudgetText.KEINE_WAHL);

        // „Nicht jetzt“ ändert nichts: beim nächsten Öffnen kommt die Frage wieder
        assertThat(dienst.lohnOffen(profil)).containsExactly(id);
        dienst.lohnAbgleichBeenden(profil, id);
        assertThat(dienst.lohnOffen(profil)).isEmpty();
    }

    /** Runde 13c (Geisterzahlungen zu 54 €): Geplante Einsätze sind nie offene Posten, auch wenn ihr Tag vorbei ist; nur Fertig und Abgeschickt. */
    @Test
    void geplanteVergangeneEinsaetzeSindKeineOffenenPosten() {
        Long id = lohnEingang(LocalDate.of(2026, 11, 10), "108.00");
        dienst.jobZuordnen(profil, id, job("Beispielcafé"));
        // Runde 13c: im Beispielprofil sind nur drei Café-Einsätze gearbeitet (Abgeschickt, Fertig), alle anderen Geplant
        assertThat(dienst.lohnVorschlag(profil, id).orElseThrow().offen()).as("nur die drei gearbeiteten, nie Geplant").hasSize(3)
                .allSatisfy(p -> assertThat(jobs.statusAm(p.eintragId(), p.vorkommen())).isIn(ArbeitStatus.FERTIG, ArbeitStatus.ABGESCHICKT));

        List<JobService.TerminZeile> fertig = oktoberFertig(2);
        jobs.statusSetzen(fertig.get(1).eintragId(), fertig.get(1).ursprung(), ArbeitStatus.ABGESCHICKT);

        assertThat(dienst.lohnVorschlag(profil, id).orElseThrow().offen()).hasSize(5).extracting(LohnTeilsumme.Posten::vorkommen)
                .containsAll(fertig.stream().map(JobService.TerminZeile::ursprung).toList());
    }

    @Test
    void derAbsenderWirdGelerntUndDerNaechsteImportBekommtDasJobProfil() {
        Long cafe = job("Beispielcafé");
        Long id = lohnEingang(LocalDate.of(2026, 10, 20), "54.00");
        dienst.kategorieSetzen(profil, id, LohnAbgleich.KATEGORIE);
        dienst.jobZuordnen(profil, id, cafe);

        dienst.kontoauszugImportieren(profil, "Beispielkonto", KontoauszugLeser.lesen(String.join("\n", "Buchungstag;Verwendungszweck;Betrag",
                "18.11.2026;Café Beispiel Lohn November;108,00", "19.11.2026;Beispielmarkt Einkauf;-12,00")).buchungen());

        LebenRechnung.Buchung neu = dienst.buchungen(profil).stream().filter(b -> b.notiz() != null && b.notiz().contains("November")).findFirst()
                .orElseThrow();
        assertThat(dienst.jobVon(profil, neu.id())).as("gelernt: gleicher Absender, gleiches Job-Profil").isEqualTo(cafe);
        assertThat(dienst.lohnOffen(profil)).contains(neu.id());
        Long einkauf = dienst.buchungen(profil).stream().filter(b -> b.notiz() != null && b.notiz().contains("Einkauf")).findFirst().orElseThrow().id();
        assertThat(dienst.jobVon(profil, einkauf)).as("eine Ausgabe bekommt nie ein Job-Profil").isNull();
        assertThatThrownBy(() -> dienst.jobZuordnen(profil, einkauf, cafe)).hasMessage(LohnBudgetText.NUR_JOB_EINNAHME);
    }

    @Test
    void gehaltWirdNachDerZuordnungAutomatischErhaltenUndDieStatistikNutztDieZuordnung() {
        Long gehalt = job("Beispielhilfskraft");
        Long oktober = dienst.buchungen(profil).stream().filter(b -> b.einnahme() && b.datum().equals(LocalDate.of(2026, 10, 1))).findFirst()
                .orElseThrow().id();

        ohneZuordnung(oktober, gehalt);
        dienst.jobZuordnen(profil, oktober, gehalt);
        List<String> meldungen = dienst.gehaltAbgleichen(profil);

        assertThat(meldungen).containsExactly("Gehalt September als erhalten markiert.");
        assertThat(meldungen.get(0)).doesNotContain("€");
        assertThat(jobs.monatsStatus(gehalt, SEPTEMBER)).isEqualTo(ArbeitStatus.ERHALTEN);
        assertThat(jobs.monatsDaten(gehalt, SEPTEMBER).erhaltenAm()).isEqualTo(LocalDate.of(2026, 10, 1));
        assertThat(dienst.gehaltAbgleichen(profil)).as("höchstens einmal je Buchung").isEmpty();
        assertThat(dienst.lohnOffen(profil)).as("Gehalt fragt nie im Dialog").isEmpty();
        // Die Arbeit-Statistik nimmt die Zuordnung: der Eingang steht beim Gehalt-Job im September, schon erhalten
        assertThat(dienst.lohnEingaenge(profil, SEPTEMBER, JobFilter.job(gehalt))).singleElement().satisfies(e -> {
            assertThat(e.datum()).isEqualTo(LocalDate.of(2026, 10, 1));
            assertThat(e.markierbar()).isFalse();
        });
    }

    @Test
    void eineDemLohnJobZugeordneteBuchungWirdNieAlsGehaltGeraten() {
        Long gehalt = job("Beispielhilfskraft");
        Long oktober = dienst.buchungen(profil).stream().filter(b -> b.einnahme() && b.datum().equals(LocalDate.of(2026, 10, 1))).findFirst()
                .orElseThrow().id();
        ohneZuordnung(oktober, gehalt);
        assertThat(dienst.lohnEingaenge(profil, SEPTEMBER, JobFilter.job(gehalt))).as("vorher geraten").hasSize(1);

        dienst.jobZuordnen(profil, oktober, job("Beispielcafé"));

        assertThat(dienst.lohnEingaenge(profil, SEPTEMBER, JobFilter.job(gehalt))).isEmpty();
        assertThat(dienst.gehaltAbgleichen(profil)).isEmpty();
        assertThat(jobs.monatsStatus(gehalt, SEPTEMBER)).isNotEqualTo(ArbeitStatus.ERHALTEN);
    }

    /** Runde 15: Das Beispielprofil ordnet das Gehalt schon zu und setzt den Monat auf Erhalten; hier wieder wie vorher (ohne Profil, Fertig). */
    private void ohneZuordnung(Long buchung, Long gehalt) {
        dienst.jobZuordnen(profil, buchung, null);
        jobs.monatsStatusMitDatenSetzen(gehalt, SEPTEMBER, ArbeitStatus.FERTIG, new StatusDaten(LocalDate.of(2026, 9, 30), null, null));
    }
}
