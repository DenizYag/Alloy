package de.studienplaner.service;

import de.studienplaner.model.Studiengang;
import de.studienplaner.model.Themenbereich;
import de.studienplaner.repository.StudiengangRepository;
import de.studienplaner.repository.ThemenbereichRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Anlegen und Abrufen der Themenbereiche eines Studiengangs.
 */
@Service
public class ThemenbereichService {

    private final StudiengangRepository studiengangRepository;
    private final ThemenbereichRepository themenbereichRepository;

    public ThemenbereichService(StudiengangRepository studiengangRepository,
                                ThemenbereichRepository themenbereichRepository) {
        this.studiengangRepository = studiengangRepository;
        this.themenbereichRepository = themenbereichRepository;
    }

    /**
     * Prüft die Eingaben und legt einen Themenbereich im Studiengang an.
     * <p>
     * {@code @Transactional}: Laden, Prüfen und Speichern laufen in einer Transaktion.
     * Nur so dürfen wir die verzögert geladenen Themenbereiche des Studiengangs lesen,
     * und bei einem Fehler wird nichts halb gespeichert.
     *
     * @param mindestModule darf null sein (keine Vorgabe)
     * @param maximalModule darf null sein (keine Vorgabe)
     * @throws IllegalArgumentException mit deutscher Meldung, wenn eine Eingabe ungültig ist
     */
    @Transactional
    public Themenbereich themenbereichAnlegen(Long studiengangId, String name, int mindestCp,
                                              boolean pflichtbereich, Integer mindestModule,
                                              Integer maximalModule, int erreichteCp) {
        Studiengang studiengang = studiengangLaden(studiengangId);

        // --- Einzelne Felder prüfen ---
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Bitte einen Namen für den Themenbereich angeben.");
        }
        String bereinigterName = name.strip();
        if (mindestCp < 0) {
            throw new IllegalArgumentException("Die Mindest-CP dürfen nicht negativ sein.");
        }
        if (erreichteCp < 0) {
            throw new IllegalArgumentException("Die erreichten CP dürfen nicht negativ sein.");
        }
        if (mindestModule != null && mindestModule < 0) {
            throw new IllegalArgumentException("Die Mindestanzahl Module darf nicht negativ sein.");
        }
        if (maximalModule != null && maximalModule < 0) {
            throw new IllegalArgumentException("Die Höchstanzahl Module darf nicht negativ sein.");
        }
        // Nur vergleichen, wenn beide Werte gesetzt sind.
        if (mindestModule != null && maximalModule != null && mindestModule > maximalModule) {
            throw new IllegalArgumentException("Die Mindestanzahl Module (" + mindestModule
                    + ") darf nicht größer sein als die Höchstanzahl (" + maximalModule + ").");
        }

        // --- Regeln, die die anderen Bereiche des Studiengangs betreffen ---
        int summeMindestCp = mindestCp;
        for (Themenbereich vorhanden : studiengang.getThemenbereiche()) {
            // equalsIgnoreCase: "Pflicht" und "pflicht" gelten als gleicher Name.
            if (vorhanden.getName().equalsIgnoreCase(bereinigterName)) {
                throw new IllegalArgumentException(
                        "Einen Themenbereich \"" + vorhanden.getName() + "\" gibt es in diesem Studiengang schon.");
            }
            summeMindestCp += vorhanden.getMindestCp();
        }
        if (summeMindestCp > studiengang.getGesamtCp()) {
            throw new IllegalArgumentException("Die Mindest-CP aller Themenbereiche (" + summeMindestCp
                    + ") wären größer als die Gesamt-CP des Studiengangs (" + studiengang.getGesamtCp() + ").");
        }

        // --- Alles gültig: anlegen und speichern ---
        Themenbereich themenbereich = new Themenbereich(bereinigterName, mindestCp, pflichtbereich);
        themenbereich.setMindestModule(mindestModule);
        themenbereich.setMaximalModule(maximalModule);
        themenbereich.setErreichteCp(erreichteCp);
        // Setzt beide Seiten der Beziehung (Studiengang <-> Themenbereich).
        studiengang.addThemenbereich(themenbereich);

        // save() schreibt sofort in die DB, danach hat der Themenbereich seine id.
        return themenbereichRepository.save(themenbereich);
    }

    /**
     * Die Themenbereiche eines Studiengangs, alphabetisch nach Name.
     * Die Module der Bereiche werden dabei nicht geladen.
     */
    public List<Themenbereich> themenbereicheVon(Long studiengangId) {
        return themenbereichRepository.findByStudiengangIdOrderByNameAsc(studiengangId);
    }

    /** Lädt den Studiengang oder meldet verständlich, dass es ihn nicht gibt. */
    private Studiengang studiengangLaden(Long studiengangId) {
        if (studiengangId == null) {
            throw new IllegalArgumentException("Bitte zuerst einen Studiengang auswählen.");
        }
        // findById liefert ein Optional: entweder den Studiengang oder "nichts gefunden".
        return studiengangRepository.findById(studiengangId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Der Studiengang mit der Id " + studiengangId + " wurde nicht gefunden."));
    }
}
