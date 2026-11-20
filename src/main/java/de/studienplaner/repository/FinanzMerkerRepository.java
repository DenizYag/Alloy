package de.studienplaner.repository;

import de.studienplaner.model.FinanzMerker;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** Zugriff auf die Finanz-Merker (Runde 8); die Oberfläche nutzt nur die Services. */
public interface FinanzMerkerRepository extends JpaRepository<FinanzMerker, Long>, ProfilDaten {

    List<FinanzMerker> findByStudiengangIdAndArt(Long studiengangId, String art);

    void deleteByStudiengangId(Long studiengangId);
}
