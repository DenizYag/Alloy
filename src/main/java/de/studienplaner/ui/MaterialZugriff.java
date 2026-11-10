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

    /** Öffnet das Formular des Materialplans. */
    void oeffnen(long modulId, String modulName);

    /** Öffnet die Versuchsseite des Moduls. */
    void versuchPlanen(long modulId);
}
