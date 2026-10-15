package de.studienplaner.repository;

import de.studienplaner.model.Kalendereintrag;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** Zugriff auf Kalendereinträge; die UI nutzt nur den KalenderService. */
public interface KalendereintragRepository extends JpaRepository<Kalendereintrag, Long> {

    List<Kalendereintrag> findByStudiengangId(Long studiengangId);

    List<Kalendereintrag> findByModulId(Long modulId);
}
