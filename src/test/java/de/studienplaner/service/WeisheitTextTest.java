package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/** Die Weisheiten des Tages (40 Zitate von Philosophen): Anzahl, Länge, keine Duplikate, Form des Autors, Auswahl nach Datum. */
class WeisheitTextTest {

    @Test
    void esGibtGenauVierzigNichtLeereZitate() {
        assertThat(WeisheitText.alle()).hasSize(WeisheitText.ANZAHL).hasSize(40).allSatisfy(z -> assertThat(z.text()).isNotBlank());
    }

    @Test
    void zitatUndNameZusammenSindHoechstensHundertzehnZeichenLang() {
        assertThat(WeisheitText.MAX_LAENGE).isEqualTo(110);
        assertThat(WeisheitText.alle()).allSatisfy(z -> assertThat(z.laenge()).as(z.text() + " / " + z.autor()).isLessThanOrEqualTo(110));
    }

    @Test
    void keineDuplikateAuchNichtBeiAnderenGrossUndKleinschreibungOderSatzzeichen() {
        Set<String> normal = new HashSet<>();
        for (WeisheitText.Zitat z : WeisheitText.alle()) {
            assertThat(normal.add(z.text().toLowerCase(Locale.GERMAN).replaceAll("[^a-zäöüß ]", ""))).as("doppelt: " + z.text()).isTrue();
        }
    }

    @Test
    void derAutorIstNieLeerUndNurDerNameOhneWerkTitel() {
        List<String> werkwoerter = List.of("Apologie", "Theaitetos", "Nomoi", "Politeia", "Metaphysik", "Ethik", "Politik", "Briefe", "Brief", "Selbstbetrachtungen",
                "Encheiridion", "Enchiridion", "Bekenntnisse", "Confessiones", "Discours", "Abhandlung", "Pensées", "Gedanken", "Traktat", "Tractatus", "Untersuchung",
                "Vertrag", "Aufklärung", "Kritik", "Pädagogik", "Rechtsphilosophie", "Vorlesungen", "Welt als", "Tagebuch", "Götzen", "Zarathustra", "Wissenschaft",
                "Utilitarismus", "Thesen", "Fragment", "Essais", "Meditationes", "Daodejing", "Lunyu", "Analekten", "Vorrede", "Kapitel", "Buch ", " aus ", " in ");
        assertThat(WeisheitText.alle()).allSatisfy(z -> {
            assertThat(z.autor()).as("Autor von: " + z.text()).isNotBlank().isEqualTo(z.autor().strip());
            assertThat(z.autor().length()).as(z.autor()).isLessThanOrEqualTo(30);
            // nur ein Name: Buchstaben, Leerzeichen, Punkt, Bindestrich, Apostroph; keine Ziffern, Kommas, Klammern, Doppelpunkte
            assertThat(z.autor()).as(z.autor()).matches("^[\\p{L}][\\p{L} .'-]*$");
            werkwoerter.forEach(w -> assertThat(z.autor().toLowerCase(Locale.GERMAN)).as(z.autor() + " enthält den Werktitel " + w)
                    .doesNotContain(w.toLowerCase(Locale.GERMAN)));
        });
    }

    @Test
    void keineErklaerzeileKeinWerkKeineAuslassungspunkteUndEinSatzMitSatzzeichenAmEnde() {
        assertThat(WeisheitText.alle()).allSatisfy(z -> {
            String w = z.text();
            assertThat(w).as(w).doesNotContain("|").doesNotContain("\"").doesNotContain("„").doesNotContain("“").doesNotContain("…")
                    .doesNotContain("...").doesNotContain("\n").doesNotContain("(").doesNotContain(" – ").doesNotContain(" - ");
            assertThat(w).as("endet mit Punkt oder Fragezeichen").matches(".*[.?]$");
            assertThat(w.strip()).isEqualTo(w);
            assertThat(w).matches("^[A-ZÄÖÜ].*");
        });
    }

    @Test
    void bekannteFalschzuschreibungenStehenNichtDrin() {
        // Beispiele, die oft einem Philosophen zugeschrieben werden, aber nicht von ihm stammen (Aristoteles, Konfuzius, Einstein und andere).
        List<String> falsch = List.of("wiederholt tun", "wiederholt machen", "Wahnsinn", "Der Weg ist das Ziel", "Einstein", "Unwissenheit ist", "wer kämpft",
                "Das Leben ist das, was passiert", "Der Klügere gibt nach", "Mut ist", "Gewohnheit wird Charakter");
        assertThat(WeisheitText.alle()).allSatisfy(z -> falsch.forEach(f -> assertThat(z.text().toLowerCase(Locale.GERMAN)).as(z.text())
                .doesNotContain(f.toLowerCase(Locale.GERMAN))));
    }

    @Test
    void dieListeIstUnveraenderlich() {
        List<WeisheitText.Zitat> alle = WeisheitText.alle();
        org.junit.jupiter.api.Assertions.assertThrows(UnsupportedOperationException.class, () -> alle.add(new WeisheitText.Zitat("neu.", "Name")));
    }

    @Test
    void gleicherTagGleichesZitatUndVierzigTageVierzigVerschiedene() {
        LocalDate start = LocalDate.ofEpochDay(40L * 300); // Anfang eines Durchlaufs (die Tage werden in Durchläufen zu 40 gezählt)
        assertThat(WeisheitText.fuer(start)).isEqualTo(WeisheitText.fuer(start));
        Set<WeisheitText.Zitat> gezeigt = java.util.stream.IntStream.range(0, 40).mapToObj(start::plusDays).map(WeisheitText::fuer).collect(Collectors.toSet());
        assertThat(gezeigt).as("in 40 Tagen kommt jedes einmal dran").hasSize(40);
    }
}
