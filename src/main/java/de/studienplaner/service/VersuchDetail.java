package de.studienplaner.service;

/**
 * Ein Versuch zusammen mit seinem Modul, so wie das gemeinsame Versuch-Formular ihn braucht.
 *
 * @param nummer Position des Versuchs im Modul (wie in der Versuchstabelle), ab 1
 */
public record VersuchDetail(ModulZeile modul, VersuchZeile versuch, int nummer) {
}
