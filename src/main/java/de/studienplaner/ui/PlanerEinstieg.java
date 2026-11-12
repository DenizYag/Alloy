package de.studienplaner.ui;

/**
 * Kontext des Links zum Planer: das Semester, das dort gewählt wird, der Rückweg (für "Abbrechen" und den Knopf "Zurück zum Lern-Planer"; null = keiner, zum
 * Beispiel beim Link über das Menü), das vorgewählte Modul (null = keins), ob der Knopf "Zurück zum Lern-Planer" oben steht und der Versuch, der gleich im
 * Formular bearbeitet wird (null = keiner; dann gilt "Versuch hinzufügen" mit dem vorgewählten Modul).
 */
record PlanerEinstieg(int semester, Runnable zurueck, Long modulId, boolean zurueckKnopf, Long versuchId) {

    PlanerEinstieg(int semester, Runnable zurueck) {
        this(semester, zurueck, null, true, null);
    }

    PlanerEinstieg(int semester, Runnable zurueck, Long modulId, boolean zurueckKnopf) {
        this(semester, zurueck, modulId, zurueckKnopf, null);
    }
}
