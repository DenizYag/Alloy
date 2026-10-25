package de.studienplaner.repository;

import de.studienplaner.model.Lernplan;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** Gespeicherte Lernpläne; die Oberfläche nutzt nur den LernplanService. */
public interface LernplanRepository extends JpaRepository<Lernplan, Long> {

    List<Lernplan> findByStudiengangIdOrderByIdAsc(Long studiengangId);

    List<Lernplan> findByStudiengangIdAndSemesterNummer(Long studiengangId, int semesterNummer);
}
