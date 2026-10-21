package de.studienplaner.service;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.DependsOn;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;
import java.sql.Date;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Übernimmt beim Start die Korrekturen aus Runde 13 (Tabelle {@code stundenkonto_korrektur}) einmalig als Buchungen mit dem
 * Grund "Sonstiges" am ersten Tag des Monats (Tabelle {@code stundenkonto_buchung}). Idempotent: Jede übernommene Zeile
 * bekommt in der Spalte {@code uebernommen} eine Markierung und wird nie ein zweites Mal übernommen, auch nicht, wenn der
 * Nutzer die Buchung später löscht. Die alten Zeilen werden nicht gelöscht oder verändert (außer der Markierung).
 */
@Component
@DependsOn("entityManagerFactory")
public class StundenkontoUebernahme {

    private static final Logger LOG = LoggerFactory.getLogger(StundenkontoUebernahme.class);

    private static final String OFFENE = "SELECT id, job_id, jahr, monat, stunden, kommentar FROM stundenkonto_korrektur "
            + "WHERE uebernommen IS NULL OR uebernommen = FALSE ORDER BY id";

    private final JdbcTemplate jdbc;
    private final TransactionTemplate transaktion;

    public StundenkontoUebernahme(DataSource dataSource) {
        this.jdbc = new JdbcTemplate(dataSource);
        this.transaktion = new TransactionTemplate(new DataSourceTransactionManager(dataSource));
    }

    @PostConstruct
    void beimStart() {
        try {
            int anzahl = uebernehmen();
            if (anzahl > 0) {
                LOG.info("Stundenkonto: {} frühere Korrektur(en) als Buchung übernommen.", anzahl);
            }
        } catch (RuntimeException fehler) {
            // Eine Hilfe, kein Muss: Ein Fehler (z. B. noch keine Tabelle) darf den Start nicht verhindern.
            LOG.warn("Stundenkonto: Die früheren Korrekturen konnten nicht übernommen werden.");
        }
    }

    /** Übernimmt alle noch nicht übernommenen Korrekturen; gibt die Zahl der übernommenen zurück (0 beim zweiten Mal). */
    public int uebernehmen() {
        List<Map<String, Object>> offene = jdbc.queryForList(OFFENE);
        for (Map<String, Object> zeile : offene) {
            // Buchung und Markierung gehören zusammen: Beides gelingt oder nichts.
            transaktion.executeWithoutResult(status -> {
                LocalDate tag = LocalDate.of(((Number) zeile.get("JAHR")).intValue(),
                        ((Number) zeile.get("MONAT")).intValue(), 1);
                jdbc.update("INSERT INTO stundenkonto_buchung (job_id, datum, grund, stunden, kommentar) VALUES (?, ?, ?, ?, ?)",
                        zeile.get("JOB_ID"), Date.valueOf(tag), "SONSTIGES", zeile.get("STUNDEN"), zeile.get("KOMMENTAR"));
                jdbc.update("UPDATE stundenkonto_korrektur SET uebernommen = TRUE WHERE id = ?", zeile.get("ID"));
            });
        }
        return offene.size();
    }
}
