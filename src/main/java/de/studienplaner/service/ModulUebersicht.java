package de.studienplaner.service;

import java.math.BigDecimal;

/**
 * Die Gesamtübersicht der Module (rechtes Feld ohne Auswahl): Zahlen aus dem StatistikService, keine Rechnung in der UI.
 *
 * @param anzahl      Anzahl aller Module
 * @param lpBestanden CP der bestandenen Module
 * @param lpOffen     CP der übrigen Module
 * @param gesamtnote  Gesamtnote bisher (Notenrechnung); null ohne Note
 */
public record ModulUebersicht(int anzahl, int lpBestanden, int lpOffen, BigDecimal gesamtnote) {
}
