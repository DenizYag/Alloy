package de.studienplaner.service;

/**
 * Was der Dialog "Arbeitsstunden als PDF" vom Profil braucht: das aktuelle Fachsemester und die Regelstudienzeit (Semesterauswahl)
 * und den Namen aus dem Profil (nur, wenn "Name anzeigen" an ist; kann leer sein). Runde 10: ohne Studium ({@code studium} false) sind
 * Semester und Regelstudienzeit nur Platzhalter; der Dialog bietet dann keinen Zeitraum "Semester" an.
 */
public record ArbeitsstundenAngaben(int aktuellesSemester, int regelstudienzeit, String nutzerName, boolean studium) {
}
