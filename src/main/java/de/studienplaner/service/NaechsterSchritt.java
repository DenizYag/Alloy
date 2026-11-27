package de.studienplaner.service;

/**
 * Phase 2 (A4): die wichtigste offene Aktion im Menü (rein, ohne JavaFX und Spring), nach fester Reihenfolge: Überfälliges, Klausur in
 * höchstens {@link #KLAUSUR_TAGE} Tagen ohne Lernplan, Einsätze von gestern ohne Status, Lohn oder Gehalt offen; sonst „Alles erledigt“.
 * Der Dienst setzt die Zahlen unsichtbarer Bereiche auf 0.
 */
public final class NaechsterSchritt {

    public static final int KLAUSUR_TAGE = 7;

    /** @param klausurModul Modul der nächsten Klausur ohne Lernplan (null = keine), {@code klausurInTagen} ab heute */
    public record Lage(int ueberfaellig, String klausurModul, int klausurInTagen, int einsaetzeOhneStatus, int lohnOffen) { }

    /** @param ziel wohin ein Klick führt; null = nichts zu tun */
    public record Schritt(String text, Navigationsziel ziel) { }

    private NaechsterSchritt() {
    }

    public static Schritt waehlen(Lage l) {
        if (l.ueberfaellig() > 0) {
            return new Schritt(MotivationText.ueberfaellig(l.ueberfaellig()), Navigationsziel.LERNPLANER);
        }
        if (l.klausurModul() != null && l.klausurInTagen() >= 0 && l.klausurInTagen() <= KLAUSUR_TAGE) {
            return new Schritt(MotivationText.klausurOhnePlan(l.klausurModul(), l.klausurInTagen()), Navigationsziel.LERNPLANER);
        }
        if (l.einsaetzeOhneStatus() > 0) {
            return new Schritt(MotivationText.einsaetzeOhneStatus(l.einsaetzeOhneStatus()), Navigationsziel.ARBEIT_EINSAETZE);
        }
        if (l.lohnOffen() > 0) {
            return new Schritt(MotivationText.lohnOffen(l.lohnOffen()), Navigationsziel.ARBEIT_EINSAETZE);
        }
        return new Schritt(MotivationText.ALLES_ERLEDIGT, null);
    }
}
