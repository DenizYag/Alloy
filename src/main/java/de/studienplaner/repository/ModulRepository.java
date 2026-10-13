package de.studienplaner.repository;

import de.studienplaner.model.Modul;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

/**
 * Zugriff auf die Tabelle MODUL.
 * <p>
 * Gespeichert werden Module weiterhin über ihren Studiengang (cascade).
 * Dieses Repository dient vor allem zum gezielten Suchen.
 */
public interface ModulRepository extends JpaRepository<Modul, Long> {

    // Alle Module eines Studiengangs, sortiert nach Regelsemester und dann nach Name.
    // Module ohne Regelsemester sollen am Ende stehen ("nulls last"). Das lässt sich nicht
    // im Methodennamen ausdrücken, deshalb steht die Abfrage hier selbst (JPQL mit @Query).
    // :studiengangId wird durch den Parameter mit @Param("studiengangId") ersetzt.
    @Query("select m from Modul m where m.studiengang.id = :studiengangId "
            + "order by m.regelsemester asc nulls last, m.name asc")
    List<Modul> findByStudiengangIdOrderByRegelsemesterAscNameAsc(@Param("studiengangId") Long studiengangId);

    // "And" verknüpft zwei Bedingungen: richtiger Studiengang UND richtiges Regelsemester.
    List<Modul> findByStudiengangIdAndRegelsemester(Long studiengangId, Integer regelsemester);
}
