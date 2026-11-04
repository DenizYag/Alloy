package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Pruefungsform;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.service.KlausurTerminPlan.Zeile;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * "Alles oder nichts" beim Übernehmen. Der Test läuft ohne eigene Test-Transaktion: Nur so führt der Fehler beim zweiten Termin
 * wirklich zum Zurückrollen der Transaktion des Services (eine Test-Transaktion würde das verdecken).
 */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({KlausurTerminImportService.class, KlausurService.class, ModulService.class, FehlversuchService.class, StudiengangService.class,
        ModulbereichService.class, StatistikService.class, PlanerService.class, KlausurTerminImportRollbackTest.FesteUhr.class})
class KlausurTerminImportRollbackTest {

    @TestConfiguration
    static class FesteUhr {
        @Bean
        @Primary
        Clock festeUhr() {
            return Clock.fixed(Instant.parse("2027-02-10T12:00:00Z"), ZoneId.of("UTC"));
        }
    }

    @Autowired
    private KlausurTerminImportService dienst;
    @Autowired
    private ModulService modulService;
    @Autowired
    private StudiengangService studiengangService;

    private Zeile zeile(Long modulId, LocalDate datum) {
        return new Zeile(new KlausurTerminParser.Pruefung("1", "Modul", "K", Pruefungsform.KLAUSUR, datum, null, null), modulId);
    }

    @Test
    void einFehlerBeimZweitenVonDreiTerminenSpeichertNichts() {
        Long profil = studiengangService.profilAnlegen("Rollback", Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER).getId();
        Long a = dienst.modulAnlegen(profil, "Alpha", "ALP", 6);
        Long b = dienst.modulAnlegen(profil, "Beta", "BET", 6);
        Long c = dienst.modulAnlegen(profil, "Gamma", "GAM", 6);
        // Das Datum des zweiten Termins liegt außerhalb der Prüfungsphase: Die Vorschau markiert es rot, hier wird es trotzdem
        // übergeben, um den Fehler im Service zu erzwingen.
        List<Zeile> zeilen = List.of(zeile(a, LocalDate.of(2027, 2, 15)), zeile(b, LocalDate.of(2027, 5, 5)), zeile(c, LocalDate.of(2027, 2, 16)));
        var ergebnisse = KlausurTerminPlan.pruefen(zeilen, dienst.stand(profil), dienst.regeln(profil));
        assertThat(ergebnisse.get(1).datumFehler()).isNotNull();

        assertThatThrownBy(() -> dienst.uebernehmen(profil, zeilen, ergebnisse, false)).isInstanceOf(IllegalArgumentException.class);

        assertThat(modulService.versuche(a)).as("der erste Termin wurde zurückgerollt").isEmpty();
        assertThat(modulService.versuche(b)).isEmpty();
        assertThat(modulService.versuche(c)).isEmpty();
    }
}
