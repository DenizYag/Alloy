package de.studienplaner.repository;

import de.studienplaner.model.EssenEintrag;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** Zugriff auf EssenEintrag; die Oberfläche nutzt nur die Services. */
public interface EssenEintragRepository extends JpaRepository<EssenEintrag, Long>, ProfilDaten {

    List<EssenEintrag> findByStudiengangId(Long studiengangId);

    void deleteByStudiengangId(Long studiengangId);
}
