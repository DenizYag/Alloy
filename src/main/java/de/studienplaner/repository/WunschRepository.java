package de.studienplaner.repository;

import de.studienplaner.model.Wunsch;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** Runde 9: Zugriff auf die Wishlist; die Oberfläche nutzt nur den WunschService. */
public interface WunschRepository extends JpaRepository<Wunsch, Long>, ProfilDaten {

    List<Wunsch> findByStudiengangId(Long studiengangId);

    void deleteByStudiengangId(Long studiengangId);
}
