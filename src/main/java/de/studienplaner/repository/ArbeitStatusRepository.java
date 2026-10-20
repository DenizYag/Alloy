package de.studienplaner.repository;

import de.studienplaner.model.ArbeitStatusEintrag;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** Status einzelner Arbeitstermine; die UI nutzt nur den JobService. */
public interface ArbeitStatusRepository extends JpaRepository<ArbeitStatusEintrag, Long> {

    List<ArbeitStatusEintrag> findByEintragIdIn(Collection<Long> eintragIds);

    List<ArbeitStatusEintrag> findByEintragId(Long eintragId);

    Optional<ArbeitStatusEintrag> findByEintragIdAndVorkommenDatum(Long eintragId, LocalDate datum);

    void deleteByEintragId(Long eintragId);
}
