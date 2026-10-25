package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Semesterlage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Die Lernplaner-Optionen: Standardwerte, Speichern je Profil und Plausibilität. */
@DataJpaTest
@Import({EinstellungService.class, StudiengangService.class})
class LernOptionenTest {

    @Autowired
    private EinstellungService service;
    @Autowired
    private StudiengangService studiengangService;
    private Long profil;

    @BeforeEach
    void vorbereiten() {
        profil = studiengangService.profilAnlegen("Informatik", Abschluss.BACHELOR, 1, 180, 6, 0, 4, Semesterlage.WINTER).getId();
    }

    @Test
    void dieStandardwerteSindVierWochenSechsStundenDreiModuleNeunBisZwanzigUhrKeineFreienTageBoss() {
        LernOptionen o = service.lernOptionen(profil);
        assertThat(o).isEqualTo(new LernOptionen(4, 6, 3, 9, 20, 0, Lernstufe.BOSS, 120, 30));
        assertThat(o.tageslimitMinuten()).isEqualTo(360);
        assertThat(o.fensterMinuten()).isEqualTo(660);
        assertThat(o.freieTage()).isEmpty();
    }

    @Test
    void werteWerdenJeProfilGespeichertUndZurueckgesetzt() {
        service.setzen(profil, Option.LERN_TAGESLIMIT, 8);
        service.setzen(profil, Option.LERN_ZIEL_STUFE, 2);
        service.setzen(profil, Option.LERN_FENSTER_BEGINN, 8);
        service.setzen(profil, Option.LERN_FREIE_TAGE, 0b1100000);
        LernOptionen o = service.lernOptionen(profil);
        assertThat(o.tageslimitStunden()).isEqualTo(8);
        assertThat(o.zielStufe()).isEqualTo(Lernstufe.NERD);
        assertThat(o.fensterBeginn()).isEqualTo(8);
        assertThat(o.istFrei(java.time.DayOfWeek.SUNDAY)).isTrue();
        assertThat(o.istFrei(java.time.DayOfWeek.MONDAY)).isFalse();
        service.zuruecksetzen(profil);
        assertThat(service.lernOptionen(profil)).isEqualTo(LernOptionen.standard());
        assertThat(service.lernOptionen(null)).isEqualTo(LernOptionen.standard());
    }

    @Test
    void unmoeglicheWerteWerdenNichtGespeichert() {
        assertThatThrownBy(() -> service.setzen(profil, Option.LERN_FENSTER_ENDE, 9)).hasMessage(LernplanText.FENSTER_ENDE_ZU_FRUEH);
        assertThatThrownBy(() -> service.setzen(profil, Option.LERN_FENSTER_BEGINN, 20)).hasMessage(LernplanText.FENSTER_BEGINN_ZU_SPAET);
        assertThatThrownBy(() -> service.setzen(profil, Option.LERN_TAGESLIMIT, 0)).hasMessage(LernplanText.LIMIT_ZU_KLEIN);
        assertThat(service.lernOptionen(profil)).isEqualTo(LernOptionen.standard());
    }

    @Test
    void ungewoehnlicheWerteZeigenVorherEinenHinweisUndLassenSichSpeichern() {
        var pruefung = service.pruefen(profil, Option.LERN_TAGESLIMIT, 11);
        assertThat(pruefung.art()).isEqualTo(LernOptionenRegeln.Pruefung.Art.UNGEWOEHNLICH);
        assertThat(pruefung.text()).isEqualTo(LernplanText.LIMIT_VIEL);
        assertThat(service.pruefen(profil, Option.LERN_TAGESLIMIT, 10).art()).isEqualTo(LernOptionenRegeln.Pruefung.Art.OK);
        service.setzen(profil, Option.LERN_TAGESLIMIT, 11);
        assertThat(service.lernOptionen(profil).tageslimitStunden()).isEqualTo(11);
    }

    @Test
    void dieTexteDerLernplanerOptionenSindVollstaendigUndOhneAuslassungspunkte() {
        for (Option option : Option.values()) {
            if (option.getGruppe() != Option.Gruppe.LERNPLANER) {
                continue;
            }
            assertThat(OptionenText.bezeichnung(option)).isNotBlank().doesNotContain("…");
            assertThat(OptionenText.erklaerung(option)).isNotBlank().endsWith(".").doesNotContain("…");
            for (int wert : option.getErlaubt().subList(0, Math.min(3, option.getErlaubt().size()))) {
                assertThat(OptionenText.wert(option, wert)).isNotBlank();
            }
        }
        assertThat(OptionenText.wert(Option.LERN_FENSTER_BEGINN, 9)).isEqualTo("09:00 Uhr");
        assertThat(OptionenText.wert(Option.LERN_FREIE_TAGE, 0)).isEqualTo("Keine");
        assertThat(OptionenText.wert(Option.LERN_FREIE_TAGE, 0b1100000)).isEqualTo("Sa, So");
        assertThat(OptionenText.wert(Option.LERN_ZIEL_STUFE, 1)).isEqualTo("Boss");
    }
}
