package de.studienplaner.service;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.DependsOn;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;

/**
 * Füllt beim Start (einmal, idempotent) die Wertung bei Modulbereichen, die noch keine haben, mit NORMAL. Die Wertung ist beim
 * Bereich eine Pflichtangabe; ältere Bereiche hatten sie noch nicht. Es wird nichts gelöscht und keine Struktur geändert.
 */
@Component
@DependsOn("entityManagerFactory")
public class WertungReparatur {

    private static final Logger LOG = LoggerFactory.getLogger(WertungReparatur.class);

    private final JdbcTemplate jdbc;

    public WertungReparatur(DataSource dataSource) {
        this.jdbc = new JdbcTemplate(dataSource);
    }

    @PostConstruct
    void beimStart() {
        try {
            LOG.info("Wertung-Reparatur: {} Bereich(e) auf NORMAL gesetzt.", fuellen());
        } catch (RuntimeException fehler) {
            // Nur eine Hilfe: Ein Fehler darf den Start nicht verhindern (der Service behandelt null ohnehin als NORMAL).
            LOG.warn("Wertung-Reparatur nicht möglich: {}", fehler.getClass().getSimpleName());
        }
    }

    /** @return die Zahl der Bereiche, die eine Wertung bekommen haben (0, wenn nichts zu tun war) */
    public int fuellen() {
        return jdbc.update("UPDATE modulbereich SET wertung = 'NORMAL' WHERE wertung IS NULL");
    }
}
