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
import de.studienplaner.repository.VersuchRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Anlegen, Ändern, Löschen und Abrufen der Module eines Studiengangs,
 * dazu Einplanen, Ausplanen, Ergebnisse, Korrektur und Löschen einzelner Prüfungsversuche.
 * <p>
 * {@code @Transactional} an der Klasse gilt für alle öffentlichen Methoden: Jede läuft
 * in einer eigenen Transaktion. Darin dürfen wir LAZY-Beziehungen lesen (z. B. den
 * Namen des Modulbereichs) und geben der UI nur fertige ModulZeilen zurück.
 */
@Service
@Transactional
public class ModulService {

    private static final int MAX_SEMESTER = 20;

    // Reihenfolge der Versuche: ohne Semester zuerst, dann nach Semester, dann nach Id.
    // Gleiche Regel wie @OrderBy in Modul.versuche; hier als Comparator für Listen im Speicher.
    private static final Comparator<Versuch> VERSUCH_REIHENFOLGE =
            Comparator.comparing(Versuch::getSemester, Comparator.nullsFirst(Comparator.<Integer>naturalOrder()))
                    .thenComparing(Versuch::getId, Comparator.nullsLast(Comparator.<Long>naturalOrder()));

    private final StudiengangRepository studiengangRepository;
    private final ModulbereichRepository modulbereichRepository;
    private final ModulRepository modulRepository;
    private final VersuchRepository versuchRepository;
    // Wiederverwendet: erstelleModul() übernimmt maxVersuche aus Studiengang.erlaubteVersuche.
    private final FehlversuchService fehlversuchService;

    public ModulService(StudiengangRepository studiengangRepository,
                        ModulbereichRepository modulbereichRepository,
                        ModulRepository modulRepository,
                        VersuchRepository versuchRepository,
                        FehlversuchService fehlversuchService) {
        this.studiengangRepository = studiengangRepository;
        this.modulbereichRepository = modulbereichRepository;
        this.modulRepository = modulRepository;
        this.versuchRepository = versuchRepository;
        this.fehlversuchService = fehlversuchService;
    }

    /** Alle Module eines Studiengangs, sortiert nach Regelsemester (ohne Angabe am Ende), dann Name. */
    public List<ModulZeile> alleModule(Long studiengangId) {
        return modulRepository.findByStudiengangIdOrderByRegelsemesterAscNameAsc(studiengangId).stream()
                .map(this::zeile)
                .toList();
    }

    /**
     * Prüft die Eingaben und legt ein Modul an.
     * Ein nachgetragenes Modul (vor der App bestanden) bekommt sofort einen BESTANDEN-Versuch
     * ohne Semester mit der angegebenen Note.
     *
     * @param regelsemester  Semester laut Studienplan, darf null sein
     * @param modulbereichId darf null sein (Modul ohne Bereich)
     * @param note           nur bei nachgetragen = true, optional (null = "B"); sonst muss sie null sein
     * @param kommentar      nur bei nachgetragen: optionaler Kommentar am BESTANDEN-Versuch
     *                       (höchstens 500 Zeichen), darf null sein
     * @throws IllegalArgumentException mit deutscher Meldung, wenn eine Eingabe ungültig ist
     */
    public ModulZeile modulAnlegen(Long studiengangId, String name, int creditPoints, Integer regelsemester,
                                   Long modulbereichId, Semesterlage semesterTyp, boolean nachgetragen,
                                   Double note, String kommentar) {
        Studiengang studiengang = studiengangLaden(studiengangId);
        // null = es gibt noch kein Modul, das bei der Namensprüfung ausgenommen werden müsste.
        String bereinigterName = pruefen(studiengang, null, name, creditPoints, regelsemester, semesterTyp);
        Modulbereich bereich = bereichLaden(modulbereichId, studiengang);
        pruefeNoteZumNachtragen(nachgetragen, note);
        String text = bereinigterKommentar(kommentar);
        if (text != null && !nachgetragen) {
            throw new IllegalArgumentException("Einen Kommentar beim Anlegen gibt es nur bei nachgetragenen Modulen.");
        }

        // Vorhandene Logik nutzen: setzt maxVersuche und beide Seiten der Beziehungen.
        Modul modul = fehlversuchService.erstelleModul(studiengang, bereinigterName, creditPoints,
                regelsemester, bereich);
        modul.setSemesterTyp(semesterTyp);
        modul.setNachgetragen(nachgetragen);
        if (nachgetragen) {
            // Bestanden vor der App: ein Versuch ohne Semester. Status BESTANDEN ergibt sich daraus.
            Versuch bestanden = new Versuch(null);
            bestanden.setErgebnis(Versuchsergebnis.BESTANDEN);
            bestanden.setNote(note);
            bestanden.setKommentar(text);
            modul.addVersuch(bestanden);
        }

        // save() schreibt sofort in die DB, danach hat das Modul seine id.
        return zeile(modulRepository.save(modul));
    }

