package de.studienplaner.repository;

import de.studienplaner.model.Entwurf;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** Die Entwürfe der Abläufe (höchstens einer je Profil und Art). */
public interface EntwurfRepository extends JpaRepository<Entwurf, Long> {

    List<Entwurf> findByStudiengangIdAndArt(Long studiengangId, String art);

    void deleteByStudiengangId(Long studiengangId);
}
