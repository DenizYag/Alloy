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
 * @param imPlan           nur bei BESTANDEN: der Lern-Plan, in dem das Modul noch steht (null = keiner)
 */
public record LernbilanzPanel(Zustand zustand, Lernbilanz bilanz, Integer blaetterErledigt, Integer blaetterGesamt, int lerntage, Long tageBisKlausur,
                             LernplanService.BestandenImPlan imPlan) {

    /** Ohne Plan-Bezug eines bestandenen Moduls. */
    public LernbilanzPanel(Zustand zustand, Lernbilanz bilanz, Integer blaetterErledigt, Integer blaetterGesamt, int lerntage, Long tageBisKlausur) {
        this(zustand, bilanz, blaetterErledigt, blaetterGesamt, lerntage, tageBisKlausur, null);
    }

    public enum Zustand { KEIN_PLAN, BESTANDEN, DATEN }

    public static LernbilanzPanel keinPlan() {
        return new LernbilanzPanel(Zustand.KEIN_PLAN, null, null, null, 0, null);
    }

    /** Bestanden; {@code imPlan} = das Modul steht noch in einem Lern-Plan (Knopf „Aus Lern-Plan nehmen“), sonst null. */
    public static LernbilanzPanel bestanden(LernplanService.BestandenImPlan imPlan) {
        return new LernbilanzPanel(Zustand.BESTANDEN, null, null, null, 0, null, imPlan);
    }
}
