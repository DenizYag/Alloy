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
import de.studienplaner.model.LernplanLernfrei;
import de.studienplaner.repository.LernplanLernfreiRepository;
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
    private final LernplanLernfreiRepository lernfreiRepository;

    public LernplanService(KlausurService klausurService, ModulService modulService, KalenderService kalenderService,
                           EinstellungService einstellungService, LernplanRepository lernplanRepository,
                           LernplanModulRepository lernplanModulRepository, KalendereintragRepository kalenderRepository,
                           LernplanLernfreiRepository lernfreiRepository) {
        this.klausurService = klausurService;
        this.modulService = modulService;
        this.kalenderService = kalenderService;
        this.einstellungService = einstellungService;
        this.lernplanRepository = lernplanRepository;
        this.lernplanModulRepository = lernplanModulRepository;
        this.kalenderRepository = kalenderRepository;
        this.lernfreiRepository = lernfreiRepository;
    }

    @org.springframework.transaction.annotation.Transactional(propagation = org.springframework.transaction.annotation.Propagation.SUPPORTS) // nur die Uhr lesen: keine Transaktion nötig

    public LocalDate heute() {
        return kalenderService.heute();
    }

    /** Die wählbaren Semester: alle mit einem Versuch im Profil plus das aktuelle und das nächste. */
    public List<LernplanSemester.Wahl> semesterOptionen(Long profilId) {
        List<Integer> vorkommend = klausurService.klausurUebersicht(profilId, true).stream().map(KlausurZeile::semester).toList();
        return LernplanSemester.optionen(vorkommend, klausurService.aktuellesSemester(profilId), heute());
    }

    /**
     * Der Name des Semesters aus der Nummer ("S3 WiSe 26/27"), immer neu berechnet: Gespeicherte Pläne zeigen so den aktuellen Namen,
     * auch wenn sich die Semesterlage geändert hat; der in der Datenbank gespeicherte Text wird nicht mehr angezeigt.
     */
    public String semesterName(Long profilId, int nummer) {
        return SemesterName.name(nummer, klausurService.aktuellesSemester(profilId), heute());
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

    /**
     * Wirkung einer Gegenmaßnahme auf die Abdeckung eines Moduls in Prozent (vorher, nachher) und ob es danach für das Ziel reicht.
     */
    public record Wirkung(int vorher, int nachher, boolean reicht) {
        public Wirkung(int vorher, int nachher) {
            this(vorher, nachher, nachher >= 100);
        }
    }

    /** "Intensivphase um 2 Wochen verlängern"; null, wenn sie schon die längste Dauer hat. */
    public Wirkung intensivWirkung(Long profilId, LernplanEntwurf entwurf, long modulId) {
        LernOptionen basis = einstellungService.lernOptionen(profilId);
        if (entwurf.angewendet(basis).intensivWochen() >= 6) {
            return null;
        }
        LernplanEntwurf probe = entwurf.kopie();
        probe.intensivVerlaengern();
        return nurBesser(wirkung(profilId, entwurf, probe, modulId));
    }

    /** Eine Gegenmaßnahme wird nur angeboten, wenn die Abdeckung danach höher ist als jetzt. */
    private static Wirkung nurBesser(Wirkung w) {
        return w.nachher() > w.vorher() ? w : null;
    }

    /** "Ziel auf <niedrigere Stufe> senken"; null, wenn das Modul schon auf Rookie steht. */
    public Wirkung zielWirkung(Long profilId, LernplanEntwurf entwurf, long modulId) {
        if (entwurf.ziel(modulId) == Lernstufe.ROOKIE) {
            return null;
        }
        LernplanEntwurf probe = entwurf.kopie();
        probe.setZiel(modulId, entwurf.ziel(modulId) == Lernstufe.NERD ? Lernstufe.BOSS : Lernstufe.ROOKIE);
        return nurBesser(wirkung(profilId, entwurf, probe, modulId));
    }

    private Wirkung wirkung(Long profilId, LernplanEntwurf vorher, LernplanEntwurf nachher, long modulId) {
        LernplanAnalyse.ModulErgebnis v = modulErgebnis(profilId, vorher, modulId);
        LernplanAnalyse.ModulErgebnis n = modulErgebnis(profilId, nachher, modulId);
        return new Wirkung(v == null ? 0 : v.abdeckungProzent(), n == null ? 0 : n.abdeckungProzent(),
                n != null && LernplanStatus.von(n) == LernplanStatus.REICHT);
    }

    private LernplanAnalyse.ModulErgebnis modulErgebnis(Long profilId, LernplanEntwurf entwurf, long modulId) {
        return analyse(profilId, entwurf).module().stream().filter(m -> m.id() == modulId).findFirst().orElse(null);
    }

    /**
     * Die Prüfung eines Moduls im Plan, für das Panel von Schritt 1: der Versuch (für "Prüfungsversuch bearbeiten"), Datum, Nummer des
     * Versuchs, Tage bis zur Prüfung und der Bereich mit Farbe. Null, wenn das Modul im Semester keinen geplanten Versuch hat.
     */
    public PruefungInfo pruefungsInfo(Long profilId, LernplanEntwurf entwurf, long modulId) {
        LocalDate heute = heute();
        KlausurZeile gewaehlt = gewaehlteVersuche(profilId, entwurf).get(modulId);
        if (gewaehlt == null) {
            return null;
        }
        ModulZeile zeile = modulService.alleModule(profilId).stream().filter(m -> m.id().equals(modulId)).findFirst().orElse(null);
        Long rest = gewaehlt.datum() == null ? null : java.time.temporal.ChronoUnit.DAYS.between(heute, gewaehlt.datum());
        return new PruefungInfo(gewaehlt.versuchId(), gewaehlt.datum(), gewaehlt.versuchNr(), rest,
                zeile == null ? null : zeile.bereichName(), zeile == null ? null : zeile.bereichFarbe());
    }

    /** Je Modul der Versuch im Semester des Plans, den der Plan zählt (der nächste kommende, sonst der erste). */
    private Map<Long, KlausurZeile> gewaehlteVersuche(Long profilId, LernplanEntwurf entwurf) {
        LocalDate heute = heute();
        Map<Long, KlausurZeile> gewaehlt = new java.util.HashMap<>();
        for (KlausurZeile z : klausurService.klausurUebersicht(profilId, false)) {
            if (z.semester() == null || z.semester() != entwurf.semester().nummer()) {
                continue;
            }
            KlausurZeile alt = gewaehlt.get(z.modulId());
            boolean besser = alt == null || (z.datum() != null && !z.datum().isBefore(heute)
                    && (alt.datum() == null || alt.datum().isBefore(heute) || z.datum().isBefore(alt.datum())));
            if (besser) {
                gewaehlt.put(z.modulId(), z);
            }
        }
        return gewaehlt;
    }

    /** Je Modul "1. Termin" oder "2. Termin" des gezählten Versuchs im Semester (dieselbe Zahl wie im Klausur-Planer). */
    public Map<Long, Integer> terminNummern(Long profilId, LernplanEntwurf entwurf) {
        Map<Long, Integer> termine = new java.util.HashMap<>();
        gewaehlteVersuche(profilId, entwurf).forEach((id, z) -> {
            if (z.terminNr() != null) {
                termine.put(id, z.terminNr());
            }
        });
        return termine;
    }

    /** Siehe {@link #pruefungsInfo}. */
    public record PruefungInfo(Long versuchId, LocalDate datum, int versuchNr, Long resttage, String bereichName, String bereichFarbe) {
    }

    /** Die Tabelle "Dein Plan" für Schritt 3. */
    public LernplanUebersicht uebersicht(Long profilId, LernplanEntwurf entwurf) {
        Eingabe eingabe = eingabe(profilId, entwurf);
        Map<Long, Boolean> klausur = eingabe.module().stream().collect(Collectors.toMap(ModulEingabe::id, ModulEingabe::klausur, (a, b) -> a));
        return LernplanUebersicht.von(LernplanAnalyse.analysiere(eingabe), klausur, eingabe.optionen(), entwurf.planStart());
    }

    /** Anzeigename je Modul im Wochenplan: das Kürzel, sonst der Name. */
    public Map<Long, String> anzeigeNamen(Long profilId) {
        return modulService.anzeigeNamen(profilId);
    }

    /** Die belegten Termine zwischen zwei Tagen für die Wochenansicht (fester Termin mit Uhrzeit, Arbeit, Klausur mit Uhrzeit). */
    public List<KalenderTermin> belegteTermine(Long profilId, LocalDate von, LocalDate bis) {
        Set<Long> frei = kalenderService.nichtBlockierendeIds(profilId);
        return kalenderService.termineImZeitraum(profilId, von, bis).stream()
                .filter(t -> t.ende() != null && !t.ganztaegig() && (t.typ() == KalenderTyp.FESTER_TERMIN) && blockiert(t, frei))
                .toList();
    }

    /**
     * Wie oben für Schritt 2 des Entwurfs: ohne die offenen Einheiten, die das Speichern ersetzt (dieselbe Menge wie beim Speichern und in der Analyse,
     * {@link #ersetzte}, dazu die automatischen Einheiten des Materialplans, die der Plan übernimmt). So zeigt der Wochenplan genau, was nach dem Speichern steht.
     */
    public List<KalenderTermin> belegteTermine(Long profilId, LernplanEntwurf entwurf, LocalDate von, LocalDate bis) {
        Set<Long> weg = new java.util.HashSet<>(ersetzte(entwurf));
        weg.addAll(vorbereiten(profilId, entwurf).autoLoeschen());
        return belegteTermine(profilId, von, bis).stream().filter(t -> !weg.contains(t.eintragId())).toList();
    }

    /** Die offenen Einheiten ab heute des bearbeiteten Plans: Speichern ersetzt sie, darum zählen sie weder als geplant noch als belegt. */
    private Set<Long> ersetzte(LernplanEntwurf entwurf) {
        LocalDate heute = heute();
        return entwurf.planId() == null ? Set.of() : ohneErledigte(kalenderRepository.findByLernplanId(entwurf.planId())).stream()
                .filter(e -> !e.getStartdatum().isBefore(heute))
                .map(Kalendereintrag::getId).collect(Collectors.toSet());
    }

    /** P5: die Einträge ohne abgehaktes Vorkommen, mit einer Abfrage für alle (statt einer je Eintrag). */
    private List<Kalendereintrag> ohneErledigte(List<Kalendereintrag> eintraege) {
        Set<Long> erledigt = kalenderService.eintraegeMitErledigten(eintraege.stream().map(Kalendereintrag::getId).toList());
        return eintraege.stream().filter(e -> !erledigt.contains(e.getId())).toList();
    }

    /**
     * Die Umgebung für Platzsuche und Regelprüfung einzelner Lerneinheiten ({@link Verteilerregeln}) zwischen zwei Tagen: die Lernoptionen des
     * Profils, die belegten Zeiten (feste Termine, Arbeit, Klausuren, lernfreie Tage aller Pläne) und die schon vorhandenen Lerneinheiten.
     * Nur lesend.
     */
    public record Platzkontext(LernOptionen optionen, List<LernplanAnalyse.Belegt> belegt, List<LernplanAnalyse.Einheit> einheiten) { }

    public Platzkontext platzkontext(Long profilId, LocalDate von, LocalDate bis) {
        LernOptionen optionen = einstellungService.lernOptionen(profilId);
        Map<String, Long> ids = modulService.bestandVon(profilId).stream().collect(Collectors.toMap(ModulBestand::name, ModulBestand::id, (a, b) -> a));
        List<LernplanAnalyse.Einheit> einheiten = new ArrayList<>();
        List<LernplanAnalyse.Belegt> belegt = new ArrayList<>();
        Set<Long> frei = kalenderService.nichtBlockierendeIds(profilId);
        for (KalenderTermin t : kalenderService.termineImZeitraum(profilId, von, bis)) {
            if (nachtschicht(t) && blockiert(t, frei)) {
                belegt.addAll(nachtschichtBelegt(t)); // P7: am Starttag bis 24:00, am Folgetag ab 0:00
                continue;
            }
            if (t.ende() == null || !t.start().toLocalDate().equals(t.ende().toLocalDate())) {
                continue;
            }
            if (t.art() == KalenderArt.LERNEINHEIT) {
                Long modulId = ids.get(t.modulName());
                if (modulId != null) {
                    einheiten.add(new LernplanAnalyse.Einheit(modulId, t.start().toLocalDate(), t.start().getHour() * 60 + t.start().getMinute(),
                            (int) Duration.between(t.start(), t.ende()).toMinutes()));
                }
            } else if (blockiert(t, frei) && (t.typ() == KalenderTyp.FESTER_TERMIN || t.art() == KalenderArt.ARBEIT || (t.klausur() != null && !t.klausur().ganztaegig()))) {
                int weg = t.art() == KalenderArt.ARBEIT && t.arbeit() != null && t.arbeit().wegMinuten() != null ? t.arbeit().wegMinuten() : 0;
                belegt.add(new LernplanAnalyse.Belegt(t.start().toLocalDate(), t.start().toLocalTime(), t.ende().toLocalTime(), weg,
                        t.art() == KalenderArt.ARBEIT, t.art().zaehltAlsPause()));
            }
        }
        List<Long> planIds = lernplanRepository.findByStudiengangIdOrderByIdAsc(profilId).stream().map(Lernplan::getId).toList();
        Map<Long, List<LernplanLernfrei>> lernfrei = planIds.isEmpty() ? Map.of()
                : lernfreiRepository.findByLernplanIdIn(planIds).stream().collect(Collectors.groupingBy(LernplanLernfrei::getLernplanId));
        for (Long planId : planIds) { // Reihenfolge wie bisher: Plan für Plan
            for (LernplanLernfrei z : lernfrei.getOrDefault(planId, List.of())) {
                for (LocalDate tag = z.getVon(); !tag.isAfter(z.getBis()); tag = tag.plusDays(1)) {
                    belegt.add(LernplanAnalyse.Belegt.ganzerTag(tag));
                }
            }
        }
        return new Platzkontext(optionen, belegt, einheiten);
    }

    public LernplanAnalyse.Ergebnis analyse(Long profilId, LernplanEntwurf entwurf) {
        return analyseDetail(profilId, entwurf).ergebnis();
    }

    /**
     * Die Analyse samt Material: Die Stücke, die die Analyse schon auf das Ziel zählte, bekommen hier ihre Einheit ({@link MaterialPlatzierung}); {@code stueck}
     * sagt, zu welchem Stück eine Einheit gehört (für den Titel beim Speichern und die Fenster-Warnungen beim Ziehen), {@code autoLoeschen} die offenen Einheiten
     * des früheren automatischen Anlegens (Materialplan), die der Plan ersetzt.
     */
    record AnalyseDetail(LernplanAnalyse.Ergebnis ergebnis, Map<LernplanAnalyse.Einheit, MaterialPlatzierung.Stueck> stueck, List<Long> autoLoeschen,
                         List<MaterialPlatzierung.Stueck> ohnePlatz) { }

    AnalyseDetail analyseDetail(Long profilId, LernplanEntwurf entwurf) {
        return aufbauen(vorbereiten(profilId, entwurf), entwurf, entwurf.mischStart());
    }

    /**
     * "Neu mischen": Legt die Lerneinheiten mit diesem Startwert auf andere Tage ({@link LernplanMischer}) und merkt ihn im Entwurf; Material-Stücke
     * bleiben in ihrem Fenster. Gibt es keine andere Verteilung, bleibt der Entwurf unverändert.
     *
     * @return true, wenn sich mindestens ein Teil der Einheiten auf einen anderen Tag verlegt hat
     */
    public boolean mischen(Long profilId, LernplanEntwurf entwurf, long startwert) {
        return mischen(profilId, entwurf, startwert, null);
    }

    /** Wie oft "Neu mischen" andere Startwerte probiert, bis die Verteilung sich ändert. */
    static final int MISCH_VERSUCHE = 20;

    /**
     * Wie oben; ein Klick ergibt sichtbar eine andere Verteilung: Der Dienst probiert bis zu {@value #MISCH_VERSUCHE} Startwerte (der gegebene zuerst) und nimmt den
     * ersten, der sich von der jetzigen Verteilung unterscheidet, am liebsten in der angezeigten {@code woche} (Montag; null = egal). Gibt es keinen, bleibt
     * der Entwurf unverändert.
     */
    public boolean mischen(Long profilId, LernplanEntwurf entwurf, long startwert, LocalDate woche) {
        Vorbereitung vor = vorbereiten(profilId, entwurf);
        List<LernplanAnalyse.Einheit> aktuell = aufbauen(vor, entwurf, entwurf.mischStart()).ergebnis().einheiten();
        Long irgendeine = null;
        for (int versuch = 0; versuch < MISCH_VERSUCHE; versuch++) {
            long wert = startwert + 104_729L * versuch;
            List<LernplanAnalyse.Einheit> neu = aufbauen(vor, entwurf, wert).ergebnis().einheiten();
            if (!LernplanMischer.andereTage(aktuell, neu)) {
                continue;
            }
            if (woche == null || LernplanMischer.andereTage(inWoche(aktuell, woche), inWoche(neu, woche))) {
                entwurf.verschiebungenLeeren(); // wie "Neu berechnen": die neue Verteilung beginnt ohne Verschiebungen von Hand
                entwurf.setMischStart(wert);
                return true;
            }
            irgendeine = irgendeine == null ? wert : irgendeine;
        }
        if (irgendeine == null) {
            return false;
        }
        entwurf.verschiebungenLeeren();
        entwurf.setMischStart(irgendeine);
        return true;
    }

    private static List<LernplanAnalyse.Einheit> inWoche(List<LernplanAnalyse.Einheit> einheiten, LocalDate montag) {
        return einheiten.stream().filter(e -> !e.datum().isBefore(montag) && e.datum().isBefore(montag.plusDays(7))).toList();
    }

    private AnalyseDetail aufbauen(Vorbereitung vor, LernplanEntwurf entwurf, Long mischStart) {
        LernplanAnalyse.Ergebnis ergebnis = LernplanAnalyse.analysiere(vor.eingabe());
        List<LernplanAnalyse.Einheit> einheiten = new ArrayList<>(ergebnis.einheiten());
        List<LernplanAnalyse.ModulErgebnis> module = ergebnis.module();
        Map<LernplanAnalyse.Einheit, MaterialPlatzierung.Stueck> stueck = new java.util.HashMap<>();
        List<MaterialPlatzierung.Stueck> ohneStuecke = new ArrayList<>();
        if (!vor.stuecke().isEmpty()) {
            MaterialPlatzierung.Ergebnis material = MaterialPlatzierung.platziere(vor.eingabe().optionen(), vor.eingabe().belegt(), einheiten, vor.stuecke(),
                    vor.eingabe().heute(), vor.eingabe().planStart());
            // Ein Stück ohne Platz zählt nicht aufs Lernziel: Die Minuten kommen vom Modul weg und der Verteiler rechnet neu (höchstens zweimal nachgerechnet).
            for (int lauf = 0; lauf < 2 && !material.ohnePlatz().isEmpty(); lauf++) {
                Map<Long, Integer> abzug = new java.util.HashMap<>();
                material.ohnePlatz().forEach(o -> abzug.merge(o.stueck().modulId(), vor.eingabe().optionen().einheitMinuten(), Integer::sum));
                LernplanAnalyse.Eingabe kleiner = new LernplanAnalyse.Eingabe(vor.eingabe().heute(), vor.eingabe().planStart(), vor.eingabe().module().stream()
                        .map(m -> new LernplanAnalyse.ModulEingabe(m.id(), m.name(), m.lp(), m.pruefung(), m.klausur(), m.eigenerStunden(), m.ziel(), m.erledigtMin(),
                                Math.max(0, m.geplantMin() - abzug.getOrDefault(m.id(), 0)))).toList(), vor.eingabe().belegt(), vor.eingabe().optionen(),
                        vor.eingabe().fremde());
                ergebnis = LernplanAnalyse.analysiere(kleiner);
                einheiten.clear();
                einheiten.addAll(ergebnis.einheiten());
                module = ergebnis.module();
                material = MaterialPlatzierung.platziere(vor.eingabe().optionen(), vor.eingabe().belegt(), einheiten, vor.stuecke(),
                        vor.eingabe().heute(), vor.eingabe().planStart());
            }
            for (MaterialPlatzierung.Gesetzt g : material.gesetzt()) {
                einheiten.add(g.einheit());
                stueck.put(g.einheit(), g.stueck());
            }
            final List<MaterialPlatzierung.Ohne> ohne = material.ohnePlatz();
            ohne.forEach(o -> ohneStuecke.add(o.stueck()));
            if (!ohne.isEmpty()) {
                module = module.stream().map(m -> {
                    List<String> extra = ohne.stream().filter(o -> o.stueck().modulId() == m.id()).map(MaterialPlatzierung.Ohne::warnung).toList();
                    if (extra.isEmpty()) {
                        return m;
                    }
                    List<String> alle = new ArrayList<>(m.warnungen());
                    alle.addAll(extra);
                    return new LernplanAnalyse.ModulErgebnis(m.id(), m.name(), m.lp(), m.pruefung(), m.wochenBisPruefung(), m.zielMin(), m.erledigtMin(),
                            m.geplantMin(), m.planbarMin(), m.abdeckungProzent(), m.istStufe(), m.zustand(), List.copyOf(alle), m.tage());
                }).toList();
            }
        }
        // "Neu mischen": die freien Einheiten auf andere Tage (Material-Stücke bleiben in ihrem Fenster liegen)
        if (mischStart != null) {
            Map<Long, LocalDate> pruefung = vor.eingabe().module().stream().filter(m -> m.pruefung() != null)
                    .collect(Collectors.toMap(LernplanAnalyse.ModulEingabe::id, LernplanAnalyse.ModulEingabe::pruefung, (a, b) -> a));
            LocalDate ab = vor.eingabe().planStart().isAfter(vor.eingabe().heute()) ? vor.eingabe().planStart() : vor.eingabe().heute();
            LernplanMischer.mische(vor.eingabe().optionen(), vor.eingabe().belegt(), einheiten, stueck.keySet(), pruefung, ab, mischStart,
                    vor.eingabe().fremde()).ifPresent(gemischt -> {
                einheiten.clear();
                einheiten.addAll(gemischt);
            });
        }
        // Von Hand verschobene Einheiten (Ziehen im Wochenplan) liegen über dem Vorschlag; Speichern, Wochenplan und Übersicht sehen dasselbe.
        for (LernplanEntwurf.Verschiebung v : entwurf.verschiebungen()) {
            int index = einheiten.indexOf(v.original());
            List<LernplanAnalyse.Einheit> ohne = new ArrayList<>(einheiten);
            ohne.remove(v.original());
            // Eine Verschiebung von Hand, die nach "Neu mischen" auf eine andere Einheit fiele, gilt nicht (dieselbe Prüfung wie überall)
            if (index >= 0 && Verteilerregeln.abstandsverstoss(vor.eingabe().belegt(), ohne, v.neu()).isEmpty()) {
                einheiten.set(index, v.neu());
                if (stueck.containsKey(v.original())) {
                    stueck.put(v.neu(), stueck.get(v.original()));
                }
            }
        }
        return new AnalyseDetail(new LernplanAnalyse.Ergebnis(module, ergebnis.bericht(), einheiten), stueck, vor.autoLoeschen(), ohneStuecke);
    }

    /**
     * "Stoff einplanen" je Modul des Entwurfs: Nur Module mit Material stehen in der Karte (An = true); die übrigen haben keine Wahl und der Schalter
     * bleibt grau.
     */
    public Map<Long, Boolean> materialModule(Long profilId, LernplanEntwurf entwurf) {
        return vorbereiten(profilId, entwurf).materialJeModul();
    }

    /** Wird für mindestens ein Modul des Entwurfs der Stoff eingeplant? */
    public boolean materialVerwenden(Long profilId, LernplanEntwurf entwurf) {
        return materialModule(profilId, entwurf).containsValue(true);
    }

    /**
     * Die Regeln, die eine von Hand verschobene Einheit verletzt ({@link Verteilerregeln}); leer = alles in Ordnung. Verglichen wird mit den übrigen Einheiten
     * des Vorschlags und den belegten Zeiten (Termine, Arbeit, lernfreie Tage des Entwurfs). Nur eine Warnung, sie sperrt nie.
     *
     * @param neu der neue Platz; {@code alt} ist der gezeigte, bisherige Platz (er zählt nicht mehr als belegt)
     */
    public List<String> verschiebenPruefen(Long profilId, LernplanEntwurf entwurf, LernplanAnalyse.Einheit alt, LernplanAnalyse.Einheit neu) {
        Platzkontext kontext = platzkontext(profilId, neu.datum(), neu.datum());
        List<LernplanAnalyse.Belegt> belegt = verschiebenBelegt(profilId, entwurf, alt, neu);
        List<LernplanAnalyse.Einheit> andere = ohneGezogene(analyseDetail(profilId, entwurf), alt, neu);
        // Das Fenster eines Material-Stücks prüft nur die Sperre (verschiebenSperre, MaterialPlatzierung.fensterSperre); hier stehen die weichen Regeln.
        return new ArrayList<>(Verteilerregeln.verstoesse(kontext.optionen(), belegt, andere, neu));
    }

    /** Die Material-Stücke des Plans je Einheit, die zu einem Stück gehört (Titel und Tooltip der Blöcke im Wochenplan). */
    public Map<LernplanAnalyse.Einheit, MaterialPlatzierung.Stueck> materialStuecke(Long profilId, LernplanEntwurf entwurf) {
        return analyseDetail(profilId, entwurf).stueck();
    }

    /** Die Material-Stücke, für die der Verteiler keinen Platz fand (Zeile „kein Platz“ im Material-Abschnitt des Wochenplans). */
    public List<MaterialPlatzierung.Stueck> materialOhnePlatz(Long profilId, LernplanEntwurf entwurf) {
        return analyseDetail(profilId, entwurf).ohnePlatz();
    }

    /**
     * Die HARTE Sperre beim Ziehen im Wochenplan: Eine Einheit eines Material-Stücks darf nicht vor die Freigabe, nicht hinter Abgabe oder Frist und nicht an
     * den Prüfungstag oder danach ({@link MaterialPlatzierung#fensterSperre}); der Grund als Satz, leer = erlaubt. Die übrigen Regeln bleiben Warnungen
     * ({@link #verschiebenPruefen}).
     */
    public java.util.Optional<String> verschiebenSperre(Long profilId, LernplanEntwurf entwurf, LernplanAnalyse.Einheit alt, LernplanAnalyse.Einheit neu) {
        AnalyseDetail detail = analyseDetail(profilId, entwurf);
        MaterialPlatzierung.Stueck stueck = detail.stueck().get(alt) != null ? detail.stueck().get(alt) : detail.stueck().get(neu);
        java.util.Optional<String> fenster = stueck == null ? java.util.Optional.empty()
                : MaterialPlatzierung.fensterSperre(stueck, neu.datum(), neu.beginn(), neu.dauerMinuten(), kalenderService.jetzt());
        if (fenster.isPresent()) {
            return fenster;
        }
        // Überlappung und Abstand sperren hart (dieselbe Prüfung wie Verteiler und Kalender); Tageslimit und Ähnliches bleiben Warnungen
        return Verteilerregeln.abstandsverstoss(verschiebenBelegt(profilId, entwurf, alt, neu), ohneGezogene(detail, alt, neu), neu);
    }

    /**
     * Die übrigen Einheiten bei einem Zug: ohne die gezogene. Steht die Verschiebung schon im Entwurf, liegt sie an ihrem neuen Platz und nur dieser fällt weg; eine
     * andere Einheit, die zufällig genau dort liegt, bleibt in der Liste (sonst sähe die Prüfung die Überlappung nicht).
     */
    private static List<LernplanAnalyse.Einheit> ohneGezogene(AnalyseDetail detail, LernplanAnalyse.Einheit alt, LernplanAnalyse.Einheit neu) {
        List<LernplanAnalyse.Einheit> andere = new ArrayList<>(detail.ergebnis().einheiten());
        if (!andere.remove(alt)) {
            andere.remove(neu);
        }
        return andere;
    }

    /** Die belegten Zeiten um einen Zug im Wochenplan: Termine, Arbeit, lernfreie Tage aller Pläne und die des Entwurfs. */
    private List<LernplanAnalyse.Belegt> verschiebenBelegt(Long profilId, LernplanEntwurf entwurf, LernplanAnalyse.Einheit alt, LernplanAnalyse.Einheit neu) {
        LocalDate von = (alt.datum().isBefore(neu.datum()) ? alt.datum() : neu.datum()).minusDays(1);
        LocalDate bis = (alt.datum().isAfter(neu.datum()) ? alt.datum() : neu.datum()).plusDays(1);
        List<LernplanAnalyse.Belegt> belegt = new ArrayList<>(platzkontext(profilId, von, bis).belegt());
        for (LernfreieZeit.Zeitraum z : entwurf.lernfrei()) {
            for (LocalDate tag = z.von(); !tag.isAfter(z.bis()); tag = tag.plusDays(1)) {
                belegt.add(LernplanAnalyse.Belegt.ganzerTag(tag));
            }
        }
        return belegt;
    }

    /** Leere Prüfungsform gilt als Klausur; Referat, Ausarbeitung, Praktikumsabschluss usw. sind keine. */
    static boolean istKlausur(Pruefungsform form) {
        return form == null || form == Pruefungsform.KLAUSUR || form == Pruefungsform.MUENDLICH;
    }

    Eingabe eingabe(Long profilId, LernplanEntwurf entwurf) {
        return vorbereiten(profilId, entwurf).eingabe();
    }

    /** Die Eingabe der Analyse mit dem, was das Material dazu beiträgt (Stücke ohne Einheit; die automatischen Einheiten, die der Plan ersetzt). */
    record Vorbereitung(Eingabe eingabe, List<MaterialPlatzierung.Stueck> stuecke, Map<Long, Boolean> materialJeModul, List<Long> autoLoeschen) { }

    Vorbereitung vorbereiten(Long profilId, LernplanEntwurf entwurf) {
        LocalDate heute = heute();
        LernOptionen optionen = entwurf.angewendet(einstellungService.lernOptionen(profilId));
        Map<Long, ModulBestand> bestand = modulService.bestandVon(profilId).stream()
                .collect(Collectors.toMap(ModulBestand::id, b -> b, (a, b) -> a));
        Map<Long, LocalDate> pruefung = pruefungstage(profilId, entwurf.semester().nummer(), bestand, heute);
        // Ein Modul steht je Semester in höchstens einem Lernplan: Module eines anderen Plans gehören nicht zu diesem Entwurf.
        ausgeschlossene(new ArrayList<>(pruefung.keySet()), entwurf).keySet().forEach(pruefung::remove);
        // Abgewählte Module zählen im Plan nirgends mit (Fortschritt, Statistik, Status, Verteiler).
        entwurf.abgewaehlt().forEach(pruefung::remove);
        LocalDate letzte = pruefung.values().stream().filter(d -> d != LocalDate.MAX).max(Comparator.naturalOrder()).orElse(heute);
        // Datumsregel: erledigt zählt nur im Zeitraum des Semesters des Plans.
        SemesterDatum.Zeitraum semester = semesterZeitraum(profilId, entwurf.semester().nummer());
        // Beim Bearbeiten ersetzen die neuen Einheiten die offenen ab heute: Sie zählen weder als geplant noch als belegt.
        Set<Long> ersetzte = ersetzte(entwurf);
        LocalDate abTag = entwurf.planStart().minusMonths(6).isBefore(semester.von()) ? entwurf.planStart().minusMonths(6) : semester.von();
        LocalDate bisTag = letzte.isAfter(semester.bis()) ? letzte : semester.bis();
        List<KalenderTermin> alle = kalenderService.termineImZeitraum(profilId, abTag, bisTag).stream()
                .filter(t -> !ersetzte.contains(t.eintragId())).toList();
        // Material je Modul ("Stoff einplanen"): nur Module mit Stücken haben eine Wahl (Wahl des Moduls, sonst die des Plans, sonst An).
        // Bei An ersetzt der Plan die offenen automatischen Einheiten des Materialplans.
        Map<Long, Boolean> materialJeModul = new LinkedHashMap<>();
        for (Long id : pruefung.keySet()) {
            ModulBestand m = bestand.get(id);
            if (m != null && !MaterialZaehlung.stuecke(alle, m.name()).isEmpty()) {
                materialJeModul.put(id, entwurf.materialFuer(id));
            }
        }
        List<Long> materialAn = materialJeModul.entrySet().stream().filter(Map.Entry::getValue).map(Map.Entry::getKey).toList();
        List<Long> autoLoeschen = materialAn.isEmpty() ? List.of() : automatischeEinheiten(profilId, materialAn, heute);
        List<KalenderTermin> termine = autoLoeschen.isEmpty() ? alle : alle.stream().filter(t -> !autoLoeschen.contains(t.eintragId())).toList();
        List<MaterialPlatzierung.Stueck> stuecke = new ArrayList<>();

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
                    erledigt += semester.enthaelt(t.start().toLocalDate()) ? minuten : 0;
                } else if (!t.start().toLocalDate().isBefore(heute) && (termin == null || t.start().toLocalDate().isBefore(termin))) {
                    geplant += minuten;
                }
            }
            if (materialAn.contains(id)) { // jedes Stück ohne eigene Einheit zählt eine Einheit auf das Ziel; offene bekommen später ihren Platz
                for (MaterialZaehlung.Stueck s : MaterialZaehlung.stuecke(termine, m.name())) {
                    LocalDate faellig = s.faelligTag();
                    if (s.arbeit() != null) {
                        continue; // zählt über seine Einheit
                    }
                    if (s.termin().aufgabeErledigt()) {
                        erledigt += semester.enthaelt(faellig) ? optionen.einheitMinuten() : 0;
                    } else if (!faellig.isBefore(heute) && (termin == null || s.termin().start().toLocalDate().isBefore(termin))) {
                        geplant += optionen.einheitMinuten();
                        stuecke.add(MaterialPlatzierung.Stueck.aus(s, id, termin));
                    }
                }
            }
            Pruefungsform form = m.info() == null ? null : m.info().pruefungsform();
            Integer eigen = m.info() == null ? null : m.info().eigenerLernaufwandStunden();
            module.add(new ModulEingabe(id, m.name(), m.cp(), termin, istKlausur(form), eigen, entwurf.ziel(id), erledigt, geplant));
        });
        return new Vorbereitung(new Eingabe(heute, entwurf.planStart(), module, belegt(termine, entwurf, optionen, kalenderService.nichtBlockierendeIds(profilId)), optionen,
                fremdeEinheiten(termine, bestand, heute)), stuecke, materialJeModul, autoLoeschen);
    }

    /**
     * Die Lerneinheiten, die neben dem Vorschlag im Kalender stehen bleiben (von Hand, anderer Plan, Material), ab heute und mit bekanntem Modul: Verteiler
     * und „Neu mischen“ zählen sie wie gelegte Einheiten (Module pro Tag, Tageslimit, Pausen), damit kein Tag ein Modul zu viel bekommt. Dieselben Einheiten
     * prüft {@link Verteilerregeln#abstandsverstoss} in Schritt 2 und beim Ziehen.
     */
    private static List<LernplanAnalyse.Einheit> fremdeEinheiten(List<KalenderTermin> termine, Map<Long, ModulBestand> bestand, LocalDate heute) {
        Map<String, Long> ids = new java.util.HashMap<>();
        bestand.values().forEach(b -> ids.putIfAbsent(b.name(), b.id()));
        List<LernplanAnalyse.Einheit> fremde = new ArrayList<>();
        for (KalenderTermin t : termine) {
            if (t.art() != KalenderArt.LERNEINHEIT || t.ende() == null || t.start().toLocalDate().isBefore(heute)
                    || !t.start().toLocalDate().equals(t.ende().toLocalDate()) || !ids.containsKey(t.modulName())) {
                continue;
            }
            fremde.add(new LernplanAnalyse.Einheit(ids.get(t.modulName()), t.start().toLocalDate(), t.start().getHour() * 60 + t.start().getMinute(),
                    (int) Duration.between(t.start(), t.ende()).toMinutes()));
        }
        return fremde;
    }

    /** Die offenen Einheiten ab heute, die der Materialplan früher automatisch anlegte (Lerneinheit mit Materialplan), für diese Module. */
    private List<Long> automatischeEinheiten(Long profilId, java.util.Collection<Long> modulIds, LocalDate heute) {
        return ohneErledigte(kalenderRepository.findByStudiengangIdAndArt(profilId, KalenderArt.LERNEINHEIT).stream()
                .filter(e -> e.getMaterialplanId() != null && e.getModul() != null && modulIds.contains(e.getModul().getId())
                        && !e.getStartdatum().isBefore(heute)).toList()).stream()
                .map(Kalendereintrag::getId).toList();
    }

    // ---------------------------------------------------------------- Pläne speichern, lesen, ändern

    /** Je Modul mit geplantem Versuch im Semester der früheste Termin ab heute (LocalDate.MAX = ohne Termin); bestandene Module fehlen. */
    private Map<Long, LocalDate> pruefungstage(Long profilId, int semester, Map<Long, ModulBestand> bestand, LocalDate heute) {
        Map<Long, LocalDate> pruefung = new LinkedHashMap<>();
        for (KlausurZeile z : klausurService.klausurUebersicht(profilId, false)) {
            if (!bestand.containsKey(z.modulId()) || bestand.get(z.modulId()).bestandene() > 0) {
                continue;
            }
            if (z.semester() == null || z.semester() != semester) {
                continue; // nur Prüfungen des gewählten Semesters
            }
            LocalDate datum = z.datum() != null && !z.datum().isBefore(heute) ? z.datum() : null;
            pruefung.merge(z.modulId(), datum == null ? LocalDate.MAX : datum, (a, b) -> a.isBefore(b) ? a : b);
        }
        return pruefung;
    }

    /** Von bis bis des Semesters (Fachsemester → Kalenderhalbjahr, Zuordnung wie im Planer). */
    private SemesterDatum.Zeitraum semesterZeitraum(Long profilId, int semester) {
        return SemesterDatum.zeitraum(semester, klausurService.aktuellesSemester(profilId), heute());
    }

    /**
     * Das Halbjahr eines gespeicherten Plans, in dem erledigte Einheiten zählen: das Halbjahr seiner letzten Einheit. Es hängt nur an den
     * gespeicherten Terminen; die Rechnung über das aktuelle Fachsemester des Profils verschiebt sich, sobald sich dieses ändert, und dann
     * lägen die abgehakten Einheiten plötzlich außerhalb (Fortschritt 0). Ohne Einheiten gilt die Rechnung über das Fachsemester.
     */
    private SemesterDatum.Zeitraum planZeitraum(Lernplan plan, List<Kalendereintrag> einheiten) {
        return einheiten.stream().map(Kalendereintrag::getStartdatum).max(LocalDate::compareTo).map(SemesterDatum::zeitraumZuDatum)
                .orElseGet(() -> semesterZeitraum(plan.getStudiengangId(), plan.getSemesterNummer()));
    }

    /** Module mit Prüfung im Semester des Entwurfs, die im selben Semester schon in einem ANDEREN Lernplan stehen: Modul-Nummer → Plan. */
    private Map<Long, Lernplan> ausgeschlossene(java.util.Collection<Long> modulIds, LernplanEntwurf entwurf) {
        Map<Long, Lernplan> ergebnis = new LinkedHashMap<>();
        if (modulIds.isEmpty()) {
            return ergebnis;
        }
        for (LernplanModul lm : lernplanModulRepository.findByModulIdIn(modulIds)) {
            if (lm.getLernplanId().equals(entwurf.planId())) {
                continue;
            }
            lernplanRepository.findById(lm.getLernplanId()).filter(plan -> plan.getSemesterNummer() == entwurf.semester().nummer())
                    .ifPresent(plan -> ergebnis.putIfAbsent(lm.getModulId(), plan));
        }
        return ergebnis;
    }

    /** Ein Modul mit Prüfung im Semester: Name, Punkte, frühester Termin (null = fehlt). */
    public record ModulKopf(long id, String name, int lp, LocalDate pruefung) { }

    /**
     * Ein Modul, das für diesen Entwurf nicht zur Wahl steht, weil es im selben Semester schon in einem anderen Lernplan ist.
     * {@code kopf} ist null, wenn nur Name und Plan bekannt sind.
     */
    public record Ausschluss(String modul, Long planId, String plan, ModulKopf kopf) {
        public Ausschluss(String modul, Long planId, String plan) {
            this(modul, planId, plan, null);
        }
    }

    /** Die ausgeschlossenen Module des Entwurfs (graue Zeilen der Tabelle), nach Modulname. */
    public List<Ausschluss> ausschluesse(Long profilId, LernplanEntwurf entwurf) {
        Map<Long, ModulKopf> kandidaten = kandidaten(profilId, entwurf);
        return ausgeschlossene(new ArrayList<>(kandidaten.keySet()), entwurf).entrySet().stream()
                .map(e -> new Ausschluss(kandidaten.get(e.getKey()).name(), e.getValue().getId(), e.getValue().getName(),
                        kandidaten.get(e.getKey())))
                .sorted(Comparator.comparing(Ausschluss::modul)).toList();
    }

    /** Die Module mit Haken weg (Zeilen der Tabelle ohne Haken), früheste Prüfung zuerst. */
    public List<ModulKopf> abgewaehlte(Long profilId, LernplanEntwurf entwurf) {
        if (entwurf.abgewaehlt().isEmpty()) {
            return List.of();
        }
        Map<Long, ModulKopf> kandidaten = kandidaten(profilId, entwurf);
        ausgeschlossene(new ArrayList<>(kandidaten.keySet()), entwurf).keySet().forEach(kandidaten::remove);
        return kandidaten.values().stream().filter(k -> entwurf.abgewaehlt().contains(k.id()))
                .sorted(Comparator.comparing(ModulKopf::pruefung, Comparator.nullsLast(Comparator.naturalOrder()))).toList();
    }

    private Map<Long, ModulKopf> kandidaten(Long profilId, LernplanEntwurf entwurf) {
        Map<Long, ModulBestand> bestand = modulService.bestandVon(profilId).stream()
                .collect(Collectors.toMap(ModulBestand::id, b -> b, (a, b) -> a));
        Map<Long, ModulKopf> ergebnis = new LinkedHashMap<>();
        pruefungstage(profilId, entwurf.semester().nummer(), bestand, heute()).forEach((id, datum) -> ergebnis.put(id,
                new ModulKopf(id, bestand.get(id).name(), bestand.get(id).cp(), datum == LocalDate.MAX ? null : datum)));
        return ergebnis;
    }

    /** Wie viele erledigte Lerneinheiten abgewählter Module im Semester liegen (sie bleiben im Kalender, zählen im Plan nicht mehr). */
    public int erledigteAbgewaehlter(Long profilId, LernplanEntwurf entwurf) {
        if (entwurf.abgewaehlt().isEmpty()) {
            return 0;
        }
        Set<String> namen = modulService.bestandVon(profilId).stream().filter(b -> entwurf.abgewaehlt().contains(b.id()))
                .map(ModulBestand::name).collect(Collectors.toSet());
        SemesterDatum.Zeitraum semester = semesterZeitraum(profilId, entwurf.semester().nummer());
        return (int) kalenderService.termineImZeitraum(profilId, semester.von(), semester.bis()).stream()
                .filter(t -> t.art() == KalenderArt.LERNEINHEIT && t.aufgabeErledigt() && namen.contains(t.modulName())).count();
    }

    /** Alle gespeicherten Pläne des Profils mit Fortschritt (erledigte von geplanten Minuten je Modul). */
    /** Modul-ID → Name des Lernplans, in dem das Modul in diesem Semester angehakt ist (für die Spalte "Lernplan" im Klausur-Planer). */
    public Map<Long, String> planNamenImSemester(Long profilId, int semesterNummer) {
        Map<Long, String> namen = new java.util.HashMap<>();
        List<Lernplan> plaene = lernplanRepository.findByStudiengangIdAndSemesterNummer(profilId, semesterNummer);
        Map<Long, List<LernplanModul>> module = moduleJePlan(plaene);
        for (Lernplan plan : plaene) {
            module.getOrDefault(plan.getId(), List.of()).forEach(m -> namen.putIfAbsent(m.getModulId(), plan.getName()));
        }
        return namen;
    }

    /** P5: die Module aller dieser Pläne mit einer Abfrage (Plan-Nummer → Module, je Plan in der Reihenfolge der Datenbank). */
    private Map<Long, List<LernplanModul>> moduleJePlan(List<Lernplan> plaene) {
        return plaene.isEmpty() ? Map.of() : lernplanModulRepository.findByLernplanIdIn(plaene.stream().map(Lernplan::getId).toList()).stream()
                .collect(Collectors.groupingBy(LernplanModul::getLernplanId));
    }

    /**
     * Die Lernbilanz je Modul für das Semester: erledigte gegen Soll-Einheiten ({@link Lernbilanz}) der Module, die in einem Lernplan dieses
     * Semesters stehen (Modul-Nummer → Bilanz; Module ohne Plan fehlen). Nur lesend, ändert nichts.
     */
    @Transactional(readOnly = true)
    public Map<Long, Lernbilanz> lernbilanz(Long profilId, int semesterNummer) {
        Map<Long, Lernbilanz> ergebnis = new LinkedHashMap<>();
        List<Lernplan> plaene = lernplanRepository.findByStudiengangIdAndSemesterNummer(profilId, semesterNummer);
        if (plaene.isEmpty()) {
            return ergebnis;
        }
        Map<Long, ModulBestand> bestand = modulService.bestandVon(profilId).stream()
                .collect(Collectors.toMap(ModulBestand::id, b -> b, (a, b) -> a));
        LocalDate heute = heute();
        int einheitMin = einstellungService.lernOptionen(profilId).einheitMinuten();
        Map<Long, List<LernplanModul>> module = moduleJePlan(plaene);
        for (Lernplan plan : plaene) {
            SemesterDatum.Zeitraum semester = planZeitraum(plan, kalenderRepository.findByLernplanId(plan.getId()));
            List<KalenderTermin> termine = kalenderService.termineImZeitraum(profilId, semester.von(), semester.bis());
            for (LernplanModul lm : module.getOrDefault(plan.getId(), List.of())) {
                ModulBestand b = bestand.get(lm.getModulId());
                if (b == null || ergebnis.containsKey(lm.getModulId())) {
                    continue; // das Modul gibt es nicht mehr, oder ein früherer Plan zählt schon
                }
                MaterialZaehlung.Minuten zaehlung = MaterialZaehlung.zaehle(termine, b.name(), heute, semester::enthaelt, einheitMin);
                ergebnis.put(lm.getModulId(), new Lernbilanz(b.cp(), Lernstufe.valueOf(lm.getZielStufe()), zaehlung.erledigt(), zaehlung.faellig()));
            }
        }
        return ergebnis;
    }

    /**
     * Runde 14 (B5): die Klausur-Bereitschaft je eingeplanter Klausur des aktuellen Semesters (Modul-Nummer → Bereitschaft). Erledigt zählt wie die
     * {@link #lernbilanz} (im Lernplan: dessen Zeitraum und Stufe), sonst im aktuellen Semester mit der Standard-Ziel-Stufe des Profils; ein Eigener
     * Lernaufwand ersetzt das Ziel ({@link Lernstufenbewertung#zielMinuten}). Module ohne Ziel (0 LP) fehlen. Nur lesend.
     */
    @Transactional(readOnly = true)
    public Map<Long, KlausurBereitschaft> bereitschaft(Long profilId) {
        Map<Long, KlausurBereitschaft> ergebnis = new LinkedHashMap<>();
        Set<Long> ids = klausurService.aktuelleKlausuren(profilId).stream().map(KlausurZeile::modulId).collect(Collectors.toSet());
        if (ids.isEmpty()) {
            return ergebnis;
        }
        int semesterNr = klausurService.aktuellesSemester(profilId);
        Map<Long, Lernbilanz> bilanzen = lernbilanz(profilId, semesterNr);
        LernOptionen optionen = einstellungService.lernOptionen(profilId);
        SemesterDatum.Zeitraum semester = semesterZeitraum(profilId, semesterNr);
        List<KalenderTermin> termine = kalenderService.termineImZeitraum(profilId, semester.von(), semester.bis());
        LocalDate heute = heute();
        for (ModulBestand b : modulService.bestandVon(profilId)) {
            if (!ids.contains(b.id())) {
                continue;
            }
            Lernbilanz bilanz = bilanzen.get(b.id());
            Integer eigen = b.info() == null ? null : b.info().eigenerLernaufwandStunden();
            long ziel = Lernstufenbewertung.zielMinuten(b.cp(), bilanz != null ? bilanz.stufe() : optionen.zielStufe(), eigen);
            int erledigt = bilanz != null ? bilanz.erledigtMin()
                    : MaterialZaehlung.zaehle(termine, b.name(), heute, semester::enthaelt, optionen.einheitMinuten()).erledigt();
            if (ziel > 0) {
                ergebnis.put(b.id(), new KlausurBereitschaft(erledigt, ziel));
            }
        }
        return ergebnis;
    }

    /**
     * Runde 14 (B7): die Bilanz eines (eben abgeschlossenen) Semesters für den Rückblick: seine Versuche mit Ergebnis ({@link SemesterRueckblick}) und die
     * abgehakte Lernzeit (Lerneinheiten) im Halbjahr des Semesters. Nur lesend.
     */
    @Transactional(readOnly = true)
    public SemesterRueckblick semesterRueckblick(Long profilId, int semester) {
        Map<Long, ModulZeile> module = modulService.alleModule(profilId).stream().collect(Collectors.toMap(ModulZeile::id, m -> m, (a, b) -> a));
        List<SemesterRueckblick.Ergebnis> versuche = klausurService.klausurUebersicht(profilId, true).stream()
                .filter(z -> z.semester() != null && z.semester() == semester && module.containsKey(z.modulId()))
                .map(z -> {
                    ModulZeile m = module.get(z.modulId());
                    return new SemesterRueckblick.Ergebnis(z.modulId(), z.ergebnis(), z.note(), m.creditPoints(),
                            m.wirksameWertung() == null ? 1 : m.wirksameWertung().getFaktor());
                }).toList();
        SemesterDatum.Zeitraum zeitraum = semesterZeitraum(profilId, semester);
        int minuten = kalenderService.termineImZeitraum(profilId, zeitraum.von(), zeitraum.bis()).stream()
                .filter(t -> t.art() == KalenderArt.LERNEINHEIT && t.aufgabeErledigt() && t.ende() != null)
                .mapToInt(t -> (int) java.time.Duration.between(t.start(), t.ende()).toMinutes()).sum();
        return SemesterRueckblick.von(semester, versuche, minuten);
    }

    /**
     * Die Lernbilanz fürs Seitenpanel der Klausurübersicht: Zustand (kein Plan, bestanden, Daten), die Bilanz des Moduls ({@link #lernbilanz}) und was das Panel
     * sonst zeigt (Blätter, Lerntage, Tage bis zur Klausur). Nur lesend.
     */
    @Transactional(readOnly = true)
    public LernbilanzPanel lernbilanzPanel(Long versuchId) {
        KlausurService.VersuchKopf kopf = klausurService.versuchKopf(versuchId);
        Long profilId = kopf.profilId();
        ModulBestand modul = modulService.bestandVon(profilId).stream().filter(b -> b.id().equals(kopf.modulId())).findFirst().orElse(null);
        if (modul == null) {
            return LernbilanzPanel.keinPlan();
        }
        if (modul.bestandene() > 0) {
            return LernbilanzPanel.bestanden(bestandeneImPlan(profilId).stream().filter(b -> b.modulId() == kopf.modulId()).findFirst().orElse(null));
        }
        if (kopf.semester() == null) {
            return LernbilanzPanel.keinPlan();
        }
        Lernbilanz bilanz = lernbilanz(profilId, kopf.semester()).get(kopf.modulId());
        if (bilanz == null) {
            return LernbilanzPanel.keinPlan();
        }
        List<Lernplan> imSemester = lernplanRepository.findByStudiengangIdAndSemesterNummer(profilId, kopf.semester());
        Map<Long, List<LernplanModul>> module = moduleJePlan(imSemester);
        Lernplan plan = imSemester.stream()
                .filter(p -> module.getOrDefault(p.getId(), List.of()).stream().anyMatch(lm -> lm.getModulId().equals(kopf.modulId()))).findFirst().orElseThrow();
        SemesterDatum.Zeitraum semester = planZeitraum(plan, kalenderRepository.findByLernplanId(plan.getId()));
        List<KalenderTermin> termine = kalenderService.termineImZeitraum(profilId, semester.von(), semester.bis());
        LocalDate heute = heute();
        long lerntage = termine.stream().filter(t -> t.art() == KalenderArt.LERNEINHEIT && modul.name().equals(t.modulName()) && t.aufgabeErledigt()
                && !t.start().toLocalDate().isAfter(heute) && semester.enthaelt(t.start().toLocalDate())).map(t -> t.start().toLocalDate()).distinct().count();
        List<MaterialZaehlung.Stueck> blaetter = MaterialZaehlung.stuecke(termine, modul.name()).stream().filter(s -> s.termin().art() == KalenderArt.UEBUNGSBLATT).toList();
        Integer blattGesamt = blaetter.isEmpty() ? null : blaetter.size();
        Integer blattErledigt = blaetter.isEmpty() ? null : (int) blaetter.stream().filter(MaterialZaehlung.Stueck::erledigt).count();
        Long tage = kopf.datum() == null || kopf.datum().isBefore(heute) ? null : java.time.temporal.ChronoUnit.DAYS.between(heute, kopf.datum());
        return new LernbilanzPanel(LernbilanzPanel.Zustand.DATEN, bilanz, blattErledigt, blattGesamt, (int) lerntage, tage);
    }

    /**
     * Verschiebt einen Eintrag im Kalender mit der Maus ({@link KalenderService#zeitVerschieben}, speichert sofort) und liefert die weichen Regeln, die eine
     * verschobene Lerneinheit verletzt ({@link Verteilerregeln}: Tageslimit, Pausen und Ähnliches); leer = alles in Ordnung. Warnungen sperren nie. Vorlesung, Übung
     * und sonstige Termine werden nie gesperrt; ihre Warnungen nennen die Lerneinheiten, die sie überschneiden (Nachbesserung 6).
     *
     * @throws IllegalArgumentException mit dem Grund, wenn der Zug hart gesperrt ist
     */
    @Transactional // schreibend, auch wenn der Dienst sonst nur liest
    public List<String> kalenderVerschieben(Long profilId, KalenderTermin termin, LocalDate neuesDatum, java.time.LocalTime neuerBeginn) {
        int dauer = (int) Duration.between(termin.start(), termin.ende()).toMinutes();
        Long modulId = termin.art() != KalenderArt.LERNEINHEIT ? null
                : modulService.bestandVon(profilId).stream().filter(b -> b.name().equals(termin.modulName())).map(ModulBestand::id).findFirst().orElse(null);
        LernplanAnalyse.Einheit neu = modulId == null ? null
                : new LernplanAnalyse.Einheit(modulId, neuesDatum, neuerBeginn.getHour() * 60 + neuerBeginn.getMinute(), dauer);
        List<LernplanAnalyse.Einheit> andere = new ArrayList<>();
        Platzkontext kontext = null;
        if (neu != null) {
            // Überlappung und Abstand: dieselbe Prüfung wie alle anderen Wege; die Einheit selbst (alter Platz) zählt nicht mit
            kontext = platzkontext(profilId, neuesDatum.minusDays(1), neuesDatum.plusDays(1));
            LernplanAnalyse.Einheit alt = new LernplanAnalyse.Einheit(modulId, termin.start().toLocalDate(), termin.start().getHour() * 60 + termin.start().getMinute(), dauer);
            andere.addAll(kontext.einheiten());
            andere.remove(alt);
            Map<Long, String> namen = modulService.anzeigeNamen(profilId);
            Verteilerregeln.abstandsverstoss(kontext.belegt(), andere, neu, namen::get).ifPresent(grund -> {
                throw new IllegalArgumentException(grund);
            });
        }
        kalenderService.zeitVerschieben(termin.eintragId(), termin.ursprungStart().toLocalDate(), neuesDatum, neuerBeginn, dauer);
        if (neu != null) {
            return new ArrayList<>(Verteilerregeln.verstoesse(kontext.optionen(), kontext.belegt(), andere, neu));
        }
        // Vorlesung, Übung, sonstiger Termin: nie gesperrt, nur orange Warnungen (überschnittene Lerneinheiten)
        int start = neuerBeginn.getHour() * 60 + neuerBeginn.getMinute();
        Map<Long, String> namen = modulService.anzeigeNamen(profilId);
        return Verteilerregeln.ueberschnitten(platzkontext(profilId, neuesDatum, neuesDatum).einheiten(), neuesDatum, start, start + dauer).stream()
                .map(e -> VerteilerText.ueberschneidetEinheit(namen.get(e.modulId()), e.beginn())).toList();
    }

    /** Ein bestandenes Modul (Note oder Status Bestanden), das noch in einem Lern-Plan steht; {@code offene} = seine offenen Einheiten ab heute. */
    public record BestandenImPlan(Long planId, long modulId, String modul, int offene) { }

    /** Alle bestandenen Module, die noch in einem Lern-Plan des Profils stehen (für die orange Warnung in Lern-Planer und Klausur-Planer). Nur lesend. */
    @Transactional(readOnly = true)
    public List<BestandenImPlan> bestandeneImPlan(Long profilId) {
        Map<Long, String> bestanden = modulService.modulListe(profilId).stream().filter(z -> z.status() == de.studienplaner.model.ModulStatus.BESTANDEN)
                .collect(Collectors.toMap(ModulZeile::id, ModulZeile::name, (a, b) -> a));
        List<BestandenImPlan> liste = new ArrayList<>();
        List<Lernplan> plaene = lernplanRepository.findByStudiengangIdOrderByIdAsc(profilId);
        Map<Long, List<LernplanModul>> module = moduleJePlan(plaene);
        for (Lernplan plan : plaene) {
            for (LernplanModul lm : module.getOrDefault(plan.getId(), List.of())) {
                if (bestanden.containsKey(lm.getModulId())) {
                    liste.add(new BestandenImPlan(plan.getId(), lm.getModulId(), bestanden.get(lm.getModulId()), offeneDesModuls(plan.getId(), lm.getModulId()).size()));
                }
            }
        }
        return liste;
    }

    /**
     * „Aus Lern-Plan nehmen“: Nur nach dem Klick entfernt; die offenen Einheiten des Moduls ab heute gehen aus dem Kalender, das Modul aus dem Plan. Abgehakte und
     * vergangene Einheiten bleiben. Nichts geschieht automatisch.
     *
     * @return wie viele Einheiten entfernt wurden
     */
    @Transactional
    public int ausPlanNehmen(Long planId, long modulId) {
        List<Kalendereintrag> offene = offeneDesModuls(planId, modulId);
        offene.forEach(e -> kalenderService.eintragLoeschen(e.getId()));
        lernplanModulRepository.findByLernplanId(planId).stream().filter(lm -> lm.getModulId() == modulId).forEach(lernplanModulRepository::delete);
        kalenderRepository.flush();
        return offene.size();
    }

    private List<Kalendereintrag> offeneDesModuls(Long planId, long modulId) {
        // P3: dieselbe Regel wie beim Löschen des Moduls, nur die Einheiten dieses Plans
        return modulService.offeneLerneinheiten(modulId).stream().filter(e -> planId.equals(e.getLernplanId())).toList();
    }

    public List<LernplanPlan> plaene(Long profilId) {
        Map<Long, ModulBestand> bestand = modulService.bestandVon(profilId).stream()
                .collect(Collectors.toMap(ModulBestand::id, b -> b, (a, b) -> a));
        List<LernplanPlan> plaene = new ArrayList<>();
        List<Lernplan> gespeichert = lernplanRepository.findByStudiengangIdOrderByIdAsc(profilId);
        Map<Long, List<LernplanModul>> module = moduleJePlan(gespeichert);
        int einheitMin = einstellungService.lernOptionen(profilId).einheitMinuten();
        for (Lernplan plan : gespeichert) {
            plaene.add(planVon(plan, bestand, module.getOrDefault(plan.getId(), List.of()), einheitMin));
        }
        return plaene;
    }

    /**
     * Die gespeicherten Pläne, danach die Entwürfe als unvollständige Zeilen (zuletzt bearbeitet zuerst). Entwürfe reservieren keine
     * Module; die Modulzahl steht nur da, wenn sie sich aus dem gespeicherten Stand rechnen lässt.
     */
    public List<LernplanPlan> plaeneMitEntwuerfen(Long profilId, List<EntwurfService.Gespeichert> entwuerfe) {
        List<LernplanPlan> liste = new ArrayList<>(plaene(profilId));
        for (EntwurfService.Gespeichert g : entwuerfe) {
            String name = g.beschreibung();
            String semester = null;
            Integer module = null;
            try {
                LernplanEntwurf.Daten daten = EntwurfJson.lesen(g.daten(), LernplanEntwurf.Daten.class);
                name = daten.name() == null || daten.name().isBlank() ? name : daten.name().strip();
                semester = semesterName(profilId, daten.semesterNummer()); // aus der Nummer berechnet, nicht der gespeicherte Text
                module = modulIds(profilId, LernplanEntwurf.aus(daten)).size();
            } catch (RuntimeException unlesbar) {
                // Zeile bleibt mit Beschreibung stehen; Weitermachen meldet den unlesbaren Stand
            }
            int gesamt = LernplanText.SCHRITTE.size();
            liste.add(new LernplanPlan(null, name, semester, false, 0, List.of(), new LernplanPlan.EntwurfInfo(g.id(), g.schritt(), gesamt,
                    module, EntwurfText.statusText(g.schritt(), gesamt, g.zuletzt().toLocalDate(), heute()))));
        }
        return liste;
    }

    private LernplanPlan planVon(Lernplan plan, Map<Long, ModulBestand> bestand) {
        return planVon(plan, bestand, lernplanModulRepository.findByLernplanId(plan.getId()),
                einstellungService.lernOptionen(plan.getStudiengangId()).einheitMinuten());
    }

    /** @param planModule die Module des Plans; {@code einheitMin} aus den Lernoptionen (P5: einmal für alle Pläne geladen) */
    private LernplanPlan planVon(Lernplan plan, Map<Long, ModulBestand> bestand, List<LernplanModul> planModule, int einheitMin) {
        List<Kalendereintrag> einheiten = kalenderRepository.findByLernplanId(plan.getId());
        Set<Long> mitErledigten = kalenderService.eintraegeMitErledigten(einheiten.stream().map(Kalendereintrag::getId).toList());
        Map<Long, Integer> geplant = new LinkedHashMap<>(); // Modul -> geplante Minuten des Plans
        int offene = 0;
        for (Kalendereintrag e : einheiten) {
            boolean erledigt = mitErledigten.contains(e.getId());
            offene += erledigt ? 0 : 1;
            if (e.getModul() != null) {
                geplant.merge(e.getModul().getId(), (int) Duration.between(e.getBeginn(), e.getEnde()).toMinutes(), Integer::sum);
            }
        }
        // Fortschritt = alle erledigten Lerneinheiten des Moduls im Semester des Plans, egal ob vom Plan oder von Hand.
        SemesterDatum.Zeitraum semester = planZeitraum(plan, einheiten);
        List<KalenderTermin> termine = kalenderService.termineImZeitraum(plan.getStudiengangId(), semester.von(), semester.bis());
        List<LernplanPlan.ModulFortschritt> module = new ArrayList<>();
        LocalDate heute = heute();
        for (LernplanModul lm : planModule) {
            ModulBestand b = bestand.get(lm.getModulId());
            if (b == null) {
                continue; // das Modul gibt es nicht mehr
            }
            // erledigt: Lerneinheiten und Material-Stücke des Moduls im Semester, jedes Stück einmal (MaterialZaehlung)
            int erledigt = MaterialZaehlung.zaehle(termine, b.name(), heute, semester::enthaelt, einheitMin).erledigt();
            int imPlan = geplant.getOrDefault(lm.getModulId(), 0);
            LernFortschritt f = LernFortschritt.von(imPlan, erledigt);
            module.add(new LernplanPlan.ModulFortschritt(b.name(), Lernstufe.valueOf(lm.getZielStufe()),
                    Lernstufenbewertung.bewerte(imPlan, b.cp()), f.erledigtMin(), f.geplantMin(), f.bonusMin()));
        }
        return new LernplanPlan(plan.getId(), plan.getName(), semesterName(plan.getStudiengangId(), plan.getSemesterNummer()), plan.isAktiv(),
                offene, module);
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
                new LernplanSemester.Wahl(plan.getSemesterNummer(), semesterName(plan.getStudiengangId(), plan.getSemesterNummer())));
        entwurf.setName(plan.getName());
        entwurf.setPlanId(planId);
        entwurf.setMaterialAlsEinheiten(plan.getMaterialAlsEinheiten());
        entwurf.setLernfrei(lernfreiRepository.findByLernplanId(planId).stream()
                .map(z -> new LernfreieZeit.Zeitraum(z.getVon(), z.getBis())).toList());
        for (LernplanModul lm : lernplanModulRepository.findByLernplanId(planId)) {
            entwurf.setZiel(lm.getModulId(), Lernstufe.valueOf(lm.getZielStufe()));
            if (lm.getMaterialEinheiten() != null) { // ohne eigene Wahl gilt die Wahl des Plans (Pläne aus der Zeit vor dem Schalter je Modul)
                entwurf.setMaterialModul(lm.getModulId(), lm.getMaterialEinheiten());
            }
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
            throw new IllegalArgumentException(Sprache.t("Gib dem Lernplan einen Namen.", "Give the study plan a name."));
        }
        LocalDate heute = heute();
        for (LernplanAnalyse.ModulErgebnis m : analyse(profilId, entwurf).module()) {
            if (LernplanStatus.von(m) == null) {
                continue;
            }
            ausgeschlossene(List.of(m.id()), entwurf).values().stream().findFirst().ifPresent(anderer -> {
                throw new IllegalArgumentException(Sprache.t(m.name() + " ist schon im Lernplan " + anderer.getName() + ".",
                        m.name() + " is already in the study plan " + anderer.getName() + "."));
            });
        }
        Lernplan plan;
        if (entwurf.planId() != null) {
            plan = lernplanLaden(entwurf.planId());
            offeneEntfernen(plan.getId(), heute);
            lernplanModulRepository.deleteByLernplanId(plan.getId());
            lernfreiRepository.deleteByLernplanId(plan.getId());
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
        for (LernfreieZeit.Zeitraum z : entwurf.lernfrei()) {
            lernfreiRepository.save(new LernplanLernfrei(plan.getId(), z.von(), z.bis()));
        }
        AnalyseDetail detail = analyseDetail(profilId, entwurf);
        LernplanAnalyse.Ergebnis analyse = detail.ergebnis();
        for (LernplanAnalyse.ModulErgebnis m : analyse.module()) {
            if (LernplanStatus.von(m) != null) {
                LernplanModul lm = new LernplanModul(plan.getId(), m.id(), entwurf.ziel(m.id()).name());
                lm.setMaterialEinheiten(entwurf.materialModul(m.id()));
                lernplanModulRepository.save(lm);
            }
        }
        plan.setMaterialAlsEinheiten(entwurf.materialAlsEinheiten());
        detail.autoLoeschen().forEach(kalenderService::eintragLoeschen); // der Plan übernimmt sie: nichts entsteht doppelt
        for (LernplanAnalyse.Einheit einheit : analyse.einheiten()) {
            MaterialPlatzierung.Stueck material = detail.stueck().get(einheit);
            EintragZeile eintrag = kalenderService.eintragAnlegen(profilId, new KalenderEingabe(KalenderArt.LERNEINHEIT, material == null ? null : material.lernTitel(), einheit.modulId(),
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
        lernfreiRepository.deleteByLernplanId(planId);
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
        return lernplanRepository.findById(planId).orElseThrow(() -> new IllegalArgumentException(Sprache.t("Diesen Lernplan gibt es nicht mehr.", "This study plan no longer exists.")));
    }

    /**
     * Eine Lerneinheit im Kalender, die nicht zum Vorschlag gehört (von Hand, anderer Plan, Vergangenes von heute): Sie blockiert ihre Zeit und davor und danach
     * die Pause zum 2. Modul ({@value LernplanAnalyse#PAUSE_ZWEITES_MODUL} Minuten), weil der Verteiler ihr Modul nicht als gelegt kennt. So liegt nie eine neue
     * Einheit ohne Mindestabstand daneben.
     */
    private static Belegt lerneinheitMitPause(KalenderTermin t) {
        int von = Math.max(0, t.start().getHour() * 60 + t.start().getMinute() - LernplanAnalyse.PAUSE_ZWEITES_MODUL);
        int bis = Math.min(24 * 60 - 1, t.ende().getHour() * 60 + t.ende().getMinute() + LernplanAnalyse.PAUSE_ZWEITES_MODUL);
        return new Belegt(t.start().toLocalDate(), java.time.LocalTime.of(von / 60, von % 60), java.time.LocalTime.of(bis / 60, bis % 60), 0, false, false);
    }

    /**
     * Die EINE Regel, ob ein Termin die Lernzeit blockiert: Importierte Termine (Kalender-Import ICS) nur mit "Anwesenheitspflicht" (alle anderen immer).
     * Wenn sie blockieren, gilt nur die Überlappung ({@link Verteilerregeln#abstandsverstoss}), kein Zusatzabstand.
     *
     * @param frei die Ids der importierten Einträge ohne "Anwesenheitspflicht" ({@link KalenderService#nichtBlockierendeIds})
     */
    static boolean blockiert(KalenderTermin t, Set<Long> frei) {
        return t.eintragId() == null || !frei.contains(t.eintragId());
    }

    /** P7: ein Arbeitseinsatz über Mitternacht (endet an einem späteren Tag). */
    private static boolean nachtschicht(KalenderTermin t) {
        return t.art() == KalenderArt.ARBEIT && t.ende() != null && t.ende().toLocalDate().isAfter(t.start().toLocalDate());
    }

    /** P7: die Tagesstücke einer Nachtschicht ({@link ArbeitRechnung#tagesstuecke}) als belegte Zeit, mit dem Weg wie jeder Einsatz. */
    private static List<Belegt> nachtschichtBelegt(KalenderTermin t) {
        int weg = t.arbeit() != null && t.arbeit().wegMinuten() != null ? t.arbeit().wegMinuten() : 0;
        return ArbeitRechnung.tagesstuecke(t.start(), t.ende()).stream()
                .map(s -> new Belegt(s.tag(), s.von(), s.bis(), weg, true, t.art().zaehltAlsPause())).toList();
    }

    /** Alle Kalendereinträge mit Uhrzeit blockieren die Lernzeit (ohne Sonderregel), dazu die lernfreien Zeiten des Entwurfs. */
    private static List<Belegt> belegt(List<KalenderTermin> termine, LernplanEntwurf entwurf, LernOptionen optionen, Set<Long> frei) {
        List<Belegt> belegt = new ArrayList<>();
        for (KalenderTermin t : termine) {
            if (!blockiert(t, frei)) {
                continue;
            }
            if (nachtschicht(t)) {
                belegt.addAll(nachtschichtBelegt(t)); // P7
                continue;
            }
            boolean mitUhrzeit = t.typ() == KalenderTyp.FESTER_TERMIN || t.art() == KalenderArt.ARBEIT
                    || (t.klausur() != null && !t.klausur().ganztaegig());
            if (mitUhrzeit && t.ende() != null && t.start().toLocalDate().equals(t.ende().toLocalDate()) && t.art() == KalenderArt.LERNEINHEIT) {
                belegt.add(lerneinheitMitPause(t));
            } else if (mitUhrzeit && t.ende() != null && t.start().toLocalDate().equals(t.ende().toLocalDate())) {
                // bei der Arbeit gilt davor und danach max(60 Minuten, Weg) (Annahme: Hin- und Rückweg gleich lang)
                int weg = t.art() == KalenderArt.ARBEIT && t.arbeit() != null && t.arbeit().wegMinuten() != null ? t.arbeit().wegMinuten() : 0;
                belegt.add(new Belegt(t.start().toLocalDate(), t.start().toLocalTime(), t.ende().toLocalTime(), weg,
                        t.art() == KalenderArt.ARBEIT, t.art().zaehltAlsPause()));
            }
        }
        for (LernfreieZeit.Zeitraum z : entwurf.lernfrei()) {
            for (LocalDate tag = z.von(); !tag.isAfter(z.bis()); tag = tag.plusDays(1)) {
                belegt.add(Belegt.ganzerTag(tag));
            }
        }
        return belegt;
    }
}
