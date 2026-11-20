package de.studienplaner.repository;

import de.studienplaner.model.FinanzPlan;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** Zugriff auf FinanzPlan; die Oberfläche nutzt nur die Services. */
public interface FinanzPlanRepository extends JpaRepository<FinanzPlan, Long>, ProfilDaten {

    List<FinanzPlan> findByStudiengangId(Long studiengangId);

    void deleteByStudiengangId(Long studiengangId);
}
