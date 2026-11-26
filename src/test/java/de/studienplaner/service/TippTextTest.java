package de.studienplaner.service;

import de.studienplaner.service.TippText.Teil;
import de.studienplaner.service.TippText.Tipp;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

class TippTextTest {

    private static final List<String> VERBOTEN = List.of("Overlay", "Hover", "Faktor", "Transaktion", "Tooltip", "Dropdown",
            "Entität", "Service", "Repository");
    /** Funktionen, die es noch nicht gibt ("Bald verfügbar"): Zu ihnen gibt es keine Tipps. */
    private static final List<String> SPERRLISTE = List.of("Semesterplaner", "Semester-Planer", "Lernstatistik", "Lernbilanz", "Honorar");
    private static final Pattern PUNKTWOERTER = Pattern.compile("\\b(CP|LP|ECTS)\\b|Credit");

    @Test
    void esGibtMindestensSechzigTippsUndKeinenDoppelt() {
        assertThat(TippText.ALLE.size()).isGreaterThanOrEqualTo(60);
        assertThat(new HashSet<>(TippText.ALLE.stream().map(Tipp::text).toList())).hasSameSizeAs(TippText.ALLE);
    }

    @Test
    void jederTippIstKurzOhneAuslassungspunkteUndOhneFachwoerter() {
        for (Tipp tipp : TippText.ALLE) {
            assertThat(tipp.text()).as(tipp.text()).hasSizeLessThanOrEqualTo(TippText.MAX_ZEICHEN).doesNotContain("…")
                    .doesNotContain("...").doesNotContain("[").doesNotContain("|").isNotBlank();
            for (String wort : VERBOTEN) {
                assertThat(tipp.text()).as(tipp.text()).doesNotContainIgnoringCase(wort);
            }
            // die Punkte heißen je Profil anders: nie als festes Wort
            assertThat(PUNKTWOERTER.matcher(tipp.text()).find()).as(tipp.text()).isFalse();
        }
    }

    @Test
    void keinTippGehoertZuEinerFunktionDieEsNochNichtGibt() {
        for (Tipp tipp : TippText.ALLE) {
            for (String wort : SPERRLISTE) {
                assertThat(tipp.text()).as(tipp.text()).doesNotContainIgnoringCase(wort);
            }
            assertThat(tipp.seite() == null || tipp.seite().istGebaut()).as(tipp.text()).isTrue();
            tipp.teile().stream().filter(t -> t.ziel() != null).forEach(t -> assertThat(t.ziel().istGebaut()).as(tipp.text()).isTrue());
        }
    }

    @Test
    void jedesLinkZielExistiertUndDieAbschnittePassenZumText() {
        for (Tipp tipp : TippText.ALLE) {
            assertThat(String.join("", tipp.teile().stream().map(Teil::text).toList())).isEqualTo(tipp.text());
            for (Teil teil : tipp.teile()) {
                if (teil.istLink()) {
                    assertThat(teil.text()).as(tipp.text()).isNotBlank();
                    if (teil.ziel() != null) {
                        assertThat(teil.ziel()).as("ein Link auf die eigene Seite wäre sinnlos: " + tipp.text()).isNotEqualTo(tipp.seite());
                        // Ein Link ins Menü ist nur erlaubt, wenn der Tipp eine Karte dort nennt (zum Beispiel „Heute“ mit „Überfälliges nachholen“).
                        if (teil.ziel() == Navigationsziel.MENUE) {
                            assertThat(tipp.text()).as("Link ins Menü braucht eine Karte: " + tipp.text()).contains("Karte");
                        }
                    }
                }
            }
        }
    }

    @Test
    void jedeGebauteSeiteHatMindestensDreiTipps() {
        for (Navigationsziel seite : Navigationsziel.values()) {
            if (seite.istGebaut()) {
                assertThat(TippText.ALLE.stream().filter(t -> t.seite() == seite).count()).as(seite.name()).isGreaterThanOrEqualTo(3);
            }
        }
        assertThat(TippText.ALLE.stream().filter(t -> t.seite() == null).count()).isGreaterThanOrEqualTo(5);
    }

