package de.studienplaner.ui;

import de.studienplaner.model.ModulStatus;

import java.util.Map;

/**
 * Was der Lern-Planer vom Materialplan braucht (verdrahtet in StudienplanerFx): Status und Kurzstatus der Module des Profils, das Formular
 * "Materialplan" (dasselbe wie im Modul-Panel) und die Versuchsseite eines Moduls ("Versuch planen ›" in der Blase bei nicht bestandenen Modulen).
 */
interface MaterialZugriff {

    /** Status je Modul-Nummer. */
    Map<Long, ModulStatus> stati();

    /** Kurzstatus ("6 Folien, 5 Blätter" oder "–") je Modul-Nummer der angefragten Module. */
    Map<Long, String> kurzstatus(java.util.Collection<Long> modulIds);

    /** Die Summe je Modul für die Spalte Material ("14 Stück"; ohne Material "–"); ohne eigene Umsetzung gilt der Kurzstatus. */
    default Map<Long, String> kurzsumme(java.util.Collection<Long> modulIds) {
        return kurzstatus(modulIds);
    }

    /** Öffnet das Formular des Materialplans. */
    void oeffnen(long modulId, String modulName);

    /** Öffnet die Versuchsseite des Moduls. */
    void versuchPlanen(long modulId);

    /**
     * Öffnet den Klausur-Planer im Semester des Lern-Planers mit diesem Modul vorgewählt; "Abbrechen" dort führt über {@code rueckweg} zum Lern-Planer zurück.
     * Ohne eigene Umsetzung gilt die Versuchsseite des Moduls.
     */
    default void klausurPlanerOeffnen(long modulId, Runnable rueckweg, int semester) {
        versuchPlanen(modulId);
    }

    /** Wie oben; mit {@code versuchId} öffnet der Planer gleich das Formular "Versuch bearbeiten" für diesen Versuch (null = "Versuch hinzufügen"). */
    default void klausurPlanerOeffnen(long modulId, Runnable rueckweg, int semester, Long versuchId) {
        klausurPlanerOeffnen(modulId, rueckweg, semester);
    }
}
