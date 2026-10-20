package de.studienplaner.service;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.StringReader;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Zitat des Tages: Auswahl nach dem Datum und Lesen der Datei (reine Logik, ohne Datenbank). */
class ZitatDesTagesTest {

    private static List<Zitat> fuenf() {
        return List.of(new Zitat("a", "A", "W"), new Zitat("b", "B", "W"), new Zitat("c", "C", "W"),
                new Zitat("d", "D", "W"), new Zitat("e", "E", "W"));
    }

    @Test
    void gleicherTagGleichesZitat() {
        LocalDate tag = LocalDate.of(2026, 10, 20);
        assertThat(ZitatDesTages.fuer(fuenf(), tag)).isEqualTo(ZitatDesTages.fuer(fuenf(), tag));
    }

    @Test
    void naechsterTagAnderesZitat() {
        LocalDate tag = LocalDate.of(2026, 10, 20);
        assertThat(ZitatDesTages.fuer(fuenf(), tag)).isNotEqualTo(ZitatDesTages.fuer(fuenf(), tag.plusDays(1)));
    }

    @Test
    void wechselUeberDieJahresgrenzeWiederholtNichts() {
        Zitat silvester = ZitatDesTages.fuer(fuenf(), LocalDate.of(2026, 12, 31)).orElseThrow();
        Zitat neujahr = ZitatDesTages.fuer(fuenf(), LocalDate.of(2027, 1, 1)).orElseThrow();
        assertThat(silvester).isNotEqualTo(neujahr);
    }

    @Test
    void dasZitatEntstehtAusDerReihenfolgeDesTages() {
        LocalDate tag = LocalDate.of(2026, 10, 20);
        assertThat(ZitatDesTages.fuer(fuenf(), tag).orElseThrow())
                .isEqualTo(fuenf().get(ZitatReihenfolge.index(5, tag)));
    }

    @Test
    void leereListeErgibtKeinZitat() {
        assertThat(ZitatDesTages.fuer(List.of(), LocalDate.of(2026, 10, 20))).isEmpty();
    }

    @Test
    void defekteZeilenWerdenUebersprungen() throws IOException {
        String datei = """
                # Kommentar
                Gut eins | Autor | Werk

                Zu wenige Teile | Autor
                Zu viele | Autor | Werk | Erklärung | noch eins
                 | Autor | Werk ohne Text
                Text | | Werk ohne Autor
                Text | Autor |
                Gut zwei | Autor 2 | Werk 2
                """;
        List<Zitat> zitate = ZitatDesTages.laden(new StringReader(datei));
        assertThat(zitate).containsExactly(new Zitat("Gut eins", "Autor", "Werk"),
                new Zitat("Gut zwei", "Autor 2", "Werk 2"));
    }

    @Test
    void erklaerungIstFreiwilligUndWirdGelesen() throws IOException {
        String datei = """
                Mit Erklärung | Autor | Werk | Das heißt einfach etwas.
                Ohne Erklärung | Autor | Werk
                Leere Erklärung | Autor | Werk |
                """;
        List<Zitat> zitate = ZitatDesTages.laden(new StringReader(datei));

        assertThat(zitate).hasSize(3);
        assertThat(zitate.get(0).erklaerung()).isEqualTo("Das heißt einfach etwas.");
        assertThat(zitate.get(0).hatErklaerung()).isTrue();
        assertThat(zitate.get(1).erklaerung()).isNull();
        assertThat(zitate.get(1).hatErklaerung()).isFalse(); // dann kein Info-Zeichen
        assertThat(zitate.get(2).hatErklaerung()).isFalse();
    }

    @Test
    void jedesMitgelieferteZitatHatEineKurzeErklaerung() {
        assertThat(ZitatDesTages.ausDatei()).allSatisfy(z -> {
            assertThat(z.hatErklaerung()).as(z.text()).isTrue();
            // ein bis zwei kurze Sätze
            assertThat(z.erklaerung().length()).as(z.text()).isBetween(20, 260);
        });
    }

    @Test
    void leereDateiErgibtKeineZitate() throws IOException {
        assertThat(ZitatDesTages.laden(new StringReader(""))).isEmpty();
    }

    @Test
    void quelleZeigtAutorUndWerk() {
        assertThat(new Zitat("t", "Marc Aurel", "Selbstbetrachtungen").quelle())
                .isEqualTo("Marc Aurel · Selbstbetrachtungen");
        assertThat(new Zitat("t", "Marc Aurel", "").quelle()).isEqualTo("Marc Aurel");
    }

    @Test
    void mitgelieferteDateiHatMindestensSechzigZitateOhneDefekt() {
        List<Zitat> zitate = ZitatDesTages.ausDatei();
        assertThat(zitate.size()).isGreaterThanOrEqualTo(100);
        assertThat(zitate).allSatisfy(z -> {
            assertThat(z.text()).isNotBlank();
            assertThat(z.autor()).isNotBlank();
            assertThat(z.werk()).isNotBlank();
        });
    }
}
