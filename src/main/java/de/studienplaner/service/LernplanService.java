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

    /** Die wählbaren Semester: alle mit einem Versuch im Profil plus das aktuelle und das nächste. */
    public List<LernplanSemester.Wahl> semesterOptionen(Long profilId) {
        List<Integer> vorkommend = klausurService.klausurUebersicht(profilId, true).stream().map(KlausurZeile::semester).toList();
        return LernplanSemester.optionen(vorkommend, klausurService.aktuellesSemester(profilId), heute());
    }

    /** Ein neuer Entwurf mit den Standards des Profils: aktuelles Semester, Planstart heute, Standard-Ziel-Stufe aus den Optionen. */
    public LernplanEntwurf neuerEntwurf(Long profilId) {
        List<LernplanSemester.Wahl> optionen = semesterOptionen(profilId);
        return new LernplanEntwurf(heute(), einstellungService.lernOptionen(profilId).zielStufe(),
                LernplanSemester.vorbelegung(optionen, klausurService.aktuellesSemester(profilId)));
    }

    /** Die Module, die im Plan stehen können: alle mit einem geplanten Prüfungsversuch im Semester, früheste Prüfung zuerst. */
    public List<Long> modulIds(Long profilId, LernplanEntwurf entwurf) {
        return eingabe(profilId, entwurf).module().stream().map(ModulEingabe::id).toList();
    }

    /** Wirkung einer Gegenmaßnahme auf die Abdeckung eines Moduls in Prozent (vorher, nachher). */
    public record Wirkung(int vorher, int nachher) { }

    /** "Mehr Tage vor der Klausur lernen" (Intensivphase +2 Wochen); null, wenn sie schon die längste Dauer hat. */
    public Wirkung intensivWirkung(Long profilId, LernplanEntwurf entwurf, long modulId) {
        LernOptionen basis = einstellungService.lernOptionen(profilId);
        if (entwurf.angewendet(basis).intensivWochen() >= 6) {
            return null;
        }
        LernplanEntwurf probe = entwurf.kopie();
        probe.intensivVerlaengern();
        return new Wirkung(prozent(profilId, entwurf, modulId), prozent(profilId, probe, modulId));
    }

    /** "Ziel auf <niedrigere Stufe> senken"; null, wenn das Modul schon auf Rookie steht. */
    public Wirkung zielWirkung(Long profilId, LernplanEntwurf entwurf, long modulId) {
        if (entwurf.ziel(modulId) == Lernstufe.ROOKIE) {
            return null;
        }
        LernplanEntwurf probe = entwurf.kopie();
        probe.setZiel(modulId, entwurf.ziel(modulId) == Lernstufe.NERD ? Lernstufe.BOSS : Lernstufe.ROOKIE);
        return new Wirkung(prozent(profilId, entwurf, modulId), prozent(profilId, probe, modulId));
    }

    private int prozent(Long profilId, LernplanEntwurf entwurf, long modulId) {
        return analyse(profilId, entwurf).module().stream().filter(m -> m.id() == modulId).findFirst()
                .map(LernplanAnalyse.ModulErgebnis::abdeckungProzent).orElse(0);
    }

    /** Anzeigename je Modul im Wochenplan: das Kürzel, sonst der Name. */
    public Map<Long, String> anzeigeNamen(Long profilId) {
        Map<Long, String> namen = new LinkedHashMap<>();
        for (ModulBestand m : modulService.bestandVon(profilId)) {
            String kuerzel = m.info() == null ? null : m.info().kuerzel();
            namen.put(m.id(), kuerzel != null && !kuerzel.isBlank() ? kuerzel : m.name());
        }
        return namen;
    }

    /** Die belegten Termine zwischen zwei Tagen für die Wochenansicht (fester Termin mit Uhrzeit, Arbeit, Klausur mit Uhrzeit). */
    public List<KalenderTermin> belegteTermine(Long profilId, LocalDate von, LocalDate bis) {
        return kalenderService.termineImZeitraum(profilId, von, bis).stream()
                .filter(t -> t.ende() != null && !t.ganztaegig() && (t.typ() == KalenderTyp.FESTER_TERMIN))
                .toList();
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
            if (z.semester() == null || z.semester() != entwurf.semester().nummer()) {
                continue; // nur Prüfungen des gewählten Semesters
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
