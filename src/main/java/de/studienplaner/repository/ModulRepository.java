package de.studienplaner.repository;

import de.studienplaner.model.Modul;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * Zugriff auf die Tabelle MODUL.
 * <p>
 * Gespeichert werden Module weiterhin über ihren Studiengang (cascade).
 * Dieses Repository dient vor allem zum gezielten Suchen.
 */
public interface ModulRepository extends JpaRepository<Modul, Long> {

    // Alle Module eines Studiengangs, sortiert nach Semester und innerhalb
    // eines Semesters alphabetisch nach Name.
    List<Modul> findByStudiengangIdOrderBySemesterAscNameAsc(Long studiengangId);

    // "And" verknüpft zwei Bedingungen: richtiger Studiengang UND richtiges Semester.
    List<Modul> findByStudiengangIdAndSemester(Long studiengangId, int semester);
}
