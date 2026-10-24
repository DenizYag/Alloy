package de.studienplaner.service;

/** Ein Profil für die Auswahl im Import: Id und Name. */
public record ProfilKurz(Long id, String name) {

    @Override
    public String toString() {
        return name;
    }
}
