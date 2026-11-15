package de.studienplaner.service;

/**
 * Was der Dialog "Arbeitsstunden als PDF" vom Profil braucht: das aktuelle Fachsemester und die Regelstudienzeit (Semesterauswahl)
 * und den Namen aus dem Profil (nur, wenn "Name anzeigen" an ist; kann leer sein).
 */
public record ArbeitsstundenAngaben(int aktuellesSemester, int regelstudienzeit, String nutzerName) {
}