    @Test
    void esGibtLinksZuDenWichtigenSeitenUndZumProfilmenue() {
        List<Teil> links = TippText.ALLE.stream().flatMap(t -> t.teile().stream()).filter(Teil::istLink).toList();
        assertThat(links.stream().map(Teil::ziel)).contains(Navigationsziel.KALENDER, Navigationsziel.PLANER, Navigationsziel.KLAUSUREN,
                Navigationsziel.MODULE, Navigationsziel.ARBEIT_STUNDENKONTO, Navigationsziel.OPTIONEN);
        assertThat(links.stream().anyMatch(Teil::profilmenue)).isTrue();
    }

    @Test
    void dieMarkupSchreibweiseWirdInTextUndAbschnitteZerlegt() {
        Tipp tipp = Tipp.aus("Im [Profilmenü|PROFILMENUE] oder im [Kalender|KALENDER] nachsehen.", null);
        assertThat(tipp.text()).isEqualTo("Im Profilmenü oder im Kalender nachsehen.");
        assertThat(tipp.teile()).extracting(Teil::text).containsExactly("Im ", "Profilmenü", " oder im ", "Kalender", " nachsehen.");
        assertThat(tipp.teile()).extracting(Teil::istLink).containsExactly(false, true, false, true, false);
        assertThat(tipp.teile().get(1).profilmenue()).isTrue();
        assertThat(tipp.teile().get(3).ziel()).isEqualTo(Navigationsziel.KALENDER);
        assertThat(Tipp.aus("Ohne Link.", null).hatLink()).isFalse();
    }

    @Test
    void dieAnzeigeBeginntMitTipp() {
        for (Tipp tipp : TippText.ALLE) {
            assertThat(TippText.anzeige(tipp)).startsWith("Tipp: ").endsWith(tipp.text());
            assertThat(TippText.anzeigeTeile(tipp).get(0).text()).isEqualTo("Tipp: ");
            assertThat(TippText.anzeigeTeile(tipp).get(0).istLink()).isFalse();
        }
    }

    /** F1 (Block C2): Jeder Link auf die Optionen nennt einen Reiter, den es gibt (oder keinen: dann Allgemein); "Anstehend" führt zu Anzeige. */
    @Test
    void linksAufDieOptionenNennenNurVorhandeneReiter() {
        List<String> reiter = List.of(OptionenText.REITER_ALLGEMEIN, OptionenText.REITER_ANZEIGE, OptionenText.REITER_LERNPLANER,
                OptionenText.REITER_STAMMDATEN); // Runde 9: den Reiter Stammdaten gibt es seit Runde 8; Runde 10 (Anforderung geändert, 26.11.): kein Reiter Widget
        int mitReiter = 0;
        for (Tipp tipp : TippText.ALLE) {
            for (Teil teil : tipp.teile()) {
                if (teil.ziel() == Navigationsziel.OPTIONEN && teil.kontext() != null) {
                    assertThat(reiter).as(tipp.text()).contains(teil.kontext());
                    mitReiter++;
                }
                if (teil.ziel() != Navigationsziel.OPTIONEN) {
                    assertThat(teil.kontext()).as("nur die Optionen kennen Reiter: " + tipp.text()).isNull();
                }
            }
        }
        assertThat(mitReiter).isGreaterThanOrEqualTo(4);
        Tipp anstehend = TippText.ALLE.stream().filter(t -> t.text().contains("„Anstehend“")).findFirst().orElseThrow();
        assertThat(anstehend.teile()).anySatisfy(t -> assertThat(t.kontext()).isEqualTo(OptionenText.REITER_ANZEIGE));
        java.util.regex.Matcher m = Pattern.compile("\\|OPTIONEN:([^\\]]+)]").matcher(LernplanText.OPTIONEN_HINWEIS);
        assertThat(m.find()).isTrue();
        assertThat(reiter).contains(m.group(1));
    }
}
