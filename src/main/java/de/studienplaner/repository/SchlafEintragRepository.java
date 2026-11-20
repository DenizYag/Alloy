package de.studienplaner.repository;

import de.studienplaner.model.SchlafEintrag;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** Zugriff auf SchlafEintrag; die Oberfläche nutzt nur die Services. */
public interface SchlafEintragRepository extends JpaRepository<SchlafEintrag, Long>, ProfilDaten {

    List<SchlafEintrag> findByStudiengangId(Long studiengangId);

    void deleteByStudiengangId(Long studiengangId);
}
