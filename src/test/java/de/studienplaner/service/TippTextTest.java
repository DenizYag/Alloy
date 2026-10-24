package de.studienplaner.service;

import de.studienplaner.service.TippText.Tipp;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

class TippTextTest {

    private static final List<String> VERBOTEN = List.of("Overlay", "Hover", "Faktor", "Transaktion", "Tooltip", "Dropdown",
            "Entität", "Service", "Repository");
    private static final Pattern PUNKTWOERTER = Pattern.compile("\\b(CP|LP|ECTS)\\b|Credit");

    @Test
    void esGibtGenugTippsUndKeinenDoppelt() {
        assertThat(TippText.ALLE.size()).isGreaterThanOrEqualTo(15);
        assertThat(new HashSet<>(TippText.ALLE.stream().map(Tipp::text).toList())).hasSameSizeAs(TippText.ALLE);
    }

    @Test
    void jederTippIstKurzOhneAuslassungspunkteUndOhneFachwoerter() {
        for (Tipp tipp : TippText.ALLE) {
            assertThat(tipp.text()).as(tipp.text()).hasSizeLessThanOrEqualTo(TippText.MAX_ZEICHEN).doesNotContain("…")
                    .doesNotContain("...").isNotBlank();
            for (String wort : VERBOTEN) {
                assertThat(tipp.text()).as(tipp.text()).doesNotContainIgnoringCase(wort);
            }
            // die Punkte heißen je Profil anders: nie als festes Wort
            assertThat(PUNKTWOERTER.matcher(tipp.text()).find()).as(tipp.text()).isFalse();
        }
    }

    @Test
    void jedesZielUndJedeSeiteExistiertUndIstGebaut() {
        for (Tipp tipp : TippText.ALLE) {
            if (tipp.ziel() != null) {
                assertThat(tipp.ziel().istGebaut()).as(tipp.text()).isTrue();
                assertThat(tipp.ziel()).as("ein Link auf die eigene Seite wäre sinnlos").isNotEqualTo(tipp.seite());
                assertThat(tipp.ziel()).isNotEqualTo(Navigationsziel.MENUE);
            }
            if (tipp.seite() != null) {
                assertThat(tipp.seite().istGebaut()).as(tipp.text()).isTrue();
            }
        }
    }

    @Test
    void esGibtAllgemeineTippsUndTippsZuSeiten() {
        assertThat(TippText.ALLE.stream().filter(t -> t.seite() == null).count()).isGreaterThanOrEqualTo(3);
        assertThat(TippText.ALLE.stream().filter(t -> t.ziel() != null).count()).isGreaterThanOrEqualTo(3);
        assertThat(TippText.ALLE.stream().filter(t -> t.seite() != null).count()).isGreaterThanOrEqualTo(5);
    }

    @Test
    void dieAnzeigeBeginntMitTipp() {
        for (Tipp tipp : TippText.ALLE) {
            assertThat(TippText.anzeige(tipp)).startsWith("Tipp: ").endsWith(tipp.text());
        }
    }
}
