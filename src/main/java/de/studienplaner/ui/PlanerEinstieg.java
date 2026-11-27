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

    /**
     * Von einem Modul (Modul-Panel „Versuch planen“, Menü „Termin eintragen“, Runde 13c): Ein geplanter Versuch ohne Termin öffnet gleich zum
     * Bearbeiten in seinem Semester, sonst „Versuch hinzufügen“ mit dem Modul im aktuellen Semester. Ohne Knopf „Zurück zum Lern-Planer“.
     */
    static PlanerEinstieg fuerModul(java.util.Optional<de.studienplaner.service.KlausurZeile> versuch, int aktuellesSemester, Runnable zurueck,
                                    long modulId) {
        return new PlanerEinstieg(versuch.map(de.studienplaner.service.KlausurZeile::semester).orElse(Math.max(1, aktuellesSemester)), zurueck,
                modulId, false, versuch.map(de.studienplaner.service.KlausurZeile::versuchId).orElse(null));
    }
}
