package de.studienplaner.service;

import de.studienplaner.service.SemesterplanDaten.GruppeDaten;
import de.studienplaner.service.SemesterplanDaten.ModulPlan;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Der Semester-Planer (Block F): Module und Übungsgruppen für ein Semester. Pläne sind Entwürfe (Art SEMESTERPLAN); ein Plan je Semester kann aktiv
 * sein. Aktivieren trägt die Termine der gewählten Gruppen und Vorlesungen als Serien in den Kalender ein und legt auf Wunsch je Modul einen
 * geplanten Prüfungsversuch an (über {@link ModulService#einplanen}, also mit allen Regeln für Versuche). Deaktivieren entfernt nur die Serien.
 * Rechnen tun {@link SemesterplanVerteiler} und {@link SemesterplanBewertung}.
 */
@Service
@Transactional
public class SemesterplanService {

    /** Ein gespeicherter Plan für die Liste der Seite. */
    public record PlanZeile(Long id, String name, int semester, int module, int lp, boolean aktiv, LocalDateTime zuletzt) { }

    /** Was Schritt 1 zur Auswahl braucht. */
    public record Grundlage(List<SemesterDatum> semester, int standardSemester, List<Integer> lpWerte) { }

    /** Ergebnis des Aktivierens: Serien im Kalender, angelegte und nicht mögliche Versuche, die Module (für den Lern-Planer). */
    public record Aktivierung(int serien, int versuche, int versucheNicht, List<Long> module) { }

    private static final String AKTIV_SCHLUESSEL = "SEMESTERPLAN_";

    private final EntwurfService entwuerfe;
    private final ModulService module;
    private final KalenderService kalender;
    private final EinstellungService einstellungen;
    private final StudiengangService profile;

    public SemesterplanService(EntwurfService entwuerfe, ModulService module, KalenderService kalender, EinstellungService einstellungen,
                               StudiengangService profile) {
        this.entwuerfe = entwuerfe;
        this.module = module;
        this.kalender = kalender;
        this.einstellungen = einstellungen;
        this.profile = profile;
    }

    // ---------- Schritt 1 und 2

    /**
     * Semester ab dem aktuellen; Standard ist das aktuelle, ab Beginn seiner Prüfungsphase das nächste. Die Punkte-Werte aller Module des Profils
     * (kleinster bis größter) für „Höchste Punkte je Modul“.
     */
    @Transactional(readOnly = true)
    public Grundlage grundlage(Long profilId) {
        int aktuell = profile.aktuellesSemester(profilId);
        List<SemesterDatum> liste = kalender.semesterOptionen(profilId).stream().filter(s -> s.nummer() >= aktuell).toList();
        LocalDate heute = kalender.heute();
        boolean spaet = !heute.isBefore(SemesterDatum.pruefungsphase(aktuell, aktuell, heute).von());
        int standard = spaet && liste.stream().anyMatch(s -> s.nummer() == aktuell + 1) ? aktuell + 1 : aktuell;
        List<Integer> lp = module.alleModule(profilId).stream().map(ModulZeile::creditPoints).filter(n -> n > 0).distinct().sorted().toList();
        return new Grundlage(liste, standard, lp);
    }

    /** Ein neuer Plan mit den Standardwerten. */
    @Transactional(readOnly = true)
    public SemesterplanDaten neuerPlan(Long profilId, int semester) {
        SemesterplanDaten d = new SemesterplanDaten();
        d.semester = semester;
        List<Integer> lp = grundlage(profilId).lpWerte();
        d.hoechsteLp = lp.isEmpty() ? 0 : lp.get(lp.size() - 1);
        d.name = SemesterplanText.planName(semesterName(profilId, semester), naechsteNummer(profilId, semester));
        return d;
    }

    @Transactional(readOnly = true)
    public String semesterName(Long profilId, int semester) {
        return kalender.semesterOptionen(profilId).stream().filter(s -> s.nummer() == semester).map(SemesterDatum::name).findFirst()
                .orElse("S" + semester);
    }

    /** Schritt 2: passende Module, wählbare oben (nach Bereichen), gesperrte darunter. */
    @Transactional(readOnly = true)
    public List<SemesterplanKandidat> kandidaten(Long profilId, int semester) {
        return SemesterplanVerteiler.schritt2Reihenfolge(module.semesterplanKandidaten(profilId, semester));
    }

    /**
     * Der Zeitraum für Vorlesungen ohne eigene Daten: zwei Wochen nach Semesterbeginn bis zwei Wochen nach Beginn der Prüfungsphase (WiSe etwa
     * 15.10. bis 29.01., SoSe 15.04. bis 29.07.).
     */
    @Transactional(readOnly = true)
    public SemesterplanVerteiler.Zeitraum zeitraum(Long profilId, int semester) {
        int aktuell = profile.aktuellesSemester(profilId);
        LocalDate heute = kalender.heute();
        SemesterDatum.Zeitraum z = SemesterDatum.zeitraum(semester, aktuell, heute);
        return new SemesterplanVerteiler.Zeitraum(z.von().plusDays(14), SemesterDatum.pruefungsphase(semester, aktuell, heute).von().plusDays(14));
    }

    /** Die Arbeitseinsätze im Zeitraum als einzelne Termine (Überschneidung = Warnung). */
    @Transactional(readOnly = true)
    public List<Lehrzeit> jobZeiten(Long profilId, int semester) {
        return jobZeiten(profilId, zeitraum(profilId, semester));
    }

    private List<Lehrzeit> jobZeiten(Long profilId, SemesterplanVerteiler.Zeitraum z) {
        List<Lehrzeit> liste = new ArrayList<>();
        for (KalenderTermin t : kalender.arbeitTermine(profilId, z.von(), z.bis())) {
            if (t.start() == null || t.ende() == null || !t.ende().isAfter(t.start())) {
                continue;
            }
            // P7: eine Nachtschicht belegt den Starttag bis 24:00 und den Folgetag ab 0:00
            for (ArbeitRechnung.Tagesstueck s : ArbeitRechnung.tagesstuecke(t.start(), t.ende())) {
                liste.add(new Lehrzeit(s.tag().getDayOfWeek(), s.von(), s.bis(), s.tag(), s.tag(), 1));
            }
        }
        return liste;
    }

    // ---------- Schritt 3

    public SemesterplanVerteiler.Ergebnis planen(Long profilId, SemesterplanDaten d, long startwert, Set<String> vermeiden) {
        SemesterplanVerteiler.Zeitraum z = zeitraum(profilId, d.semester); // P5: einmal je Aufruf
        return SemesterplanVerteiler.planen(kandidaten(profilId, d.semester), d, jobZeiten(profilId, z), z, startwert, vermeiden);
    }

    /** Übernimmt ein Ergebnis in die Daten: gewählte Module und Gruppen (Status GEWAEHLT für neue Gruppen). */
    public static void uebernehmen(SemesterplanDaten d, SemesterplanVerteiler.Ergebnis e) {
        for (ModulPlan mp : d.module) {
            mp.gewaehlt = false;
        }
        for (SemesterplanVerteiler.Wahl w : e.wahl()) {
            ModulPlan mp = d.modulOderNeu(w.modulId());
            mp.gewaehlt = true;
            mp.gruppe = w.gruppe();
            mp.gruppeMitNummer(w.gruppe()).ifPresent(g -> {
                if (g.status == null) {
                    g.status = SemesterplanDaten.GEWAEHLT;
                }
            });
        }
        d.module.stream().filter(mp -> !mp.gewaehlt).forEach(mp -> {
            mp.gruppe = null;
            mp.modulFixiert = false;
            mp.gruppeFixiert = false;
        });
        d.geplant = true;
    }

    /** Die gewählten Module mit ihrer Gruppe. */
    public static List<SemesterplanVerteiler.Wahl> wahl(SemesterplanDaten d) {
        return d.module.stream().filter(mp -> mp.gewaehlt).map(mp -> new SemesterplanVerteiler.Wahl(mp.modulId, mp.gruppe)).toList();
    }

    @Transactional(readOnly = true)
    public SemesterplanBewertung.Ergebnis bewerten(Long profilId, SemesterplanDaten d, List<String> draussen) {
        Map<Long, Integer> lp = new java.util.HashMap<>();
        module.alleModule(profilId).forEach(m -> lp.put(m.id(), m.creditPoints()));
        List<SemesterplanVerteiler.Wahl> wahl = wahl(d);
        int summe = wahl.stream().mapToInt(w -> lp.getOrDefault(w.modulId(), 0)).sum();
        return SemesterplanBewertung.bewerten(SemesterplanVerteiler.teile(wahl, d, zeitraum(profilId, d.semester)), d, summe,
                jobZeiten(profilId, d.semester), draussen);
    }

    /** Gruppe abgelehnt: Status setzen und die beste andere mögliche Gruppe wählen (leer = keine; dann bleibt die abgelehnte stehen). */
    public Optional<GruppeDaten> abgelehnt(Long profilId, SemesterplanDaten d, long modulId) {
        ModulPlan mp = d.modulOderNeu(modulId);
        mp.gruppeMitNummer(mp.gruppe).ifPresent(g -> g.status = SemesterplanDaten.ABGELEHNT);
        Optional<Integer> neu = SemesterplanVerteiler.besteAndereGruppe(d, modulId, wahl(d), jobZeiten(profilId, d.semester), zeitraum(profilId, d.semester));
        if (neu.isEmpty()) {
            return Optional.empty();
        }
        mp.gruppe = neu.get();
        mp.gruppeFixiert = false;
        GruppeDaten g = mp.gruppeMitNummer(neu.get()).orElseThrow();
        g.status = SemesterplanDaten.GEWAEHLT;
        return Optional.of(g);
    }

    // ---------- Speichern, Liste, Löschen

    @Transactional(readOnly = true)
    public List<PlanZeile> plaene(Long profilId) {
        Map<Long, Integer> lp = new java.util.HashMap<>();
        module.alleModule(profilId).forEach(m -> lp.put(m.id(), m.creditPoints()));
        List<PlanZeile> zeilen = new ArrayList<>();
        for (EntwurfService.Gespeichert g : entwuerfe.liste(profilId, EntwurfService.Art.SEMESTERPLAN)) {
            try {
                SemesterplanDaten d = SemesterplanDaten.aus(g.daten());
                List<SemesterplanVerteiler.Wahl> wahl = wahl(d);
                boolean aktiv = aktiverPlan(profilId, d.semester).map(g.id()::equals).orElse(false);
                zeilen.add(new PlanZeile(g.id(), d.name, d.semester, wahl.size(), wahl.stream().mapToInt(w -> lp.getOrDefault(w.modulId(), 0)).sum(),
                        aktiv, g.zuletzt()));
            } catch (EntwurfUnlesbar unlesbar) {
                // ein unlesbarer Plan erscheint nicht; er bleibt in der Datenbank (nichts wird gelöscht)
            }
        }
        return zeilen;
    }

    @Transactional(readOnly = true)
    public Optional<SemesterplanDaten> laden(Long profilId, Long id) {
        return entwuerfe.laden(profilId, EntwurfService.Art.SEMESTERPLAN, id).map(g -> SemesterplanDaten.aus(g.daten()));
    }

    /** Speichert den Plan (neu: id null) und gibt seine Nummer zurück. */
    public Long speichern(Long profilId, Long id, SemesterplanDaten d, int schritt) {
        String schluessel = id == null ? null
                : entwuerfe.laden(profilId, EntwurfService.Art.SEMESTERPLAN, id).map(EntwurfService.Gespeichert::schluessel).orElse(null);
        if (schluessel == null || !schluessel.startsWith(d.semester + ":")) {
            schluessel = d.semester + ":" + naechsteNummer(profilId, d.semester);
        }
        Long neu = entwuerfe.speichern(profilId, EntwurfService.Art.SEMESTERPLAN, schluessel, schritt, d.name, d.alsText());
        if (id != null && !id.equals(neu)) {
            entwuerfe.loeschen(id); // das Semester wurde gewechselt: der alte Schlüssel gehört nicht mehr dazu
        }
        return neu;
    }

    /** Der Schlüssel eines gespeicherten Plans („Semester:Nummer“), sonst ein neuer für das Semester. */
    @Transactional(readOnly = true)
    public String schluessel(Long profilId, Long id, int semester) {
        String vorhanden = id == null ? null
                : entwuerfe.laden(profilId, EntwurfService.Art.SEMESTERPLAN, id).map(EntwurfService.Gespeichert::schluessel).orElse(null);
        return vorhanden != null && vorhanden.startsWith(semester + ":") ? vorhanden : semester + ":" + naechsteNummer(profilId, semester);
    }

    private int naechsteNummer(Long profilId, int semester) {
        int hoechste = 0;
        for (EntwurfService.Gespeichert g : entwuerfe.liste(profilId, EntwurfService.Art.SEMESTERPLAN)) {
            String s = g.schluessel();
            if (s != null && s.startsWith(semester + ":")) {
                try {
                    hoechste = Math.max(hoechste, Integer.parseInt(s.substring(s.indexOf(':') + 1)));
                } catch (NumberFormatException unlesbar) {
                    // fremder Schlüssel: zählt nicht
                }
            }
        }
        return hoechste + 1;
    }

    /** Löscht den Plan; ist er aktiv, verschwinden vorher seine Kalenderserien (Prüfungsversuche bleiben). */
    public void loeschen(Long profilId, Long id) {
        laden(profilId, id).ifPresent(d -> {
            if (aktiverPlan(profilId, d.semester).map(id::equals).orElse(false)) {
                deaktivieren(profilId, d.semester);
            }
        });
        entwuerfe.loeschen(id);
    }

    // ---------- Aktivieren und Deaktivieren

    @Transactional(readOnly = true)
    public Optional<Long> aktiverPlan(Long profilId, int semester) {
        return einstellungen.datenLesen(profilId, AKTIV_SCHLUESSEL + semester).flatMap(text -> {
            try {
                return Optional.of(Long.parseLong(text));
            } catch (NumberFormatException unlesbar) {
                return Optional.empty();
            }
        });
    }

    /**
     * Macht den Plan zum aktiven Plan seines Semesters. Ein anderer aktiver Plan desselben Semesters wird vorher deaktiviert. War dieser Plan schon
     * aktiv (geändert), werden seine Serien angepasst: Serien, die schon begonnen haben, enden gestern (vergangene Termine bleiben), spätere
     * verschwinden; die neuen beginnen frühestens heute.
     */
    public Aktivierung aktivieren(Long profilId, Long id, boolean versucheAnlegen) {
        SemesterplanDaten d = laden(profilId, id).orElseThrow(() -> new IllegalArgumentException(Sprache.t("Der Plan wurde nicht gefunden.", "The plan was not found.")));
        LocalDate heute = kalender.heute();
        Optional<Long> vorher = aktiverPlan(profilId, d.semester);
        LocalDate ab = null;
        if (vorher.isPresent() && vorher.get().equals(id)) {
            for (KalenderService.PlanSerie s : serien(profilId, id)) {
                if (s.start() != null && s.start().isBefore(heute)) {
                    if (s.ende() == null || !s.ende().isBefore(heute)) {
                        kalender.semesterplanSerieBeenden(s.id(), heute.minusDays(1));
                    }
                } else {
                    kalender.eintragLoeschen(s.id());
                }
            }
            ab = heute;
        } else if (vorher.isPresent()) {
            deaktivieren(profilId, d.semester);
        }
        Map<Long, String> namen = module.anzeigeNamen(profilId);
        SemesterplanVerteiler.Zeitraum zeitraum = zeitraum(profilId, d.semester);
        int serien = 0;
        int versuche = 0;
        int nicht = 0;
        List<Long> gewaehlt = new ArrayList<>();
        List<ModulZeile> alleModule = null; // P5: erst bei Bedarf und dann einmal für alle Module geladen
        for (ModulPlan mp : d.module) {
            if (!mp.gewaehlt) {
                continue;
            }
            gewaehlt.add(mp.modulId);
            String name = namen.getOrDefault(mp.modulId, Sprache.t("Modul", "Module"));
            int n = 0;
            for (SemesterplanBewertung.Teil t : SemesterplanVerteiler.vorlesungTeile(mp, zeitraum)) {
                serien += serie(profilId, name + " " + SemesterplanText.VORLESUNG, mp.modulId, t, "SP" + id + "-" + mp.modulId + "-V" + (n++), ab);
            }
            Optional<GruppeDaten> g = mp.gruppeMitNummer(mp.gruppe);
            if (g.isPresent()) {
                n = 0;
                for (SemesterplanBewertung.Teil t : SemesterplanVerteiler.gruppenTeile(mp, g.get(), zeitraum)) {
                    serien += serie(profilId, name + " " + g.get().name, mp.modulId, t, "SP" + id + "-" + mp.modulId + "-U" + (n++), ab);
                }
            }
            if (versucheAnlegen) {
                if (module.einplanenFehler(mp.modulId, d.semester, 1) == null) {
                    module.einplanen(mp.modulId, d.semester);
                    versuche++;
                } else {
                    if (alleModule == null) {
                        alleModule = module.alleModule(profilId); // jedes Modul steht nur einmal im Plan: frühere Einplanungen betreffen andere Module
                    }
                    if (alleModule.stream().filter(m -> m.id().equals(mp.modulId)).noneMatch(m -> m.geplanteSemester().contains(d.semester))) {
                        nicht++; // schon im Semester geplant zählt nicht als "nicht möglich"
                    }
                }
            }
        }
        einstellungen.datenSetzen(profilId, AKTIV_SCHLUESSEL + d.semester, String.valueOf(id));
        return new Aktivierung(serien, versuche, nicht, gewaehlt);
    }

    /** Eine Serie anlegen; beginnt sie vor {@code ab} (Anpassen), beginnt sie erst dann. @return 1 = angelegt, 0 = nichts mehr übrig */
    private int serie(Long profilId, String titel, Long modulId, SemesterplanBewertung.Teil t, String uid, LocalDate ab) {
        Lehrzeit z = t.zeit();
        if (z.start() == null || z.ende() == null) {
            return 0;
        }
        LocalDate start = ab != null && z.start().isBefore(ab) ? ab : z.start();
        if (start.isAfter(z.ende())) {
            return 0;
        }
        Lehrzeit ab2 = new Lehrzeit(z.wochentag(), z.von(), z.bis(), start, z.ende(), z.intervallWochen());
        if (z.intervallWochen() == 2 && !start.equals(z.start())) {
            // 14-täglich: im Takt der ursprünglichen Serie bleiben
            LocalDate erster = z.termine().stream().filter(tag -> !tag.isBefore(ab)).findFirst().orElse(null);
            if (erster == null) {
                return 0;
            }
            ab2 = new Lehrzeit(z.wochentag(), z.von(), z.bis(), erster, z.ende(), 2);
        }
        if (ab2.termine().isEmpty()) {
            return 0;
        }
        kalender.semesterplanSerieAnlegen(profilId, titel, modulId, ab2, uid, t.anwesend());
        return 1;
    }

    private List<KalenderService.PlanSerie> serien(Long profilId, Long planId) {
        return kalender.semesterplanSerien(profilId).stream().filter(s -> s.uid() != null && s.uid().startsWith("SP" + planId + "-")).toList();
    }

    /** Der aktive Plan des Semesters ist nicht mehr aktiv: seine Serien verschwinden aus dem Kalender, Prüfungsversuche bleiben. @return entfernte Serien */
    public int deaktivieren(Long profilId, int semester) {
        Optional<Long> aktiv = aktiverPlan(profilId, semester);
        if (aktiv.isEmpty()) {
            return 0;
        }
        List<KalenderService.PlanSerie> weg = serien(profilId, aktiv.get());
        weg.forEach(s -> kalender.eintragLoeschen(s.id()));
        einstellungen.datenSetzen(profilId, AKTIV_SCHLUESSEL + semester, null);
        return weg.size();
    }
}
