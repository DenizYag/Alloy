package de.studienplaner.repository;

import de.studienplaner.model.GewichtEintrag;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** Zugriff auf GewichtEintrag; die Oberfläche nutzt nur die Services. */
public interface GewichtEintragRepository extends JpaRepository<GewichtEintrag, Long>, ProfilDaten {

    List<GewichtEintrag> findByStudiengangId(Long studiengangId);

    void deleteByStudiengangId(Long studiengangId);
}
