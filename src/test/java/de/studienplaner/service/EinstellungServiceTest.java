package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Einstellung;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.repository.EinstellungRepository;
import de.studienplaner.service.EinstellungService.OptionsZeile;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Speichern, Lesen und Zurücksetzen der Allgemeinen Optionen, getrennt je Profil. */
@DataJpaTest
@Import({EinstellungService.class, StudiengangService.class})
class EinstellungServiceTest {

    @Autowired
    private EinstellungService service;
    @Autowired
    private StudiengangService studiengangService;
    @Autowired
    private EinstellungRepository repository;

    private Long profilA;
    private Long profilB;

    @BeforeEach
    void vorbereiten() {
        profilA = studiengangService.profilAnlegen("Informatik", Abschluss.BACHELOR, 1, 180, 6, 0, 4,
                Semesterlage.WINTER).getId();
        profilB = studiengangService.profilAnlegen("Mathematik", Abschluss.BACHELOR, 1, 180, 6, 0, 4,
                Semesterlage.WINTER).getId();
    }

    @Test
    void ohneGespeichertenWertGiltDerStandard() {
        for (Option option : Option.values()) {
            assertThat(service.wert(profilA, option)).as(option.name()).isEqualTo(option.getStandard());
        }
        assertThat(service.alle(profilA)).allMatch(OptionsZeile::istStandard).hasSize(Option.values().length);
    }

    @Test
    void einWertWirdGespeichertUndGelesen() {
        service.setzen(profilA, Option.EINHEITSDAUER, 90);
        assertThat(service.wert(profilA, Option.EINHEITSDAUER)).isEqualTo(90);
        service.setzen(profilA, Option.EINHEITSDAUER, 60);
        assertThat(service.wert(profilA, Option.EINHEITSDAUER)).isEqualTo(60);
        // Zweimal setzen ergibt weiter genau eine Zeile je Profil und Schlüssel.
        assertThat(repository.findByStudiengangId(profilA)).hasSize(1);
    }

    @Test
    void dieZeileMeldetObDerWertVomStandardAbweicht() {
        service.setzen(profilA, Option.ANSTEHEND_TAGE, 14);
        List<OptionsZeile> zeilen = service.alle(profilA);
        OptionsZeile tage = zeilen.stream().filter(z -> z.option() == Option.ANSTEHEND_TAGE).findFirst().orElseThrow();
        assertThat(tage.wert()).isEqualTo(14);
        assertThat(tage.istStandard()).isFalse();
        assertThat(zeilen.stream().filter(z -> z.option() != Option.ANSTEHEND_TAGE)).allMatch(OptionsZeile::istStandard);
    }

    @Test
    void jedesProfilHatSeineEigenenWerte() {
        service.setzen(profilA, Option.EINHEITSDAUER, 90);
        assertThat(service.wert(profilB, Option.EINHEITSDAUER)).isEqualTo(120);
        service.zuruecksetzen(profilB);
        assertThat(service.wert(profilA, Option.EINHEITSDAUER)).isEqualTo(90);
    }

    @Test
    void zuruecksetzenStelltAlleOptionenDesProfilsAufDenStandard() {
        service.setzen(profilA, Option.EINHEITSDAUER, 90);
        service.setzen(profilA, Option.ANSTEHEND_ANZAHL, 50);
        service.zuruecksetzen(profilA);
        assertThat(service.alle(profilA)).allMatch(OptionsZeile::istStandard);
        assertThat(repository.findByStudiengangId(profilA)).isEmpty();
    }

    @Test
    void ungueltigerGespeicherterWertErgibtDenStandardUndKeinenFehler() {
        repository.save(new Einstellung(profilA, Option.EINHEITSDAUER.getSchluessel(), "kaputt"));
        repository.save(new Einstellung(profilA, Option.ANSTEHEND_TAGE.getSchluessel(), "7"));
        assertThat(service.wert(profilA, Option.EINHEITSDAUER)).isEqualTo(120);
        assertThat(service.wert(profilA, Option.ANSTEHEND_TAGE)).isEqualTo(30);
        assertThat(service.alle(profilA)).allMatch(OptionsZeile::istStandard);
    }

