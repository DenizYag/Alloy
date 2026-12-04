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
                .orElseThrow(() -> new IllegalArgumentException(Sprache.t("Das Profil wurde nicht gefunden.", "The profile was not found.")));
        return berechne(studiengang);
    }

    /** Gesamtübersicht der Module für das rechte Feld der Modulansicht. */
    @Transactional(readOnly = true)
    public ModulUebersicht modulUebersichtVon(Long studiengangId) {
        Studiengang studiengang = studiengangRepository.findById(studiengangId)
                .orElseThrow(() -> new IllegalArgumentException(Sprache.t("Das Profil wurde nicht gefunden.", "The profile was not found.")));
        return modulUebersicht(studiengang);
    }

    /** Ohne Datenbank: Anzahl, CP bestanden/offen und die Gesamtnote bisher. */
    public ModulUebersicht modulUebersicht(Studiengang studiengang) {
        int bestanden = 0;
        for (Modul modul : studiengang.getModule()) {
            if (modul.getStatus() == ModulStatus.BESTANDEN) {
                bestanden += modul.getCreditPoints();
            }
        }
        Statistik statistik = berechne(studiengang);
        // Offen = Gesamt-LP des Profils minus erreichte LP (eine Rechnung, OffeneLp); die Summe der Module zählt nicht.
        return new ModulUebersicht(studiengang.getModule().size(), bestanden, statistik.verbleibendeCp(), studiengang.getGesamtCp(),
                statistik.notenschnitt());
    }

    /**
     * P2: Die EINE Rechnung für erreichte LP: Startwert des Profils plus CP ALLER bestandenen Module, nachgetragen oder nicht. Der
     * Startwert enthält nur CP, die NICHT als Modul in der App stehen; deshalb zählt jedes Modul mit. Offene und nicht bestandene zählen nicht.
     */
    static int erreichteLp(Studiengang studiengang) {
        return studiengang.getErreichteCp() + studiengang.getModule().stream()
                .filter(m -> m.getStatus() == ModulStatus.BESTANDEN).mapToInt(Modul::getCreditPoints).sum();
    }

    public Statistik berechne(Studiengang studiengang) {
        int erreichteCp = erreichteLp(studiengang);
        int modulCp = erreichteCp - studiengang.getErreichteCp();

        // Gesamtnote: bestandene Module mit Note, LP und Faktor (Wertung); gerechnet wird in Notenrechnung.
        List<Notenrechnung.Eintrag> eintraege = new ArrayList<>();

        for (Modul modul : studiengang.getModule()) {
            // Offene und nicht bestandene Module zählen nirgends mit.
            if (modul.getStatus() != ModulStatus.BESTANDEN) {
                continue;
            }

            // Die Note zählt auch bei nachgetragenen Modulen: Sie gehört zum Studium dazu.
            // "B" (bestanden ohne Note) zählt oben zu den CP, aber NICHT zum Schnitt: Die Gesamtnote
            // ist das gewichtete Mittel aller BENOTETEN Modulprüfungen (Eintrag ohne Note zählt nicht).
            eintraege.add(Notenrechnung.Eintrag.von(modul.getNote(), modul.getCreditPoints(),
                    modul.getWirksameWertung().getFaktor()));
        }

        int verbleibendeCp = OffeneLp.profilZahl(studiengang.getGesamtCp(), erreichteCp);

        // Ohne Noten gibt es keinen Schnitt (null statt einer irreführenden 0,0).
        BigDecimal notenschnitt = Notenrechnung.gesamtnote(eintraege).orElse(null);

        List<BereichStatistik> bereiche = new ArrayList<>();
        for (Modulbereich bereich : BereichsReihenfolge.sortiert(studiengang.getModulbereiche())) {
            bereiche.add(berechneBereich(bereich, studiengang.getModule()));
        }
        // Eingeplante CP je Semester: Ein Modul zählt in JEDEM Semester, in dem es eingeplant ist (R6), dort aber nur einmal
        // (P2: 1. und 2. Termin im selben Semester). TreeMap hält die Semester sortiert; merge addiert die CP pro Semester auf.
        Map<Integer, Integer> eingeplanteCp = new TreeMap<>();
        Map<Integer, Integer> bestandeneCp = new TreeMap<>();
        for (Modul modul : studiengang.getModule()) {
            modul.getGeplanteVersuche().stream().map(Versuch::getSemester).distinct()
                    .forEach(semester -> eingeplanteCp.merge(semester, modul.getCreditPoints(), Integer::sum));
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
        int anzahlModule = 0;
        List<Notenrechnung.Eintrag> noten = new ArrayList<>();
        for (Modul modul : alleModule) {
            // == vergleicht das Objekt: Innerhalb einer Transaktion gibt es jeden Bereich nur einmal.
            if (modul.getModulbereich() != bereich) {
                continue;
            }
            angelegteModulCp += modul.getCreditPoints();
            anzahlModule++;
            if (modul.getStatus() != ModulStatus.BESTANDEN) {
                continue;
            }
            bestandeneModule++;
            // Ø im Bereich: jedes Modul mit Faktor 1 (die Wertung gilt für die Gesamtnote, nicht für den Bereichs-Ø).
            noten.add(Notenrechnung.Eintrag.von(modul.getNote(), modul.getCreditPoints(), 1));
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
            warnung = Sprache.englisch()
                    ? "In the required area '" + bereich.getName() + "' " + (bereich.getMindestCp() - angelegteCp) + " "
                            + Leistungseinheit.name() + " are still missing as modules. Add the missing modules."
                    : "Im Pflichtbereich '" + bereich.getName() + "' fehlen noch "
                            + (bereich.getMindestCp() - angelegteCp) + " " + Leistungseinheit.name() + " als Module. Lege die fehlenden Module an.";
        }

        return new BereichStatistik(bereich.getName(), erreichteCp, bereich.getMindestCp(), prozent,
                bestandeneModule, mindestModule, bereich.getMaximalModule(), erfuellt, bereich.getId(), modulCp,
                bereich.isPflichtbereich(), angelegteCp, warnung, anzahlModule, angelegteModulCp,
                Notenrechnung.gesamtnote(noten).orElse(null), bereich.getWertung(), BereichsFarbe.wirksam(bereich).name(),
                OffeneLp.bereich(bereich.getMindestCp(), erreichteCp));
    }

    /** Anteil erreichter LP am Ziel in Prozent, höchstens 100 (P6: auch der Balken im Menü rechnet hier). */
    public static double fortschritt(int erreichteCp, int gesamtCp) {
        // Schutz vor Division durch 0 (eigentlich verhindert @Min(1) das schon).
        if (gesamtCp <= 0) {
            return 0;
        }
        // 100.0 statt 100: Sonst rechnet Java mit ganzen Zahlen und 90 / 180 wäre 0.
        double prozent = erreichteCp * 100.0 / gesamtCp;
        return Math.min(100.0, prozent);
    }
}
