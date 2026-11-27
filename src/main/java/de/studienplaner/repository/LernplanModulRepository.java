package de.studienplaner.repository;

import de.studienplaner.model.LernplanModul;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** Die Module eines Lernplans. */
public interface LernplanModulRepository extends JpaRepository<LernplanModul, Long> {

    List<LernplanModul> findByLernplanId(Long lernplanId);

    List<LernplanModul> findByLernplanIdIn(java.util.Collection<Long> lernplanIds);

    List<LernplanModul> findByModulId(Long modulId);

    List<LernplanModul> findByModulIdIn(java.util.Collection<Long> modulIds);

    void deleteByLernplanId(Long lernplanId);
}
