package de.studienplaner.repository;

import de.studienplaner.model.FinanzEintrag;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** Zugriff auf FinanzEintrag; die Oberfläche nutzt nur die Services. */
public interface FinanzEintragRepository extends JpaRepository<FinanzEintrag, Long>, ProfilDaten {

    List<FinanzEintrag> findByStudiengangId(Long studiengangId);

    void deleteByStudiengangId(Long studiengangId);
}
