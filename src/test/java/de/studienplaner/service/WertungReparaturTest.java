package de.studienplaner.service;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import static org.assertj.core.api.Assertions.assertThat;

/** Die Start-Füllung: Bereiche ohne Wertung bekommen NORMAL, vorhandene Wertungen und alle Zeilen bleiben, zweiter Lauf tut nichts. */
class WertungReparaturTest {

    @Test
    void bereicheOhneWertungWerdenNormalAndereBleiben() {
        JdbcTemplate jdbc = new JdbcTemplate(new DriverManagerDataSource("jdbc:h2:mem:wertung1;DB_CLOSE_DELAY=-1", "sa", ""));
        jdbc.execute("CREATE TABLE modulbereich (id INT PRIMARY KEY, name VARCHAR(50), wertung VARCHAR(50))");
        jdbc.update("INSERT INTO modulbereich VALUES (1, 'Alt', NULL)");
        jdbc.update("INSERT INTO modulbereich VALUES (2, 'Arbeit', 'VIERFACH')");
        jdbc.update("INSERT INTO modulbereich VALUES (3, 'Frei', 'OHNE')");

        WertungReparatur reparatur = new WertungReparatur(jdbc.getDataSource());
        assertThat(reparatur.fuellen()).isEqualTo(1);

        assertThat(jdbc.queryForList("SELECT wertung FROM modulbereich ORDER BY id", String.class))
                .containsExactly("NORMAL", "VIERFACH", "OHNE");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM modulbereich", Integer.class)).isEqualTo(3);
        assertThat(reparatur.fuellen()).isZero();
    }
}
