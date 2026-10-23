package de.studienplaner.repository;

import de.studienplaner.model.Einstellung;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/** Gespeicherte Optionen je Profil; die Oberfläche nutzt nur den EinstellungService. */
public interface EinstellungRepository extends JpaRepository<Einstellung, Long> {

    List<Einstellung> findByStudiengangId(Long studiengangId);

    Optional<Einstellung> findByStudiengangIdAndSchluessel(Long studiengangId, String schluessel);

    void deleteByStudiengangId(Long studiengangId);
}
