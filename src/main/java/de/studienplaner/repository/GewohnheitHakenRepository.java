package de.studienplaner.repository;

import de.studienplaner.model.GewohnheitHaken;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/** Runde 15: Zugriff auf die Haken der Gewohnheiten. */
public interface GewohnheitHakenRepository extends JpaRepository<GewohnheitHaken, Long>, ProfilDaten {

    List<GewohnheitHaken> findByStudiengangId(Long studiengangId);

    Optional<GewohnheitHaken> findByGewohnheitIdAndTag(Long gewohnheitId, LocalDate tag);

    void deleteByGewohnheitId(Long gewohnheitId);

    void deleteByStudiengangId(Long studiengangId);
}
