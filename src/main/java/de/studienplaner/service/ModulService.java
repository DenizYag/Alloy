package de.studienplaner.service;

import de.studienplaner.model.Modul;
import de.studienplaner.model.ModulStatus;
import de.studienplaner.model.Modulbereich;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Studiengang;
import de.studienplaner.model.Versuch;
import de.studienplaner.model.Versuchsergebnis;
import de.studienplaner.repository.ModulRepository;
import de.studienplaner.repository.ModulbereichRepository;
import de.studienplaner.repository.StudiengangRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;

/**
 * Anlegen, Ändern, Löschen und Abrufen der Module eines Studiengangs,
 * dazu Einplanen, Ausplanen und Ergebnisse der Prüfungsversuche.
 * <p>
 * {@code @Transactional} an der Klasse gilt für alle öffentlichen Methoden: Jede läuft
 * in einer eigenen Transaktion. Darin dürfen wir LAZY-Beziehungen lesen (z. B. den
 * Namen des Modulbereichs) und geben der UI nur fertige ModulZeilen zurück.
 */
@Service
@Transactional
public class ModulService {

    private static final int MAX_SEMESTER = 20;

    private final StudiengangRepository studiengangRepository;
    private final ModulbereichRepository modulbereichRepository;
    private final ModulRepository modulRepository;
    // Wiederverwendet: erstelleModul() übernimmt maxVersuche aus Studiengang.erlaubteVersuche.
    private final FehlversuchService fehlversuchService;

    public ModulService(StudiengangRepository studiengangRepository,
                        ModulbereichRepository modulbereichRepository,
                        ModulRepository modulRepository,
                        FehlversuchService fehlversuchService) {
        this.studiengangRepository = studiengangRepository;
        this.modulbereichRepository = modulbereichRepository;
        this.modulRepository = modulRepository;
        this.fehlversuchService = fehlversuchService;
    }

    /** Alle Module eines Studiengangs, sortiert nach Semester und dann Name. */
    public List<ModulZeile> alleModule(Long studiengangId) {
        return modulRepository.findByStudiengangIdOrderBySemesterAscNameAsc(studiengangId).stream()
                .map(this::zeile)
                .toList();
    }

    /**
     * Prüft die Eingaben und legt ein Modul an.
     *
     * @param modulbereichId darf null sein (Modul ohne Bereich)
     * @throws IllegalArgumentException mit deutscher Meldung, wenn eine Eingabe ungültig ist
     */
    public ModulZeile modulAnlegen(Long studiengangId, String name, int creditPoints, int semester,
                                   Long modulbereichId, Semesterlage semesterTyp, boolean nachgetragen) {
        Studiengang studiengang = studiengangLaden(studiengangId);
        // null = es gibt noch kein Modul, das bei der Namensprüfung ausgenommen werden müsste.
        String bereinigterName = pruefen(studiengang, null, name, creditPoints, semester, semesterTyp);
        Modulbereich bereich = bereichLaden(modulbereichId, studiengang);

        // Vorhandene Logik nutzen: setzt maxVersuche und beide Seiten der Beziehungen.
        Modul modul = fehlversuchService.erstelleModul(studiengang, bereinigterName, creditPoints,
                semester, bereich);
        modul.setSemesterTyp(semesterTyp);
        modul.setNachgetragen(nachgetragen);

        // save() schreibt sofort in die DB, danach hat das Modul seine id.
        return zeile(modulRepository.save(modul));
    }

    /**
     * Prüft die Eingaben und ändert Stammdaten eines Moduls.
     * Status, Note, Fehlversuche und maxVersuche bleiben unverändert (Ergebnisse kommen in 3.3c).
     *
     * @param modulbereichId darf null sein (Zuordnung zum Bereich entfernen)
     * @throws IllegalArgumentException mit deutscher Meldung, wenn eine Eingabe ungültig ist
     */
    public ModulZeile modulAendern(Long modulId, String name, int creditPoints, int semester,
                                   Long modulbereichId, Semesterlage semesterTyp, boolean nachgetragen) {
        Modul modul = modulLaden(modulId);
        Studiengang studiengang = modul.getStudiengang();
        // Das Modul selbst ausnehmen, sonst wäre sein eigener Name "schon vergeben".
        String bereinigterName = pruefen(studiengang, modul, name, creditPoints, semester, semesterTyp);
        Modulbereich neuerBereich = bereichLaden(modulbereichId, studiengang);

        modul.setName(bereinigterName);
        modul.setCreditPoints(creditPoints);
        modul.setSemester(semester);
        modul.setSemesterTyp(semesterTyp);
        modul.setNachgetragen(nachgetragen);
        bereichWechseln(modul, neuerBereich);

        return zeile(modulRepository.save(modul));
    }

