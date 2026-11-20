package de.studienplaner.repository;

import de.studienplaner.model.ToDo;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** Zugriff auf ToDo; die Oberfläche nutzt nur die Services. */
public interface ToDoRepository extends JpaRepository<ToDo, Long>, ProfilDaten {

    List<ToDo> findByStudiengangId(Long studiengangId);

    void deleteByStudiengangId(Long studiengangId);
}