    /** Wie oben, ohne Kommentar (für alle Aufrufe, die keinen brauchen). */
    public ModulZeile modulAnlegen(Long studiengangId, String name, int creditPoints, Integer regelsemester,
                                   Long modulbereichId, Semesterlage semesterTyp, boolean nachgetragen,
                                   Double note) {
        return modulAnlegen(studiengangId, name, creditPoints, regelsemester, modulbereichId, semesterTyp,
                nachgetragen, note, null);
    }

    /**
     * Prüft die Eingaben und ändert Stammdaten eines Moduls.
     * Versuche (Status, Note, Fehlversuche) und maxVersuche bleiben unverändert.
     * Der Haken "nachgetragen" kann nicht geändert werden.
     *
     * @param regelsemester  Semester laut Studienplan, darf null sein
     * @param modulbereichId darf null sein (Zuordnung zum Bereich entfernen)
     * @throws IllegalArgumentException mit deutscher Meldung, wenn eine Eingabe ungültig ist
     */
    public ModulZeile modulAendern(Long modulId, String name, int creditPoints, Integer regelsemester,
                                   Long modulbereichId, Semesterlage semesterTyp, boolean nachgetragen) {
        Modul modul = modulLaden(modulId);
        // Ein nachgetragenes Modul hat einen BESTANDEN-Versuch ohne Semester. Den Haken
        // umzuschalten würde die Versuche widersprüchlich machen, deshalb ist er fest.
        if (nachgetragen != modul.isNachgetragen()) {
            throw new IllegalArgumentException("Der Haken 'nachgetragen' kann nicht geändert werden. "
                    + "Bitte das Modul löschen und neu anlegen.");
        }
        Studiengang studiengang = modul.getStudiengang();
        // Das Modul selbst ausnehmen, sonst wäre sein eigener Name "schon vergeben".
        String bereinigterName = pruefen(studiengang, modul, name, creditPoints, regelsemester, semesterTyp);
        Modulbereich neuerBereich = bereichLaden(modulbereichId, studiengang);

        modul.setName(bereinigterName);
        modul.setCreditPoints(creditPoints);
        modul.setRegelsemester(regelsemester);
        modul.setSemesterTyp(semesterTyp);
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
        return versuchEntfernen(modul, geplant);
    }

    /**
     * Gemeinsamer Kern von ausplanen() und versuchLoeschen(): Versuch aus dem Modul entfernen.
     * Über den Helper im Modul (setzt beide Seiten); orphanRemoval löscht ihn in der DB.
     * Status, Note, Fehlversuche und "geplant" ergeben sich danach aus den übrigen Versuchen.
     */
    private ModulZeile versuchEntfernen(Modul modul, Versuch versuch) {
        modul.removeVersuch(versuch);
        return zeile(modul);
    }

    // ---------- Versuche: Ergebnisse ----------

    /**
     * Trägt am geplanten Versuch "nicht bestanden" ein (Regeln im FehlversuchService).
     *
     * @param kommentar optional (null oder leer = kein Kommentar), höchstens 500 Zeichen
     */
    public ModulZeile fehlversuchEintragen(Long modulId, String kommentar) {
        Modul modul = modulLaden(modulId);
        // Erst prüfen, dann ändern: Den Kommentar vor dem Eintragen prüfen.
        String text = bereinigterKommentar(kommentar);
        // Den geplanten Versuch vorher merken: Nach dem Eintragen ist er nicht mehr GEPLANT.
        Versuch geplant = modul.getGeplanterVersuch();

        fehlversuchService.registriereFehlversuch(modul);
        kommentarSetzen(geplant, text);
        return zeile(modul);
    }

