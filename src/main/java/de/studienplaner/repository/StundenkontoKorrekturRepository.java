package de.studienplaner.repository;

import de.studienplaner.model.StundenkontoKorrektur;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** Korrekturen des Stundenkontos; die UI nutzt nur den JobService. */
public interface StundenkontoKorrekturRepository extends JpaRepository<StundenkontoKorrektur, Long> {

    List<StundenkontoKorrektur> findByJobId(Long jobId);

    void deleteByJobId(Long jobId);
}
