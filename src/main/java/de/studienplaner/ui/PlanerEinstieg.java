package de.studienplaner.ui;

/**
 * Kontext des Links zum Planer: das Semester, das dort gewählt wird, und der Rückweg, den der Knopf "Zurück zum Lernplaner"
 * geht (null = kein Knopf, zum Beispiel beim Link über das Menü).
 */
record PlanerEinstieg(int semester, Runnable zurueck) {
}
