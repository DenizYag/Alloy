package de.studienplaner.service;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Die Start-Reparatur an einer In-Memory-H2: ENUM-Spalten werden VARCHAR, Werte bleiben, zweiter Lauf tut nichts. */
class EnumSpaltenReparaturTest {

    private JdbcTemplate datenbank(String name) {
        return new JdbcTemplate(new DriverManagerDataSource("jdbc:h2:mem:" + name + ";DB_CLOSE_DELAY=-1", "sa", ""));
    }

    @Test
    void enumSpalteWirdVarcharAlteWerteBleibenUndNeueSindErlaubt() {
        JdbcTemplate jdbc = datenbank("enum1");
        jdbc.execute("CREATE TABLE arbeitsstatus (id INT PRIMARY KEY, status ENUM('ABGESCHICKT','ERHALTEN','FERTIG',"
                + "'GEPLANT') NOT NULL)");
        jdbc.update("INSERT INTO arbeitsstatus VALUES (1, 'FERTIG')");
        jdbc.update("INSERT INTO arbeitsstatus VALUES (2, 'ERHALTEN')");
        // vorher: die Datenbank lehnt den neuen Wert ab
        assertThatThrownBy(() -> jdbc.update("INSERT INTO arbeitsstatus VALUES (3, 'AUSGEFALLEN')"))
                .isInstanceOf(RuntimeException.class);

        int repariert = new EnumSpaltenReparatur(((JdbcTemplate) jdbc).getDataSource()).reparieren();

        assertThat(repariert).isEqualTo(1);
        jdbc.update("INSERT INTO arbeitsstatus VALUES (3, 'AUSGEFALLEN')");
        assertThat(jdbc.queryForList("SELECT status FROM arbeitsstatus ORDER BY id", String.class))
                .containsExactly("FERTIG", "ERHALTEN", "AUSGEFALLEN");
        // Pflichtspalte bleibt Pflichtspalte
        assertThatThrownBy(() -> jdbc.update("INSERT INTO arbeitsstatus VALUES (4, NULL)"))
                .isInstanceOf(RuntimeException.class);
        // idempotent: nichts mehr zu tun
        assertThat(new EnumSpaltenReparatur(jdbc.getDataSource()).reparieren()).isZero();
    }

