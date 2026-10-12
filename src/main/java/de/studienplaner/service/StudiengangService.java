package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Studiengang;
import de.studienplaner.repository.StudiengangRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Anlegen und Abrufen von Studiengang-Profilen.
 * <p>
 * Die Oberfläche ruft nur diesen Service auf, nie direkt das Repository.
 * So stehen die Eingaberegeln an genau einer Stelle.
 */
@Service
public class StudiengangService {

    private final StudiengangRepository repository;

    // Konstruktor-Injektion: Spring sieht den Parameter und übergibt das passende Repository.
    // "final" stellt sicher, dass es danach nicht mehr ausgetauscht wird.
    public StudiengangService(StudiengangRepository repository) {
        this.repository = repository;
    }

    /**
     * Prüft die Eingaben, legt einen Studiengang an und speichert ihn.
     *
     * @throws IllegalArgumentException mit deutscher Meldung, wenn eine Eingabe ungültig ist
     */
    public Studiengang profilAnlegen(String name, Abschluss abschluss, int aktuellesSemester,
                                     int gesamtCp, int regelstudienzeit, int erreichteCp,
                                     int erlaubteVersuche) {
        // Erst alles prüfen, dann speichern: Ungültige Daten landen nie in der Datenbank.
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Bitte einen Namen für den Studiengang angeben.");
        }
        if (abschluss == null) {
            throw new IllegalArgumentException("Bitte einen Abschluss wählen.");
        }
        if (gesamtCp < 1) {
            throw new IllegalArgumentException("Die Gesamt-CP müssen mindestens 1 sein.");
        }
        if (regelstudienzeit < 1) {
            throw new IllegalArgumentException("Die Regelstudienzeit muss mindestens 1 Semester sein.");
        }
        if (aktuellesSemester < 1) {
            throw new IllegalArgumentException("Das aktuelle Semester muss mindestens 1 sein.");
        }
        if (erreichteCp < 0) {
            throw new IllegalArgumentException("Die erreichten CP dürfen nicht negativ sein.");
        }
        if (erreichteCp > gesamtCp) {
            throw new IllegalArgumentException(
                    "Die erreichten CP (" + erreichteCp + ") dürfen nicht größer sein als die Gesamt-CP ("
                            + gesamtCp + ").");
        }
        if (erlaubteVersuche < 1) {
            throw new IllegalArgumentException("Es muss mindestens 1 Prüfungsversuch erlaubt sein.");
        }

        // strip() entfernt Leerzeichen am Anfang und Ende, z. B. aus " Informatik ".
        Studiengang studiengang = new Studiengang(name.strip(), gesamtCp, regelstudienzeit);
        studiengang.setAbschluss(abschluss);
        studiengang.setAktuellesSemester(aktuellesSemester);
        studiengang.setErreichteCp(erreichteCp);
        studiengang.setStandardFehlversuche(erlaubteVersuche);

        // save() gibt das gespeicherte Objekt zurück, jetzt mit vergebener id.
        return repository.save(studiengang);
    }

    /** Alle gespeicherten Studiengänge, alphabetisch nach Name. */
    public List<Studiengang> alleProfile() {
        // Sort.by("name") sortiert direkt in der Datenbank (ORDER BY name).
        return repository.findAll(Sort.by("name"));
    }
}