    /**
     * Trägt am geplanten Versuch "bestanden" ein (Regeln im FehlversuchService).
     *
     * @param note      optional; null = "B" (bestanden ohne Note: zählt zu den CP, nicht zum Schnitt)
     * @param kommentar optional (null oder leer = kein Kommentar), höchstens 500 Zeichen
     */
    public ModulZeile bestandenEintragen(Long modulId, Double note, String kommentar) {
        Modul modul = modulLaden(modulId);
        String text = bereinigterKommentar(kommentar);
        Versuch geplant = modul.getGeplanterVersuch();

        fehlversuchService.markiereBestanden(modul, note);
        kommentarSetzen(geplant, text);
        return zeile(modul);
    }

    /**
     * Ändert die Note eines bestandenen Moduls. Der Änderungsvermerk des bestandenen Versuchs
     * wird auf "Note von 2,0 auf 1,7 geändert" gesetzt (ersetzt einen älteren Vermerk).
     * Der Kommentar bekommt KEINE automatische Zeile; er bleibt der Text des Nutzers.
     * Die neue Note darf null sein: Dann wird der Versuch zu "B" (bestanden ohne Note).
     *
     * @param neueNote  neue Note oder null für "B"
     * @param kommentar optional; ein neuer Kommentartext des Nutzers ersetzt den alten,
     *                  null oder leer lässt den alten Kommentar stehen
     * @throws IllegalArgumentException wenn das Modul nicht bestanden ist, die Note ungültig
     *                                  oder unverändert ist oder der Kommentar zu lang ist
     */
    public ModulZeile noteKorrigieren(Long modulId, Double neueNote, String kommentar) {
        Modul modul = modulLaden(modulId);
        Versuch bestanden = modul.getBestandenerVersuch();
        if (bestanden == null) {
            throw new IllegalArgumentException("Nur bei bestandenen Modulen kann die Note korrigiert werden.");
        }
        // Gleiche Prüfung wie beim Bestehen, aus dem FehlversuchService (nur wenn eine Note angegeben ist).
        FehlversuchService.pruefeOptionaleNote(neueNote);
        Double alteNote = bestanden.getNote();
        // Objects.equals vergleicht auch null richtig: B auf B ist ebenfalls unverändert.
        if (Objects.equals(alteNote, neueNote)) {
            throw new IllegalArgumentException("Die Note ist unverändert.");
        }

        String text = bereinigterKommentar(kommentar);

        bestanden.setNote(neueNote);
        // Immer nur der neueste Vermerk: Ein älterer wird einfach überschrieben.
        bestanden.setAenderungsvermerk("Note von " + noteAlsText(alteNote) + " auf " + noteAlsText(neueNote)
                + " geändert");
        kommentarSetzen(bestanden, text);
        return zeile(modul);
    }

    /**
     * Ändert den Kommentar eines Versuchs. Ein leerer Text löscht den Kommentar.
     *
     * @throws IllegalArgumentException wenn der Versuch nicht zu diesem Modul gehört
     */
    public ModulZeile kommentarAendern(Long modulId, Long versuchId, String text) {
        Modul modul = modulLaden(modulId);
        if (versuchId == null) {
            throw new IllegalArgumentException("Bitte zuerst einen Versuch auswählen.");
        }
        // Nur in den Versuchen DIESES Moduls suchen: So kann man keinen fremden Versuch ändern.
        Versuch versuch = modul.getVersuche().stream()
                .filter(v -> versuchId.equals(v.getId()))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(
                        "Der Versuch mit der Id " + versuchId + " gehört nicht zu diesem Modul."));

