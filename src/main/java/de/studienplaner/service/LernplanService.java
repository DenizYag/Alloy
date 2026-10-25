package de.studienplaner.service;

import de.studienplaner.model.KalenderArt;
import de.studienplaner.model.KalenderTyp;
import de.studienplaner.model.Pruefungsform;
import de.studienplaner.service.LernplanAnalyse.Belegt;
import de.studienplaner.service.LernplanAnalyse.Eingabe;
import de.studienplaner.service.LernplanAnalyse.ModulEingabe;
import de.studienplaner.model.Kalendereintrag;
import de.studienplaner.model.Lernplan;
import de.studienplaner.model.LernplanModul;
import de.studienplaner.repository.KalendereintragRepository;
import de.studienplaner.repository.LernplanModulRepository;
import de.studienplaner.repository.LernplanRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import de.studienplaner.model.KalenderArt;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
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
    private final LernplanRepository lernplanRepository;
    private final LernplanModulRepository lernplanModulRepository;
    private final KalendereintragRepository kalenderRepository;

    public LernplanService(KlausurService klausurService, ModulService modulService, KalenderService kalenderService,
                           EinstellungService einstellungService, LernplanRepository lernplanRepository,
                           LernplanModulRepository lernplanModulRepository, KalendereintragRepository kalenderRepository) {
        this.klausurService = klausurService;
        this.modulService = modulService;
        this.kalenderService = kalenderService;
        this.einstellungService = einstellungService;
        this.lernplanRepository = lernplanRepository;
        this.lernplanModulRepository = lernplanModulRepository;
        this.kalenderRepository = kalenderRepository;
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
        // Beim Bearbeiten ersetzen die neuen Einheiten die offenen ab heute: Sie zählen weder als geplant noch als belegt.
        Set<Long> ersetzte = entwurf.planId() == null ? Set.of() : kalenderRepository.findByLernplanId(entwurf.planId()).stream()
                .filter(e -> !e.getStartdatum().isBefore(heute) && kalenderService.erledigteVorkommen(e.getId()).isEmpty())
                .map(Kalendereintrag::getId).collect(Collectors.toSet());
        List<KalenderTermin> termine = kalenderService.termineImZeitraum(profilId, entwurf.planStart().minusMonths(6), letzte).stream()
                .filter(t -> !ersetzte.contains(t.eintragId())).toList();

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

    // ---------------------------------------------------------------- Pläne speichern, lesen, ändern

    /** Alle gespeicherten Pläne des Profils mit Fortschritt (erledigte von geplanten Minuten je Modul). */
    public List<LernplanPlan> plaene(Long profilId) {
        Map<Long, ModulBestand> bestand = modulService.bestandVon(profilId).stream()
                .collect(Collectors.toMap(ModulBestand::id, b -> b, (a, b) -> a));
        List<LernplanPlan> plaene = new ArrayList<>();
        for (Lernplan plan : lernplanRepository.findByStudiengangIdOrderByIdAsc(profilId)) {
            plaene.add(planVon(plan, bestand));
        }
        return plaene;
    }

    private LernplanPlan planVon(Lernplan plan, Map<Long, ModulBestand> bestand) {
        List<Kalendereintrag> einheiten = kalenderRepository.findByLernplanId(plan.getId());
        Map<Long, int[]> minuten = new LinkedHashMap<>(); // Modul -> {geplant, erledigt}
        int offene = 0;
        for (Kalendereintrag e : einheiten) {
            boolean erledigt = !kalenderService.erledigteVorkommen(e.getId()).isEmpty();
            offene += erledigt ? 0 : 1;
            if (e.getModul() != null) {
                int[] summe = minuten.computeIfAbsent(e.getModul().getId(), k -> new int[2]);
                int dauer = (int) Duration.between(e.getBeginn(), e.getEnde()).toMinutes();
                summe[0] += dauer;
                summe[1] += erledigt ? dauer : 0;
            }
        }
        List<LernplanPlan.ModulFortschritt> module = new ArrayList<>();
        for (LernplanModul lm : lernplanModulRepository.findByLernplanId(plan.getId())) {
            ModulBestand b = bestand.get(lm.getModulId());
            if (b == null) {
                continue; // das Modul gibt es nicht mehr
            }
            int[] summe = minuten.getOrDefault(lm.getModulId(), new int[2]);
            module.add(new LernplanPlan.ModulFortschritt(b.name(), Lernstufe.valueOf(lm.getZielStufe()),
                    Lernstufenbewertung.bewerte(summe[0], b.cp()), summe[1], summe[0]));
        }
        return new LernplanPlan(plan.getId(), plan.getName(), plan.getSemesterText(), plan.isAktiv(), offene, module);
    }

    /** Gibt es schon einen Plan für dieses Semester (außer dem, der gerade bearbeitet wird)? */
    public Optional<LernplanPlan> planFuerSemester(Long profilId, int semesterNummer, Long ausser) {
        Map<Long, ModulBestand> bestand = modulService.bestandVon(profilId).stream()
                .collect(Collectors.toMap(ModulBestand::id, b -> b, (a, b) -> a));
        return lernplanRepository.findByStudiengangIdAndSemesterNummer(profilId, semesterNummer).stream()
                .filter(p -> !p.getId().equals(ausser)).findFirst().map(p -> planVon(p, bestand));
    }

    /** Der Entwurf eines gespeicherten Plans zum Bearbeiten (Planstart nie vor heute). */
    public LernplanEntwurf entwurfVon(Long planId) {
        Lernplan plan = lernplanLaden(planId);
        LocalDate heute = heute();
        LernplanEntwurf entwurf = new LernplanEntwurf(plan.getPlanStart() == null || plan.getPlanStart().isBefore(heute) ? heute
                : plan.getPlanStart(), Lernstufe.valueOf(plan.getZielStufe()),
                new LernplanSemester.Wahl(plan.getSemesterNummer(), plan.getSemesterText()));
        entwurf.setName(plan.getName());
        entwurf.setPlanId(planId);
        for (LernplanModul lm : lernplanModulRepository.findByLernplanId(planId)) {
            entwurf.setZiel(lm.getModulId(), Lernstufe.valueOf(lm.getZielStufe()));
        }
        return entwurf;
    }

    /** Die Zusammenfassung für Schritt 3 (nach dem aktuellen Stand der Analyse). */
    public String zusammenfassung(Long profilId, LernplanEntwurf entwurf) {
        LernplanAnalyse.Ergebnis e = analyse(profilId, entwurf);
        List<LernplanAnalyse.ModulErgebnis> imPlan = e.module().stream().filter(m -> LernplanStatus.von(m) != null).toList();
        java.util.Set<Lernstufe> ziele = imPlan.stream().map(m -> entwurf.ziel(m.id())).collect(Collectors.toSet());
        LocalDate von = e.einheiten().stream().map(LernplanAnalyse.Einheit::datum).min(LocalDate::compareTo).orElse(null);
        LocalDate bis = e.einheiten().stream().map(LernplanAnalyse.Einheit::datum).max(LocalDate::compareTo).orElse(null);
        return LernplanText.zusammenfassung(e.einheiten().size(), von, bis, imPlan.size(), ziele.size() == 1 ? ziele.iterator().next() : null);
    }

    /**
     * Speichert den Plan und legt seine Lerneinheiten im Kalender an: alles in einer Transaktion (bei einem Fehler wird nichts gespeichert).
     * Bei einem bestehenden Entwurf (Bearbeiten) werden die offenen Einheiten ab heute ersetzt; sonst wird ein neuer Plan angelegt,
     * wobei {@code ersetzePlanId} einen Plan nennt, der vorher gelöscht wird (nur dessen offene Einheiten).
     */
    @Transactional
    public LernplanPlan speichern(Long profilId, LernplanEntwurf entwurf, Long ersetzePlanId) {
        if (entwurf.name() == null || entwurf.name().isBlank()) {
            throw new IllegalArgumentException("Gib dem Lernplan einen Namen.");
        }
        LocalDate heute = heute();
        Lernplan plan;
        if (entwurf.planId() != null) {
            plan = lernplanLaden(entwurf.planId());
            offeneEntfernen(plan.getId(), heute);
            lernplanModulRepository.deleteByLernplanId(plan.getId());
            plan.setName(entwurf.name().strip());
            plan.setSemesterNummer(entwurf.semester().nummer());
            plan.setSemesterText(entwurf.semester().text());
            plan.setZielStufe(entwurf.zielStufe().name());
            plan.setPlanStart(entwurf.planStart());
        } else {
            if (ersetzePlanId != null) {
                loeschen(ersetzePlanId);
            }
            plan = lernplanRepository.save(new Lernplan(profilId, entwurf.name().strip(), entwurf.semester().nummer(),
                    entwurf.semester().text(), entwurf.zielStufe().name(), entwurf.planStart(), heute));
            plan.setAktiv(lernplanRepository.findByStudiengangIdOrderByIdAsc(profilId).stream().noneMatch(p -> p.isAktiv()));
        }
        lernplanRepository.flush();
        LernplanAnalyse.Ergebnis analyse = analyse(profilId, entwurf);
        for (LernplanAnalyse.ModulErgebnis m : analyse.module()) {
            if (LernplanStatus.von(m) != null) {
                lernplanModulRepository.save(new LernplanModul(plan.getId(), m.id(), entwurf.ziel(m.id()).name()));
            }
        }
        for (LernplanAnalyse.Einheit einheit : analyse.einheiten()) {
            EintragZeile eintrag = kalenderService.eintragAnlegen(profilId, new KalenderEingabe(KalenderArt.LERNEINHEIT, null, einheit.modulId(),
                    null, null, Set.of(einheit.datum().getDayOfWeek()), einheit.beginn(), einheit.ende(), einheit.datum(), einheit.datum(),
                    null, null, null, null, null, null), true);
            kalenderRepository.findById(eintrag.id()).orElseThrow().setLernplanId(plan.getId());
        }
        kalenderRepository.flush();
        Map<Long, ModulBestand> bestand = modulService.bestandVon(profilId).stream()
                .collect(Collectors.toMap(ModulBestand::id, b -> b, (a, b) -> a));
        return planVon(plan, bestand);
    }

    /** Genau ein aktiver Plan je Profil. */
    @Transactional
    public void aktivSetzen(Long planId) {
        Lernplan plan = lernplanLaden(planId);
        for (Lernplan p : lernplanRepository.findByStudiengangIdOrderByIdAsc(plan.getStudiengangId())) {
            p.setAktiv(p.getId().equals(planId));
        }
    }

    /** Löscht den Plan; seine offenen Lerneinheiten gehen aus dem Kalender, erledigte bleiben ohne Planbezug. */
    @Transactional
    public void loeschen(Long planId) {
        Lernplan plan = lernplanLaden(planId);
        for (Kalendereintrag e : kalenderRepository.findByLernplanId(planId)) {
            if (kalenderService.erledigteVorkommen(e.getId()).isEmpty()) {
                kalenderService.eintragLoeschen(e.getId());
            } else {
                e.setLernplanId(null);
            }
        }
        lernplanModulRepository.deleteByLernplanId(planId);
        lernplanRepository.delete(plan);
        lernplanRepository.flush();
        // Gab es einen aktiven Plan und er ist weg, wird der jüngste übrige aktiv.
        List<Lernplan> uebrig = lernplanRepository.findByStudiengangIdOrderByIdAsc(plan.getStudiengangId());
        if (plan.isAktiv() && !uebrig.isEmpty()) {
            uebrig.get(uebrig.size() - 1).setAktiv(true);
        }
    }

    private void offeneEntfernen(Long planId, LocalDate ab) {
        for (Kalendereintrag e : kalenderRepository.findByLernplanId(planId)) {
            if (!e.getStartdatum().isBefore(ab) && kalenderService.erledigteVorkommen(e.getId()).isEmpty()) {
                kalenderService.eintragLoeschen(e.getId());
            }
        }
        kalenderRepository.flush();
    }

    private Lernplan lernplanLaden(Long planId) {
        return lernplanRepository.findById(planId).orElseThrow(() -> new IllegalArgumentException("Diesen Lernplan gibt es nicht mehr."));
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
