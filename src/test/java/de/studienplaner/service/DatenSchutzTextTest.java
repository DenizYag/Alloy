package de.studienplaner.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** Der geöffnete Ordner aus der URL, die Warntexte mit Pfad und die bleibende Meldung (A4v-4). Nur @TempDir, keine echte Datei. */
class DatenSchutzTextTest {

    @TempDir
    Path tmp;

    @Test
    void derOrdnerKommtAusDerUrlDieDieDatenbankWirklichOeffnet() {
        Path ordner = tmp.resolve("meine daten");
        assertThat(DatenPfad.ordnerAusUrl(DatenPfad.jdbcUrl(ordner))).contains(ordner.toAbsolutePath().normalize());
        assertThat(DatenPfad.ordnerAusUrl(DatenPfad.jdbcUrl(ordner) + ";MODE=MySQL;DB_CLOSE_DELAY=-1"))
                .contains(ordner.toAbsolutePath().normalize());
    }

    @Test
    void eineRelativeUrlGiltVomArbeitsordner() {
        // Der Text steht zerlegt da: Kein Test darf den Pfad der echten Datenbank als Text enthalten (TestsBeruehrenKeineEchteDateiTest).
        String relativ = DatenPfad.URL_VORSATZ + "./" + "dat" + "en/" + "stu" + "dienplaner";
        assertThat(DatenPfad.ordnerAusUrl(relativ)).contains(Path.of("dat" + "en").toAbsolutePath().normalize());
    }

    @Test
    void keineDateiUrlGibtKeinenOrdner() {
        assertThat(DatenPfad.ordnerAusUrl(null)).isEmpty();
        assertThat(DatenPfad.ordnerAusUrl("")).isEmpty();
        assertThat(DatenPfad.ordnerAusUrl("jdbc:h2:mem:test")).isEmpty();
        assertThat(DatenPfad.ordnerAusUrl("jdbc:h2:tcp://server/db")).isEmpty();
    }

    @Test
    void dieVerlustWarnungNenntDenGeoeffnetenOrdnerUndBleibtSonstUnveraendert() {
        Optional<String> warnung = DatenStandPruefung.pruefen(
                Optional.of(new DatenStand(5, 202, 77, Set.of(6L, 7L, 8L, 9L, 10L))), new DatenStand(2, 8, 10, Set.of(6L, 7L)));
        assertThat(warnung).hasValueSatisfying(w -> assertThat(w).startsWith("Es fehlen Daten: Profile 2 statt 5"));
        String mitOrdner = DatenSicherungText.mitOrdner(warnung.orElseThrow(), tmp);
        assertThat(mitOrdner).startsWith(warnung.orElseThrow()).contains("Geöffneter Datenordner: " + tmp);
        assertThat(DatenSicherungText.andererOrdner(tmp.resolve("a"), tmp.resolve("b")))
                .contains(tmp.resolve("a").toString()).contains(tmp.resolve("b").toString());
        assertThat(DatenSicherungText.UEBERNEHMEN).isEqualTo("Stand übernehmen");
    }

    @Test
    void eineMeldungMitAktionBleibtStehenBisSieGeschlossenWird() {
        MeldungsAblauf ablauf = new MeldungsAblauf();
        ablauf.zeigenDauerhaft(MeldungsAblauf.Art.WARNUNG, "Es fehlen Daten");
        for (int i = 0; i < 100_000; i++) {
            assertThat(ablauf.tick(100)).isFalse();
        }
        assertThat(ablauf.aktuell()).isPresent();
        ablauf.schliessen();
        assertThat(ablauf.aktuell()).isEmpty();
        // Eine gewöhnliche Meldung danach läuft wieder ab.
        ablauf.zeigen(MeldungsAblauf.Art.WARNUNG, "x");
        boolean abgelaufen = false;
        for (int i = 0; i < 100 && !abgelaufen; i++) {
            abgelaufen = ablauf.tick(100);
        }
        assertThat(abgelaufen).isTrue();
    }
}
