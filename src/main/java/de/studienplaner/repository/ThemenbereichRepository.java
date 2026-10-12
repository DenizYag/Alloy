package de.studienplaner.repository;

import de.studienplaner.model.Themenbereich;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * Zugriff auf die Tabelle THEMENBEREICH.
 * <p>
 * Wie beim StudiengangRepository erzeugt Spring Data die Umsetzung selbst.
 */
public interface ThemenbereichRepository extends JpaRepository<Themenbereich, Long> {

    // Spring liest den Methodennamen: "findBy" + "StudiengangId"
    // = alle Themenbereiche, deren Feld studiengang die übergebene id hat.
    List<Themenbereich> findByStudiengangId(Long studiengangId);

    // Wie oben, zusätzlich alphabetisch nach Name sortiert (ORDER BY name ASC).
    List<Themenbereich> findByStudiengangIdOrderByNameAsc(Long studiengangId);
}
