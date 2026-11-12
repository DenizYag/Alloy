package de.studienplaner.service;

import de.studienplaner.model.Versuchsergebnis;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Welcher Versuch öffnet im Klausur-Planer gleich zum Bearbeiten, wenn man von einem Modul kommt (Panel im Lern-Planer, Materialplan, Modul-Panel)? Reine
 * Auswahl ohne Spring und JavaFX: der geplante Versuch des Moduls ohne Prüfungstermin (bei mehreren der aus dem frühesten Semester, dann der kleinste Versuch).
 * Gibt es keinen, öffnet "Versuch hinzufügen" mit dem Modul.
 */
public final class PlanerEinstiegWahl {

    private PlanerEinstiegWahl() {
    }

    public static Optional<KlausurZeile> offenerVersuch(List<KlausurZeile> zeilen, long modulId) {
        return zeilen.stream()
                .filter(z -> z.modulId() != null && z.modulId() == modulId && z.ergebnis() == Versuchsergebnis.GEPLANT && z.datum() == null
                        && z.semester() != null)
                .min(Comparator.comparing(KlausurZeile::semester).thenComparingInt(KlausurZeile::versuchNr));
    }
}