        versuch.setKommentar(bereinigterKommentar(text));
        return zeile(modul);
    }

    /** Alle Versuche eines Moduls: ohne Semester zuerst, dann nach Semester, dann nach Id. */
    public List<VersuchZeile> versuche(Long modulId) {
        Modul modul = modulLaden(modulId);
        // Zusätzlich hier sortieren: Neu angelegte Versuche hängen sonst am Ende der Liste,
        // bis sie das nächste Mal aus der DB geladen werden.
        return modul.getVersuche().stream()
                .sorted(VERSUCH_REIHENFOLGE)
                .map(v -> new VersuchZeile(v.getId(), v.getSemester(), v.getErgebnis(), v.getNote(),
                        v.getKommentar(), istErgebnisAenderbar(modul, v), v.getAenderungsvermerk()))
                .toList();
    }

    /**
     * Ändert das Ergebnis eines Versuchs nachträglich (Korrektur), z. B. "Nicht bestanden"
     * war falsch, es war "Bestanden". Fehlversuche, Status und Note des Moduls ergeben sich
     * danach wie immer aus den Versuchen.
     *
     * @param note bei BESTANDEN optional (null = "B", sonst 1,0 bis 4,0); bei NICHT_BESTANDEN wird sie entfernt
     * @throws IllegalArgumentException wenn eine der Regeln verletzt ist
     */
    public ModulZeile ergebnisAendern(Long versuchId, Versuchsergebnis neuesErgebnis, Double note) {
        Versuch versuch = versuchLaden(versuchId);
        Modul modul = versuch.getModul();
        // Gleiche Regeln wie istErgebnisAenderbar(), hier mit genauer Meldung.
        if (versuch.getErgebnis() == Versuchsergebnis.GEPLANT) {
            throw new IllegalArgumentException(
                    "Der Versuch ist eingeplant. Das Ergebnis trägt man über 'Ergebnis eintragen' ein.");
        }
        if (modul.isNachgetragen()) {
            throw new IllegalArgumentException("Das Modul ist nachgetragen. Die Note lässt sich ändern, "
                    + "das Ergebnis nicht. Wenn das Modul falsch ist, bitte löschen und neu anlegen.");
        }
        Versuch letzter = letzterVersuch(modul);
        if (letzter == null || !Objects.equals(letzter.getId(), versuch.getId())) {
            throw new IllegalArgumentException("Nur der letzte Versuch kann geändert werden.");
        }
        if (neuesErgebnis != Versuchsergebnis.BESTANDEN && neuesErgebnis != Versuchsergebnis.NICHT_BESTANDEN) {
            throw new IllegalArgumentException("Als neues Ergebnis sind nur 'Bestanden' und 'Nicht bestanden' möglich.");
        }
        if (neuesErgebnis == versuch.getErgebnis()) {
            throw new IllegalArgumentException("Das Ergebnis ist unverändert.");
        }
        if (neuesErgebnis == Versuchsergebnis.BESTANDEN) {
            // Note optional (null = "B"); eine angegebene Note muss zwischen 1,0 und 4,0 liegen.
            FehlversuchService.pruefeOptionaleNote(note);
        }

        // Vermerk z. B. "Ergebnis von Nicht bestanden auf Bestanden (Note 1,7) geändert"
        // bzw. "... auf Bestanden (B) geändert"; ersetzt einen älteren Vermerk, Kommentar bleibt.
        String neu = neuesErgebnis.getAnzeigename();
        if (neuesErgebnis == Versuchsergebnis.BESTANDEN) {
            neu += note == null ? " (B)" : " (Note " + noteAlsText(note) + ")";
        }
        versuch.setAenderungsvermerk("Ergebnis von " + versuch.getErgebnis().getAnzeigename()
                + " auf " + neu + " geändert");

        versuch.setErgebnis(neuesErgebnis);
        // Eine Note gibt es nur bei BESTANDEN.
        versuch.setNote(neuesErgebnis == Versuchsergebnis.BESTANDEN ? note : null);
        return zeile(modul);
    }

    /**
     * Löscht einen einzelnen Versuch. Status, Note und Fehlversuche des Moduls werden
     * danach aus den übrigen Versuchen neu berechnet.
     * Ein GEPLANTER Versuch darf auch gelöscht werden: Das ist dasselbe wie "Rausnehmen" im
     * Planer (gleicher Kern versuchEntfernen), das Modul ist danach wieder nicht eingeplant.
     *
     * @throws IllegalArgumentException nur beim Bestanden-Versuch eines nachgetragenen Moduls
     */
    public ModulZeile versuchLoeschen(Long versuchId) {
        Versuch versuch = versuchLaden(versuchId);
        Modul modul = versuch.getModul();
        if (versuch.getErgebnis() == Versuchsergebnis.BESTANDEN && modul.isNachgetragen()) {
            throw new IllegalArgumentException(
                    "Das Modul ist nachgetragen. Wenn es falsch ist, bitte das Modul löschen und neu anlegen.");
        }
        return versuchEntfernen(modul, versuch);
    }

    /**
     * Trägt Fehlversuche von vor der App nach: Versuche mit NICHT_BESTANDEN ohne Semester.
     * Erlaubt bis zur erlaubten Versuchszahl des Profils (siehe nachtragbareFehlversuche).
     * Sind danach alle Versuche verbraucht, ist das Modul endgültig nicht bestanden (Härtefall).
     *
     * @throws IllegalArgumentException wenn anzahl kleiner 1 ist, das Modul bestanden ist
     *                                  oder mehr nachgetragen werden soll als möglich
     */
    public ModulZeile fehlversuchNachtragen(Long modulId, int anzahl) {
        Modul modul = modulLaden(modulId);
        if (anzahl < 1) {
            throw new IllegalArgumentException("Bitte mindestens 1 Fehlversuch zum Nachtragen angeben.");
        }
        fehlversuchService.pruefeWeitererVersuchMoeglich(modul);
        int moeglich = nachtragbareFehlversuche(modul);
        if (anzahl > moeglich) {
            throw new IllegalArgumentException("Es können höchstens " + moeglich + " Fehlversuche nachgetragen "
                    + "werden (erlaubt sind " + modul.getMaxVersuche() + " Versuche, "
                    + (modul.getMaxVersuche() - moeglich) + " sind schon belegt).");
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

    /**
     * Wie viele Fehlversuche sich noch nachtragen lassen: erlaubte Versuche minus vorhandene
     * Fehlversuche minus ein eingeplanter Versuch (der zählt schon als Versuch). 0 bei bestanden
     * oder aufgebraucht. Die einzige Stelle für diese Regel; auch das Formular nutzt sie (ModulZeile).
     */
    static int nachtragbareFehlversuche(Modul modul) {
        if (modul.getStatus() == ModulStatus.BESTANDEN || modul.isVersucheAufgebraucht()) {
            return 0;
        }
        int belegt = modul.getFehlversuche() + (modul.getGeplanterVersuch() != null ? 1 : 0);
        return Math.max(0, modul.getMaxVersuche() - belegt);
    }

    /**
     * Nachgetragen: Note ist optional (null = "B", bestanden ohne Note); eine angegebene Note muss
     * gültig sein (gleiche Prüfung wie beim Bestehen).
     * Nicht nachgetragen: Es darf keine Note angegeben sein (Noten kommen über die Versuche).
     */
    private static void pruefeNoteZumNachtragen(boolean nachgetragen, Double note) {
        if (nachgetragen) {
            FehlversuchService.pruefeOptionaleNote(note);
        } else if (note != null) {
            throw new IllegalArgumentException("Eine Note gibt es nur bei nachgetragenen Modulen.");
        }
    }

    /** strip() und leer = null; wirft eine Ausnahme bei mehr als 500 Zeichen. */
    private static String bereinigterKommentar(String kommentar) {
        if (kommentar == null || kommentar.isBlank()) {
            return null;
        }
        String text = kommentar.strip();
        pruefeKommentarLaenge(text);
        return text;
    }

    private static void pruefeKommentarLaenge(String text) {
        if (text.length() > Versuch.MAX_KOMMENTAR_LAENGE) {
            throw new IllegalArgumentException("Der Kommentar darf höchstens "
                    + Versuch.MAX_KOMMENTAR_LAENGE + " Zeichen lang sein, hat aber " + text.length() + ".");
        }
    }

    /** Setzt den Kommentar nur, wenn einer angegeben wurde (null überschreibt nichts). */
    private static void kommentarSetzen(Versuch versuch, String text) {
        if (text != null) {
            versuch.setKommentar(text);
        }
    }

    /** Deutsches Zahlenformat mit einer Nachkommastelle, z. B. 1.7 -> "1,7"; ohne Note "B". */
    private static String noteAlsText(Double note) {
        // Locale.GERMANY sorgt für das Komma statt des Punkts. null = bestanden ohne Note = "B".
        return note == null ? "B" : String.format(Locale.GERMANY, "%.1f", note);
    }

    /** Prüft den erlaubten Bereich 1 bis 20. Gemeinsam für Modul und Versuch. */
    private static void pruefeSemesterBereich(int semester) {
        if (semester < 1 || semester > MAX_SEMESTER) {
            throw new IllegalArgumentException(
                    "Das Semester muss zwischen 1 und " + MAX_SEMESTER + " liegen, war aber " + semester + ".");
        }
    }

    /**
     * Prüft das Semester für einen geplanten Versuch: im Bereich 1 bis 20,
     * nach dem letzten Versuch mit bekanntem Semester und passend zur Semesterlage.
     * Gilt für Einplanen und Verschieben.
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
        pruefeSemesterlage(modul, semester);
    }

    /**
     * Ein Nur-SoSe- bzw. Nur-WiSe-Modul darf nur in ein passendes Semester.
     * Die Lage des Ziel-Semesters berechnet der Studiengang aus dem 1. Fachsemester.
     */
    private static void pruefeSemesterlage(Modul modul, int semester) {
        Semesterlage modulLage = modul.getSemesterTyp();
        if (modulLage == Semesterlage.BEIDE) {
            return; // in jedem Semester erlaubt
        }
        // Innerhalb der Transaktion dürfen wir den (LAZY geladenen) Studiengang lesen.
        Semesterlage zielLage = modul.getStudiengang().semesterlage(semester);
        if (zielLage != modulLage) {
            throw new IllegalArgumentException("Das Modul wird nur im " + modulLage.getLangname()
                    + " angeboten, Semester " + semester + " ist ein " + zielLage.getLangname() + ".");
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
                           int creditPoints, Integer regelsemester, Semesterlage semesterTyp) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Bitte einen Namen für das Modul angeben.");
        }
        String bereinigterName = name.strip();
        if (creditPoints <= 0) {
            throw new IllegalArgumentException("Ein Modul muss mindestens 1 CP haben.");
        }
        // Das Regelsemester ist optional: nur prüfen, wenn ein Wert angegeben ist.
        if (regelsemester != null) {
            pruefeSemesterBereich(regelsemester);
        }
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
                modul.getRegelsemester(),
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
                versuchText(modul.getStatus(), info),
                modul.getVersuche().stream()
                        .anyMatch(v -> v.getKommentar() != null && !v.getKommentar().isBlank()),
                haertefallHinweis(modul),
                nachtragbareFehlversuche(modul));
    }

    /**
     * Text für endgültig nicht bestandene Module (alle Versuche aufgebraucht), sonst null.
     * Die Bedingung kommt aus dem Modul (isVersucheAufgebraucht), die UI zeigt den Text nur an.
     */
    static String haertefallHinweis(Modul modul) {
        if (!modul.isVersucheAufgebraucht()) {
            return null;
        }
        return "Alle " + modul.getMaxVersuche() + " Versuche sind aufgebraucht. "
                + "Möglich ist nur noch ein Härtefallantrag (siehe Prüfungsordnung).";
    }

    /**
     * Baut den Anzeigetext zu den Versuchen. Steht hier im Service, damit die UI
     * keine Regeln kennen muss, sondern nur Text anzeigt.
     */
    private static String versuchText(ModulStatus status, Versuchsinfo info) {
        if (status == ModulStatus.BESTANDEN) {
            // Nur die Nummer des Versuchs, der zum Bestehen geführt hat, z. B. "3".
            // versuchNummer = Fehlversuche + 1: Nach dem Bestehen gibt es keinen weiteren Versuch,
            // also ist der bestandene immer der letzte (gleiche Nr. wie in der Versuchstabelle).
            return String.valueOf(info.versuchNummer());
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

    private Versuch versuchLaden(Long versuchId) {
        if (versuchId == null) {
            throw new IllegalArgumentException("Bitte zuerst einen Versuch auswählen.");
        }
        return versuchRepository.findById(versuchId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Der Versuch mit der Id " + versuchId + " wurde nicht gefunden."));
    }

    /** Der letzte Versuch in der üblichen Reihenfolge, oder null, wenn es keinen gibt. */
    private static Versuch letzterVersuch(Modul modul) {
        return modul.getVersuche().stream().max(VERSUCH_REIHENFOLGE).orElse(null);
    }

    /**
     * Darf das Ergebnis dieses Versuchs geändert werden? Nur beim letzten Versuch, der nicht
     * geplant ist, in einem Modul, das nicht nachgetragen ist. Dieselben Regeln prüft
     * ergebnisAendern() mit genauen Meldungen.
     */
    private static boolean istErgebnisAenderbar(Modul modul, Versuch versuch) {
        Versuch letzter = letzterVersuch(modul);
        return !modul.isNachgetragen()
                && versuch.getErgebnis() != Versuchsergebnis.GEPLANT
                && letzter != null
                && Objects.equals(letzter.getId(), versuch.getId());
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
