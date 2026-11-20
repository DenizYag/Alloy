package de.studienplaner.repository;

import de.studienplaner.model.Notiz;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** Zugriff auf Notiz; die Oberfläche nutzt nur die Services. */
public interface NotizRepository extends JpaRepository<Notiz, Long>, ProfilDaten {

    List<Notiz> findByStudiengangId(Long studiengangId);

    void deleteByStudiengangId(Long studiengangId);
}
