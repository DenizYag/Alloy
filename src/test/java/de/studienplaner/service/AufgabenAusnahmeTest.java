package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.KalenderArt;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.repository.EinsatzAbweichungRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** "Nur diesen Termin" einer wöchentlichen Aufgabe: eigenes Datum von "Verfügbar ab" und "Abgabe bis". */
@DataJpaTest
@Import({KalenderService.class, ModulService.class, FehlversuchService.class, StudiengangService.class})
class AufgabenAusnahmeTest {

    // Vergangene Wochen: Altbestand und vergangene Termine sind genauso änderbar.
    private static final LocalDate START = LocalDate.of(2026, 9, 7); // Montag
    private static final LocalDate MO2 = START.plusWeeks(1);

    @Autowired
    private KalenderService service;
    @Autowired
    private StudiengangService studiengangService;
    @Autowired
    private EinsatzAbweichungRepository abweichungen;

    private Long profilId;
    private Long blattId;

    @BeforeEach
    void vorbereiten() {
        profilId = studiengangService.profilAnlegen("Informatik", Abschluss.BACHELOR, 1, 180, 6, 0, 4,
                Semesterlage.WINTER).getId();
        // Montag 08:00 verfügbar, Sonntag 23:59 abzugeben, ohne Ende.
        blattId = service.eintragAnlegen(profilId, new KalenderEingabe(KalenderArt.UEBUNGSBLATT, "Blatt", null, null,
                null, null, null, null, START, null, DayOfWeek.MONDAY, LocalTime.of(8, 0), DayOfWeek.SUNDAY,
                LocalTime.of(23, 59), null, null, null, 60)).id();
    }

    private KalenderTermin termin(LocalDate ursprung) {
        return service.termineImZeitraum(profilId, ursprung.minusDays(14), ursprung.plusDays(30)).stream()
                .filter(t -> t.eintragId().equals(blattId) && t.ursprung().equals(ursprung)).findFirst().orElseThrow();
    }

    @Test
    void ohneAusnahmeFolgtDieFristDerSerie() {
        assertThat(termin(MO2).start()).isEqualTo(LocalDateTime.of(2026, 9, 14, 8, 0));
        assertThat(termin(MO2).ende()).isEqualTo(LocalDateTime.of(2026, 9, 20, 23, 59));
        assertThat(service.fristDatum(blattId, MO2)).isEqualTo(LocalDate.of(2026, 9, 20));
        assertThat(service.fristEigens(blattId, MO2)).isFalse();
    }

    @Test
    void verschobenesVerfuegbarAbNimmtDieNichtEigeneFristMit() {
        List<String> hinweise = service.aufgabeTerminSetzen(blattId, MO2, MO2.plusDays(2),
                service.fristDatum(blattId, MO2).plusDays(2));

        assertThat(hinweise).isEmpty();
        assertThat(termin(MO2).start()).isEqualTo(LocalDateTime.of(2026, 9, 16, 8, 0));
        assertThat(termin(MO2).ende()).isEqualTo(LocalDateTime.of(2026, 9, 22, 23, 59));
        assertThat(termin(MO2).zeitText()).isEqualTo("ab 08:00, Frist Di 23:59");
        assertThat(service.fristEigens(blattId, MO2)).isFalse(); // sie folgt der Serie, nichts Eigenes gespeichert
        assertThat(service.fristDatum(blattId, MO2)).isEqualTo(LocalDate.of(2026, 9, 22));
        // Ohne Datum (null) gilt ebenfalls der Wert der Serie plus Verschiebung.
        service.aufgabeTerminSetzen(blattId, MO2, MO2.plusDays(3), null);
        assertThat(service.fristDatum(blattId, MO2)).isEqualTo(LocalDate.of(2026, 9, 23));
    }

    @Test
    void eigeneFristBleibtStehenWennVerfuegbarAbWandert() {
        service.aufgabeTerminSetzen(blattId, MO2, MO2, LocalDate.of(2026, 9, 25)); // eigene Frist
        assertThat(service.fristEigens(blattId, MO2)).isTrue();
        assertThat(termin(MO2).ende()).isEqualTo(LocalDateTime.of(2026, 9, 25, 23, 59));

        // "Verfügbar ab" wandert, die Frist (im Formular unverändert übergeben) bleibt.
        service.aufgabeTerminSetzen(blattId, MO2, MO2.plusDays(2), LocalDate.of(2026, 9, 25));

        assertThat(termin(MO2).start().toLocalDate()).isEqualTo(LocalDate.of(2026, 9, 16));
        assertThat(termin(MO2).ende()).isEqualTo(LocalDateTime.of(2026, 9, 25, 23, 59));
        assertThat(termin(MO2).verschoben()).isTrue();
    }

