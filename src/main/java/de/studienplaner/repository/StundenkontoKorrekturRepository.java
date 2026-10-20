package de.studienplaner.repository;

import de.studienplaner.model.StundenkontoKorrektur;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/** Korrekturen des Stundenkontos; die UI nutzt nur den JobService. */
public interface StundenkontoKorrekturRepository extends JpaRepository<StundenkontoKorrektur, Long> {

    List<StundenkontoKorrektur> findByJobId(Long jobId);

    Optional<StundenkontoKorrektur> findByJobIdAndJahrAndMonat(Long jobId, int jahr, int monat);

    void deleteByJobId(Long jobId);
}
