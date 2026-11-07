package de.studienplaner.service;

import de.studienplaner.model.Modul;
import de.studienplaner.model.ModulStatus;
import de.studienplaner.model.Studiengang;
import de.studienplaner.model.Versuch;
import de.studienplaner.model.Versuchsergebnis;
import de.studienplaner.repository.ModulRepository;
import de.studienplaner.repository.StudiengangRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/**
 * Liefert die Knoten des Semesterbaums im Planer mit Summen und Warnungen.
 * Die Oberfläche zeigt sie nur an und rechnet nichts.
 */
@Service
public class PlanerService {

    private final StudiengangRepository studiengangRepository;
    private final ModulRepository modulRepository;
    private final ModulService modulService;
    private final StatistikService statistikService;

    public PlanerService(StudiengangRepository studiengangRepository, ModulRepository modulRepository,
                         ModulService modulService, StatistikService statistikService) {
        this.studiengangRepository = studiengangRepository;
        this.modulRepository = modulRepository;
        this.modulService = modulService;
        this.statistikService = statistikService;
    }

    /**
     * Alle Knoten in der Reihenfolge des Baums: Wurzel "Studienverlauf", Anerkannt, Nicht eingeplant,
     * dann die Semester 1 bis N (mindestens bis zur Regelstudienzeit, zum aktuellen Semester und zum
     * höchsten Semester eines Versuchs).
     * <ul>
     *   <li>Semester: Eingeplant = CP der Module mit einem GEPLANTEN Versuch dort, Bestanden = CP der
     *       Module mit einem BESTANDENEN Versuch dort. Nicht bestanden zählt nirgends.</li>
     *   <li>Anerkannt: Bestanden = Startwert des Profils plus CP der anerkannten Module (bestanden und
     *       nachgetragen oder ohne Semester beim bestandenen Versuch); Eingeplant leer.</li>
     *   <li>Nicht eingeplant: beide Spalten leer.</li>
     *   <li>Wurzel: Eingeplant = Summe aller Semester, Bestanden = erreichte CP laut Statistik,
     *       Warnungen = alle Warnungen aller Semester.</li>
     * </ul>
     */
    /** Ein bestandener Versuch ohne Semester gehört in keinen Semesterknoten; sein Modul zählt unter "Anerkannt" (wie in der Statistik). */
    private static boolean ohneSemester(Versuch bestanden) {
        return bestanden == null || bestanden.getSemester() == null;
    }

    @Transactional(readOnly = true)
    public List<PlanerKnoten> knoten(Long studiengangId) {
        Studiengang studiengang = studiengangRepository.findById(studiengangId)
                .orElseThrow(() -> new IllegalArgumentException("Das Profil wurde nicht gefunden."));
        List<Modul> module = modulRepository.findByStudiengangIdOrderByRegelsemesterAscNameAsc(studiengangId);

        int hoechstes = module.stream().flatMap(m -> m.getVersuche().stream())
                .map(Versuch::getSemester).filter(java.util.Objects::nonNull)
                .mapToInt(Integer::intValue).max().orElse(0);
        int anzahl = Math.min(Studienverlauf.MAX_SEMESTER, Math.max(hoechstes,
                Math.max(studiengang.getRegelstudienzeit(), studiengang.getAktuellesSemester())));

        List<PlanerKnoten> semesterKnoten = new ArrayList<>();
        int eingeplantGesamt = 0;
        List<String> alleWarnungen = new ArrayList<>();
        for (int n = 1; n <= anzahl; n++) {
            int eingeplant = 0;
            int bestanden = 0;
            List<String> warnungen = new ArrayList<>();
            for (Modul modul : module) {
                for (Versuch versuch : modul.getVersuche()) {
                    if (versuch.getSemester() == null || versuch.getSemester() != n) {
                        continue;
                    }
                    if (versuch.getErgebnis() == Versuchsergebnis.GEPLANT) {
                        eingeplant += modul.getCreditPoints();
                    } else if (versuch.getErgebnis() == Versuchsergebnis.BESTANDEN) {
                        bestanden += modul.getCreditPoints();
                    }
                    for (String text : ModulService.warnungen(modul, versuch, modulService.heute())) {
                        warnungen.add(modul.getName() + ": " + text);
                    }
                }
            }
            String name = SemesterName.imBaum(SemesterName.name(n, studiengang.getAktuellesSemester(), modulService.heute()),
                    n == studiengang.getAktuellesSemester());
            semesterKnoten.add(new PlanerKnoten(PlanerKnoten.Art.SEMESTER, n, name, eingeplant, bestanden,
                    warnungen));
            eingeplantGesamt += eingeplant;
            alleWarnungen.addAll(warnungen);
        }

        List<Modul> anerkannt = module.stream()
                .filter(m -> m.getStatus() == ModulStatus.BESTANDEN && (m.isNachgetragen() || ohneSemester(m.getBestandenerVersuch())))
                .toList();
        int anerkanntCp = studiengang.getErreichteCp()
                + anerkannt.stream().mapToInt(Modul::getCreditPoints).sum();

        List<PlanerKnoten> alle = new ArrayList<>();
        alle.add(new PlanerKnoten(PlanerKnoten.Art.WURZEL, 0, "Studienverlauf", eingeplantGesamt,
                statistikService.berechne(studiengang).erreichteCp(), alleWarnungen));
        alle.add(new PlanerKnoten(PlanerKnoten.Art.ANERKANNT, 0, "Anerkannt (" + anerkannt.size() + ")",
                null, anerkanntCp, List.of()));
        alle.add(new PlanerKnoten(PlanerKnoten.Art.NICHT_EINGEPLANT, 0,
                "Nicht eingeplant (" + modulService.nichtEingeplant(studiengangId).size() + ")",
                null, null, List.of()));
        alle.addAll(semesterKnoten);
        return alle;
    }
}
