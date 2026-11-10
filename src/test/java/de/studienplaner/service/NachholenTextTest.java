package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/** Texte des Nachholens: Knopf, Link und Fenster heißen überall gleich, der alte Name ist ersetzt (Quelltext, Tipps, Tests, Doku). */
class NachholenTextTest {

    @Test
    void derKnopfDasFensterUndDerLinkHabenZentralEineBezeichnung() {
        assertThat(LernHeuteText.NACHHOLEN).isEqualTo("Überfälliges nachholen");
        assertThat(LernHeuteText.NACHHOLEN_TITEL).isEqualTo(LernHeuteText.NACHHOLEN);
        assertThat(LernHeuteText.NACHHOLEN_LINK).isEqualTo("Nachholen ›");
        assertThat(LernHeuteText.NACHHOLEN + LernHeuteText.NACHHOLEN_LINK + LernHeuteText.NACHHOLEN_TIPP).doesNotContain("…").doesNotContain("...");
    }

    @Test
    void derAlteNameNeuVerteilenKommtNirgendsMehrVor() throws IOException {
        List<Path> wurzeln = List.of(Path.of("src", "main"), Path.of("src", "test"), Path.of("docs"));
        for (Path wurzel : wurzeln) {
            if (!Files.exists(wurzel)) {
                continue;
            }
            try (Stream<Path> dateien = Files.walk(wurzel)) {
                for (Path datei : dateien.filter(Files::isRegularFile).filter(d -> !d.toString().replace('\\', '/').contains("docs/intern/")
                        && !d.getFileName().toString().equals("NachholenTextTest.java")).filter(d -> d.toString().matches(".*\\.(java|md|css)$")).toList()) {
                    assertThat(Files.readString(datei)).as(datei.toString()).doesNotContain("Neu verteilen").doesNotContain("neu verteilen");
                }
            }
        }
    }

    @Test
    void keinTippNenntDenAltenNamenUndEinTippFuehrtZurKarteHeute() {
        assertThat(TippText.ALLE).allSatisfy(t -> assertThat(t.text()).doesNotContain("Neu verteilen"));
        TippText.Tipp tipp = TippText.nachId("MENUE_FORTSCHRITT").orElseThrow();
        assertThat(tipp.text()).contains("Überfälliges nachholen").contains("Karte Heute").hasSizeLessThanOrEqualTo(110);
        assertThat(tipp.teile().stream().filter(TippText.Teil::istLink)).hasSize(1).allSatisfy(t -> assertThat(t.ziel()).isEqualTo(Navigationsziel.MENUE));
    }
}
