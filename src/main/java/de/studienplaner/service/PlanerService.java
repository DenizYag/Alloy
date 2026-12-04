package de.studienplaner.service;

import de.studienplaner.model.Modul;
import de.studienplaner.model.ModulStatus;
import de.studienplaner.model.Studiengang;
import de.studienplaner.model.Versuch;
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
     *   <li>Wurzel: Eingeplant = CP jedes eingeplanten Moduls einmal (P2), Bestanden = erreichte CP laut Statistik,
     *       Warnungen = alle Warnungen aller Semester.</li>
     * </ul>
     */
    /** Ein bestandener Versuch ohne Semester gehört in keinen Semesterknoten; sein Modul zählt unter "Anerkannt" (wie in der Statistik). */
    private static boolean ohneSemester(Versuch bestanden) {
        return bestanden == null || bestanden.getSemester() == null;
    }

    @Transactional(readOnly = true)
    public List<PlanerKnoten> knoten(Long studiengangId) {
        return daten(studiengangId).knoten();
    }

    /** P5: alles, was der Klausur-Planer beim Laden braucht, aus EINEM Lesen der Module: Baum, Statistik, Modulzeilen und „Nicht eingeplant“. */
    public record Daten(List<PlanerKnoten> knoten, Statistik statistik, List<ModulZeile> module, List<ModulZeile> nichtEingeplant) { }

    @Transactional(readOnly = true)
    public Daten daten(Long studiengangId) {
        Studiengang studiengang = studiengangRepository.findById(studiengangId)
                .orElseThrow(() -> new IllegalArgumentException(Sprache.t("Das Profil wurde nicht gefunden.", "The profile was not found.")));
        List<Modul> module = modulRepository.findByStudiengangIdOrderByRegelsemesterAscNameAsc(studiengangId);

        int hoechstes = module.stream().flatMap(m -> m.getVersuche().stream())
                .map(Versuch::getSemester).filter(java.util.Objects::nonNull)
                .mapToInt(Integer::intValue).max().orElse(0);
        int anzahl = SemesterListeText.letztes(studiengang.getRegelstudienzeit(), studiengang.getAktuellesSemester(), hoechstes);
        // P2: alle LP-Summen aus EINER Rechnung (StatistikService): je Semester jedes Modul einmal
        Statistik statistik = statistikService.berechne(studiengang);

        List<PlanerKnoten> semesterKnoten = new ArrayList<>();
        int bestandenInSemestern = 0;
        List<String> alleWarnungen = new ArrayList<>();
        for (int n = 1; n <= anzahl; n++) {
            int eingeplant = statistik.eingeplanteCpJeSemester().getOrDefault(n, 0);
            int bestanden = statistik.bestandeneCpJeSemester().getOrDefault(n, 0);
            List<String> warnungen = new ArrayList<>();
            for (Modul modul : module) {
                for (Versuch versuch : modul.getVersuche()) {
                    if (versuch.getSemester() == null || versuch.getSemester() != n) {
                        continue;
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
            bestandenInSemestern += bestanden;
            alleWarnungen.addAll(warnungen);
        }
        // P2: die Wurzel zählt jedes eingeplante Modul einmal (auch wenn es in S3 und S4 steht)
        int eingeplantGesamt = module.stream().filter(m -> !m.getGeplanteVersuche().isEmpty()).mapToInt(Modul::getCreditPoints).sum();

        // Ein nachgetragenes Modul hat nie ein Semester (ModulService.modulAendern); die Liste zählt dieselben Module wie die LP.
        List<Modul> anerkannt = module.stream()
                .filter(m -> m.getStatus() == ModulStatus.BESTANDEN && (m.isNachgetragen() || ohneSemester(m.getBestandenerVersuch())))
                .toList();
        // P2: Anerkannt = erreichte LP (Statistik) minus die LP in den Semestern, keine eigene Summe
        int anerkanntCp = statistik.erreichteCp() - bestandenInSemestern;

        List<PlanerKnoten> alle = new ArrayList<>();
        alle.add(new PlanerKnoten(PlanerKnoten.Art.WURZEL, 0, Sprache.t("Studienverlauf", "Study progress"), eingeplantGesamt,
                statistik.erreichteCp(), alleWarnungen));
        alle.add(new PlanerKnoten(PlanerKnoten.Art.ANERKANNT, 0, Sprache.t("Anerkannt (", "Credited (") + anerkannt.size() + ")",
                null, anerkanntCp, List.of()));
        List<ModulZeile> nichtEingeplant = modulService.nichtEingeplant(module);
        alle.add(new PlanerKnoten(PlanerKnoten.Art.NICHT_EINGEPLANT, 0,
                Sprache.t("Nicht eingeplant (", "Not scheduled (") + nichtEingeplant.size() + ")",
                null, null, List.of()));
        alle.addAll(semesterKnoten);
        return new Daten(alle, statistik, modulService.zeilen(module), nichtEingeplant);
    }
}
