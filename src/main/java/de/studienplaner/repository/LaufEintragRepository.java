package de.studienplaner.repository;

import de.studienplaner.model.LaufEintrag;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** Zugriff auf LaufEintrag; die Oberfläche nutzt nur die Services. */
public interface LaufEintragRepository extends JpaRepository<LaufEintrag, Long>, ProfilDaten {

    List<LaufEintrag> findByStudiengangId(Long studiengangId);

    void deleteByStudiengangId(Long studiengangId);
}
