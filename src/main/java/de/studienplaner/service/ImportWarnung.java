package de.studienplaner.service;

/**
 * Eine Abweichung beim Auslesen, die den Import nicht stoppt.
 *
 * @param zeile Zeilennummer im eingefügten Text (ab 1) bzw. Seite im Handbuch; 0 = gilt allgemein
 * @param text  der Hinweis in einfachen Worten
 */
public record ImportWarnung(int zeile, String text) {
}
