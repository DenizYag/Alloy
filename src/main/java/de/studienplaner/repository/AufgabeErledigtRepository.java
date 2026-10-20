package de.studienplaner.repository;

import de.studienplaner.model.AufgabeErledigt;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** Erledigt-Markierungen einzelner Vorkommen von Aufgaben und Fristen; die UI nutzt nur den KalenderService. */
public interface AufgabeErledigtRepository extends JpaRepository<AufgabeErledigt, Long> {

    List<AufgabeErledigt> findByEintragIdIn(Collection<Long> eintragIds);

    List<AufgabeErledigt> findByEintragId(Long eintragId);

    Optional<AufgabeErledigt> findByEintragIdAndVorkommenBeginn(Long eintragId, LocalDateTime beginn);

    void deleteByEintragId(Long eintragId);
}
