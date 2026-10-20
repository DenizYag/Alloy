package de.studienplaner.repository;

import de.studienplaner.model.EinsatzAbweichung;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** Ausnahmen einzelner Tage einer Serie; die UI nutzt nur die Services. */
public interface EinsatzAbweichungRepository extends JpaRepository<EinsatzAbweichung, Long> {

    List<EinsatzAbweichung> findByEintragIdIn(Collection<Long> eintragIds);

    List<EinsatzAbweichung> findByEintragId(Long eintragId);

    Optional<EinsatzAbweichung> findByEintragIdAndDatum(Long eintragId, LocalDate datum);

    void deleteByEintragId(Long eintragId);
}
