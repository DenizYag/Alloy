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

import org.springframework.beans.factory.ObjectProvider;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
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
    /** Daten der Bereiche Produktivität und Leben (Block G, H): gehen mit dem Profil. */
    private final List<de.studienplaner.repository.ProfilDaten> zusatzdaten;
    private final Clock uhr;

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
                              de.studienplaner.repository.EntwurfRepository entwurfRepository,
                              de.studienplaner.repository.ImportRegelRepository importRegelRepository,
                              List<de.studienplaner.repository.ProfilDaten> zusatzdaten,
                              ObjectProvider<Clock> uhr) {
        // alle Tabellen, die „ProfilDaten“ sind (To-dos, Notizen, Lifestyle): gehen mit dem Profil; neue Tabellen kommen von selbst dazu
        this.zusatzdaten = List.copyOf(zusatzdaten);
        this.uhr = uhr.getIfAvailable(Clock::systemDefaultZone);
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
        this.importRegelRepository = importRegelRepository;
    }

    private final de.studienplaner.repository.ImportRegelRepository importRegelRepository;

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
        studiengang.setStudiumAngelegt(true); // Runde 9: nach der Prüfung oben hat das Profil ein Studium (auch beim ersten Anlegen)

        // save() gibt das gespeicherte Objekt zurück, jetzt mit vergebener id.
        return repository.save(studiengang);
    }

    /**
     * Runde 9: ein Profil ohne Studium (Onboarding). Pflicht ist nur der Name der Person; das Studium legt man später auf der Seite
     * „Studiengang“ an ({@link #studiumAngelegt}).
     */
    @Transactional
    public Studiengang profilOhneStudium(String nutzerName, Integer avatarFarbe) {
        String name = bereinigterNutzerName(nutzerName);
        if (name == null) {
            throw new IllegalArgumentException(Sprache.t("Gib deinen Namen ein.", "Enter your name."));
        }
        // Runde 10: 1 statt 0, weil ältere Datenbanken CHECK-Regeln aus @Min(1) haben; „kein Studium“ sagt allein studium_angelegt
        Studiengang s = new Studiengang("", 1, 1);
        s.setStudiumAngelegt(false);
        s.setNutzerName(name);
        s.setAvatarFarbe(avatarFarbe);
        return repository.save(s);
    }

    /**
     * Runde 10 (Prüfung 22.11.): die Zahlen des Studiums aus Einstellungen › Stammdaten › Studium (statt der Seite „Studiengang“). Mit
     * Gesamt-Punkten und Regelstudienzeit ist das Studium angelegt; alles leer ändert nichts. Das Semester folgt dem Studienbeginn.
     */
    @Transactional
    public Studiengang studienzahlenSetzen(Long studiengangId, Integer gesamtCp, Integer regelstudienzeit, Integer erreichteCp,
                                           Integer erlaubteVersuche) {
        Studiengang s = profilLaden(studiengangId);
        if (gesamtCp == null && regelstudienzeit == null && erreichteCp == null && erlaubteVersuche == null) {
            return s;
        }
        if (gesamtCp == null || regelstudienzeit == null) {
            throw new IllegalArgumentException(Leistungseinheit.text(Sprache.t("Für das Studium brauchst du Gesamt-{LP} und Regelstudienzeit.", "For your studies you need total {LP} and the standard period of study.")));
        }
        int erreicht = erreichteCp == null ? 0 : erreichteCp;
        int versuche = erlaubteVersuche == null ? s.getErlaubteVersuche() : erlaubteVersuche;
        if (s.getName() == null || s.getName().isBlank()) {
            throw new IllegalArgumentException(Sprache.t("Bitte einen Namen für den Studiengang angeben.", "Please enter a name for the degree program."));
        }
        if (gesamtCp < 1 || gesamtCp > 1000) {
            throw new IllegalArgumentException(Leistungseinheit.text(Sprache.t("Die Gesamt-{LP} liegen zwischen 1 und 1000.", "The total {LP} are between 1 and 1000.")));
        }
        if (regelstudienzeit < 1 || regelstudienzeit > Studienverlauf.MAX_SEMESTER) {
            throw new IllegalArgumentException(Sprache.englisch() ? "The standard period of study is between 1 and " + Studienverlauf.MAX_SEMESTER + " semesters."
                    : "Die Regelstudienzeit liegt zwischen 1 und " + Studienverlauf.MAX_SEMESTER + " Semestern.");
        }
        if (erreicht < 0 || erreicht > gesamtCp) {
            throw new IllegalArgumentException(Leistungseinheit.text(Sprache.t("Die schon erreichten {LP} liegen zwischen 0 und den Gesamt-{LP}.", "The {LP} already earned are between 0 and the total {LP}.")));
        }
        if (versuche < 1 || versuche > 10) {
            throw new IllegalArgumentException(Sprache.t("Prüfungsversuche: 1 bis 10.", "Exam attempts: 1 to 10."));
        }
        s.setGesamtCp(gesamtCp);
        s.setRegelstudienzeit(regelstudienzeit);
        s.setErreichteCp(erreicht);
        s.setErlaubteVersuche(versuche);
        s.setStudiumAngelegt(true);
        return repository.save(s);
    }

    /**
     * Runde 9 (6b): Name der Person und Studien-Angaben aus dem Reiter „Stammdaten“ (Bezeichnung, Abschluss, Hochschule, Studienbeginn,
     * angerechnete Fachsemester). Sie bleiben im Datensatz des Studiengangs (nichts verschoben). Mit angelegtem Studium braucht es eine
     * Bezeichnung; ohne Studium darf sie leer sein.
     */
    @Transactional
    public Studiengang studienangabenSetzen(Long studiengangId, String nutzerName, String bezeichnung, Abschluss abschluss, String hochschule,
                                            String studienbeginn, Integer angerechneteFachsemester) {
        Studiengang s = profilLaden(studiengangId);
        String person = bereinigterNutzerName(nutzerName);
        if (person == null) {
            throw new IllegalArgumentException(Sprache.t("Gib deinen Namen ein.", "Enter your name."));
        }
        String name = bezeichnung == null ? "" : bezeichnung.strip();
        if (s.isStudiumAngelegt() && name.isEmpty()) {
            throw new IllegalArgumentException(Sprache.t("Bitte einen Namen für den Studiengang angeben.", "Please enter a name for the degree program."));
        }
        if (name.length() > 100) {
            throw new IllegalArgumentException(Sprache.t("Der Name des Studiengangs ist zu lang (höchstens 100 Zeichen).", "The name of the degree program is too long (at most 100 characters)."));
        }
        pruefeDetails(hochschule, studienbeginn, angerechneteFachsemester, s.getWunschNote(), s.getAvatarFarbe());
        s.setNutzerName(person);
        s.setName(name);
        if (abschluss != null) {
            s.setAbschluss(abschluss);
        }
        repository.save(s);
        return profilDetailsSetzen(studiengangId, hochschule, studienbeginn, angerechneteFachsemester, s.getWunschNote(), s.getAvatarFarbe());
    }

    /**
     * Runde 9 (6c): „Profil bearbeiten“: Name, Profilfarbe und Profilbild (aufbereitetes PNG oder null = keins). Studium bleibt, wie es ist.
     */
    @Transactional
    public Studiengang profilSetzen(Long studiengangId, String nutzerName, Integer avatarFarbe, byte[] profilbild) {
        Studiengang s = profilLaden(studiengangId);
        String person = bereinigterNutzerName(nutzerName);
        if (person == null) {
            throw new IllegalArgumentException(Sprache.t("Gib deinen Namen ein.", "Enter your name."));
        }
        pruefeDetails(s.getHochschule(), s.getStudienbeginn(), s.getAngerechneteFachsemester(), s.getWunschNote(), avatarFarbe);
        s.setNutzerName(person);
        s.setAvatarFarbe(avatarFarbe);
        s.setProfilbild(profilbild);
        return repository.save(s);
    }

    /** Runde 9: Hat das Profil ein Studium? Ohne Studium zeigen die Seiten von Studium und Lernen „Studium noch nicht angelegt“. */
    @Transactional(readOnly = true)
    public boolean studiumAngelegt(Long studiengangId) {
        return repository.findById(studiengangId).map(Studiengang::isStudiumAngelegt).orElse(true);
    }

    /** Legt ein Profil aus den Angaben des Formulars an (gleiche Prüfung wie oben). */
    @Transactional
    public Studiengang profilAnlegen(ProfilEingabe e) {
        pruefeNamePflicht(e);
        // Neue Felder vorab prüfen: ein ungültiger Wert legt kein halbes Profil an.
        if (e.hatDetails()) {
            pruefeDetails(e.hochschule(), e.studienbeginn(), e.angerechneteFachsemester(), e.wunschNote(), e.avatarFarbe());
        }
        Studiengang angelegt = profilAnlegen(e.name(), e.abschluss(), e.aktuellesSemester(), e.gesamtCp(), e.regelstudienzeit(),
                e.erreichteCp(), e.erlaubteVersuche(), e.ersteSemesterLage(), e.nutzerName());
        return e.hatDetails()
                ? profilDetailsSetzen(angelegt.getId(), e.hochschule(), e.studienbeginn(), e.angerechneteFachsemester(),
                        e.wunschNote(), e.avatarFarbe())
                : angelegt;
    }

    /**
     * Ändert ein Profil samt der persönlichen Angaben in EINER Transaktion: Scheitert eines von beiden (z. B. ein Wert der Angaben
     * ist ungültig), bleibt das Profil unverändert. Die Akzentfarbe kommt aus der Eingabe (der Aufrufer reicht die gespeicherte durch).
     */
    @Transactional
    public Studiengang profilAendern(Long studiengangId, ProfilEingabe e) {
        pruefeNamePflicht(e);
        profilAendern(studiengangId, e.name(), e.abschluss(), e.aktuellesSemester(), e.gesamtCp(), e.regelstudienzeit(),
                e.erreichteCp(), e.erlaubteVersuche(), e.ersteSemesterLage(), e.nutzerName());
        return profilDetailsSetzen(studiengangId, e.hochschule(), e.studienbeginn(), e.angerechneteFachsemester(), e.wunschNote(),
                e.avatarFarbe());
    }

    /**
     * Was beim Speichern mit der neuen Lage des 1. Fachsemesters mit den Versuchen passiert (ändert nichts): nichts (leerer Plan),
     * Versuche, die rücken, Anerkannt oder Semester fehlt bekommen, oder ein Fehler (ein geplanter Versuch lässt sich nicht
     * verschieben). Das Formular zeigt bei einem nicht leeren Plan den Dialog und ruft dann {@link #profilAendernMitVerschieben}.
     *
     * @param neuesAktuellesSemester das aktuelle Semester, wie es nach dem Speichern gelten soll (für den neuen Semesternamen)
     */
    @Transactional(readOnly = true)
    public LagenVerschiebung.Plan lagenwechselPlan(Long studiengangId, Semesterlage neueLage, int neuesAktuellesSemester) {
        Studiengang s = profilLaden(studiengangId);
        if (neueLage == s.getErsteSemesterLage()) {
            return LagenVerschiebung.Plan.LEER;
        }
        return LagenVerschiebung.planen(s.getModule(), neueLage, s.getAktuellesSemester(), neuesAktuellesSemester, heute());
    }

    /**
     * Wie {@link #profilAendern(Long, ProfilEingabe)}, ändert aber vorher die Versuche, die zur neuen Lage nicht mehr passen (Plan:
     * {@link #lagenwechselPlan}): Sie rücken, werden Anerkannt oder bekommen Semester fehlt; das Datum eines verschobenen geplanten
     * Versuchs fällt weg. Alles in EINER Transaktion: Scheitert irgendein Schritt, bleibt alles wie es war.
     *
     * @throws IllegalArgumentException bei einem Fehler im Plan oder wenn das Profil abgelehnt wird
     */
    @Transactional
    public Studiengang profilAendernMitVerschieben(Long studiengangId, ProfilEingabe e) {
        Studiengang s = profilLaden(studiengangId);
        if (e.ersteSemesterLage() != s.getErsteSemesterLage()) {
            LagenVerschiebung.Plan plan = LagenVerschiebung.planen(s.getModule(), e.ersteSemesterLage(), s.getAktuellesSemester(),
                    e.aktuellesSemester(), heute());
            if (plan.fehler() != null) {
                throw new IllegalArgumentException(plan.fehler());
            }
            for (LagenVerschiebung.Eintrag eintrag : plan.eintraege()) {
                Versuch versuch = s.getModule().stream().flatMap(m -> m.getVersuche().stream())
                        .filter(v -> eintrag.versuchId().equals(v.getId())).findFirst().orElseThrow();
                if (eintrag.art() != LagenVerschiebung.Art.RUECKT) { // Anerkannt oder fehlt: der Versuch behält sein Ergebnis
                    versuch.setSemester(null);
                    versuch.setTerminNr(null);
                    versuch.setAenderungsvermerk(LagenText.vermerkOhneSemester(eintrag.von()));
                    continue;
                }
                versuch.setSemester(eintrag.nach());
                versuch.setTerminNr(eintrag.termin() == 2 ? 2 : null);
                versuch.setAenderungsvermerk(eintrag.nach() == eintrag.von() ? LagenText.vermerkTermin(eintrag.terminAlt(), eintrag.termin())
                        : LagenText.vermerk(eintrag.von(), eintrag.nach()));
                if (eintrag.datumFaelltWeg()) {
                    versuch.setPruefungsdatum(null);
                    versuch.setPruefungsuhrzeit(null);
                }
            }
        }
        return profilAendern(studiengangId, e);
    }

    // ---------- Persönliche Angaben und Studienverlauf (A2.1b) ----------

    /** Heute laut Uhr (ohne Uhr im Test: Systemzeit). */
    public LocalDate heute() {
        return LocalDate.now(uhr);
    }

    /**
     * Setzt die persönlichen Angaben eines Profils: Hochschule, Studienbeginn ("2024W"/"2025S"), angerechnete Fachsemester,
     * Wunschnote (eine der zehn Stufen) und Akzentfarbe (0 bis 5). Leer (null oder nur Leerzeichen) heißt "nicht angegeben";
     * ein Studienbeginn in der Zukunft wird gespeichert, aber wie leer behandelt. Danach läuft der Write-Through
     * ({@link #studienverlaufNachfuehren}).
     *
     * @throws IllegalArgumentException mit Klartext bei einem ungültigen Wert (dann ändert sich nichts)
     */
    @Transactional
    public Studiengang profilDetailsSetzen(Long studiengangId, String hochschule, String studienbeginn,
                                           Integer angerechneteFachsemester, BigDecimal wunschNote, Integer avatarFarbe) {
        return profilDetailsSetzen(studiengangId, hochschule, studienbeginn, angerechneteFachsemester, wunschNote, avatarFarbe,
                heute());
    }

    /** Wie oben, mit {@code heute} als Parameter (Tests). */
    @Transactional
    public Studiengang profilDetailsSetzen(Long studiengangId, String hochschule, String studienbeginn,
                                           Integer angerechneteFachsemester, BigDecimal wunschNote, Integer avatarFarbe,
                                           LocalDate heute) {
        Studiengang studiengang = profilLaden(studiengangId);
        pruefeDetails(hochschule, studienbeginn, angerechneteFachsemester, wunschNote, avatarFarbe);
        studiengang.setHochschule(leerZuNull(hochschule));
        studiengang.setStudienbeginn(leerZuNull(studienbeginn));
        studiengang.setAngerechneteFachsemester(angerechneteFachsemester);
        studiengang.setWunschNote(wunschNote == null ? null : wunschNote.setScale(1, java.math.RoundingMode.UNNECESSARY));
        studiengang.setAvatarFarbe(avatarFarbe);
        studienverlaufNachfuehren(studiengang, heute);
        return repository.save(studiengang);
    }

    private static void pruefeDetails(String hochschule, String studienbeginn, Integer angerechnet, BigDecimal wunschNote,
                                      Integer avatarFarbe) {
        String schule = leerZuNull(hochschule);
        if (schule != null && schule.length() > Studiengang.MAX_HOCHSCHULE_LAENGE) {
            throw new IllegalArgumentException(Sprache.englisch()
                    ? "The university may have at most " + Studiengang.MAX_HOCHSCHULE_LAENGE + " characters, but has " + schule.length() + "."
                    : "Die Hochschule darf höchstens " + Studiengang.MAX_HOCHSCHULE_LAENGE
                    + " Zeichen lang sein, hat aber " + schule.length() + ".");
        }
        String beginn = leerZuNull(studienbeginn);
        if (beginn != null && Studienverlauf.beginn(beginn) == null) {
            throw new IllegalArgumentException(Sprache.t("Bitte einen Studienbeginn aus der Liste wählen.", "Please choose a start of studies from the list."));
        }
        if (angerechnet != null && (angerechnet < 0 || angerechnet > Studienverlauf.MAX_SEMESTER)) {
            throw new IllegalArgumentException(Sprache.englisch()
                    ? "The credited subject semesters must be between 0 and " + Studienverlauf.MAX_SEMESTER + "."
                    : "Die angerechneten Fachsemester müssen zwischen 0 und " + Studienverlauf.MAX_SEMESTER + " liegen.");
        }
        if (wunschNote != null && stufeOderNull(wunschNote) == null) {
            throw new IllegalArgumentException(Sprache.t("Bitte als Wunschnote eine der Notenstufen von 1,0 bis 4,0 wählen.", "Please choose a target grade from the grade steps 1.0 to 4.0."));
        }
        if (avatarFarbe != null && (avatarFarbe < 0 || avatarFarbe >= Studiengang.AVATAR_FARBEN)) {
            throw new IllegalArgumentException(Sprache.t("Bitte eine der Farben aus der Liste wählen.", "Please choose one of the colors from the list."));
        }
    }

    /** Die Notenstufe, die dem Wert entspricht (1,7 gleich 1.70), sonst null. */
    /** Die Notenstufe, auf der {@code wert} liegt, sonst null (auch für die Prognose). */
    static BigDecimal stufeOderNull(BigDecimal wert) {
        return Notenrechnung.stufen().stream().filter(s -> s.compareTo(wert) == 0).findFirst().orElse(null);
    }

    private static String leerZuNull(String text) {
        return text == null || text.isBlank() ? null : text.strip();
    }

    /**
     * Die Wunschnote des Profils für die Prognose (Startwert der Zielnote): die Stufe aus
     * {@link Notenrechnung#stufen()}, oder null, wenn keine gesetzt ist oder der gespeicherte Wert auf keiner Stufe liegt.
     */
    @Transactional(readOnly = true)
    public BigDecimal wunschNote(Long studiengangId) {
        BigDecimal wert = profilLaden(studiengangId).getWunschNote();
        return wert == null ? null : stufeOderNull(wert);
    }

    /**
     * Setzt für ein Profil mit (erreichtem) Studienbeginn das aktuelle Fachsemester aus {@link Studienverlauf#fachsemester} und
     * die Lage des 1. Fachsemesters aus dem heutigen Datum. Ohne Studienbeginn, bei unlesbarem oder zukünftigem Beginn bleibt
     * alles wie es ist. Speichert nur bei einer Änderung; true, wenn etwas geändert wurde.
     */
    boolean studienverlaufNachfuehren(Studiengang s, LocalDate heute) {
        Integer fachsemester = Studienverlauf.fachsemester(s.getStudienbeginn(), s.getAngerechneteFachsemester(), heute);
        if (fachsemester == null) {
            return false;
        }
        Semesterlage lage = Studienverlauf.lageErstesSemester(fachsemester, heute);
        if (s.getAktuellesSemester() == fachsemester && s.getErsteSemesterLage() == lage) {
            return false;
        }
        s.setAktuellesSemester(fachsemester);
        s.setErsteSemesterLage(lage);
        return true;
    }

    /**
     * P2: Hinweis „Ein neues Semester hat begonnen. Aktuelles Semester auf n erhöhen?“ für ein Profil ohne (erreichten) Studienbeginn,
     * dessen gespeichertes aktuelles Semester nicht mehr im heutigen Halbjahr liegt; leer, wenn alles passt. Mit Studienbeginn führt
     * {@link #studienverlaufNachfuehren} das Semester selbst nach. Erhöhen: {@link #aktuellesSemesterSetzen}.
     */
    @Transactional(readOnly = true)
    public java.util.Optional<String> semesterHinweis(Long studiengangId) {
        Studiengang s = profilLaden(studiengangId);
        LocalDate heute = heute();
        int aktuell = Math.max(1, s.getAktuellesSemester());
        if (!s.isStudiumAngelegt() || aktuell >= Studienverlauf.MAX_SEMESTER
                || Studienverlauf.fachsemester(s.getStudienbeginn(), s.getAngerechneteFachsemester(), heute) != null) {
            return java.util.Optional.empty();
        }
        // shortcut: gespeichert ist nur die Lage zum aktuellen Semester, kein Datum; ein ganzes Jahr ohne Pflege fällt nicht auf.
        // Upgrade: das Halbjahr beim Setzen des Semesters mitspeichern (neue Spalte), wenn das stört.
        boolean passt = Studiengang.semesterlage(s.getErsteSemesterLage(), aktuell) == Studienverlauf.lageHeute(heute);
        return passt ? java.util.Optional.empty() : java.util.Optional.of(ProfilText.neuesSemester(aktuell + 1));
    }

    /**
     * Runde 13 (P4): alles für die Box „Dieses Semester“ im Menü: Name des aktuellen Semesters, die Module mit Versuch darin
     * ({@link ModulService#imSemester}, ohne bestandene) mit Bereich und frühestem geplanten Prüfungstermin, dazu der {@link #semesterHinweis}.
     */
    @Transactional(readOnly = true)
    public DiesesSemester diesesSemester(Long studiengangId) {
        Studiengang s = profilLaden(studiengangId);
        LocalDate heute = heute();
        int aktuell = Math.max(1, s.getAktuellesSemester());
        record Eintrag(LocalDate datum, DiesesSemester.ModulTermin modul) { }
        // Runde 13c: Kürzel wie überall (eindeutig über alle Module des Profils)
        java.util.Map<Long, String> kuerzel = ModulKuerzel.anzeigeNamen(s.getModule().stream()
                .map(m -> ModulService.kuerzelQuelle(m.getId(), m.getName(), m.getKuerzel(), ModulInfo.von(m))).toList());
        List<DiesesSemester.ModulTermin> module = s.getModule().stream()
                .filter(m -> m.getStatus() != de.studienplaner.model.ModulStatus.BESTANDEN && ModulService.imSemester(m, aktuell))
                .map(m -> {
                    LocalDate datum = m.getVersuche().stream()
                            .filter(v -> v.getErgebnis() == de.studienplaner.model.Versuchsergebnis.GEPLANT && v.getSemester() != null
                                    && v.getSemester() == aktuell && v.getPruefungsdatum() != null)
                            .map(Versuch::getPruefungsdatum).min(java.util.Comparator.naturalOrder()).orElse(null);
                    Modulbereich b = m.getModulbereich();
                    return new Eintrag(datum, new DiesesSemester.ModulTermin(m.getId(), m.getName(), kuerzel.getOrDefault(m.getId(), m.getName()),
                            b == null ? null : b.getName(), b == null ? null : BereichsFarbe.wirksam(b).name(),
                            datum == null ? null : SemesterBoxText.tag(datum), datum == null ? null : SemesterBoxText.rest(datum, heute),
                            datum != null && DiesesSemester.bald(java.time.temporal.ChronoUnit.DAYS.between(heute, datum))));
                })
                .sorted(java.util.Comparator.comparing(Eintrag::datum, java.util.Comparator.nullsLast(java.util.Comparator.<LocalDate>naturalOrder()))
                        .thenComparing(e -> e.modul().name(), String.CASE_INSENSITIVE_ORDER))
                .map(Eintrag::modul).toList();
        return new DiesesSemester(aktuell, SemesterName.name(aktuell, aktuell, heute), module, semesterHinweis(studiengangId));
    }

    /**
     * "Aktuelles Semester ändern" bei gesetztem Studienbeginn: Der Studienbeginn wird geleert, das gewählte Semester gilt
     * (wie vor dem Studienbeginn-Feld); die Lage des 1. Fachsemesters folgt dem heutigen Datum. Die angerechneten
     * Fachsemester bleiben stehen.
     *
     * @throws IllegalArgumentException bei Semester unter 1 oder unbekanntem Profil
     */
    @Transactional
    public Studiengang studienbeginnZuruecksetzen(Long studiengangId, int semester) {
        return studienbeginnZuruecksetzen(studiengangId, semester, heute());
    }

    /** Wie oben, mit {@code heute} als Parameter (Tests). */
    @Transactional
    public Studiengang studienbeginnZuruecksetzen(Long studiengangId, int semester, LocalDate heute) {
        Studiengang studiengang = profilLaden(studiengangId);
        pruefeAktuellesSemester(semester);
        studiengang.setStudienbeginn(null);
        studiengang.setAktuellesSemester(semester);
        studiengang.setErsteSemesterLage(Studienverlauf.lageErstesSemester(semester, heute));
        return repository.save(studiengang);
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
            throw new IllegalArgumentException(Leistungseinheit.text(Sprache.englisch()
                    ? "Total {LP} (" + gesamtCp + ") must not be smaller than the planned required {LP} (" + geplanteMindestCp + "). "
                            + "Lower the required {LP} of the module areas first."
                    : "Gesamt-{LP} (" + gesamtCp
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
        studiengang.setStudiumAngelegt(true); // Runde 9: so wird das Studium angelegt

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
        if (studiengang.getStudienbeginn() == null) {
            // Wer das Semester setzt, ist JETZT darin: die Lage des 1. Semesters folgt dem Datum (sonst falscher semesterHinweis)
            studiengang.setErsteSemesterLage(Studienverlauf.lageErstesSemester(semester, heute()));
        }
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
        importRegelRepository.deleteByStudiengangId(studiengangId); // gelernte Zuordnungen des Kalender-Imports
        // To-dos, Notizen, Gewicht, Schlaf, Training, Finanzen des Profils (Block G, H)
        zusatzdatenLoeschen(studiengangId);
        repository.delete(studiengang);
    }

    /**
     * Alle gespeicherten Studiengänge, alphabetisch nach Name. Beim Laden läuft für Profile mit Studienbeginn der Write-Through
     * ({@link #studienverlaufNachfuehren}); alle anderen bleiben unverändert.
     */
    @Transactional
    public List<Studiengang> alleProfile() {
        return alleProfile(heute());
    }

    /** Wie oben, mit {@code heute} als Parameter (Tests). */
    @Transactional
    public List<Studiengang> alleProfile(LocalDate heute) {
        // Sort.by("name") sortiert direkt in der Datenbank (ORDER BY name).
        List<Studiengang> alle = repository.findAll(Sort.by("name"));
        for (Studiengang s : alle) {
            if (studienverlaufNachfuehren(s, heute)) {
                repository.save(s);
            }
        }
        return alle;
    }

    /**
     * Beim Laden der Profile: Welche Module eines Profils mit Studienbeginn passen mit ihren Versuchen nicht zur Lage des 1. Fachsemesters
     * ({@link LagenVerschiebung#unpassendeModule})? Nur für eine Warnung (Name und Lage, z. B. „Mathe (nur WiSe)“): Es wird nichts verschoben
     * oder geändert. Leer ohne Studienbeginn.
     */
    @Transactional(readOnly = true)
    public List<String> moduleOhneLagenpassung(Long studiengangId) {
        Studiengang s = profilLaden(studiengangId);
        if (s.getStudienbeginn() == null || s.getStudienbeginn().isBlank()) {
            return List.of();
        }
        return LagenVerschiebung.unpassendeModule(s.getModule(), s.getErsteSemesterLage()).stream()
                .map(m -> LagenText.modulMitLage(m.getName(), m.getSemesterTyp())).toList();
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
            throw new IllegalArgumentException(Sprache.t("Bitte einen Namen für den Studiengang angeben.", "Please enter a name for the degree program."));
        }
        if (abschluss == null) {
            throw new IllegalArgumentException(Sprache.t("Bitte einen Abschluss wählen.", "Please choose a degree."));
        }
        if (gesamtCp < 1) {
            throw new IllegalArgumentException(Leistungseinheit.text(Sprache.t("Die Gesamt-{LP} müssen mindestens 1 sein.", "The total {LP} must be at least 1.")));
        }
        if (regelstudienzeit < 1) {
            throw new IllegalArgumentException(Sprache.t("Die Regelstudienzeit muss mindestens 1 Semester sein.", "The standard period of study must be at least 1 semester."));
        }
        pruefeAktuellesSemester(aktuellesSemester);
        if (erreichteCp < 0) {
            throw new IllegalArgumentException(Leistungseinheit.text(Sprache.t("Die erreichten {LP} dürfen nicht negativ sein.", "The earned {LP} must not be negative.")));
        }
        if (erreichteCp > gesamtCp) {
            throw new IllegalArgumentException(Leistungseinheit.text(Sprache.englisch()
                    ? "The earned {LP} (" + erreichteCp + ") must not exceed the total {LP} (" + gesamtCp + ")."
                    : "Die erreichten {LP} (" + erreichteCp + ") dürfen nicht größer sein als die Gesamt-{LP} ("
                            + gesamtCp + ")."));
        }
        if (erlaubteVersuche < 1) {
            throw new IllegalArgumentException(Sprache.t("Es muss mindestens 1 Prüfungsversuch erlaubt sein.", "At least 1 exam attempt must be allowed."));
        }
        // Ein Semester ist entweder Winter oder Sommer, BEIDE ergibt hier keinen Sinn.
        if (ersteSemesterLage == null || ersteSemesterLage.istUneingeschraenkt()) {
            throw new IllegalArgumentException(Sprache.t(
                    "Bitte angeben, ob das 1. Fachsemester ein Winter- oder Sommersemester ist.",
                    "Please state whether the 1st semester is a winter or summer semester."));
        }
        // strip() entfernt Leerzeichen am Anfang und Ende, z. B. aus " Informatik ".
        return name.strip();
    }

    /** Grenze für das aktuelle Semester; gemeinsam für Anlegen, Ändern und aktuellesSemesterSetzen. */
    private static void pruefeAktuellesSemester(int aktuellesSemester) {
        if (aktuellesSemester < 1) {
            throw new IllegalArgumentException(Sprache.t("Das aktuelle Semester muss mindestens 1 sein.", "The current semester must be at least 1."));
        }
    }

    /**
     * Verlangt das Profilformular den Namen ({@code nameErforderlich}), lehnt der Dienst einen leeren oder nur aus Leerzeichen bestehenden ab.
     * Geprüft wird nur beim Speichern; ein vorhandenes Profil ohne Namen bleibt unverändert, solange es nicht gespeichert wird.
     */
    private static void pruefeNamePflicht(ProfilEingabe e) {
        if (e.nameErforderlich() && (e.nutzerName() == null || e.nutzerName().isBlank())) {
            throw new IllegalArgumentException(ProfilText.NAME_PFLICHT);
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
            throw new IllegalArgumentException(Sprache.englisch()
                    ? "The name may have at most " + Studiengang.MAX_NUTZERNAME_LAENGE + " characters, but has " + name.length() + "."
                    : "Der Name darf höchstens " + Studiengang.MAX_NUTZERNAME_LAENGE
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
                    throw new IllegalArgumentException(Sprache.englisch()
                            ? "The position of the 1st semester cannot be changed: '" + modul.getName() + "' (only " + modulLage.getKuerzel()
                            + ") has an attempt in semester " + versuch.getSemester() + ", which would then be a " + neueSemesterlage.getLangname()
                            + ". Move the attempt to a suitable semester first."
                            : "Die Lage des 1. Fachsemesters kann nicht geändert werden: '"
                            + modul.getName() + "' (nur " + modulLage.getKuerzel() + ") hat einen Versuch in Semester "
                            + versuch.getSemester() + ", das dann ein " + neueSemesterlage.getLangname() + " wäre. "
                            + "Verschiebe zuerst den Versuch in ein passendes Semester.");
                }
            }
        }
    }

    private void zusatzdatenLoeschen(Long studiengangId) {
        zusatzdaten.forEach(r -> r.deleteByStudiengangId(studiengangId));
    }

    /** Das aktuelle Fachsemester des Profils (mindestens 1). */
    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public int aktuellesSemester(Long studiengangId) {
        return Math.max(1, profilLaden(studiengangId).getAktuellesSemester());
    }

    /** Lädt das Profil oder meldet verständlich, dass es fehlt. */
    private Studiengang profilLaden(Long studiengangId) {
        if (studiengangId == null) {
            throw new IllegalArgumentException(Sprache.t("Bitte zuerst ein Profil auswählen.", "Please choose a profile first."));
        }
        // findById liefert ein Optional: entweder den Studiengang oder "nichts gefunden".
        return repository.findById(studiengangId)
                .orElseThrow(() -> new IllegalArgumentException(
                        Sprache.t("Das Profil wurde nicht gefunden.", "The profile was not found.")));
    }
}
