package de.studienplaner.repository;

import de.studienplaner.model.WunschPreis;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** Runde 9: Preisverlauf der Wishlist. */
public interface WunschPreisRepository extends JpaRepository<WunschPreis, Long>, ProfilDaten {

    List<WunschPreis> findByWunschId(Long wunschId);

    void deleteByWunschId(Long wunschId);

    void deleteByStudiengangId(Long studiengangId);
}
