package de.studienplaner.service;

/**
 * Was das Seitenpanel der Klausurübersicht als Lernbilanz zeigt (rein, ohne Spring und JavaFX). Die Rechnung steht in {@link Lernbilanz} und
 * {@link Aufwandsrechnung}, die Texte in {@link LernbilanzText}.
 *
 * @param bilanz           null bei KEIN_PLAN und BESTANDEN
 * @param blaetterErledigt abgegebene Übungsblätter des Moduls (null ohne Blätter)
 * @param blaetterGesamt   alle Übungsblätter des Moduls im Plan-Semester
 * @param lerntage         Tage bis heute, an denen eine Lerneinheit des Moduls abgehakt wurde
 * @param tageBisKlausur   Tage von heute bis zur Klausur (null ohne Termin oder nach dem Termin)
 */
public record LernbilanzPanel(Zustand zustand, Lernbilanz bilanz, Integer blaetterErledigt, Integer blaetterGesamt, int lerntage, Long tageBisKlausur) {

    public enum Zustand { KEIN_PLAN, BESTANDEN, DATEN }

    public static LernbilanzPanel keinPlan() {
        return new LernbilanzPanel(Zustand.KEIN_PLAN, null, null, null, 0, null);
    }

    public static LernbilanzPanel bestanden() {
        return new LernbilanzPanel(Zustand.BESTANDEN, null, null, null, 0, null);
    }
}
