package de.studienplaner.service;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * Wie lange ist eine Rechnung schon abgeschickt, ohne dass das Geld da ist? Die Stufe färbt den Hintergrund des
 * Status-Symbols ABGESCHICKT (reine Logik; die Farben stehen in studienplaner.css unter "status-stufe-…"):
 * 0 bis 6 Tage neutral, ab 7 Tagen hellgelb (#FFF3C4), ab 14 Tagen hellrot-orange (#FFD6CC), ab 21 Tagen rot (#FFB4A8).
 * Die Info steht nie nur als Farbe da, sondern auch im Tooltip.
 */
public enum AbgeschicktStufe {
    NEUTRAL(null), GELB("status-stufe-gelb"), ORANGE("status-stufe-orange"), ROT("status-stufe-rot");

    private final String cssKlasse;

    AbgeschicktStufe(String cssKlasse) {
        this.cssKlasse = cssKlasse;
    }

    /** CSS-Klasse der Stufe; null bei NEUTRAL. */
    public String cssKlasse() {
        return cssKlasse;
    }

    /** Die Stufe nach Tagen seit dem Abschicken. */
    public static AbgeschicktStufe nachTagen(long tage) {
        if (tage >= 21) {
            return ROT;
        }
        if (tage >= 14) {
            return ORANGE;
        }
        if (tage >= 7) {
            return GELB;
        }
        return NEUTRAL;
    }

    /** Die Stufe zum Abschick-Datum; ohne Datum NEUTRAL. */
    public static AbgeschicktStufe von(LocalDate abgeschicktAm, LocalDate heute) {
        return abgeschicktAm == null ? NEUTRAL : nachTagen(ChronoUnit.DAYS.between(abgeschicktAm, heute));
    }
}
