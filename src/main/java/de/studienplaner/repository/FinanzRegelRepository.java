package de.studienplaner.repository;

import de.studienplaner.model.FinanzRegel;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** Zugriff auf die gelernten Kategorien; die Oberfläche nutzt nur die Services. */
public interface FinanzRegelRepository extends JpaRepository<FinanzRegel, Long>, ProfilDaten {

    List<FinanzRegel> findByStudiengangId(Long studiengangId);

    void deleteByStudiengangId(Long studiengangId);
}
