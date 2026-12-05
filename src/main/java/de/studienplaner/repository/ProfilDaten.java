package de.studienplaner.repository;

/** Tabellen, deren Zeilen nur über die Profil-Nummer zum Profil gehören: Sie gehen beim Löschen des Profils mit. */
public interface ProfilDaten {

    void deleteByStudiengangId(Long studiengangId);
}
