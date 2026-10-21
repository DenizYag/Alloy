package de.studienplaner.repository;

import de.studienplaner.model.StundenkontoBuchung;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** Buchungen des Stundenkontos; die UI nutzt nur den JobService. */
public interface StundenkontoBuchungRepository extends JpaRepository<StundenkontoBuchung, Long> {

    List<StundenkontoBuchung> findByJobId(Long jobId);

    void deleteByJobId(Long jobId);
}
