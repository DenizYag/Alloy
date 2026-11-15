package de.studienplaner.repository;

import de.studienplaner.model.KalenderArt;
import de.studienplaner.model.Kalendereintrag;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** Zugriff auf Kalendereinträge; die UI nutzt nur den KalenderService. */
public interface KalendereintragRepository extends JpaRepository<Kalendereintrag, Long> {

    List<Kalendereintrag> findByStudiengangId(Long studiengangId);

    List<Kalendereintrag> findByModulId(Long modulId);

    /** Einträge einer Art (der Arbeit liest die Arbeitstermine). */
    List<Kalendereintrag> findByStudiengangIdAndArt(Long studiengangId, KalenderArt art);

    /** Gibt es Termine, die zu diesem Job gehören? */
    boolean existsByJobId(Long jobId);

    List<Kalendereintrag> findByJobId(Long jobId);

    /** Die Lerneinheiten eines Lernplans. */
    List<Kalendereintrag> findByLernplanId(Long lernplanId);

    List<Kalendereintrag> findByMaterialplanId(Long materialplanId);

    /** Die Einträge, die der Kalender-Import (ICS) angelegt hat. */
    List<Kalendereintrag> findByStudiengangIdAndImportQuelleIsNotNull(Long studiengangId);
}
