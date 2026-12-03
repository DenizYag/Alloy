package de.studienplaner.repository;

import de.studienplaner.model.Karteikarte;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** Runde 15 (9): Zugriff auf die Karteikarten; die Oberfläche nutzt nur den KarteikartenService. */
public interface KarteikarteRepository extends JpaRepository<Karteikarte, Long>, ProfilDaten {

    List<Karteikarte> findByStudiengangId(Long studiengangId);

    void deleteByStudiengangId(Long studiengangId);
}
