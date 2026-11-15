package de.studienplaner.repository;

import de.studienplaner.model.ImportRegel;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/** Gelernte Modul-Zuordnungen des Kalender-Imports je Profil; die Oberfläche nutzt nur den IcsImportService. */
public interface ImportRegelRepository extends JpaRepository<ImportRegel, Long> {
    List<ImportRegel> findByStudiengangId(Long studiengangId);

    Optional<ImportRegel> findByStudiengangIdAndQuelleAndArtAndSchluessel(Long studiengangId, String quelle, String art, String schluessel);

    long countByStudiengangId(Long studiengangId);

    void deleteByStudiengangId(Long studiengangId);
}
