package de.studienplaner.repository;

import de.studienplaner.model.LernplanLernfrei;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** Die lernfreien Zeiträume eines Lernplans. */
public interface LernplanLernfreiRepository extends JpaRepository<LernplanLernfrei, Long> {

    List<LernplanLernfrei> findByLernplanId(Long lernplanId);

    List<LernplanLernfrei> findByLernplanIdIn(java.util.Collection<Long> lernplanIds);

    void deleteByLernplanId(Long lernplanId);
}