    /**
     * Löscht ein Modul endgültig.
     *
     * @throws IllegalArgumentException wenn die Id fehlt oder unbekannt ist
     */
    public void modulLoeschen(Long modulId) {
        Modul modul = modulLaden(modulId);
        // Erst aus dem Bereich lösen, dann aus dem Studiengang entfernen:
        // orphanRemoval im Studiengang löscht das Modul danach in der DB.
        bereichWechseln(modul, null);
        modul.getStudiengang().removeModul(modul);
    }

    // ---------- Versuche: einplanen, verschieben, ausplanen ----------

    /**
     * Plant einen neuen Versuch im angegebenen Semester ein (Ergebnis GEPLANT).
     *
     * @throws IllegalArgumentException wenn das Modul bestanden ist, die Versuche aufgebraucht
     *                                  sind, schon ein Versuch geplant ist oder das Semester nicht passt
     */
    public ModulZeile einplanen(Long modulId, int semester) {
        Modul modul = modulLaden(modulId);
        // Gleiche Regel wie beim Eintragen eines Fehlversuchs, deshalb aus dem FehlversuchService.
        fehlversuchService.pruefeWeitererVersuchMoeglich(modul);
        Versuch geplant = modul.getGeplanterVersuch();
        if (geplant != null) {
            throw new IllegalArgumentException(
                    "Das Modul ist schon in Semester " + geplant.getSemester() + " eingeplant.");
        }
        pruefeSemester(modul, semester, null);

        modul.addVersuch(new Versuch(semester));
        return zeile(modul);
    }

    /**
     * Verschiebt den geplanten Versuch in ein anderes Semester.
     *
     * @throws IllegalArgumentException wenn kein Versuch geplant ist oder das Semester nicht passt
     */
    public ModulZeile planungVerschieben(Long modulId, int neuesSemester) {
        Modul modul = modulLaden(modulId);
        Versuch geplant = geplanterVersuchOderFehler(modul);
        // Der geplante Versuch selbst zählt nicht als "letzter Versuch".
        pruefeSemester(modul, neuesSemester, geplant);

        geplant.setSemester(neuesSemester);
        return zeile(modul);
    }

    /**
     * Nimmt das Modul aus der Planung: Entfernt NUR den geplanten Versuch.
     * Frühere Versuche (die Historie) bleiben erhalten.
     *
     * @throws IllegalArgumentException wenn kein Versuch geplant ist
     */
    public ModulZeile ausplanen(Long modulId) {
        Modul modul = modulLaden(modulId);
        Versuch geplant = geplanterVersuchOderFehler(modul);

        // orphanRemoval löscht den entfernten Versuch in der DB.
        modul.removeVersuch(geplant);
        return zeile(modul);
    }

    // ---------- Versuche: Ergebnisse ----------

    /** Trägt am geplanten Versuch "nicht bestanden" ein (Regeln im FehlversuchService). */
    public ModulZeile fehlversuchEintragen(Long modulId) {
        Modul modul = modulLaden(modulId);
        fehlversuchService.registriereFehlversuch(modul);
        return zeile(modul);
    }

    /** Trägt am geplanten Versuch "bestanden" mit Note ein (Regeln im FehlversuchService). */
    public ModulZeile bestandenEintragen(Long modulId, double note) {
        Modul modul = modulLaden(modulId);
        fehlversuchService.markiereBestanden(modul, note);
        return zeile(modul);
    }

