package de.studienplaner.repository;

import de.studienplaner.model.Materialplan;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/** Die Materialpläne der Module (höchstens einer je Modul). */
public interface MaterialplanRepository extends JpaRepository<Materialplan, Long>, ProfilDaten {

    Optional<Materialplan> findByModulId(Long modulId);

    List<Materialplan> findByStudiengangId(Long studiengangId);

    void deleteByStudiengangId(Long studiengangId);
}
