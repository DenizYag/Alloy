package de.studienplaner.service;

import de.studienplaner.model.KalenderArt;
import de.studienplaner.model.KalenderTyp;
import de.studienplaner.model.Pruefungsform;
import de.studienplaner.service.LernplanAnalyse.Belegt;
import de.studienplaner.service.LernplanAnalyse.Eingabe;
import de.studienplaner.service.LernplanAnalyse.ModulEingabe;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Sammelt für die Analyse des Lernplaners alles aus der Datenbank (Module mit geplanter Prüfung, erledigte und geplante Lerneinheiten,
 * belegte Zeiten, Optionen) und ruft die reine {@link LernplanAnalyse}. Gespeichert wird hier nichts.
 */
@Service
@Transactional(readOnly = true)
public class LernplanService {

    private final KlausurService klausurService;
    private final ModulService modulService;
    private final KalenderService kalenderService;
    private final EinstellungService einstellungService;

    public LernplanService(KlausurService klausurService, ModulService modulService, KalenderService kalenderService,
                           EinstellungService einstellungService) {
        this.klausurService = klausurService;
        this.modulService = modulService;
        this.kalenderService = kalenderService;
        this.einstellungService = einstellungService;
    }

    public LocalDate heute() {
        return kalenderService.heute();
    }

    /** Das aktuelle Semester des Profils als Text ("WiSe 2026/27"), wie der Planer es zählt. */
    public String semesterText(Long profilId) {
        int semester = klausurService.aktuellesSemester(profilId);
        return KlausurGruppen.zeitText(semester, semester, heute());
    }

    /** Ein neuer Entwurf mit den Standards des Profils (Planstart heute, Standard-Ziel-Stufe aus den Optionen). */
    public LernplanEntwurf neuerEntwurf(Long profilId, String semesterText) {
        return new LernplanEntwurf(heute(), einstellungService.lernOptionen(profilId).zielStufe(), semesterText);
    }

    /** Die Module, die im Plan stehen können: alle mit einem geplanten Prüfungsversuch (bestandene nie), früheste Prüfung zuerst. */
    public List<Long> modulIds(Long profilId) {
        return eingabe(profilId, neuerEntwurf(profilId, "")).module().stream().map(ModulEingabe::id).toList();
    }

    public LernplanAnalyse.Ergebnis analyse(Long profilId, LernplanEntwurf entwurf) {
        return LernplanAnalyse.analysiere(eingabe(profilId, entwurf));
    }

    /** Leere Prüfungsform gilt als Klausur; Referat, Ausarbeitung, Praktikumsabschluss usw. sind keine. */
    static boolean istKlausur(Pruefungsform form) {
        return form == null || form == Pruefungsform.KLAUSUR || form == Pruefungsform.MUENDLICH;
    }

    Eingabe eingabe(Long profilId, LernplanEntwurf entwurf) {
        LocalDate heute = heute();
        LernOptionen optionen = entwurf.angewendet(einstellungService.lernOptionen(profilId));
        Map<Long, ModulBestand> bestand = modulService.bestandVon(profilId).stream()
                .collect(Collectors.toMap(ModulBestand::id, b -> b, (a, b) -> a));
        // je Modul der nächste geplante Versuch (mit Datum ab heute, sonst irgendein geplanter Versuch ohne Termin)
        Map<Long, LocalDate> pruefung = new LinkedHashMap<>();
        for (KlausurZeile z : klausurService.klausurUebersicht(profilId, false)) {
            if (!bestand.containsKey(z.modulId()) || bestand.get(z.modulId()).bestandene() > 0) {
                continue;
            }
            LocalDate datum = z.datum() != null && !z.datum().isBefore(heute) ? z.datum() : null;
            pruefung.merge(z.modulId(), datum == null ? LocalDate.MAX : datum, (a, b) -> a.isBefore(b) ? a : b);
        }
        LocalDate letzte = pruefung.values().stream().filter(d -> d != LocalDate.MAX).max(Comparator.naturalOrder()).orElse(heute);
        List<KalenderTermin> termine = kalenderService.termineImZeitraum(profilId, entwurf.planStart().minusMonths(6), letzte);

        List<ModulEingabe> module = new ArrayList<>();
        pruefung.forEach((id, datum) -> {
            ModulBestand m = bestand.get(id);
            LocalDate termin = datum == LocalDate.MAX ? null : datum;
            int erledigt = 0;
            int geplant = 0;
            for (KalenderTermin t : termine) {
                if (t.art() != KalenderArt.LERNEINHEIT || !m.name().equals(t.modulName())) {
                    continue;
                }
                int minuten = t.ende() == null ? optionen.einheitMinuten() : (int) Duration.between(t.start(), t.ende()).toMinutes();
                if (t.aufgabeErledigt()) {
                    erledigt += minuten;
                } else if (!t.start().toLocalDate().isBefore(heute) && (termin == null || t.start().toLocalDate().isBefore(termin))) {
                    geplant += minuten;
                }
            }
            Pruefungsform form = m.info() == null ? null : m.info().pruefungsform();
            Integer eigen = m.info() == null ? null : m.info().eigenerLernaufwandStunden();
            module.add(new ModulEingabe(id, m.name(), m.cp(), termin, istKlausur(form), eigen, entwurf.ziel(id), erledigt, geplant));
        });
        return new Eingabe(heute, entwurf.planStart(), module, belegt(termine, entwurf, optionen), optionen);
    }

    /** Alle Kalendereinträge mit Uhrzeit blockieren die Lernzeit (ohne Sonderregel), dazu die Pause des Entwurfs. */
    private static List<Belegt> belegt(List<KalenderTermin> termine, LernplanEntwurf entwurf, LernOptionen optionen) {
        List<Belegt> belegt = new ArrayList<>();
        for (KalenderTermin t : termine) {
            boolean mitUhrzeit = t.typ() == KalenderTyp.FESTER_TERMIN || t.art() == KalenderArt.ARBEIT
                    || (t.klausur() != null && !t.klausur().ganztaegig());
            if (mitUhrzeit && t.ende() != null && t.start().toLocalDate().equals(t.ende().toLocalDate())) {
                belegt.add(new Belegt(t.start().toLocalDate(), t.start().toLocalTime(), t.ende().toLocalTime()));
            }
        }
        if (entwurf.pauseVon() != null && entwurf.pauseBis() != null) {
            for (LocalDate tag = entwurf.pauseVon(); !tag.isAfter(entwurf.pauseBis()); tag = tag.plusDays(1)) {
                belegt.add(new Belegt(tag, LocalTime.MIN, LocalTime.of(23, 59)));
            }
        }
        return belegt;
    }
}
