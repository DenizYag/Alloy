package de.studienplaner.repository;

import de.studienplaner.model.JobMonatStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** Monatsstatus der Gehalt-Jobs; die UI nutzt nur den JobService. */
public interface JobMonatStatusRepository extends JpaRepository<JobMonatStatus, Long> {

    List<JobMonatStatus> findByJobId(Long jobId);

    List<JobMonatStatus> findByJobIdIn(Collection<Long> jobIds);

    Optional<JobMonatStatus> findByJobIdAndJahrAndMonat(Long jobId, int jahr, int monat);

    void deleteByJobId(Long jobId);
}
