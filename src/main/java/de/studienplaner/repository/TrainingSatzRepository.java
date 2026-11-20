package de.studienplaner.repository;

import de.studienplaner.model.TrainingSatz;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** Zugriff auf TrainingSatz; die Oberfläche nutzt nur die Services. */
public interface TrainingSatzRepository extends JpaRepository<TrainingSatz, Long>, ProfilDaten {

    List<TrainingSatz> findByStudiengangId(Long studiengangId);

    void deleteByStudiengangId(Long studiengangId);
}
