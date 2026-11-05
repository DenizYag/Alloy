package de.studienplaner.service;

import de.studienplaner.model.Studiengang;
import de.studienplaner.repository.ModulRepository;
import de.studienplaner.repository.StudiengangRepository;
import de.studienplaner.repository.VersuchRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.stream.Collectors;

/** Zählt, was in der Datenbank steht (Profile mit Nummern, Module, Versuche); Grundlage der Verlust-Warnung. */
@Service
@Transactional(readOnly = true)
public class DatenStandService {

    private final StudiengangRepository studiengangRepository;
    private final ModulRepository modulRepository;
    private final VersuchRepository versuchRepository;

    public DatenStandService(StudiengangRepository studiengangRepository, ModulRepository modulRepository,
                             VersuchRepository versuchRepository) {
        this.studiengangRepository = studiengangRepository;
        this.modulRepository = modulRepository;
        this.versuchRepository = versuchRepository;
    }

    public DatenStand aktuell() {
        var ids = studiengangRepository.findAll().stream().map(Studiengang::getId).collect(Collectors.toSet());
        return new DatenStand(ids.size(), (int) modulRepository.count(), (int) versuchRepository.count(), ids);
    }
}
