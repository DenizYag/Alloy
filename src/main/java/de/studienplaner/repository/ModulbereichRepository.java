package de.studienplaner.repository;

import de.studienplaner.model.Modulbereich;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * Zugriff auf die Tabelle MODULBEREICH.
 * <p>
 * Wie beim StudiengangRepository erzeugt Spring Data die Umsetzung selbst.
 */
public interface ModulbereichRepository extends JpaRepository<Modulbereich, Long> {

    // Spring liest den Methodennamen: "findBy" + "StudiengangId"
    // = alle Modulbereiche, deren Feld studiengang die übergebene id hat.
    List<Modulbereich> findByStudiengangId(Long studiengangId);

    // Wie oben, zusätzlich alphabetisch nach Name sortiert (ORDER BY name ASC).
    List<Modulbereich> findByStudiengangIdOrderByNameAsc(Long studiengangId);
}
