package de.studienplaner.service;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.DependsOn;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Vergibt beim Start (einmal, idempotent) die Position an Modulbereiche, die noch keine haben: nach ihrer bisherigen alphabetischen
 * Reihenfolge, hinter den schon vergebenen Positionen des Profils. Für den Nutzer ändert sich nichts Sichtbares; es wird nichts
 * gelöscht, nur die neue Spalte gefüllt.
 */
@Component
@DependsOn("entityManagerFactory")
public class BereichsPositionReparatur {

    private static final Logger LOG = LoggerFactory.getLogger(BereichsPositionReparatur.class);

    private final JdbcTemplate jdbc;

    public BereichsPositionReparatur(DataSource dataSource) {
        this.jdbc = new JdbcTemplate(dataSource);
    }

    @PostConstruct
    void beimStart() {
        try {
            LOG.info("Bereichs-Position: {} Bereich(e) bekamen eine Position.", fuellen());
        } catch (RuntimeException fehler) {
            // Nur eine Hilfe: Ohne Position sortieren die Bereiche alphabetisch, der Start darf nicht scheitern.
            LOG.warn("Bereichs-Position nicht möglich: {}", fehler.getClass().getSimpleName());
        }
    }

    /** @return die Zahl der Bereiche, die eine Position bekommen haben (0, wenn nichts zu tun war) */
    public int fuellen() {
        Map<Long, List<Object[]>> ohne = new LinkedHashMap<>();
        Map<Long, Integer> hoechste = new LinkedHashMap<>();
        for (Map<String, Object> zeile : jdbc.queryForList("SELECT id, studiengang_id, name, position FROM modulbereich")) {
            Long profil = ((Number) zeile.get("STUDIENGANG_ID")).longValue();
            Object position = zeile.get("POSITION");
            if (position == null) {
                ohne.computeIfAbsent(profil, k -> new ArrayList<>())
                        .add(new Object[] {((Number) zeile.get("ID")).longValue(), String.valueOf(zeile.get("NAME"))});
            } else {
                hoechste.merge(profil, ((Number) position).intValue(), Math::max);
            }
        }
        Collator collator = Collator.getInstance(Locale.GERMAN);
        collator.setStrength(Collator.SECONDARY);
        int anzahl = 0;
        for (Map.Entry<Long, List<Object[]>> eintrag : ohne.entrySet()) {
            eintrag.getValue().sort(Comparator.comparing((Object[] z) -> (String) z[1], collator).thenComparing(z -> (Long) z[0]));
            int naechste = hoechste.getOrDefault(eintrag.getKey(), 0) + 1;
            for (Object[] z : eintrag.getValue()) {
                jdbc.update("UPDATE modulbereich SET position = ? WHERE id = ?", naechste++, z[0]);
                anzahl++;
            }
        }
        return anzahl;
    }
}
