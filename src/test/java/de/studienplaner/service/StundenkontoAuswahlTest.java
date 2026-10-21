package de.studienplaner.service;

import de.studienplaner.service.StundenkontoAuswahl.Eintrag;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Die Job-Profil-Auswahl im Stundenkonto: Platzhalter zuerst und nicht wählbar, die Wahl wird gemerkt. */
class StundenkontoAuswahlTest {

    private static final Long STUDIENGANG = 1L;
    private final List<Eintrag> jobs = List.of(new Eintrag(7L, "Hilfskraft"), new Eintrag(9L, "Tutor"));

    @BeforeEach
    @AfterEach
    void aufraeumen() {
        StundenkontoAuswahl.zuruecksetzen();
    }

    @Test
    void derPlatzhalterStehtZuerstUndIstNichtWaehlbar() {
        List<Eintrag> eintraege = StundenkontoAuswahl.eintraege(jobs);

        assertThat(eintraege).hasSize(3);
        assertThat(eintraege.get(0)).isSameAs(StundenkontoAuswahl.PLATZHALTER);
        assertThat(eintraege.get(0).name()).isEqualTo("Wähle ein Job-Profil");
        assertThat(eintraege.get(0).waehlbar()).isFalse();
        assertThat(eintraege.subList(1, 3)).allMatch(Eintrag::waehlbar);
    }

    @Test
    void dieAuswahlStartetAufDemPlatzhalterBisEtwasGewaehltWurde() {
        List<Eintrag> eintraege = StundenkontoAuswahl.eintraege(jobs);
        assertThat(StundenkontoAuswahl.start(STUDIENGANG, eintraege)).isSameAs(StundenkontoAuswahl.PLATZHALTER);
    }

    @Test
    void dieWahlBleibtErhaltenAuchNachDemWechselDesTabs() {
        List<Eintrag> eintraege = StundenkontoAuswahl.eintraege(jobs);
        StundenkontoAuswahl.merken(STUDIENGANG, jobs.get(1));

        // eine neue Ansicht (anderer Tab und zurück) startet auf der gemerkten Wahl
        assertThat(StundenkontoAuswahl.start(STUDIENGANG, StundenkontoAuswahl.eintraege(jobs))).isEqualTo(jobs.get(1));
        // ein anderer Studiengang weiß nichts davon
        assertThat(StundenkontoAuswahl.start(2L, eintraege)).isSameAs(StundenkontoAuswahl.PLATZHALTER);
        // der Platzhalter vergisst die Wahl wieder
        StundenkontoAuswahl.merken(STUDIENGANG, StundenkontoAuswahl.PLATZHALTER);
        assertThat(StundenkontoAuswahl.start(STUDIENGANG, eintraege)).isSameAs(StundenkontoAuswahl.PLATZHALTER);
    }

    @Test
    void einJobProfilDasEsNichtMehrGibtFaelltAufDenPlatzhalterZurueck() {
        StundenkontoAuswahl.merken(STUDIENGANG, new Eintrag(99L, "Gelöscht"));
        assertThat(StundenkontoAuswahl.start(STUDIENGANG, StundenkontoAuswahl.eintraege(jobs)))
                .isSameAs(StundenkontoAuswahl.PLATZHALTER);
    }
}
