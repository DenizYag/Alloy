package de.studienplaner.service;

/**
 * Die Lernbilanz eines Moduls im Semester seines Lernplans (rein, ohne Spring und JavaFX): erledigte Einheiten von den Soll-Einheiten.
 * <ul>
 *   <li><b>Soll</b> = LP / 6 × Einheiten der Zielstufe des Plans (Rookie 20, Boss 28, Nerd 35 je 6 LP, eine Einheit = 2 Stunden), die einzige Rechnung
 *       steht in {@link Aufwandsrechnung#lernminuten}.</li>
 *   <li><b>Erledigt</b> = alle abgehakten Lerneinheiten des Moduls im Semester des Plans (vom Plan oder von Hand), in Minuten; angezeigt in
 *       Einheiten zu 2 Stunden, auf ganze Einheiten gerundet.</li>
 *   <li><b>Rückstand</b> = bis heute waren Lerneinheiten des Moduls fällig (Datum vor heute, im Semester des Plans), und weniger Minuten sind erledigt als fällig waren.
 *       Das ist nur ein Hinweis (orange), er blockiert nichts; die Klausurübersicht zeigt ihn nur, solange die Prüfung noch aussteht.</li>
 * </ul>
 *
 * @param lp          Punkte des Moduls
 * @param stufe       Zielstufe des Plans für dieses Modul
 * @param erledigtMin abgehakte Lerneinheiten im Semester, in Minuten
 * @param faelligMin  Minuten aller Lerneinheiten des Moduls im Semester des Plans mit Datum vor heute, abgehakt oder nicht
 */
public record Lernbilanz(int lp, Lernstufe stufe, int erledigtMin, int faelligMin) {

    /** Soll in Minuten. */
    public int sollMin() {
        return (int) Aufwandsrechnung.lernminuten(lp, stufe);
    }

    /** Soll-Einheiten (aufgerundet, wie überall bei der Lernzeit). */
    public int sollEinheiten() {
        return Aufwandsrechnung.einheiten(sollMin(), Lernstufe.REFERENZ_MINUTEN);
    }

    /** Erledigte Einheiten zu 2 Stunden, auf ganze Einheiten gerundet. */
    public int erledigtEinheiten() {
        return (int) Math.round(erledigtMin / (double) Lernstufe.REFERENZ_MINUTEN);
    }

    /** Bis heute fällige Einheiten, auf ganze Einheiten gerundet. */
    public int faelligEinheiten() {
        return (int) Math.round(faelligMin / (double) Lernstufe.REFERENZ_MINUTEN);
    }

    /** Hinkt der Nutzer dem eigenen Plan hinterher? Gilt auch bei einer einzigen fehlenden Minute. */
    public boolean rueckstand() {
        return erledigtMin < faelligMin;
    }
}
