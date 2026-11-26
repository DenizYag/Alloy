package de.studienplaner.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Runde 10 (Prüfung 22.11.): Datenbanken aus älteren Versionen haben CHECK-Regeln aus {@code @Min(1)} (Gesamt-Punkte, Regelstudienzeit).
 * Ein Profil ohne Studium muss trotzdem entstehen (vorher: „Profil erstellen“ tat nichts, die Datenbank lehnte 0 ab).
 */
@DataJpaTest
@Import({StudiengangService.class, EinstellungService.class})
class Runde10AltbestandTest {

    @Autowired
    private StudiengangService studiengaenge;
    @Autowired
    private JdbcTemplate datenbank;

    @Test
    void profilOhneStudiumTrotzAlterCheckRegeln() {
        datenbank.execute("ALTER TABLE studiengang ADD CONSTRAINT alt_gesamt CHECK (gesamt_cp >= 1)");
        datenbank.execute("ALTER TABLE studiengang ADD CONSTRAINT alt_regel CHECK (regelstudienzeit >= 1)");
        de.studienplaner.model.Studiengang p = studiengaenge.profilOhneStudium("Max Muster", null);
        assertThat(p.getId()).isNotNull();
        assertThat(p.isStudiumAngelegt()).isFalse();
    }

    /** Prüfung 22.11.: ohne Seite „Studiengang“ legt man das Studium in den Stammdaten an (Gesamt-Punkte, Regelstudienzeit). */
    @Test
    void studiumInDenStammdatenAnlegen() {
        de.studienplaner.model.Studiengang p = studiengaenge.profilOhneStudium("Max Muster", null);
        studiengaenge.studienangabenSetzen(p.getId(), "Max Muster", "Beispielstudium", de.studienplaner.model.Abschluss.BACHELOR, null, null, null);
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> studiengaenge.studienzahlenSetzen(p.getId(), 180, null, null, null))
                .isInstanceOf(IllegalArgumentException.class);
        de.studienplaner.model.Studiengang neu = studiengaenge.studienzahlenSetzen(p.getId(), 180, 6, 30, 3);
        assertThat(neu.isStudiumAngelegt()).isTrue();
        assertThat(neu.getGesamtCp()).isEqualTo(180);
        assertThat(neu.getRegelstudienzeit()).isEqualTo(6);
        assertThat(neu.getErreichteCp()).isEqualTo(30);
        assertThat(neu.getErlaubteVersuche()).isEqualTo(3);
        assertThat(studiengaenge.studienzahlenSetzen(p.getId(), null, null, null, null).isStudiumAngelegt()).as("leer ändert nichts").isTrue();
    }
}
