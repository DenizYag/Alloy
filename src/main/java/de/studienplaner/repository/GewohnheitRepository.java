package de.studienplaner.repository;

import de.studienplaner.model.Gewohnheit;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** Runde 15: Zugriff auf Gewohnheit; die Oberfläche nutzt nur die Services. */
public interface GewohnheitRepository extends JpaRepository<Gewohnheit, Long>, ProfilDaten {

    List<Gewohnheit> findByStudiengangIdOrderByIdAsc(Long studiengangId);

    void deleteByStudiengangId(Long studiengangId);
}
