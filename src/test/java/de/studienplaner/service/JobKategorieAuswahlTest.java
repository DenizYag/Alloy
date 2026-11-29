package de.studienplaner.service;

import de.studienplaner.model.Verguetung;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Runde 15: „Job ›“ als ausklappbarer Eintrag mit den Job-Profilen (erfundene Namen). */
class JobKategorieAuswahlTest {

    private static final List<JobService.JobName> JOBS = List.of(new JobService.JobName(1L, "Testcafé", Verguetung.LOHN),
            new JobService.JobName(2L, "Testinstitut", Verguetung.GEHALT));
    private static final Map<Long, String> NAMEN = Map.of(1L, "Testcafé", 2L, "Testinstitut");

    @Test
    void jobWirdZurGruppeNurMitArbeit() {
        assertThat(JobKategorieAuswahl.eintraege(List.of("Essen", "Job", "Miete"), true)).containsExactly("Essen", "Job ›", "Miete");
        assertThat(JobKategorieAuswahl.eintraege(List.of("Essen", "Job"), false)).containsExactly("Essen", "Job");
        assertThat(JobKategorieAuswahl.zeigtProfile("Job ›", true)).isTrue();
        assertThat(JobKategorieAuswahl.zeigtProfile(" job ", true)).as("eingetippt öffnet auch").isTrue();
        assertThat(JobKategorieAuswahl.zeigtProfile("Job", false)).isFalse();
        assertThat(JobKategorieAuswahl.zeigtProfile("Essen", true)).isFalse();
    }

    @Test
    void untereintraegeJeProfilSonstHinweis() {
        assertThat(JobKategorieAuswahl.unter(JOBS, true)).extracting(JobKategorieAuswahl.Unter::text).containsExactly("Testcafé", "Testinstitut");
        assertThat(JobKategorieAuswahl.unter(JOBS, true)).allMatch(JobKategorieAuswahl.Unter::waehlbar);
        assertThat(JobKategorieAuswahl.unter(List.of(), true)).containsExactly(new JobKategorieAuswahl.Unter(null, "Noch kein Job-Profil"));
        assertThat(JobKategorieAuswahl.unter(JOBS, false)).singleElement().matches(u -> !u.waehlbar());
    }

    @Test
    void anzeigeZeigtProfilnamenOderAltbestand() {
        assertThat(JobKategorieAuswahl.anzeige("Job", 2L, NAMEN, true)).isEqualTo("Testinstitut");
        assertThat(JobKategorieAuswahl.anzeige("Job", null, NAMEN, true)).isEqualTo("Job (ohne Profil)");
        assertThat(JobKategorieAuswahl.anzeige("Job", 9L, NAMEN, true)).as("gelöschtes Profil").isEqualTo("Job (ohne Profil)");
        assertThat(JobKategorieAuswahl.anzeige("Job", 2L, NAMEN, false)).isEqualTo("Job");
        assertThat(JobKategorieAuswahl.anzeige("Essen", null, NAMEN, true)).isEqualTo("Essen");
    }

    @Test
    void filterMitGruppeUndJeProfil() {
        assertThat(JobKategorieAuswahl.filter(List.of("Essen", "Job", "Miete"), JOBS, true))
                .containsExactly("Essen", "Job", "Job › Testcafé", "Job › Testinstitut", "Miete");
        assertThat(JobKategorieAuswahl.filter(List.of("Job"), JOBS, false)).containsExactly("Job");
        assertThat(JobKategorieAuswahl.passt(null, "Essen", null, NAMEN)).isTrue();
        assertThat(JobKategorieAuswahl.passt("Job", "Job", null, NAMEN)).as("Gruppe: auch ohne Profil").isTrue();
        assertThat(JobKategorieAuswahl.passt("Job › Testcafé", "Job", 1L, NAMEN)).isTrue();
        assertThat(JobKategorieAuswahl.passt("Job › Testcafé", "Job", 2L, NAMEN)).isFalse();
        assertThat(JobKategorieAuswahl.passt("Job › Testcafé", "Job", null, NAMEN)).isFalse();
        assertThat(JobKategorieAuswahl.passt("Essen", "Job", 1L, NAMEN)).isFalse();
        assertThat(JobKategorieAuswahl.kategorie("Job › Testcafé")).isEqualTo("Job");
        assertThat(JobKategorieAuswahl.kategorie("Job ›")).isEqualTo("Job");
        assertThat(JobKategorieAuswahl.kategorie("Essen")).isEqualTo("Essen");
    }
}
