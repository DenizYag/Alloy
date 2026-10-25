package de.studienplaner.service;

/**
 * Der Fortschritt eines Moduls im Lernplan (rein): erledigte Minuten gegen die geplanten. Bis zum Ziel zählt alles; was darüber
 * hinaus erledigt wurde, ist der Bonus und füllt den Balken nicht weiter.
 *
 * @param geplantMin die geplanten Minuten des Plans für das Modul (das Ziel des Fortschritts)
 * @param erledigtMin erledigt bis zum Ziel (nie mehr als geplant)
 * @param bonusMin   zusätzlich Erledigtes über das Ziel hinaus
 */
public record LernFortschritt(int geplantMin, int erledigtMin, int bonusMin) {

    /** @param erledigtGesamtMin alle erledigten Lerneinheiten des Moduls im Zeitraum, egal ob vom Plan oder von Hand angelegt */
    public static LernFortschritt von(int geplantMin, int erledigtGesamtMin) {
        int geplant = Math.max(0, geplantMin);
        int erledigt = Math.max(0, erledigtGesamtMin);
        return new LernFortschritt(geplant, Math.min(erledigt, geplant), Math.max(0, erledigt - geplant));
    }

    /** Erledigt ÷ geplant in ganzen Prozent (0 ohne Planung, höchstens 100). */
    public int prozent() {
        return geplantMin <= 0 ? 0 : (int) Math.min(100, Math.round(erledigtMin * 100.0 / geplantMin));
    }

    public boolean hatBonus() {
        return bonusMin > 0;
    }
}
