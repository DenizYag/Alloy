package de.studienplaner.repository;

import de.studienplaner.model.Versuch;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Zugriff auf die Tabelle VERSUCH.
 * <p>
 * Gespeichert und gelöscht werden Versuche über ihr Modul (cascade, orphanRemoval).
 * Dieses Repository dient nur zum Finden eines Versuchs über seine Id.
 */
public interface VersuchRepository extends JpaRepository<Versuch, Long> {
}
