package de.studienplaner.service;

import java.util.Objects;

/** Eine Warnung mit dem Text und dem Feld (der Spalte), das sie verursacht. Ohne Feld gibt es keine Warnung. */
public record Warnung(WarnFeld feld, String text) {

    public Warnung {
        Objects.requireNonNull(feld, "Jede Warnung braucht ein Feld");
        Objects.requireNonNull(text, "Jede Warnung braucht einen Text");
    }
}
