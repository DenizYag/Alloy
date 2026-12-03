package de.studienplaner.service;

import de.studienplaner.model.KalenderArt;
import de.studienplaner.model.ModulStatus;
import de.studienplaner.model.Versuchsergebnis;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Phase 2 (Gruppe C): liefert die Daten für Schnellsuche, Schnellerfassung (Vorbelegung), Monatsabschluss und Erinnerungen. Rechnet nicht
 * selbst (das tun {@link Schnellsuche}, {@link Monatsabschluss}, {@link Erinnerungen}) und speichert nichts außer den eigenen Merkern
 * unter DATEN_. Was ein ausgeschalteter Bereich besitzt, kommt nie vor ({@link AppBereiche#sichtbar}).
 */
@Service
public class EffizienzService {

    private static final DateTimeFormatter TAG = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    /** So weit voraus sucht die Vorbelegung die nächste Klausur. */
    static final int KLAUSUR_VORAUS_TAGE = 180;
    /** So weit zurück sucht die Vorbelegung den letzten Einsatz. */
    static final int EINSATZ_RUECKBLICK_TAGE = 120;

    private final ModulService module;
    private final KalenderService kalender;
    private final ProduktivService produktiv;
    private final LebenService leben;
    private final JobService jobs;
    private final EinstellungService einstellungen;
    private final KarteikartenService karten;
    private final ZieleService ziele;
    private final KarriereService karriere;
    private final WunschService wuensche;

    public EffizienzService(ModulService module, KalenderService kalender, ProduktivService produktiv, LebenService leben, JobService jobs,
                            EinstellungService einstellungen, KarteikartenService karten, ZieleService ziele, KarriereService karriere,
                            WunschService wuensche) {
        this.karten = karten;
        this.ziele = ziele;
        this.karriere = karriere;
        this.wuensche = wuensche;
        this.module = module;
        this.kalender = kalender;
        this.produktiv = produktiv;
        this.leben = leben;
        this.jobs = jobs;
        this.einstellungen = einstellungen;
    }

    // ---------- Schnellsuche

    /** Alles, was die Schnellsuche durchsucht (einmal je Öffnen geladen). */
    public List<Schnellsuche.Eintrag> suchEintraege(Long profilId) {
        List<Schnellsuche.Eintrag> alle = new ArrayList<>();
        for (Navigationsziel z : Navigationsziel.values()) {
            if (z.istGebaut() && AppBereiche.sichtbar(z)) {
                alle.add(new Schnellsuche.Eintrag(Schnellsuche.Art.SEITE, z.getTitel(), "", z, null));
            }
        }
        if (AppBereiche.sichtbar(Navigationsziel.MODULE)) {
            Map<Long, String> kuerzel = module.anzeigeNamen(profilId);
            for (ModulZeile m : module.alleModule(profilId)) {
                String k = kuerzel.get(m.id());
                alle.add(new Schnellsuche.Eintrag(Schnellsuche.Art.MODUL, m.name(), k == null || k.equals(m.name()) ? "" : k,
                        Navigationsziel.MODULE, m.id()));
            }
        }
        if (AppBereiche.sichtbar(Navigationsziel.KALENDER)) {
            for (EintragZeile e : kalender.alleEintraege(profilId)) {
                if (e.titel() == null || e.titel().isBlank()) {
                    continue; // Einsätze ohne eigenen Titel heißen wie ihr Job-Profil (steht schon als Job-Profil da)
                }
                LocalDate tag = e.eingabe() == null ? null : e.eingabe().faelligDatum() != null ? e.eingabe().faelligDatum() : e.eingabe().startdatum();
                alle.add(new Schnellsuche.Eintrag(Schnellsuche.Art.TERMIN, e.titel(), e.artName() + (e.modulName() == null ? "" : " · " + e.modulName()),
                        Navigationsziel.KALENDER, tag));
            }
        }
        if (AppBereiche.sichtbar(Navigationsziel.NOTIZEN)) {
            for (ProduktivService.ToDoZeile t : produktiv.todos(profilId)) {
                if (!t.erledigt()) {
                    alle.add(new Schnellsuche.Eintrag(Schnellsuche.Art.TODO, t.text(), t.faellig() == null ? "" : TAG.format(t.faellig()),
                            Navigationsziel.NOTIZEN, null));
                }
            }
            for (ProduktivService.NotizZeile n : produktiv.notizen(profilId, "")) {
                String titel = n.titel() != null && !n.titel().isBlank() ? n.titel() : erste(n.text());
                alle.add(new Schnellsuche.Eintrag(Schnellsuche.Art.NOTIZ, titel, "", Navigationsziel.NOTIZEN, null));
            }
        }
        if (AppBereiche.sichtbar(Navigationsziel.ARBEIT_JOBPROFILE)) {
            for (JobService.JobZeile j : jobs.jobsListe(profilId)) {
                alle.add(new Schnellsuche.Eintrag(Schnellsuche.Art.JOB, j.name(), j.arbeitgeber() == null ? "" : j.arbeitgeber(),
                        Navigationsziel.ARBEIT_JOBPROFILE, null));
            }
        }
        if (AppBereiche.sichtbar(Navigationsziel.FINANZEN)) {
            Set<String> schon = new HashSet<>(); // je Empfänger nur die neueste Buchung (sonst zwölfmal dieselbe Zeile); nie ein Betrag
            for (LebenRechnung.Buchung b : leben.buchungen(profilId)) {
                if (b.notiz() != null && !b.notiz().isBlank() && schon.add(Schnellsuche.normal(b.notiz()))) {
                    alle.add(new Schnellsuche.Eintrag(Schnellsuche.Art.BUCHUNG, b.notiz().strip(), b.datum() == null ? "" : TAG.format(b.datum()),
                            Navigationsziel.FINANZEN, null));
                }
            }
        }
        if (AppBereiche.sichtbar(Navigationsziel.LERNPLANER)) {
            for (KarteikartenService.KarteZeile k : karten.karten(profilId, null)) { // nur die Vorderseite
                alle.add(new Schnellsuche.Eintrag(Schnellsuche.Art.KARTE, erste(k.vorderseite()), "", Navigationsziel.LERNPLANER, null));
            }
        }
        if (AppBereiche.sichtbar(Navigationsziel.ZIELE)) {
            for (ZieleService.ZielZeile z : ziele.ziele(profilId, module.alleModule(profilId))) {
                alle.add(new Schnellsuche.Eintrag(Schnellsuche.Art.ZIEL, z.titel(), z.zieldatum() == null ? "" : TAG.format(z.zieldatum()),
                        Navigationsziel.ZIELE, null));
            }
        }
        if (AppBereiche.sichtbar(Navigationsziel.BEWERBUNGEN)) {
            for (BewerbungZeile b : karriere.bewerbungen(profilId)) {
                alle.add(new Schnellsuche.Eintrag(Schnellsuche.Art.BEWERBUNG, b.firma(), b.stelle() == null ? "" : b.stelle(),
                        Navigationsziel.BEWERBUNGEN, null));
            }
        }
        if (AppBereiche.sichtbar(Navigationsziel.FINANZEN)) { // Wünsche und Verträge liegen im Finanz-Reiter; nie ein Betrag
            for (WunschService.Zeile w : wuensche.liste(profilId)) {
                alle.add(new Schnellsuche.Eintrag(Schnellsuche.Art.WUNSCH, w.name(), "", Navigationsziel.FINANZEN, null));
            }
            for (VertragsFrist.Vertrag v : leben.vertraege(profilId)) {
                alle.add(new Schnellsuche.Eintrag(Schnellsuche.Art.VERTRAG, v.name(), "", Navigationsziel.FINANZEN, null));
            }
        }
        return alle;
    }

    private static String erste(String text) {
        if (text == null) {
            return "";
        }
        String zeile = text.strip().lines().findFirst().orElse("");
        return zeile.length() > 60 ? zeile.substring(0, 60) : zeile;
    }

    // ---------- Schnellerfassung

    /** Eine Wahl in einer Auswahlliste. */
    public record Wahl(Long id, String name) {
        @Override
        public String toString() {
            return name;
        }
    }

    /**
     * Die Vorbelegung der Schnellerfassung; die Listen sind leer, wenn ihr Bereich nicht sichtbar ist.
     *
     * @param letzterJob    das Job-Profil des letzten Einsatzes (sonst das erste aktive); null ohne Job-Profil
     * @param naechstesModul das offene Modul mit der nächsten geplanten Klausur (sonst das erste offene); null ohne Modul
     */
    public record Vorbelegung(LocalDate heute, List<String> kategorien, List<Wahl> jobs, Long letzterJob, List<Wahl> module, Long naechstesModul) {
    }

    public Vorbelegung vorbelegung(Long profilId) {
        LocalDate heute = kalender.heute();
        List<String> kategorien = AppBereiche.sichtbar(Navigationsziel.FINANZEN) ? List.copyOf(leben.budgets(profilId).keySet()) : List.of();
        List<Wahl> jobListe = List.of();
        Long letzterJob = null;
        if (AppBereiche.sichtbar(Navigationsziel.ARBEIT_EINSAETZE)) {
            jobListe = jobs.jobsListe(profilId).stream().filter(JobService.JobZeile::aktiv).map(j -> new Wahl(j.id(), j.name())).toList();
            Set<Long> aktive = new HashSet<>(jobListe.stream().map(Wahl::id).toList());
            letzterJob = kalender.arbeitTermine(profilId, heute.minusDays(EINSATZ_RUECKBLICK_TAGE), heute).stream()
                    .filter(t -> t.arbeit() != null && aktive.contains(t.arbeit().jobId()))
                    .max(Comparator.comparing(KalenderTermin::start)).map(t -> t.arbeit().jobId())
                    .orElse(jobListe.isEmpty() ? null : jobListe.get(0).id());
        }
        List<Wahl> modulListe = List.of();
        Long naechstes = null;
        if (AppBereiche.sichtbar(Navigationsziel.LERNPLANER)) {
            List<ModulZeile> offen = module.alleModule(profilId).stream().filter(m -> m.status() != ModulStatus.BESTANDEN).toList();
            modulListe = offen.stream().map(m -> new Wahl(m.id(), m.name())).toList();
            Map<String, Long> idJeName = new java.util.HashMap<>();
            offen.forEach(m -> idJeName.putIfAbsent(m.name(), m.id()));
            naechstes = kalender.termineImZeitraum(profilId, heute, heute.plusDays(KLAUSUR_VORAUS_TAGE)).stream()
                    .filter(t -> t.istKlausur() && t.klausur().ergebnis() == Versuchsergebnis.GEPLANT && idJeName.containsKey(t.modulName()))
                    .min(Comparator.comparing(KalenderTermin::start)).map(t -> idJeName.get(t.modulName()))
                    .orElse(offen.isEmpty() ? null : offen.get(0).id());
        }
        return new Vorbelegung(heute, kategorien, jobListe, letzterJob, modulListe, naechstes);
    }

    // ---------- Monatsabschluss

    /** Die Liste für heute; leer außerhalb der Zeit ({@link Monatsabschluss#monat}). */
    public Optional<Monatsabschluss.Stand> monatsabschluss(Long profilId) {
        Optional<YearMonth> monat = Monatsabschluss.monat(kalender.heute());
        if (monat.isEmpty()) {
            return Optional.empty();
        }
        YearMonth m = monat.get();
        boolean arbeit = AppBereiche.sichtbar(Navigationsziel.ARBEIT_EINSAETZE);
        boolean finanzen = AppBereiche.sichtbar(Navigationsziel.FINANZEN);
        return Optional.of(Monatsabschluss.stand(m, kalender.heute(),
                arbeit ? jobs.termineImMonat(profilId, m, JobFilter.ALLE) : null,
                finanzen ? leben.auszuege(profilId, Integer.MAX_VALUE) : null,
                finanzen ? leben.budgetStand(profilId, m) : null,
                einstellungen.datenLesen(profilId, Monatsabschluss.schluessel(m)).orElse(null)));
    }

    /** Hakt einen Punkt ab (oder nimmt den Haken weg); {@link Monatsabschluss#ZU} schließt die Liste des Monats. */
    public void abschlussMerken(Long profilId, YearMonth monat, String eintrag, boolean an) {
        String schluessel = Monatsabschluss.schluessel(monat);
        einstellungen.datenSetzen(profilId, schluessel,
                Monatsabschluss.setzen(einstellungen.datenLesen(profilId, schluessel).orElse(null), eintrag, an));
    }

    // ---------- Erinnerungen

    /** Ist die Option „Erinnerungen“ im Profil an? */
    public boolean erinnerungenAn(Long profilId) {
        return einstellungen.wert(profilId, Option.ERINNERUNGEN) == 1;
    }

    /**
     * Die jetzt fälligen Erinnerungen (nur sichtbare Bereiche); sie gelten danach als gemeldet und kommen nie wieder. Leer, wenn die Option
     * aus ist.
     */
    public List<Erinnerungen.Erinnerung> erinnerungenMelden(Long profilId) {
        if (!erinnerungenAn(profilId)) {
            return List.of();
        }
        LocalDateTime jetzt = kalender.jetzt();
        LocalDate heute = jetzt.toLocalDate();
        boolean arbeit = AppBereiche.sichtbar(Navigationsziel.ARBEIT_EINSAETZE);
        boolean klausuren = AppBereiche.sichtbar(Navigationsziel.KLAUSUREN);
        boolean fristen = AppBereiche.sichtbar(Navigationsziel.KALENDER);
        List<KalenderTermin> termine = kalender.termineImZeitraum(profilId, heute.minusDays(1), heute.plusDays(3)).stream()
                .filter(t -> t.art() == KalenderArt.ARBEIT ? arbeit : t.istKlausur() ? klausuren : fristen).toList();
        Set<String> gemeldet = Erinnerungen.lesen(einstellungen.datenLesen(profilId, Erinnerungen.MERKER).orElse(null));
        List<Erinnerungen.Erinnerung> neu = new ArrayList<>(Erinnerungen.faellige(termine, jetzt, gemeldet));
        if (AppBereiche.sichtbar(Navigationsziel.FINANZEN)) { // Runde 15 (12): Kündigungsfristen in höchstens 30 Tagen
            neu.addAll(VertragsFrist.erinnerungen(leben.vertraege(profilId), heute, gemeldet));
        }
        if (!neu.isEmpty()) {
            einstellungen.datenSetzen(profilId, Erinnerungen.MERKER, Erinnerungen.merken(gemeldet, neu, heute, EinstellungService.DATEN_MAX));
        }
        return neu;
    }
}
