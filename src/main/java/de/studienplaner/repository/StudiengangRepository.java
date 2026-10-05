package de.studienplaner.repository;

import de.studienplaner.model.Studiengang;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Zugriff auf die Tabelle STUDIENGANG.
 * <p>
 * Es gibt hier absichtlich keinen Code: Spring Data erzeugt die Umsetzung selbst.
 * Methoden wie save(), findAll(), findById(), delete() und count() sind schon vorhanden.
 */
public interface StudiengangRepository extends JpaRepository<Studiengang, Long> {
}
