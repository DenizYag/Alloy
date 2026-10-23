package de.studienplaner.service;

import java.util.Arrays;
import java.util.List;

/**
 * Die Gruppen der Schnellnavigation oben im Fenster. Die Einträge einer Gruppe sind die {@link Navigationsziel}e, die ihr
 * zugeordnet sind, in der Reihenfolge der Liste.
 */
public enum NavigationsGruppe {
    STUDIUM("Studium"),
    PLANUNG("Planung"),
    ARBEIT("Arbeit");

    private final String titel;

    NavigationsGruppe(String titel) {
        this.titel = titel;
    }

    public String getTitel() {
        return titel;
    }

    /** Die Einträge der Liste dieser Gruppe, oben nach unten. */
    public List<Navigationsziel> eintraege() {
        return Arrays.stream(Navigationsziel.values()).filter(z -> z.getGruppe() == this).toList();
    }
}
