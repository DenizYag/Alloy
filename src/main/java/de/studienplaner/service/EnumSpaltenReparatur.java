package de.studienplaner.service;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.DependsOn;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.util.List;
import java.util.Map;

/**
 * Repariert beim Start (einmal, nach dem Schema-Update von Hibernate; idempotent) drei Dinge in einer bestehenden
 * H2-Datenbank, die {@code ddl-auto=update} nicht ändert:
 * <ul>
 *   <li>Die CHECK-Regeln mit fester Werteliste, die Hibernate für Enum-Spalten anlegt, werden gelöscht; sonst lehnt die
 *       Datenbank jeden später hinzugefügten Enum-Wert ab (z. B. die Art ONLINE_TEST).</li>
 *   <li>Spalten vom Typ ENUM (so legte Hibernate frühere Enum-Spalten an, mit festen Werten) werden zu VARCHAR(50);
 *       die Werte bleiben erhalten. Neue Enum-Spalten entstehen dank {@code @JdbcTypeCode(SqlTypes.VARCHAR)} gar nicht erst
 *       als ENUM. Ohne die Reparatur lehnt die Datenbank neue Werte ab (z. B. AUSGEFALLEN).</li>
 *   <li>{@code job.beschaeftigt_seit} war früher NOT NULL; "Beschäftigt seit" ist jetzt freiwillig, die Spalte wird nullable.</li>
 * </ul>
 * Es werden nur Spaltentypen und die Nullbarkeit geändert, nie Daten. Geloggt wird nur die Zahl der reparierten Spalten.
 */
@Component
@DependsOn("entityManagerFactory")
public class EnumSpaltenReparatur {

    private static final Logger LOG = LoggerFactory.getLogger(EnumSpaltenReparatur.class);

    private static final String ENUM_SPALTEN = "SELECT TABLE_NAME, COLUMN_NAME, IS_NULLABLE "
            + "FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA = 'PUBLIC' AND DATA_TYPE = 'ENUM'";
    private static final String SEIT_SPALTE = "SELECT TABLE_NAME, COLUMN_NAME FROM INFORMATION_SCHEMA.COLUMNS "
            + "WHERE TABLE_SCHEMA = 'PUBLIC' AND UPPER(TABLE_NAME) = 'JOB' AND UPPER(COLUMN_NAME) = 'BESCHAEFTIGT_SEIT' "
            + "AND IS_NULLABLE = 'NO'";

    // Die CHECK-Regeln, die Hibernate für Enum-Spalten anlegt: "SPALTE" IN('WERT_A', 'WERT_B', ...) (Namen in Großbuchstaben).
    private static final String CHECK_REGELN = "SELECT t.TABLE_NAME, t.CONSTRAINT_NAME, c.CHECK_CLAUSE "
            + "FROM INFORMATION_SCHEMA.TABLE_CONSTRAINTS t JOIN INFORMATION_SCHEMA.CHECK_CONSTRAINTS c "
            + "ON t.CONSTRAINT_SCHEMA = c.CONSTRAINT_SCHEMA AND t.CONSTRAINT_NAME = c.CONSTRAINT_NAME "
            + "WHERE t.CONSTRAINT_SCHEMA = 'PUBLIC' AND t.CONSTRAINT_TYPE = 'CHECK'";
    private static final java.util.regex.Pattern ENUM_REGEL = java.util.regex.Pattern.compile(
            "^\"?[A-Z0-9_]+\"?\\s+IN\\s*\\(\\s*'[A-Z0-9_]+'(\\s*,\\s*'[A-Z0-9_]+')*\\s*\\)$");

    private final JdbcTemplate jdbc;

    public EnumSpaltenReparatur(DataSource dataSource) {
        this.jdbc = new JdbcTemplate(dataSource);
    }

    /** Läuft beim Start, wenn das Schema angelegt bzw. aktualisiert ist. */
    @PostConstruct
    void beimStart() {
        try {
            int repariert = reparieren();
            LOG.info("Datenbank-Reparatur: {} Änderung(en) am Schema.", repariert);
        } catch (RuntimeException fehler) {
            // Die Reparatur ist nur eine Hilfe: Ein Fehler (z. B. andere Datenbank) darf den Start nicht verhindern.
            LOG.warn("Datenbank-Reparatur nicht möglich: {}", fehler.getClass().getSimpleName());
        }
    }

    /**
     * Repariert alle ENUM-Spalten und die Spalte beschaeftigt_seit.
     *
     * @return die Zahl der reparierten Spalten (0, wenn nichts zu tun war)
     */
    public int reparieren() {
        int anzahl = 0;
        List<Map<String, Object>> spalten = jdbc.queryForList(ENUM_SPALTEN);
        for (Map<String, Object> spalte : spalten) {
            String tabelle = (String) spalte.get("TABLE_NAME");
            String name = (String) spalte.get("COLUMN_NAME");
            boolean pflicht = "NO".equals(spalte.get("IS_NULLABLE"));
            jdbc.execute("ALTER TABLE \"" + tabelle + "\" ALTER COLUMN \"" + name + "\" SET DATA TYPE VARCHAR(50)");
            if (pflicht) {
                jdbc.execute("ALTER TABLE \"" + tabelle + "\" ALTER COLUMN \"" + name + "\" SET NOT NULL");
            }
            anzahl++;
        }
        for (Map<String, Object> spalte : jdbc.queryForList(SEIT_SPALTE)) {
            jdbc.execute("ALTER TABLE \"" + spalte.get("TABLE_NAME") + "\" ALTER COLUMN \"" + spalte.get("COLUMN_NAME")
                    + "\" SET NULL");
            anzahl++;
        }
        anzahl += alteEnumRegelnLoeschen();
        return anzahl;
    }

    /**
     * Hibernate legt für jede Enum-Spalte beim Anlegen der Tabelle eine CHECK-Regel mit den damaligen Werten an
     * ({@code ART IN('VORLESUNG', ...)}) und ändert sie nie. Ein später hinzugefügter Wert (z. B. ONLINE_TEST) würde dann
     * abgelehnt. Gelöscht werden nur Regeln dieser Form; andere CHECK-Regeln bleiben. Die Werte prüft weiter das Programm
     * (Java-Enum). Nur Schema, keine Daten.
     */
    private int alteEnumRegelnLoeschen() {
        int geloescht = 0;
        for (Map<String, Object> regel : jdbc.queryForList(CHECK_REGELN)) {
            String klausel = String.valueOf(regel.get("CHECK_CLAUSE")).strip();
            if (ENUM_REGEL.matcher(klausel).matches()) {
                jdbc.execute("ALTER TABLE \"" + regel.get("TABLE_NAME") + "\" DROP CONSTRAINT \""
                        + regel.get("CONSTRAINT_NAME") + "\"");
                geloescht++;
            }
        }
        return geloescht;
    }
}
