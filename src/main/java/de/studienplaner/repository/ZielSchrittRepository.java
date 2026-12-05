package de.studienplaner.repository;

import de.studienplaner.model.ZielSchritt;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** Zugriff auf die Teilschritte der Ziele. */
public interface ZielSchrittRepository extends JpaRepository<ZielSchritt, Long>, ProfilDaten {

    List<ZielSchritt> findByStudiengangId(Long studiengangId);

    void deleteByZielId(Long zielId);

    void deleteByStudiengangId(Long studiengangId);
}