    /**
     * Trägt Fehlversuche von vor der App nach: Versuche mit NICHT_BESTANDEN ohne Semester.
     * Danach muss mindestens 1 Versuch übrig bleiben.
     *
     * @throws IllegalArgumentException wenn anzahl kleiner 1 ist, das Modul bestanden ist
     *                                  oder danach kein Versuch mehr übrig wäre
     */
    public ModulZeile fehlversuchNachtragen(Long modulId, int anzahl) {
        Modul modul = modulLaden(modulId);
        if (anzahl < 1) {
            throw new IllegalArgumentException("Bitte mindestens 1 Fehlversuch zum Nachtragen angeben.");
        }
        fehlversuchService.pruefeWeitererVersuchMoeglich(modul);
        int nachher = modul.getFehlversuche() + anzahl;
        int hoechstens = modul.getMaxVersuche() - 1;
        if (nachher > hoechstens) {
            throw new IllegalArgumentException("Nach dem Nachtragen wären es " + nachher
                    + " Fehlversuche. Erlaubt sind höchstens " + hoechstens
                    + ", damit noch 1 von " + modul.getMaxVersuche() + " Versuchen übrig bleibt.");
        }

        for (int i = 0; i < anzahl; i++) {
            // null = Semester unbekannt (vor der App).
            Versuch versuch = new Versuch(null);
            versuch.setErgebnis(Versuchsergebnis.NICHT_BESTANDEN);
            modul.addVersuch(versuch);
        }
        return zeile(modul);
    }

    // ---------- Hilfsmethoden ----------

    /** Prüft den erlaubten Bereich 1 bis 20. Gemeinsam für Modul und Versuch. */
    private static void pruefeSemesterBereich(int semester) {
        if (semester < 1 || semester > MAX_SEMESTER) {
            throw new IllegalArgumentException(
                    "Das Semester muss zwischen 1 und " + MAX_SEMESTER + " liegen, war aber " + semester + ".");
        }
    }

    /**
     * Prüft das Semester für einen geplanten Versuch: im Bereich 1 bis 20 und
     * nach dem letzten Versuch mit bekanntem Semester.
     *
     * @param ausgenommen Versuch, der nicht mitzählt (beim Verschieben der geplante selbst)
     */
    private static void pruefeSemester(Modul modul, int semester, Versuch ausgenommen) {
        pruefeSemesterBereich(semester);
        // Versuche ohne Semester (nachgetragen) werden ignoriert.
        Integer letztes = null;
        for (Versuch versuch : modul.getVersuche()) {
            if (versuch == ausgenommen || versuch.getSemester() == null) {
                continue;
            }
            if (letztes == null || versuch.getSemester() > letztes) {
                letztes = versuch.getSemester();
            }
        }
        if (letztes != null && semester <= letztes) {
            throw new IllegalArgumentException(
                    "Das Semester muss nach Semester " + letztes + " liegen (letzter Versuch).");
        }
    }

    private static Versuch geplanterVersuchOderFehler(Modul modul) {
        Versuch geplant = modul.getGeplanterVersuch();
        if (geplant == null) {
            throw new IllegalArgumentException("Das Modul ist nicht eingeplant.");
        }
        return geplant;
    }

