package de.studienplaner.repository;

import de.studienplaner.model.SchritteEintrag;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** Zugriff auf SchritteEintrag; die Oberfläche nutzt nur die Services. */
public interface SchritteEintragRepository extends JpaRepository<SchritteEintrag, Long>, ProfilDaten {

    List<SchritteEintrag> findByStudiengangId(Long studiengangId);

    void deleteByStudiengangId(Long studiengangId);
}
