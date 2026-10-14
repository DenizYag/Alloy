package de.studienplaner.service;

import de.studienplaner.model.Modul;
import de.studienplaner.model.ModulStatus;
import de.studienplaner.model.Modulbereich;
import de.studienplaner.model.Studiengang;
import de.studienplaner.model.Versuch;
import de.studienplaner.repository.StudiengangRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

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

    /**
     * Wie der Notendurchschnitt gekürzt wird: auf NOTEN_STELLEN Stellen, DOWN = weitere Stellen
     * werden ohne Rundung gestrichen (1,666… → 1,66).
     * Quelle: PO MIN B.Sc. § 15 Abs. 3 Satz 3 (für die Gesamtnote entsprechend): "Die beiden ersten
     * Dezimalstellen hinter dem Komma werden berücksichtigt, alle weiteren Stellen werden ohne
     * Rundung gestrichen." Die Fachspezifischen Bestimmungen WI können abweichen, noch nicht geprüft.
     * Bewusst NICHT eingebaut: die Zuordnung auf Notenstufen (1,0 / 1,3 / 1,7 …). Diese Tabelle gilt
     * in der PO bei Teilleistungen eines Moduls; ob sie für die Gesamtnote gilt, ist offen.
     */
    public static final RoundingMode NOTEN_RUNDUNG = RoundingMode.DOWN;

    // Zwei Nachkommastellen laut PO § 15 Abs. 3 Satz 3.
    private static final int NOTEN_STELLEN = 2;

    // Stellen für die Division vor dem Kürzen. Genug, damit z. B. 1,8499999… nicht entsteht.
    private static final int ZWISCHEN_STELLEN = 10;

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

        // CP ALLER bestandenen Module, nachgetragen oder nicht. Der Startwert im Profil enthält
        // nur CP, die NICHT als Modul in der App stehen; deshalb zählt jedes Modul hier mit.
        int modulCp = 0;

        // Für den gewichteten Schnitt: Summe (Note * CP) und Summe der CP mit Note.
        // BigDecimal statt double: rechnet mit Dezimalstellen exakt (1,7 * 6 = 10,2 genau).
        BigDecimal summeNoteMalCp = BigDecimal.ZERO;
        int cpMitNote = 0;

        for (Modul modul : studiengang.getModule()) {
            // Offene und nicht bestandene Module zählen nirgends mit.
            if (modul.getStatus() != ModulStatus.BESTANDEN) {
                continue;
            }

            modulCp += modul.getCreditPoints();

            // Die Note zählt auch bei nachgetragenen Modulen: Sie gehört zum Studium dazu.
            // "B" (bestanden ohne Note) zählt oben zu den CP, aber NICHT zum Schnitt: Die Gesamtnote
            // ist das gewichtete Mittel aller BENOTETEN Modulprüfungen (PO; FSB noch nicht geprüft).
            if (modul.getNote() != null) {
                // valueOf(double) nimmt die kurze Dezimaldarstellung ("1.7"), nicht 1,69999…
                BigDecimal note = BigDecimal.valueOf(modul.getNote());
                summeNoteMalCp = summeNoteMalCp.add(note.multiply(BigDecimal.valueOf(modul.getCreditPoints())));
                cpMitNote += modul.getCreditPoints();
            }
        }

        int erreichteCp = startCp + modulCp;
        int verbleibendeCp = Math.max(0, studiengang.getGesamtCp() - erreichteCp);

        // Ohne Noten gibt es keinen Schnitt (null statt einer irreführenden 0,0).
        BigDecimal notenschnitt = cpMitNote > 0 ? notenschnitt(summeNoteMalCp, cpMitNote) : null;

        List<BereichStatistik> bereiche = new ArrayList<>();
        for (Modulbereich bereich : studiengang.getModulbereiche()) {
            bereiche.add(berechneBereich(bereich, studiengang.getModule()));
        }
        // Eingeplante CP je Semester: Ein Modul zählt in JEDEM Semester, in dem es eingeplant ist (R6).
        // TreeMap hält die Semester sortiert; merge addiert die CP pro Semester auf.
        Map<Integer, Integer> eingeplanteCp = new TreeMap<>();
        Map<Integer, Integer> bestandeneCp = new TreeMap<>();
        for (Modul modul : studiengang.getModule()) {
            for (Versuch geplant : modul.getGeplanteVersuche()) {
                eingeplanteCp.merge(geplant.getSemester(), modul.getCreditPoints(), Integer::sum);
            }
            // Bestandene CP je Semester: das Semester des bestandenen Versuchs (unbekannt = nirgends).
            Versuch bestanden = modul.getBestandenerVersuch();
            if (bestanden != null && bestanden.getSemester() != null) {
                bestandeneCp.merge(bestanden.getSemester(), modul.getCreditPoints(), Integer::sum);
            }
        }

        // "Noch keine Daten": weder Module noch Bereiche angelegt.
        boolean hatDaten = !studiengang.getModule().isEmpty() || !studiengang.getModulbereiche().isEmpty();

        return new Statistik(erreichteCp, verbleibendeCp,
                notenschnitt, fortschritt(erreichteCp, studiengang.getGesamtCp()),
                studiengang.getGesamtCp(), bereiche, hatDaten, modulCp, eingeplanteCp,
                bestandeneCp);
    }

    /**
     * Ein Bereich, nach derselben Regel wie der ganze Studiengang:
     * erreichte CP = Start-CP des Bereichs + CP aller bestandenen Module darin (auch nachgetragene).
     * Der Modulzähler zählt ebenfalls alle bestandenen Module des Bereichs.
     */
    private BereichStatistik berechneBereich(Modulbereich bereich, List<Modul> alleModule) {
        int modulCp = 0;
        int bestandeneModule = 0;
        int angelegteModulCp = 0;
        for (Modul modul : alleModule) {
            // == vergleicht das Objekt: Innerhalb einer Transaktion gibt es jeden Bereich nur einmal.
            if (modul.getModulbereich() != bereich) {
                continue;
            }
            angelegteModulCp += modul.getCreditPoints();
            if (modul.getStatus() != ModulStatus.BESTANDEN) {
                continue;
            }
            bestandeneModule++;
            modulCp += modul.getCreditPoints();
        }
        // Angelegt = alle Module im Bereich (nicht nur bestandene) plus Startwert des Bereichs.
        int angelegteCp = bereich.getErreichteCp() + angelegteModulCp;
        int erreichteCp = bereich.getErreichteCp() + modulCp;

        Integer mindestModule = bereich.getMindestModule();
        boolean erfuellt = erreichteCp >= bereich.getMindestCp()
                && (mindestModule == null || bestandeneModule >= mindestModule);

        // Bereich ohne Mindest-CP: nichts zu erreichen, also gleich 100 %.
        double prozent = bereich.getMindestCp() <= 0 ? 100.0 : fortschritt(erreichteCp, bereich.getMindestCp());

        // Pflichtbereich: Die Module, die die Mindest-CP füllen, müssen alle angelegt sein.
        String warnung = null;
        if (bereich.isPflichtbereich() && angelegteCp < bereich.getMindestCp()) {
            warnung = "Pflichtbereich '" + bereich.getName() + "': Es sind erst " + angelegteCp + " von "
                    + bereich.getMindestCp() + " CP als Module angelegt. Lege die fehlenden Module an ("
                    + (bereich.getMindestCp() - angelegteCp) + " CP).";
        }

        return new BereichStatistik(bereich.getName(), erreichteCp, bereich.getMindestCp(), prozent,
                bestandeneModule, mindestModule, bereich.getMaximalModule(), erfuellt, bereich.getId(), modulCp,
                bereich.isPflichtbereich(), angelegteCp, warnung);
    }

    /**
     * Summe (Note * CP) / Summe CP: erst mit ZWISCHEN_STELLEN teilen, dann auf
     * NOTEN_STELLEN Stellen nach NOTEN_RUNDUNG kürzen. Beispiel: 30 / 18 = 1,666… → 1,66.
     */
    static BigDecimal notenschnitt(BigDecimal summeNoteMalCp, int cpMitNote) {
        BigDecimal genau = summeNoteMalCp.divide(BigDecimal.valueOf(cpMitNote), ZWISCHEN_STELLEN, RoundingMode.HALF_UP);
        return genau.setScale(NOTEN_STELLEN, NOTEN_RUNDUNG);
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
