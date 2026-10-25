package de.studienplaner.service;

import java.time.LocalDate;
import java.util.List;

/** Rückstand (rein): geplante Minuten vor heute minus die davon erledigten; nie negativ. */
public final class Rueckstand {

    /** Eine geplante Lerneinheit mit Tag, Dauer und Haken. */
    public record Einheit(LocalDate datum, int minuten, boolean erledigt) { }

    private Rueckstand() {
    }

    public static int minuten(List<Einheit> einheiten, LocalDate heute) {
        int geplant = 0;
        int erledigt = 0;
        for (Einheit e : einheiten) {
            if (e.datum().isBefore(heute)) {
                geplant += e.minuten();
                if (e.erledigt()) {
                    erledigt += e.minuten();
                }
            }
        }
        return Math.max(0, geplant - erledigt);
    }
}
