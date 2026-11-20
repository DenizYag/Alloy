package de.studienplaner.repository;

import de.studienplaner.model.ImportProtokoll;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** Zugriff auf ImportProtokoll; die Oberfläche nutzt nur die Services. */
public interface ImportProtokollRepository extends JpaRepository<ImportProtokoll, Long>, ProfilDaten {

    List<ImportProtokoll> findByStudiengangIdOrderByZeitDescIdDesc(Long studiengangId);

    void deleteByStudiengangId(Long studiengangId);
}
