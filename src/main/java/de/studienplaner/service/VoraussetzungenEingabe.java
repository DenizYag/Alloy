package de.studienplaner.service;

import java.util.List;

/**
 * Die verbindlichen Voraussetzungen eines Moduls als Eingabe: Gruppen von Modul-Ids (ODER innerhalb einer Gruppe, UND zwischen den
 * Gruppen) und optional "mindestens X CP bestanden". In {@link ModulEingabe} bedeutet {@code null}: beim Anlegen keine, beim
 * Ändern unverändert.
 */
public record VoraussetzungenEingabe(List<List<Long>> gruppen, Integer mindestCp) {

    public static final VoraussetzungenEingabe KEINE = new VoraussetzungenEingabe(List.of(), null);
}
