package de.studienplaner.repository;

import de.studienplaner.model.Bewerbung;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** Zugriff auf Bewerbung (Runde 15, Karriere); die Oberfläche nutzt nur die Services. */
public interface BewerbungRepository extends JpaRepository<Bewerbung, Long>, ProfilDaten {

    List<Bewerbung> findByStudiengangId(Long studiengangId);

    void deleteByStudiengangId(Long studiengangId);
}