    @Test
    void fristVorVerfuegbarAbWirdAngehobenMitHinweis() {
        // "Verfügbar ab" Mi 30.09., die Frist soll Do 17.09. sein: wird auf Mi 30.09. angehoben (23:59 liegt nicht davor).
        List<String> hinweise = service.aufgabeTerminSetzen(blattId, MO2, LocalDate.of(2026, 9, 30),
                LocalDate.of(2026, 9, 17));

        assertThat(hinweise).containsExactly("Abgabe bis");
        assertThat(termin(MO2).ende()).isEqualTo(LocalDateTime.of(2026, 9, 30, 23, 59));
        assertThat(service.fristEigens(blattId, MO2)).isTrue();
    }

    @Test
    void andereTermineUndDieSerieBleibenUnberuehrt() {
        service.aufgabeTerminSetzen(blattId, MO2, MO2.plusDays(1), LocalDate.of(2026, 9, 30));

        KalenderTermin davor = termin(START);
        KalenderTermin danach = termin(MO2.plusWeeks(1));
        assertThat(davor.start()).isEqualTo(LocalDateTime.of(2026, 9, 7, 8, 0));
        assertThat(davor.ende()).isEqualTo(LocalDateTime.of(2026, 9, 13, 23, 59));
        assertThat(danach.start()).isEqualTo(LocalDateTime.of(2026, 9, 21, 8, 0));
        assertThat(danach.ende()).isEqualTo(LocalDateTime.of(2026, 9, 27, 23, 59));
    }

    @Test
    void zurueckAufDenUrsprungLoeschtDieAusnahme() {
        service.aufgabeTerminSetzen(blattId, MO2, MO2.plusDays(2), LocalDate.of(2026, 9, 30));
        assertThat(abweichungen.findByEintragId(blattId)).hasSize(1);

        service.aufgabeTerminSetzen(blattId, MO2, MO2, null);

        assertThat(abweichungen.findByEintragId(blattId)).isEmpty();
        assertThat(termin(MO2).start()).isEqualTo(LocalDateTime.of(2026, 9, 14, 8, 0));
    }

    @Test
    void serieLoeschenEntferntDieAusnahmen() {
        service.aufgabeTerminSetzen(blattId, MO2, MO2.plusDays(1), LocalDate.of(2026, 9, 30));

        service.eintragLoeschen(blattId);

        assertThat(abweichungen.findByEintragId(blattId)).isEmpty();
    }

    @Test
    void ungueltigeEingabenWerdenAbgelehnt() {
        assertThatThrownBy(() -> service.aufgabeTerminSetzen(blattId, MO2, null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.aufgabeTerminSetzen(blattId, MO2.plusDays(1), MO2.plusDays(2), null)) // Dienstag
                .isInstanceOf(IllegalArgumentException.class);
        // Ohne Frist gibt es kein Frist-Datum.
        Long ohneFrist = service.eintragAnlegen(profilId, new KalenderEingabe(KalenderArt.FOLIEN, "Folien", null, null,
                null, null, null, null, START, null, DayOfWeek.MONDAY, LocalTime.of(8, 0), null, null, null, null))
                .id();
        assertThatThrownBy(() -> service.aufgabeTerminSetzen(ohneFrist, MO2, MO2, MO2.plusDays(3)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(service.aufgabeTerminSetzen(ohneFrist, MO2, MO2.plusDays(1), null)).isEmpty();
        assertThat(service.fristDatum(ohneFrist, MO2)).isNull();
    }

    @Test
    void uhrzeitenUndBearbeitungszeitWirkenNebenDenDaten() {
        service.abweichungSetzen(blattId, MO2, new VorkommenZusammenbau.Werte("Blatt", LocalTime.of(10, 0),
                LocalTime.of(12, 0), null, null));
        service.dauerAusnahmeSetzen(blattId, MO2, 120);
        service.aufgabeTerminSetzen(blattId, MO2, MO2.plusDays(1), null);

        KalenderTermin t = termin(MO2);
        assertThat(t.start()).isEqualTo(LocalDateTime.of(2026, 9, 15, 10, 0));
        assertThat(t.ende()).isEqualTo(LocalDateTime.of(2026, 9, 21, 12, 0));
        assertThat(service.dauerAusnahme(blattId, MO2)).isEqualTo(120);
    }
}
