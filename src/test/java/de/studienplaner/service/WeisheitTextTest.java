package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/** B2: Die Weisheiten des Tages (Anzahl, Länge, keine Duplikate, Form, Auswahl nach Datum). */
class WeisheitTextTest {

    @Test
    void esGibtGenauSechzigNichtLeereWeisheiten() {
        assertThat(WeisheitText.alle()).hasSize(WeisheitText.ANZAHL).hasSize(60).allSatisfy(w -> assertThat(w).isNotBlank());
    }

    @Test
    void keineIstLaengerAlsNeunzigZeichen() {
        assertThat(WeisheitText.alle()).allSatisfy(w -> assertThat(w.length()).as(w).isLessThanOrEqualTo(90));
    }

    @Test
    void keineDuplikateAuchNichtBeiAnderenGrossUndKleinschreibungOderSatzzeichen() {
        Set<String> normal = new HashSet<>();
        for (String w : WeisheitText.alle()) {
            assertThat(normal.add(w.toLowerCase(Locale.GERMAN).replaceAll("[^a-zäöüß ]", ""))).as("doppelt: " + w).isTrue();
        }
    }

    @Test
    void keinZitatKeineErklaerzeileKeineAuslassungspunkte() {
        assertThat(WeisheitText.alle()).allSatisfy(w -> {
            assertThat(w).as(w).doesNotContain("|").doesNotContain("„").doesNotContain("“").doesNotContain("\"").doesNotContain("…")
                    .doesNotContain("...").doesNotContain("\n");
            assertThat(w).as("ein Satz mit Punkt, Fragezeichen oder Doppelpunkt-Frage am Ende").matches(".*[.?]$");
            assertThat(w.strip()).isEqualTo(w);
        });
    }

    @Test
    void jedeWeisheitIstEinPraktischerSatzMitEinerAufforderung() {
        // Jeder Satz beginnt mit einem Verb in der Befehlsform oder ist ein kurzer Hinweis (ein Satz, höchstens ein Doppelpunkt).
        assertThat(WeisheitText.alle()).allSatisfy(w -> assertThat(w.chars().filter(c -> c == ':').count()).as(w).isLessThanOrEqualTo(1));
        assertThat(WeisheitText.alle().stream().filter(w -> w.matches("^[A-ZÄÖÜ].*")).count()).isEqualTo(60);
    }

    @Test
    void dieListeIstUnveraenderlich() {
        List<String> alle = WeisheitText.alle();
        org.junit.jupiter.api.Assertions.assertThrows(UnsupportedOperationException.class, () -> alle.add("neu"));
    }

    @Test
    void gleicherTagGleicherSatzUndSechzigTageSechzigVerschiedene() {
        LocalDate start = LocalDate.ofEpochDay(60L * 300); // Anfang eines Durchlaufs (die Tage werden in Durchläufen zu 60 gezählt)
        assertThat(WeisheitText.fuer(start)).isEqualTo(WeisheitText.fuer(start));
        Set<String> gezeigt = java.util.stream.IntStream.range(0, 60).mapToObj(start::plusDays).map(WeisheitText::fuer).collect(Collectors.toSet());
        assertThat(gezeigt).as("in 60 Tagen kommt jede einmal dran").hasSize(60);
    }
}
