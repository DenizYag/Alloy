package de.studienplaner.repository;

import de.studienplaner.model.MonatFertigSicherung;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/** Sicherungen der Sammelaktion "Fertig" einer Gehalt-Monatszeile; die UI nutzt nur den JobService. */
public interface MonatFertigSicherungRepository extends JpaRepository<MonatFertigSicherung, Long> {

    List<MonatFertigSicherung> findByJobIdAndJahrAndMonat(Long jobId, int jahr, int monat);

    Optional<MonatFertigSicherung> findByEintragIdAndVorkommenDatum(Long eintragId, LocalDate vorkommenDatum);

    void deleteByJobId(Long jobId);

    void deleteByEintragId(Long eintragId);
}
