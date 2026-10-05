package de.studienplaner.service;

/**
 * Auskunft über die Prüfungsversuche eines Moduls (unveränderlich, wie Statistik).
 *
 * @param versuchNummer der wievielte Versuch als Nächstes ansteht (fehlversuche + 1)
 * @param maxVersuche   wie viele Versuche insgesamt erlaubt sind
 * @param warnung       Warnstufe für die Oberfläche
 */
public record Versuchsinfo(int versuchNummer, int maxVersuche, Warnstufe warnung) {
}