    /**
     * Gemeinsame Prüfung für Anlegen und Ändern. Gibt den bereinigten Namen zurück.
     *
     * @param ausgenommen Modul, das bei der Namensprüfung übersprungen wird (beim Anlegen null)
     */
    private String pruefen(Studiengang studiengang, Modul ausgenommen, String name,
                           int creditPoints, int semester, Semesterlage semesterTyp) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Bitte einen Namen für das Modul angeben.");
        }
        String bereinigterName = name.strip();
        if (creditPoints <= 0) {
            throw new IllegalArgumentException("Ein Modul muss mindestens 1 CP haben.");
        }
        pruefeSemesterBereich(semester);
        if (semesterTyp == null) {
            throw new IllegalArgumentException("Bitte eine Semesterlage wählen.");
        }
        // Innerhalb der Transaktion dürfen wir die LAZY-Liste der Module lesen.
        for (Modul vorhanden : studiengang.getModule()) {
            if (ausgenommen != null && Objects.equals(vorhanden.getId(), ausgenommen.getId())) {
                continue;
            }
            // equalsIgnoreCase: "Mathe 1" und "mathe 1" gelten als gleicher Name.
            if (vorhanden.getName().equalsIgnoreCase(bereinigterName)) {
                throw new IllegalArgumentException(
                        "Ein Modul \"" + vorhanden.getName() + "\" gibt es in diesem Profil schon.");
            }
        }
        return bereinigterName;
    }

    /**
     * Ordnet das Modul einem anderen Bereich zu (oder keinem, bei null).
     * Nutzt addModul/removeModul des Bereichs, die beide Seiten der Beziehung setzen.
     */
    private static void bereichWechseln(Modul modul, Modulbereich neuerBereich) {
        Modulbereich alterBereich = modul.getModulbereich();
        Long alteId = alterBereich == null ? null : alterBereich.getId();
        Long neueId = neuerBereich == null ? null : neuerBereich.getId();
        if (Objects.equals(alteId, neueId)) {
            return; // nichts zu tun
        }
        if (alterBereich != null) {
            alterBereich.removeModul(modul);
        }
        if (neuerBereich != null) {
            neuerBereich.addModul(modul);
        }
    }

    /** Wandelt eine Entity in eine ModulZeile um. Muss innerhalb der Transaktion laufen (LAZY). */
    private ModulZeile zeile(Modul modul) {
        Modulbereich bereich = modul.getModulbereich();
        // Die Versuchsregeln stehen schon im FehlversuchService, wir nutzen sie nur.
        Versuchsinfo info = fehlversuchService.versuchsInfo(modul);
        Versuch geplant = modul.getGeplanterVersuch();
        return new ModulZeile(
                modul.getId(),
                modul.getName(),
                modul.getCreditPoints(),
                modul.getSemester(),
                geplant == null ? null : geplant.getSemester(),
                modul.getSemesterTyp(),
                bereich == null ? null : bereich.getId(),
                bereich == null ? null : bereich.getName(),
                modul.getStatus(),
                modul.getNote(),
                modul.getFehlversuche(),
                modul.getMaxVersuche(),
                modul.isNachgetragen(),
                info.versuchNummer(),
                info.warnung(),
                versuchText(modul.getStatus(), info));
    }

    /**
     * Baut den Anzeigetext zu den Versuchen. Steht hier im Service, damit die UI
     * keine Regeln kennen muss, sondern nur Text anzeigt.
     */
    private static String versuchText(ModulStatus status, Versuchsinfo info) {
        if (status == ModulStatus.BESTANDEN) {
            return "bestanden";
        }
        String text = "Versuch " + info.versuchNummer() + " von " + info.maxVersuche();
        // switch-Ausdruck: liefert je nach Warnstufe einen Wert zurück.
        return switch (info.warnung()) {
            case AUFGEBRAUCHT -> "endgültig nicht bestanden";
            case LETZTER_VERSUCH -> text + " (letzter Versuch)";
            case KEINE -> text;
        };
    }

    private Studiengang studiengangLaden(Long studiengangId) {
        if (studiengangId == null) {
            throw new IllegalArgumentException("Bitte zuerst ein Profil auswählen.");
        }
        return studiengangRepository.findById(studiengangId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Das Profil mit der Id " + studiengangId + " wurde nicht gefunden."));
    }

    private Modul modulLaden(Long modulId) {
        if (modulId == null) {
            throw new IllegalArgumentException("Bitte zuerst ein Modul auswählen.");
        }
        return modulRepository.findById(modulId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Das Modul mit der Id " + modulId + " wurde nicht gefunden."));
    }

    /**
     * Lädt den Modulbereich, falls eine Id angegeben ist, und prüft, dass er zum
     * selben Studiengang gehört. Ohne Id gibt es keinen Bereich (null).
     */
    private Modulbereich bereichLaden(Long modulbereichId, Studiengang studiengang) {
        if (modulbereichId == null) {
            return null;
        }
        Modulbereich bereich = modulbereichRepository.findById(modulbereichId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Der Modulbereich mit der Id " + modulbereichId + " wurde nicht gefunden."));
        if (!Objects.equals(bereich.getStudiengang().getId(), studiengang.getId())) {
            throw new IllegalArgumentException(
                    "Der Modulbereich \"" + bereich.getName() + "\" gehört zu einem anderen Profil.");
        }
        return bereich;
    }
}
