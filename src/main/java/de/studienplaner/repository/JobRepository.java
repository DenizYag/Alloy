package de.studienplaner.repository;

import de.studienplaner.model.Job;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/** Zugriff auf Jobs; die UI nutzt nur den JobService. */
public interface JobRepository extends JpaRepository<Job, Long> {

    List<Job> findByStudiengangId(Long studiengangId);

    Optional<Job> findByStudiengangIdAndNameIgnoreCase(Long studiengangId, String name);
}
