package de.studienplaner.repository;

import de.studienplaner.model.Reflexion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/** Runde 15: Zugriff auf die Tagesreflexion (gesundheitsnah: nur lokal). */
public interface ReflexionRepository extends JpaRepository<Reflexion, Long>, ProfilDaten {

    List<Reflexion> findByStudiengangId(Long studiengangId);

    Optional<Reflexion> findByStudiengangIdAndTag(Long studiengangId, LocalDate tag);

    void deleteByStudiengangId(Long studiengangId);
}
