package de.studienplaner.service;

import de.studienplaner.model.Abschluss;
import de.studienplaner.model.Modul;
import de.studienplaner.model.Modulbereich;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Studiengang;
import de.studienplaner.model.Versuch;
import de.studienplaner.model.Job;
import de.studienplaner.model.Kalendereintrag;
import de.studienplaner.repository.ArbeitStatusRepository;
import de.studienplaner.repository.AufgabeErledigtRepository;
import de.studienplaner.repository.EinsatzAbweichungRepository;
import de.studienplaner.repository.EinstellungRepository;
import de.studienplaner.repository.JobMonatStatusRepository;
import de.studienplaner.repository.JobRepository;
import de.studienplaner.repository.KalendereintragRepository;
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
    private final KalendereintragRepository kalenderRepository;
    private final JobRepository jobRepository;
    private final JobMonatStatusRepository monatStatusRepository;
    private final ArbeitStatusRepository arbeitStatusRepository;
    private final AufgabeErledigtRepository erledigtRepository;
    private final EinsatzAbweichungRepository abweichungRepository;
    private final EinstellungRepository einstellungRepository;
    private final de.studienplaner.repository.LernplanRepository lernplanRepository;
    private final de.studienplaner.repository.LernplanModulRepository lernplanModulRepository;
    private final de.studienplaner.repository.LernplanLernfreiRepository lernplanLernfreiRepository;
    private final de.studienplaner.repository.EntwurfRepository entwurfRepository;

    // Konstruktor-Injektion: Spring sieht die Parameter und übergibt die passenden Repositories.
    // "final" stellt sicher, dass sie danach nicht mehr ausgetauscht werden.
    public StudiengangService(StudiengangRepository repository,
                              ModulbereichRepository modulbereichRepository,
                              KalendereintragRepository kalenderRepository, JobRepository jobRepository,
                              JobMonatStatusRepository monatStatusRepository,
                              ArbeitStatusRepository arbeitStatusRepository,
                              AufgabeErledigtRepository erledigtRepository,
                              EinsatzAbweichungRepository abweichungRepository,
                              EinstellungRepository einstellungRepository,
                              de.studienplaner.repository.LernplanRepository lernplanRepository,
                              de.studienplaner.repository.LernplanModulRepository lernplanModulRepository,
                              de.studienplaner.repository.LernplanLernfreiRepository lernplanLernfreiRepository,
                              de.studienplaner.repository.EntwurfRepository entwurfRepository) {
        this.repository = repository;
        this.modulbereichRepository = modulbereichRepository;
        this.kalenderRepository = kalenderRepository;
        this.jobRepository = jobRepository;
        this.monatStatusRepository = monatStatusRepository;
        this.arbeitStatusRepository = arbeitStatusRepository;
        this.erledigtRepository = erledigtRepository;
        this.abweichungRepository = abweichungRepository;
        this.einstellungRepository = einstellungRepository;
        this.lernplanRepository = lernplanRepository;
        this.lernplanModulRepository = lernplanModulRepository;
        this.lernplanLernfreiRepository = lernplanLernfreiRepository;
        this.entwurfRepository = entwurfRepository;
    }

    /**
     * Prüft die Eingaben, legt einen Studiengang an und speichert ihn.
     *
     * @throws IllegalArgumentException mit deutscher Meldung, wenn eine Eingabe ungültig ist
     */
    public Studiengang profilAnlegen(String name, Abschluss abschluss, int aktuellesSemester,
                                     int gesamtCp, int regelstudienzeit, int erreichteCp,
                                     int erlaubteVersuche, Semesterlage ersteSemesterLage,
                                     String nutzerName) {
        // Erst alles prüfen, dann speichern: Ungültige Daten landen nie in der Datenbank.
        String bereinigterName = pruefen(name, abschluss, aktuellesSemester, gesamtCp,
                regelstudienzeit, erreichteCp, erlaubteVersuche, ersteSemesterLage);
        String bereinigterNutzerName = bereinigterNutzerName(nutzerName);

        Studiengang studiengang = new Studiengang(bereinigterName, gesamtCp, regelstudienzeit);
        studiengang.setAbschluss(abschluss);
        studiengang.setAktuellesSemester(aktuellesSemester);
        studiengang.setErreichteCp(erreichteCp);
        studiengang.setErlaubteVersuche(erlaubteVersuche);
        studiengang.setErsteSemesterLage(ersteSemesterLage);
        studiengang.setNutzerName(bereinigterNutzerName);

        // save() gibt das gespeicherte Objekt zurück, jetzt mit vergebener id.
        return repository.save(studiengang);
    }

    /** Legt ein Profil aus den Angaben des Formulars an (gleiche Prüfung wie oben). */
    public Studiengang profilAnlegen(ProfilEingabe e) {
        return profilAnlegen(e.name(), e.abschluss(), e.aktuellesSemester(), e.gesamtCp(), e.regelstudienzeit(), e.erreichteCp(),
                e.erlaubteVersuche(), e.ersteSemesterLage(), e.nutzerName());
    }

    /**
     * Prüft Angaben für ein neues Profil, ohne etwas zu speichern (der Import-Ablauf bestätigt sie vor dem Import).
     *
     * @throws IllegalArgumentException mit deutscher Meldung, wenn eine Angabe ungültig ist
     */
    public void profilPruefen(ProfilEingabe e) {
        pruefen(e.name(), e.abschluss(), e.aktuellesSemester(), e.gesamtCp(), e.regelstudienzeit(), e.erreichteCp(),
                e.erlaubteVersuche(), e.ersteSemesterLage());
    }

    /** Wie oben, ohne Nutzernamen (für Aufrufe, die keinen brauchen). */
    public Studiengang profilAnlegen(String name, Abschluss abschluss, int aktuellesSemester,
                                     int gesamtCp, int regelstudienzeit, int erreichteCp,
                                     int erlaubteVersuche, Semesterlage ersteSemesterLage) {
        return profilAnlegen(name, abschluss, aktuellesSemester, gesamtCp, regelstudienzeit, erreichteCp,
                erlaubteVersuche, ersteSemesterLage, null);
    }

    /**
     * Prüft die Eingaben und ändert ein vorhandenes Profil.
     * Zusätzlich zu den Regeln beim Anlegen darf die Gesamt-CP nicht unter die
     * Summe der Mindest-CP der Modulbereiche fallen, und eine geänderte Lage des
     * 1. Fachsemesters muss zu allen Versuchen von Nur-SoSe-/Nur-WiSe-Modulen passen.
     *
     * @throws IllegalArgumentException mit deutscher Meldung, wenn eine Eingabe ungültig ist
     */
    @Transactional
    public Studiengang profilAendern(Long studiengangId, String name, Abschluss abschluss,
                                     int aktuellesSemester, int gesamtCp, int regelstudienzeit,
                                     int erreichteCp, int erlaubteVersuche,
                                     Semesterlage ersteSemesterLage, String nutzerName) {
        Studiengang studiengang = profilLaden(studiengangId);

        String bereinigterName = pruefen(name, abschluss, aktuellesSemester, gesamtCp,
                regelstudienzeit, erreichteCp, erlaubteVersuche, ersteSemesterLage);
        String bereinigterNutzerName = bereinigterNutzerName(nutzerName);

        // Nur beim Ändern: Es gibt evtl. schon Modulbereiche mit Mindest-CP.
        // Wir fragen das Repository statt studiengang.getModulbereiche(): eine klare Abfrage,
        // unabhängig davon, ob die LAZY-Liste schon geladen ist.
        int geplanteMindestCp = modulbereichRepository.findByStudiengangId(studiengangId).stream()
                .mapToInt(Modulbereich::getMindestCp)
                .sum();
        if (gesamtCp < geplanteMindestCp) {
            throw new IllegalArgumentException(Leistungseinheit.text("Gesamt-{LP} (" + gesamtCp
                    + ") darf nicht kleiner sein als die geplanten nötigen {LP} (" + geplanteMindestCp + "). "
                    + "Senke zuerst die nötigen {LP} der Modulbereiche."));
        }
        // Nur wenn sich die Lage des 1. Fachsemesters wirklich ändert, die Versuche prüfen.
        if (ersteSemesterLage != studiengang.getErsteSemesterLage()) {
            pruefeLagenwechsel(studiengang, ersteSemesterLage);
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
        studiengang.setNutzerName(bereinigterNutzerName);

        return repository.save(studiengang);
    }

    /**
     * Ändert NUR das aktuelle Semester (z. B. per Planer), alle anderen Felder bleiben.
     * Gleiche Grenze wie beim Anlegen und Ändern (pruefeAktuellesSemester).
     *
     * @throws IllegalArgumentException bei ungültigem Semester oder unbekanntem Profil
     */
    @Transactional
    public Studiengang aktuellesSemesterSetzen(Long studiengangId, int semester) {
        Studiengang studiengang = profilLaden(studiengangId);
        pruefeAktuellesSemester(semester);
        studiengang.setAktuellesSemester(semester);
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
        // Kalendereinträge zuerst löschen (sie verweisen auf das Profil und ggf. auf Module), mit ihren Markierungen,
        // Status und Ausnahmen; danach die Job-Profile mit ihrem Monatsstatus.
        for (Kalendereintrag e : kalenderRepository.findByStudiengangId(studiengangId)) {
            erledigtRepository.deleteByEintragId(e.getId());
            arbeitStatusRepository.deleteByEintragId(e.getId());
            abweichungRepository.deleteByEintragId(e.getId());
            kalenderRepository.delete(e);
        }
        kalenderRepository.flush();
        for (Job job : jobRepository.findByStudiengangId(studiengangId)) {
            monatStatusRepository.deleteByJobId(job.getId());
            jobRepository.delete(job);
        }
        jobRepository.flush();
        // Die Lernpläne des Profils mit ihren Modulen (die Lerneinheiten sind schon als Kalendereinträge gelöscht).
        for (de.studienplaner.model.Lernplan plan : lernplanRepository.findByStudiengangIdOrderByIdAsc(studiengangId)) {
            lernplanModulRepository.deleteByLernplanId(plan.getId());
            lernplanLernfreiRepository.deleteByLernplanId(plan.getId());
            lernplanRepository.delete(plan);
        }
        // Die Optionen des Profils gehen mit (sie verweisen nur über die Profil-ID).
        einstellungRepository.deleteByStudiengangId(studiengangId);
        entwurfRepository.deleteByStudiengangId(studiengangId); // zwischengespeicherte Abläufe des Profils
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
            throw new IllegalArgumentException(Leistungseinheit.text("Die Gesamt-{LP} müssen mindestens 1 sein."));
        }
        if (regelstudienzeit < 1) {
            throw new IllegalArgumentException("Die Regelstudienzeit muss mindestens 1 Semester sein.");
        }
        pruefeAktuellesSemester(aktuellesSemester);
        if (erreichteCp < 0) {
            throw new IllegalArgumentException(Leistungseinheit.text("Die erreichten {LP} dürfen nicht negativ sein."));
        }
        if (erreichteCp > gesamtCp) {
            throw new IllegalArgumentException(Leistungseinheit.text(
                    "Die erreichten {LP} (" + erreichteCp + ") dürfen nicht größer sein als die Gesamt-{LP} ("
                            + gesamtCp + ")."));
        }
        if (erlaubteVersuche < 1) {
            throw new IllegalArgumentException("Es muss mindestens 1 Prüfungsversuch erlaubt sein.");
        }
        // Ein Semester ist entweder Winter oder Sommer, BEIDE ergibt hier keinen Sinn.
        if (ersteSemesterLage == null || ersteSemesterLage.istUneingeschraenkt()) {
            throw new IllegalArgumentException(
                    "Bitte angeben, ob das 1. Fachsemester ein Winter- oder Sommersemester ist.");
        }
        // strip() entfernt Leerzeichen am Anfang und Ende, z. B. aus " Informatik ".
        return name.strip();
    }

    /** Grenze für das aktuelle Semester; gemeinsam für Anlegen, Ändern und aktuellesSemesterSetzen. */
    private static void pruefeAktuellesSemester(int aktuellesSemester) {
        if (aktuellesSemester < 1) {
            throw new IllegalArgumentException("Das aktuelle Semester muss mindestens 1 sein.");
        }
    }

    /**
     * Optionaler Name für die Begrüßung im Menü: Leerzeichen am Rand weg, leer = null,
     * höchstens Studiengang.MAX_NUTZERNAME_LAENGE Zeichen.
     */
    private static String bereinigterNutzerName(String nutzerName) {
        if (nutzerName == null || nutzerName.isBlank()) {
            return null;
        }
        String name = nutzerName.strip();
        if (name.length() > Studiengang.MAX_NUTZERNAME_LAENGE) {
            throw new IllegalArgumentException("Der Name darf höchstens " + Studiengang.MAX_NUTZERNAME_LAENGE
                    + " Zeichen lang sein, hat aber " + name.length() + ".");
        }
        return name;
    }

    /**
     * Prüft, ob mit der neuen Lage des 1. Fachsemesters noch alle Versuche zu ihren
     * Modulen passen. Beispiel: Ein Nur-SoSe-Modul hat einen Versuch in Semester 2.
     * Startet das Studium jetzt im Sommer, wäre Semester 2 ein Wintersemester.
     * Läuft in der Transaktion von profilAendern, deshalb dürfen Module und Versuche
     * (beide LAZY) hier gelesen werden.
     */
    private static void pruefeLagenwechsel(Studiengang studiengang, Semesterlage neueLage) {
        for (Modul modul : studiengang.getModule()) {
            Semesterlage modulLage = modul.getSemesterTyp();
            if (modulLage.istUneingeschraenkt()) {
                continue; // passt in jedes Semester
            }
            for (Versuch versuch : modul.getVersuche()) {
                // Nachgetragene Versuche ohne Semester zählen nicht.
                if (versuch.getSemester() == null) {
                    continue;
                }
                Semesterlage neueSemesterlage = Studiengang.semesterlage(neueLage, versuch.getSemester());
                if (neueSemesterlage != modulLage) {
                    // Nur das erste gefundene Modul nennen, dann abbrechen.
                    throw new IllegalArgumentException("Die Lage des 1. Fachsemesters kann nicht geändert werden: '"
                            + modul.getName() + "' (nur " + modulLage.getKuerzel() + ") hat einen Versuch in Semester "
                            + versuch.getSemester() + ", das dann ein " + neueSemesterlage.getLangname() + " wäre. "
                            + "Verschiebe zuerst den Versuch in ein passendes Semester.");
                }
            }
        }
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
