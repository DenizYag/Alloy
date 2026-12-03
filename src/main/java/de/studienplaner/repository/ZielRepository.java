package de.studienplaner.repository;

import de.studienplaner.model.Ziel;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** Runde 15: Zugriff auf Ziel. */
public interface ZielRepository extends JpaRepository<Ziel, Long>, ProfilDaten {

    List<Ziel> findByStudiengangId(Long studiengangId);

    void deleteByStudiengangId(Long studiengangId);
}