    @Test
    void einUnerlaubterWertWirdBeimSpeichernAbgelehnt() {
        assertThatThrownBy(() -> service.setzen(profilA, Option.EINHEITSDAUER, 45))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.setzen(null, Option.EINHEITSDAUER, 60))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Profil");
        assertThat(repository.findByStudiengangId(profilA)).isEmpty();
    }

    @Test
    void ohneProfilGiltDerStandard() {
        assertThat(service.wert(null, Option.ANSTEHEND_ANZAHL)).isEqualTo(20);
    }

    @Test
    void profilLoeschenEntferntDieEinstellungenOhneFehlerUndLaesstAndereUnberuehrt() {
        service.setzen(profilA, Option.EINHEITSDAUER, 90);
        service.setzen(profilB, Option.ANSTEHEND_TAGE, 60);

        studiengangService.profilLoeschen(profilA);

        assertThat(repository.findByStudiengangId(profilA)).isEmpty();
        assertThat(service.wert(profilB, Option.ANSTEHEND_TAGE)).isEqualTo(60);
    }

    @Test
    void automatischZwischenspeichernIstImStandardAnAuchOhneProfil() {
        assertThat(service.global(Option.AUTO_SPEICHERN)).isEqualTo(1);
        assertThat(service.wert(null, Option.AUTO_SPEICHERN)).isEqualTo(1);
        assertThat(service.wert(profilA, Option.AUTO_SPEICHERN)).isEqualTo(1);
    }

    @Test
    void automatischZwischenspeichernGiltFuerAlleProfileUndWirdUnterDerPlatzhalterIdGespeichert() {
        service.setzen(profilA, Option.AUTO_SPEICHERN, 0);

        assertThat(service.global(Option.AUTO_SPEICHERN)).isZero();
        assertThat(service.wert(profilB, Option.AUTO_SPEICHERN)).isZero();
        assertThat(service.wert(null, Option.AUTO_SPEICHERN)).isZero();
        assertThat(repository.findByStudiengangId(profilA)).isEmpty();
        assertThat(repository.findByStudiengangId(EinstellungService.GLOBAL_ID)).hasSize(1);
        // ohne Profil lässt sie sich auch setzen (Seite "Meine Profile")
        service.setzen(null, Option.AUTO_SPEICHERN, 1);
        assertThat(service.global(Option.AUTO_SPEICHERN)).isEqualTo(1);
        assertThat(repository.findByStudiengangId(EinstellungService.GLOBAL_ID)).hasSize(1);
        assertThatThrownBy(() -> service.setzen(profilA, Option.AUTO_SPEICHERN, 2)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void zuruecksetzenUndProfilLoeschenLassenDieAppOptionUnberuehrt() {
        service.setzen(profilA, Option.AUTO_SPEICHERN, 0);
        service.setzen(profilA, Option.EINHEITSDAUER, 90);

        service.zuruecksetzen(profilA);
        assertThat(service.global(Option.AUTO_SPEICHERN)).isZero();
        assertThat(service.wert(profilA, Option.EINHEITSDAUER)).isEqualTo(120);

        studiengangService.profilLoeschen(profilA);
        assertThat(service.global(Option.AUTO_SPEICHERN)).isZero();
    }

    @Test
    void dieBezeichnungDerPunkteIstImStandardLpUndGiltJeProfil() {
        assertThat(service.einheit(profilA)).isEqualTo(Leistungseinheit.Bezeichnung.LP);
        assertThat(service.einheit(null)).isEqualTo(Leistungseinheit.Bezeichnung.LP);

        service.setzen(profilA, Option.EINHEIT_BEZEICHNUNG, Leistungseinheit.Bezeichnung.CP.wert());
        assertThat(service.einheit(profilA)).isEqualTo(Leistungseinheit.Bezeichnung.CP);
        // Profilwechsel: Das andere Profil hat seine eigene Einstellung
        assertThat(service.einheit(profilB)).isEqualTo(Leistungseinheit.Bezeichnung.LP);
        service.setzen(profilB, Option.EINHEIT_BEZEICHNUNG, Leistungseinheit.Bezeichnung.ECTS.wert());
        assertThat(service.einheit(profilB)).isEqualTo(Leistungseinheit.Bezeichnung.ECTS);
        assertThat(service.einheit(profilA)).isEqualTo(Leistungseinheit.Bezeichnung.CP);
        // nur die vier Werte sind erlaubt; Zurücksetzen bringt LP zurück
        assertThatThrownBy(() -> service.setzen(profilA, Option.EINHEIT_BEZEICHNUNG, 7))
                .isInstanceOf(IllegalArgumentException.class);
        service.zuruecksetzen(profilA);
        assertThat(service.einheit(profilA)).isEqualTo(Leistungseinheit.Bezeichnung.LP);
    }
}