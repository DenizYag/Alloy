package de.studienplaner.service;

import java.util.List;

/**
 * Runde 15: das Account-Level (rein, ohne JavaFX und Spring). Punkte (XP) gibt es viel für Erfolge (je Stufe, wiederholbare je Mal) und
 * wenig für jeden Lerntag der Lern-Serie. Kurve: von Level n zu n + 1 braucht es {@link #XP_GRUND} · n XP, Level n beginnt also bei
 * 50 · n · (n − 1) XP (Level 2 bei 100, Level 5 bei 1.000, Level 10 bei 4.500). Das Aussehen wechselt alle {@link #LEVEL_JE_AUSSEHEN} Level.
 */
public final class AccountLevel {

    public static final int XP_JE_LERNTAG = 5;
    public static final int XP_GRUND = 100;
    public static final int LEVEL_JE_AUSSEHEN = 5;
    /** Das letzte Aussehen (ab Level 20). */
    public static final int AUSSEHEN_MAX = 4;

    /**
     * @param xpImLevel       XP seit Beginn des Levels
     * @param xpFuerNaechstes XP, die das Level von Anfang bis zum nächsten braucht
     */
    public record Stand(int level, int xp, int xpImLevel, int xpFuerNaechstes) {

        /** 0 (Level 1 bis 4) bis {@link #AUSSEHEN_MAX} (ab Level 20). */
        public int aussehen() {
            return Math.min(AUSSEHEN_MAX, level / LEVEL_JE_AUSSEHEN);
        }

        public double anteil() {
            return (double) xpImLevel / xpFuerNaechstes;
        }
    }

    private AccountLevel() {
    }

    /** XP aus erreichten Erfolgen (Stufe mal Anzahl) und Lerntagen. */
    public static int xp(List<Erfolge.Abzeichen> abzeichen, int lerntage) {
        int xp = Math.max(0, lerntage) * XP_JE_LERNTAG;
        for (Erfolge.Abzeichen a : abzeichen) {
            xp += a.erfolg().stufe.xp * a.anzahl();
        }
        return xp;
    }

    /** Ab so vielen XP gilt das Level. */
    public static int beginn(int level) {
        return XP_GRUND / 2 * level * (level - 1);
    }

    public static Stand stand(int xp) {
        int level = 1;
        while (xp >= beginn(level + 1)) {
            level++;
        }
        return new Stand(level, xp, xp - beginn(level), XP_GRUND * level);
    }
}
