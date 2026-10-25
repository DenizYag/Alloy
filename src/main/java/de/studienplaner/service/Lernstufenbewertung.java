package de.studienplaner.service;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * Welche Stufe ein Lernplan erreicht (rein): Ist-Stunden pro LP gegen die Grenzen 20, 25 und 30. Gerechnet wird in Minuten, damit die
 * Grenzen genau stimmen (6 LP: 119 h Lücke, 120 h Rookie, 121 bis 150 h Boss, 151 bis 180 h Nerd, 181 h Mehr als Nerd).
 */
public final class Lernstufenbewertung {

    /** Die Ist-Stufe aus den geplanten und erledigten Stunden. */
    public enum Stufe { NICHT_GEPLANT, LUECKE, ROOKIE, BOSS, NERD, MEHR_ALS_NERD }

    /** Ab hier gilt ein Modul mit Prüfung als dringend (Tage bis zur Prüfung). */
    public static final int DRINGEND_TAGE = 7;

    /** Danger-Zone nur bei deutlicher Lücke: Mögliche Zeit unter diesem Anteil der Rookie-Zeit in Prozent. */
    public static final int DANGER_SCHWELLE_PROZENT = 85;

    private Lernstufenbewertung() {
    }

    public static Stufe bewerte(long minuten, int lp) {
        if (minuten <= 0 || lp <= 0) {
            return Stufe.NICHT_GEPLANT;
        }
        long proLp = 60L * lp;
        if (minuten < proLp * Lernstufe.ROOKIE.getStundenProCp()) {
            return Stufe.LUECKE;
        }
        if (minuten == proLp * Lernstufe.ROOKIE.getStundenProCp()) {
            return Stufe.ROOKIE;
        }
        if (minuten <= proLp * Lernstufe.BOSS.getStundenProCp()) {
            return Stufe.BOSS;
        }
        return minuten <= proLp * Lernstufe.NERD.getStundenProCp() ? Stufe.NERD : Stufe.MEHR_ALS_NERD;
    }

    /** Zielzeit in Minuten: LP × Stunden der Ziel-Stufe; ein Eigener Lernaufwand (Stunden) ersetzt sie; ohne LP 0. */
    public static long zielMinuten(int lp, Lernstufe ziel, Integer eigenerStunden) {
        if (lp <= 0) {
            return 0;
        }
        return eigenerStunden != null ? eigenerStunden * 60L : Aufwandsrechnung.lernzeit(lp, ziel).longValue() * 60;
    }

    /**
     * Danger-Zone (rot): selbst mit der vollen möglichen Planung werden nicht einmal {@value #DANGER_SCHWELLE_PROZENT} % der Rookie-Zeit
     * erreicht (zwischen 85 und 100 % ist es nur ein Hinweis), oder die Prüfung ist in höchstens
     * 7 Tagen und weniger als die halbe Rookie-Zeit ist geplant.
     *
     * @param moeglichMinuten  erledigt + geplant + noch planbar
     * @param vorhandenMinuten erledigt + schon geplant
     */
    public static boolean dangerZone(long moeglichMinuten, long vorhandenMinuten, long rookieMinuten, LocalDate heute, LocalDate pruefung) {
        if (rookieMinuten <= 0) {
            return false;
        }
        if (moeglichMinuten * 100 < rookieMinuten * DANGER_SCHWELLE_PROZENT) {
            return true;
        }
        long tage = ChronoUnit.DAYS.between(heute, pruefung);
        return tage <= DRINGEND_TAGE && vorhandenMinuten * 2 < rookieMinuten;
    }
}
