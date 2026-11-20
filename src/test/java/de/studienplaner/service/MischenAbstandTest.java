package de.studienplaner.service;

import de.studienplaner.model.KalenderArt;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * „Neu mischen“ hält Überlappung und Abstand in JEDER Konstellation (Fund im Lauf F, G, H): Beispielprofil (erfundene Daten), Heute Fr 13.11.2026,
 * dazu ein fester Termin morgen von 18 bis 19 Uhr. Über die Dienst-Methode, die der Knopf aufruft ({@link LernplanService#mischen}); geprüft wird
 * mit der einen Prüffunktion {@link Verteilerregeln#abstandsverstoss} gegen alles, was Schritt 2 zeigt (wie RegelnAnzeigenTest).
 */
@DataJpaTest
@Import({BeispielProfil.class, MaterialplanService.class, NachholenService.class, LernplanService.class, KalenderService.class, JobService.class, ModulService.class,
        FehlversuchService.class, StudiengangService.class, KlausurService.class, EinstellungService.class, ModulbereichService.class, MischenAbstandTest.Uhr.class})
class MischenAbstandTest {

    @TestConfiguration
    static class Uhr {
        @Bean
        @Primary
        Clock feste() {
            return Clock.fixed(Instant.parse("2026-11-13T10:00:00Z"), ZoneId.of("UTC"));
        }
    }

    private static final LocalDate HEUTE = LocalDate.of(2026, 11, 13);

    @Autowired
    private BeispielProfil beispiel;
    @Autowired
    private LernplanService lernplan;
    @Autowired
    private KalenderService kalender;
    @Autowired
    private ModulService modulService;

    private Long profil;

    @BeforeEach
    void vorbereiten() {
        profil = beispiel.anlegen().profilId();
    }

    private LernplanEntwurf entwurf() {
        return lernplan.entwurfVon(lernplan.plaene(profil).stream().filter(LernplanPlan::aktiv).findFirst().orElseThrow().id());
    }

    /** Verstöße in Schritt 2, je mit allen Einheiten des Tages (zum Finden der Ursache). */
    private List<String> verstoesse(LernplanEntwurf e) {
        List<LernplanAnalyse.Einheit> vorschlag = lernplan.analyse(profil, e).einheiten();
        LocalDate von = vorschlag.stream().map(LernplanAnalyse.Einheit::datum).min(LocalDate::compareTo).orElse(HEUTE);
        LocalDate bis = vorschlag.stream().map(LernplanAnalyse.Einheit::datum).max(LocalDate::compareTo).orElse(HEUTE);
        Map<String, Long> ids = modulService.alleModule(profil).stream().collect(Collectors.toMap(m -> m.name(), m -> m.id(), (a, b) -> a));
        List<LernplanAnalyse.Einheit> daneben = lernplan.belegteTermine(profil, e, von, bis).stream().filter(t -> t.art() == KalenderArt.LERNEINHEIT)
                .map(t -> new LernplanAnalyse.Einheit(ids.get(t.modulName()), t.start().toLocalDate(), t.start().getHour() * 60 + t.start().getMinute(),
                        (int) Duration.between(t.start(), t.ende()).toMinutes())).toList();
        List<LernplanAnalyse.Belegt> belegt = new ArrayList<>(lernplan.platzkontext(profil, von, bis).belegt());
        for (LernfreieZeit.Zeitraum z : e.lernfrei()) {
            for (LocalDate t = z.von(); !t.isAfter(z.bis()); t = t.plusDays(1)) {
                belegt.add(LernplanAnalyse.Belegt.ganzerTag(t));
            }
        }
        List<String> fehler = new ArrayList<>();
        for (LernplanAnalyse.Einheit x : vorschlag) {
            List<LernplanAnalyse.Einheit> andere = new ArrayList<>(vorschlag);
            andere.remove(x);
            andere.addAll(daneben);
            Verteilerregeln.abstandsverstoss(belegt, andere, x).ifPresent(g -> fehler.add(x.datum() + " " + x.beginn() + " Modul " + x.modulId() + ": " + g
                    + " | Vorschlag am Tag: " + vorschlag.stream().filter(v -> v.datum().equals(x.datum())).map(v -> v.modulId() + "@" + v.beginn() + "+" + v.dauerMinuten()).toList()
                    + " | daneben: " + daneben.stream().filter(v -> v.datum().equals(x.datum())).map(v -> v.modulId() + "@" + v.beginn() + "+" + v.dauerMinuten()).toList()));
        }
        return fehler;
    }

    @Test
    void mischenHaeltDenAbstandAuchMitEinemZusaetzlichenTerminMorgen() {
        kalender.eintragAnlegen(profil, new KalenderEingabe(KalenderArt.SONSTIGES_TERMIN, "Erfundener Termin", null, null, null,
                Set.of(HEUTE.plusDays(1).getDayOfWeek()), LocalTime.of(18, 0), LocalTime.of(19, 0), HEUTE.plusDays(1), HEUTE.plusDays(1),
                null, null, null, null, null, null));
        assertThat(verstoesse(entwurf())).as("Neu berechnen").isEmpty();
        for (long seed = 1; seed <= 25; seed++) {
            LernplanEntwurf x = entwurf();
            lernplan.mischen(profil, x, seed);
            assertThat(verstoesse(x)).as("Neu mischen, Startwert " + seed).isEmpty();
        }
    }
}
