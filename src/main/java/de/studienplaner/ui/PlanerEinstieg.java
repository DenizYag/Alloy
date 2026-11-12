package de.studienplaner.ui;

/**
 * Kontext des Links zum Planer: das Semester, das dort gewählt wird, der Rückweg (für "Abbrechen" und den Knopf "Zurück zum Lern-Planer"; null = keiner, zum
 * Beispiel beim Link über das Menü), das vorgewählte Modul (null = keins) und ob der Knopf "Zurück zum Lern-Planer" oben steht.
 */
record PlanerEinstieg(int semester, Runnable zurueck, Long modulId, boolean zurueckKnopf) {

    PlanerEinstieg(int semester, Runnable zurueck) {
        this(semester, zurueck, null, true);
    }
}
