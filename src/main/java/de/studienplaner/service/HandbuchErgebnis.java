package de.studienplaner.service;

import java.util.List;

/**
 * Das ausgelesene Modulhandbuch (unveränderlich).
 *
 * @param studiengang Name des Studiengangs von der Titelseite (null, wenn nicht gefunden)
 * @param stand       "Stand: TT.MM.JJJJ" von der Titelseite (null, wenn nicht gefunden)
 * @param entwurf     die Titelseite nennt eine Entwurfsfassung
 */
public record HandbuchErgebnis(String studiengang, String stand, boolean entwurf, List<HandbuchModul> module,
                               List<ImportWarnung> warnungen) {

    public HandbuchErgebnis {
        module = List.copyOf(module);
        warnungen = List.copyOf(warnungen);
    }
}
