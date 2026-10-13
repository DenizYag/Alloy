package de.studienplaner.service;

import de.studienplaner.model.Modul;
import de.studienplaner.model.ModulStatus;
import de.studienplaner.model.Modulbereich;
import de.studienplaner.model.Studiengang;
import de.studienplaner.repository.StudiengangRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/**
 * Berechnet CP, Notenschnitt und Fortschritt eines Studiengangs, auch pro Modulbereich.
 * <p>
 * Zwei Wege:
 * <ul>
 *   <li>{@link #statistikVon(Long)} für die Oberfläche: lädt das Profil und rechnet in einer
 *       Transaktion. Die UI bekommt nur das fertige DTO Statistik.</li>
 *   <li>{@link #berechne(Studiengang)} rechnet nur mit dem übergebenen Objekt, ohne Datenbank.
 *       Deshalb lässt es sich als reiner Unit-Test prüfen.</li>
 * </ul>
 */
@Service
public class StatistikService {

    private final StudiengangRepository studiengangRepository;

    public StatistikService(StudiengangRepository studiengangRepository) {
        this.studiengangRepository = studiengangRepository;
    }

    /**
     * Statistik für die Oberfläche.
     * {@code readOnly = true}: Die Transaktion liest nur. Innerhalb der Transaktion dürfen wir
     * die LAZY-Listen (Module, Versuche, Bereiche) lesen; nach außen geht nur das DTO.
     *
     * @throws IllegalArgumentException wenn es das Profil nicht gibt
     */
    @Transactional(readOnly = true)
    public Statistik statistikVon(Long studiengangId) {
        Studiengang studiengang = studiengangRepository.findById(studiengangId)
                .orElseThrow(() -> new IllegalArgumentException("Das Profil wurde nicht gefunden."));
        return berechne(studiengang);
    }

    public Statistik berechne(Studiengang studiengang) {
        int startCp = studiengang.getErreichteCp();

        // CP der bestandenen Module, getrennt nach "neu" und "nachgetragen".
        int neueCp = 0;
        int nachgetrageneCp = 0;

        // Für den gewichteten Schnitt: Summe (Note * CP) und Summe der CP mit Note.
        double summeNoteMalCp = 0;
        int cpMitNote = 0;

        for (Modul modul : studiengang.getModule()) {
            // Offene und nicht bestandene Module zählen nirgends mit.
            if (modul.getStatus() != ModulStatus.BESTANDEN) {
                continue;
            }

            if (modul.isNachgetragen()) {
                nachgetrageneCp += modul.getCreditPoints();
            } else {
                neueCp += modul.getCreditPoints();
            }

            // Die Note zählt auch bei nachgetragenen Modulen: Sie gehört zum Studium dazu.
            if (modul.getNote() != null) {
                summeNoteMalCp += modul.getNote() * modul.getCreditPoints();
                cpMitNote += modul.getCreditPoints();
            }
        }

        int erreichteCp = startCp + neueCp;
        int verbleibendeCp = Math.max(0, studiengang.getGesamtCp() - erreichteCp);
        int nochEinzutragendeCp = Math.max(0, startCp - nachgetrageneCp);

        // Ohne Noten gibt es keinen Schnitt (null statt einer irreführenden 0,0).
        Double notenschnitt = cpMitNote > 0 ? summeNoteMalCp / cpMitNote : null;

        List<BereichStatistik> bereiche = new ArrayList<>();
        for (Modulbereich bereich : studiengang.getModulbereiche()) {
            bereiche.add(berechneBereich(bereich, studiengang.getModule()));
        }
        // "Noch keine Daten": weder Module noch Bereiche angelegt.
        boolean hatDaten = !studiengang.getModule().isEmpty() || !studiengang.getModulbereiche().isEmpty();

        return new Statistik(erreichteCp, verbleibendeCp, nochEinzutragendeCp,
                notenschnitt, fortschritt(erreichteCp, studiengang.getGesamtCp()),
                studiengang.getGesamtCp(), bereiche, hatDaten);
    }

    /**
     * Ein Bereich, nach derselben Regel wie der ganze Studiengang:
     * erreichte CP = Start-CP des Bereichs + bestandene, nicht nachgetragene Module darin.
     * Gezählt werden alle bestandenen Module (auch nachgetragene), denn die Anzahl steckt
     * nicht in den Start-CP.
     */
    private BereichStatistik berechneBereich(Modulbereich bereich, List<Modul> alleModule) {
        int erreichteCp = bereich.getErreichteCp();
        int bestandeneModule = 0;
        for (Modul modul : alleModule) {
            // == vergleicht das Objekt: Innerhalb einer Transaktion gibt es jeden Bereich nur einmal.
            if (modul.getModulbereich() != bereich || modul.getStatus() != ModulStatus.BESTANDEN) {
                continue;
            }
            bestandeneModule++;
            if (!modul.isNachgetragen()) {
                erreichteCp += modul.getCreditPoints();
            }
        }

        Integer mindestModule = bereich.getMindestModule();
        boolean erfuellt = erreichteCp >= bereich.getMindestCp()
                && (mindestModule == null || bestandeneModule >= mindestModule);

        // Bereich ohne Mindest-CP: nichts zu erreichen, also gleich 100 %.
        double prozent = bereich.getMindestCp() <= 0 ? 100.0 : fortschritt(erreichteCp, bereich.getMindestCp());

        return new BereichStatistik(bereich.getName(), erreichteCp, bereich.getMindestCp(), prozent,
                bestandeneModule, mindestModule, bereich.getMaximalModule(), erfuellt);
    }

    private double fortschritt(int erreichteCp, int gesamtCp) {
        // Schutz vor Division durch 0 (eigentlich verhindert @Min(1) das schon).
        if (gesamtCp <= 0) {
            return 0;
        }
        // 100.0 statt 100: Sonst rechnet Java mit ganzen Zahlen und 90 / 180 wäre 0.
        double prozent = erreichteCp * 100.0 / gesamtCp;
        return Math.min(100.0, prozent);
    }
}
