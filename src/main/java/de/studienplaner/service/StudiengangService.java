package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Modulbereich;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Studiengang;
import de.studienplaner.repository.ModulbereichRepository;
import de.studienplaner.repository.StudiengangRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Anlegen, Ändern und Abrufen von Studiengang-Profilen.
 * <p>
 * Die Oberfläche ruft nur diesen Service auf, nie direkt das Repository.
 * So stehen die Eingaberegeln an genau einer Stelle.
 */
@Service
public class StudiengangService {

    private final StudiengangRepository repository;
    private final ModulbereichRepository modulbereichRepository;

    // Konstruktor-Injektion: Spring sieht die Parameter und übergibt die passenden Repositories.
    // "final" stellt sicher, dass sie danach nicht mehr ausgetauscht werden.
    public StudiengangService(StudiengangRepository repository,
                              ModulbereichRepository modulbereichRepository) {
        this.repository = repository;
        this.modulbereichRepository = modulbereichRepository;
    }

    /**
     * Prüft die Eingaben, legt einen Studiengang an und speichert ihn.
     *
     * @throws IllegalArgumentException mit deutscher Meldung, wenn eine Eingabe ungültig ist
     */
    public Studiengang profilAnlegen(String name, Abschluss abschluss, int aktuellesSemester,
                                     int gesamtCp, int regelstudienzeit, int erreichteCp,
                                     int erlaubteVersuche, Semesterlage ersteSemesterLage) {
        // Erst alles prüfen, dann speichern: Ungültige Daten landen nie in der Datenbank.
        String bereinigterName = pruefen(name, abschluss, aktuellesSemester, gesamtCp,
                regelstudienzeit, erreichteCp, erlaubteVersuche, ersteSemesterLage);

        Studiengang studiengang = new Studiengang(bereinigterName, gesamtCp, regelstudienzeit);
        studiengang.setAbschluss(abschluss);
        studiengang.setAktuellesSemester(aktuellesSemester);
        studiengang.setErreichteCp(erreichteCp);
        studiengang.setErlaubteVersuche(erlaubteVersuche);
        studiengang.setErsteSemesterLage(ersteSemesterLage);

        // save() gibt das gespeicherte Objekt zurück, jetzt mit vergebener id.
        return repository.save(studiengang);
    }

    /**
     * Prüft die Eingaben und ändert ein vorhandenes Profil.
     * Zusätzlich zu den Regeln beim Anlegen darf die Gesamt-CP nicht unter die
     * Summe der Mindest-CP der Modulbereiche fallen.
     *
     * @throws IllegalArgumentException mit deutscher Meldung, wenn eine Eingabe ungültig ist
     */
    @Transactional
    public Studiengang profilAendern(Long studiengangId, String name, Abschluss abschluss,
                                     int aktuellesSemester, int gesamtCp, int regelstudienzeit,
                                     int erreichteCp, int erlaubteVersuche,
                                     Semesterlage ersteSemesterLage) {
        Studiengang studiengang = profilLaden(studiengangId);

        String bereinigterName = pruefen(name, abschluss, aktuellesSemester, gesamtCp,
                regelstudienzeit, erreichteCp, erlaubteVersuche, ersteSemesterLage);

        // Nur beim Ändern: Es gibt evtl. schon Modulbereiche mit Mindest-CP.
        // Wir fragen das Repository statt studiengang.getModulbereiche(): eine klare Abfrage,
        // unabhängig davon, ob die LAZY-Liste schon geladen ist.
        int geplanteMindestCp = modulbereichRepository.findByStudiengangId(studiengangId).stream()
                .mapToInt(Modulbereich::getMindestCp)
                .sum();
        if (gesamtCp < geplanteMindestCp) {
            throw new IllegalArgumentException("Gesamt-CP (" + gesamtCp
                    + ") darf nicht kleiner sein als die geplanten Mindest-CP (" + geplanteMindestCp + ").");
        }

        // --- Alles gültig: Werte übernehmen ---
        studiengang.setName(bereinigterName);
        studiengang.setAbschluss(abschluss);
        studiengang.setAktuellesSemester(aktuellesSemester);
        studiengang.setGesamtCp(gesamtCp);
        studiengang.setRegelstudienzeit(regelstudienzeit);
        studiengang.setErreichteCp(erreichteCp);
        // erlaubteVersuche ist nur der Standard für NEUE Module. Bestehende Module behalten
        // ihr maxVersuche, denn für sie galt beim Anlegen die damalige Regel
        // (und ihre Fehlversuche wurden danach gezählt).
        studiengang.setErlaubteVersuche(erlaubteVersuche);
        studiengang.setErsteSemesterLage(ersteSemesterLage);

        return repository.save(studiengang);
    }

    /**
     * Löscht ein Profil endgültig.
     * Modulbereiche und Module verschwinden mit, weil der Studiengang sie über
     * cascade = ALL und orphanRemoval "besitzt".
     *
     * @throws IllegalArgumentException wenn die Id fehlt oder unbekannt ist
     */
    @Transactional
    public void profilLoeschen(Long studiengangId) {
        Studiengang studiengang = profilLaden(studiengangId);
        repository.delete(studiengang);
    }

    /** Alle gespeicherten Studiengänge, alphabetisch nach Name. */
    public List<Studiengang> alleProfile() {
        // Sort.by("name") sortiert direkt in der Datenbank (ORDER BY name).
        return repository.findAll(Sort.by("name"));
    }

    /**
     * Gemeinsame Eingabeprüfung für Anlegen und Ändern.
     * Wirft bei der ersten Verletzung eine IllegalArgumentException und gibt
     * sonst den bereinigten Namen zurück.
     */
    private String pruefen(String name, Abschluss abschluss, int aktuellesSemester, int gesamtCp,
                           int regelstudienzeit, int erreichteCp, int erlaubteVersuche,
                           Semesterlage ersteSemesterLage) {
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
        // Ein Semester ist entweder Winter oder Sommer, BEIDE ergibt hier keinen Sinn.
        if (ersteSemesterLage == null || ersteSemesterLage == Semesterlage.BEIDE) {
            throw new IllegalArgumentException(
                    "Bitte angeben, ob das 1. Fachsemester ein Winter- oder Sommersemester ist.");
        }
        // strip() entfernt Leerzeichen am Anfang und Ende, z. B. aus " Informatik ".
        return name.strip();
    }

    /** Lädt das Profil oder meldet verständlich, dass es fehlt. */
    private Studiengang profilLaden(Long studiengangId) {
        if (studiengangId == null) {
            throw new IllegalArgumentException("Bitte zuerst ein Profil auswählen.");
        }
        // findById liefert ein Optional: entweder den Studiengang oder "nichts gefunden".
        return repository.findById(studiengangId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Das Profil mit der Id " + studiengangId + " wurde nicht gefunden."));
    }
}