    @Test
    void mehrereTabellenUndSpaltenOhnePflichtWerden() {
        JdbcTemplate jdbc = datenbank("enum2");
        jdbc.execute("CREATE TABLE job_monat_status (id INT PRIMARY KEY, status ENUM('GEPLANT','FERTIG') NOT NULL)");
        jdbc.execute("CREATE TABLE versuch (id INT PRIMARY KEY, ergebnis ENUM('GEPLANT','BESTANDEN'))");
        jdbc.update("INSERT INTO versuch VALUES (1, NULL)");

        assertThat(new EnumSpaltenReparatur(jdbc.getDataSource()).reparieren()).isEqualTo(2);

        jdbc.update("INSERT INTO versuch VALUES (2, 'NICHT_BESTANDEN')");
        jdbc.update("INSERT INTO job_monat_status VALUES (1, 'AUSGEFALLEN')");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS WHERE DATA_TYPE = 'ENUM' "
                + "AND TABLE_SCHEMA = 'PUBLIC'", Integer.class)).isZero();
    }

    @Test
    void alteCheckRegelWirdGeloeschtNeueWerteGehenAlteBleiben() {
        JdbcTemplate jdbc = datenbank("check1");
        // Zustand einer Datenbank, die Hibernate mit den damaligen Enum-Werten angelegt hat (Regel mit fester Liste).
        jdbc.execute("CREATE TABLE kalendereintrag (id INT PRIMARY KEY, art VARCHAR(50) NOT NULL, "
                + "CHECK (art IN ('VORLESUNG', 'UEBUNG', 'ARBEIT', 'UEBUNGSBLATT', 'KLAUSUR')))");
        jdbc.execute("CREATE TABLE arbeitsstatus (id INT PRIMARY KEY, status VARCHAR(50) NOT NULL, "
                + "CHECK (status IN ('GEPLANT', 'FERTIG', 'ABGESCHICKT', 'ERHALTEN')))");
        jdbc.update("INSERT INTO kalendereintrag VALUES (1, 'VORLESUNG')");
        jdbc.update("INSERT INTO kalendereintrag VALUES (2, 'UEBUNGSBLATT')");
        jdbc.update("INSERT INTO arbeitsstatus VALUES (1, 'ERHALTEN')");
        assertThatThrownBy(() -> jdbc.update("INSERT INTO kalendereintrag VALUES (3, 'ONLINE_TEST')"))
                .isInstanceOf(RuntimeException.class);
        assertThatThrownBy(() -> jdbc.update("INSERT INTO arbeitsstatus VALUES (2, 'AUSGEFALLEN')"))
                .isInstanceOf(RuntimeException.class);

        int repariert = new EnumSpaltenReparatur(jdbc.getDataSource()).reparieren();

        assertThat(repariert).isEqualTo(2);
        jdbc.update("INSERT INTO kalendereintrag VALUES (3, 'ONLINE_TEST')");
        jdbc.update("INSERT INTO arbeitsstatus VALUES (2, 'AUSGEFALLEN')");
        assertThat(jdbc.queryForList("SELECT art FROM kalendereintrag ORDER BY id", String.class))
                .containsExactly("VORLESUNG", "UEBUNGSBLATT", "ONLINE_TEST");
        assertThat(jdbc.queryForList("SELECT status FROM arbeitsstatus ORDER BY id", String.class))
                .containsExactly("ERHALTEN", "AUSGEFALLEN");
        // idempotent
        assertThat(new EnumSpaltenReparatur(jdbc.getDataSource()).reparieren()).isZero();
    }

    @Test
    void andereCheckRegelnBleibenErhalten() {
        JdbcTemplate jdbc = datenbank("check2");
        jdbc.execute("CREATE TABLE modul (id INT PRIMARY KEY, credit_points INT CHECK (credit_points > 0), "
                + "semester_typ VARCHAR(50) CHECK (semester_typ IN ('WINTER', 'SOMMER', 'BEIDE')))");

        assertThat(new EnumSpaltenReparatur(jdbc.getDataSource()).reparieren()).isEqualTo(1);

        jdbc.update("INSERT INTO modul VALUES (1, 6, 'NEUER_WERT')");
        assertThatThrownBy(() -> jdbc.update("INSERT INTO modul VALUES (2, 0, 'WINTER')"))
                .isInstanceOf(RuntimeException.class);
    }

    @Test
    void semesterlageUnbekanntPasstNachDerReparaturInDieAlteCheckRegel() {
        JdbcTemplate jdbc = datenbank("check3");
        // Die Regel, die Hibernate für die Semesterlage der Module damals angelegt hat (nur drei Werte).
        jdbc.execute("CREATE TABLE modul (id INT PRIMARY KEY, semester_typ VARCHAR(50) NOT NULL DEFAULT 'BEIDE', "
                + "CHECK (semester_typ IN ('WINTER', 'SOMMER', 'BEIDE')))");
        jdbc.update("INSERT INTO modul VALUES (1, 'WINTER')");
        assertThatThrownBy(() -> jdbc.update("INSERT INTO modul VALUES (2, 'UNBEKANNT')"))
                .isInstanceOf(RuntimeException.class);

        assertThat(new EnumSpaltenReparatur(jdbc.getDataSource()).reparieren()).isEqualTo(1);

        jdbc.update("INSERT INTO modul VALUES (2, 'UNBEKANNT')");
        assertThat(jdbc.queryForList("SELECT semester_typ FROM modul ORDER BY id", String.class))
                .containsExactly("WINTER", "UNBEKANNT"); // der alte Wert bleibt unverändert
        assertThat(new EnumSpaltenReparatur(jdbc.getDataSource()).reparieren()).isZero();
    }

    @Test
    void beschaeftigtSeitWirdNullable() {
        JdbcTemplate jdbc = datenbank("enum3");
        jdbc.execute("CREATE TABLE job (id INT PRIMARY KEY, beschaeftigt_seit DATE NOT NULL)");
        jdbc.update("INSERT INTO job VALUES (1, DATE '2026-03-01')");

        assertThat(new EnumSpaltenReparatur(jdbc.getDataSource()).reparieren()).isEqualTo(1);

        jdbc.update("INSERT INTO job VALUES (2, NULL)");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM job", Integer.class)).isEqualTo(2);
        assertThat(new EnumSpaltenReparatur(jdbc.getDataSource()).reparieren()).isZero();
    }

    @Test
    void dieNeueArtLerneinheitPasstNachDerReparaturInEineAlteCheckRegel() {
        JdbcTemplate jdbc = datenbank("check_lerneinheit");
        // Zustand einer Datenbank, die Hibernate vor der Art LERNEINHEIT angelegt hat (Regel mit fester Liste).
        jdbc.execute("CREATE TABLE kalendereintrag (id INT PRIMARY KEY, art VARCHAR(50) NOT NULL, "
                + "CHECK (art IN ('VORLESUNG', 'UEBUNG', 'ARBEIT', 'SONSTIGES_TERMIN', 'UEBUNGSBLATT', 'ONLINE_TEST', 'FOLIEN', "
                + "'HAUSARBEIT', 'PRAESENTATION', 'SONSTIGE_FRIST')))");
        jdbc.update("INSERT INTO kalendereintrag VALUES (1, 'UEBUNGSBLATT')");
        assertThatThrownBy(() -> jdbc.update("INSERT INTO kalendereintrag VALUES (2, 'LERNEINHEIT')"))
                .isInstanceOf(RuntimeException.class);

        assertThat(new EnumSpaltenReparatur(jdbc.getDataSource()).reparieren()).isEqualTo(1);

        jdbc.update("INSERT INTO kalendereintrag VALUES (2, '" + de.studienplaner.model.KalenderArt.LERNEINHEIT.name() + "')");
        assertThat(jdbc.queryForList("SELECT art FROM kalendereintrag ORDER BY id", String.class))
                .containsExactly("UEBUNGSBLATT", "LERNEINHEIT");
    }
}
