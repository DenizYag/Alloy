package de.studienplaner.service;

import de.studienplaner.model.AufgabeErledigt;
import de.studienplaner.model.ArbeitStatus;
import de.studienplaner.model.KalenderArt;
import de.studienplaner.model.Kalendereintrag;
import de.studienplaner.model.Studiengang;
import de.studienplaner.model.Versuchsergebnis;
import de.studienplaner.repository.AufgabeErledigtRepository;
import de.studienplaner.repository.KalendereintragRepository;
import de.studienplaner.repository.StudiengangRepository;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Phase 2 (Gruppe A): liefert dem Menü und der Profilseite Lern-Serie, Erfolge, Wochenrückblick und nächsten Schritt als fertige Records.
 * Die Regeln stehen in {@link LernSerie}, {@link Erfolge}, {@link WochenRueckblick} und {@link NaechsterSchritt}. Gemerkt wird unter
 * {@code DATEN_…} (Rekord, Datum je Erfolg, geschlossene Woche).
 */
@Service
@Transactional
public class MotivationService {

    static final String REKORD = "LERNSERIE_REKORD";
    static final String ERFOLG = "ERFOLG_";
    static final String WOCHE = "WOCHE_GESCHLOSSEN";

    /**
     * @param serie      null, wenn Lern-Planer und Lern-Timer aus sind
     * @param neueErfolge Titel der eben erreichten Erfolge (jetzt gemerkt)
     * @param rueckblick null = nicht zeigen (in dieser Woche geschlossen oder nichts zu sagen)
     */
    public record MenueDaten(LernSerie.Ergebnis serie, NaechsterSchritt.Schritt schritt, List<String> neueErfolge, WochenRueckblick.Inhalt rueckblick,
                             AccountLevel.Stand level, boolean aufgestiegen) { }

    /** Runde 15: Album und Level für die Profilseite. */
    public record ProfilDaten(List<Erfolge.Abzeichen> erfolge, AccountLevel.Stand level) { }

    static final String LEVEL = "ACCOUNT_LEVEL";

    private final KalendereintragRepository eintraege;
    private final AufgabeErledigtRepository erledigte;
    private final StudiengangRepository profile;
    private final EinstellungService einstellungen;
    private final KalenderService kalender;
    private final KlausurService klausuren;
    private final StatistikService statistik;
    private final JobService jobs;
    private final NachholenService nachholen;
    private final LebenService leben;
    // Runde 15: per ObjectProvider, so bleibt der Dienst ohne diese Bereiche (und in kleinen Tests) lauffähig
    private final ObjectProvider<ZieleService> ziele;
    private final ObjectProvider<ErsteSchritte> ersteSchritte;
    private final ObjectProvider<KarriereService> karriere;
    private final ObjectProvider<ModulService> module;

    public MotivationService(KalendereintragRepository eintraege, AufgabeErledigtRepository erledigte, StudiengangRepository profile,
                             EinstellungService einstellungen, KalenderService kalender, KlausurService klausuren, StatistikService statistik,
                             JobService jobs, NachholenService nachholen, LebenService leben, ObjectProvider<ZieleService> ziele,
                             ObjectProvider<ErsteSchritte> ersteSchritte, ObjectProvider<KarriereService> karriere,
                             ObjectProvider<ModulService> module) {
        this.ziele = ziele;
        this.ersteSchritte = ersteSchritte;
        this.karriere = karriere;
        this.module = module;
        this.eintraege = eintraege;
        this.erledigte = erledigte;
        this.profile = profile;
        this.einstellungen = einstellungen;
        this.kalender = kalender;
        this.klausuren = klausuren;
        this.statistik = statistik;
        this.jobs = jobs;
        this.nachholen = nachholen;
        this.leben = leben;
    }

    /** Alles für das Menü in einem Aufruf; merkt einen neuen Rekord und neu erreichte Erfolge. */
    public MenueDaten menue(Long profilId) {
        LocalDate heute = kalender.heute();
        Erledigt daten = erledigt(profilId);
        LernSerie.Ergebnis serie = serie(profilId, daten, heute);
        List<Erfolge.Abzeichen> abzeichen = erfolge(profilId, daten, serie, heute);
        for (Erfolge.Abzeichen a : abzeichen) {
            if (a.neu()) {
                einstellungen.datenSetzen(profilId, ERFOLG + a.erfolg().name(), new Erfolge.Gemerkt(a.datum(), a.anzahl()).text());
            }
        }
        List<String> neu = Erfolge.neueTitel(abzeichen);
        if (serie.rekord() > einstellungen.datenLesen(profilId, REKORD).map(MotivationService::zahl).orElse(0)) {
            einstellungen.datenSetzen(profilId, REKORD, String.valueOf(serie.rekord()));
        }
        WochenRueckblick.Inhalt rueckblick = WochenRueckblick.zeigen(heute, einstellungen.datenLesen(profilId, WOCHE).orElse(null))
                ? rueckblick(profilId, daten, heute) : null;
        // Runde 15: ein Aufstieg wird einmal gemeldet; beim ersten Merken nicht (sonst meldete jedes alte Profil einen Aufstieg)
        AccountLevel.Stand level = AccountLevel.stand(AccountLevel.xp(abzeichen, lerntage(daten, heute)));
        java.util.Optional<Integer> gemerkt = einstellungen.datenLesen(profilId, LEVEL).map(MotivationService::zahl);
        if (gemerkt.isEmpty() || level.level() > gemerkt.get()) {
            einstellungen.datenSetzen(profilId, LEVEL, String.valueOf(level.level()));
        }
        boolean aufgestiegen = gemerkt.isPresent() && level.level() > gemerkt.get();
        return new MenueDaten(lernenSichtbar() ? serie : null, naechsterSchritt(profilId, heute), neu, rueckblick, level, aufgestiegen);
    }

    /** Alle Abzeichen sichtbarer Bereiche und das Level für die Profilseite (neu erreichte stehen schon mit heutigem Datum da). */
    @Transactional(readOnly = true)
    public ProfilDaten profil(Long profilId) {
        LocalDate heute = kalender.heute();
        Erledigt daten = erledigt(profilId);
        List<Erfolge.Abzeichen> abzeichen = erfolge(profilId, daten, serie(profilId, daten, heute), heute);
        return new ProfilDaten(abzeichen, AccountLevel.stand(AccountLevel.xp(abzeichen, lerntage(daten, heute))));
    }

    /** Die Tage, die für die Lern-Serie zählen (bis heute); 0, wenn Lern-Planer und Lern-Timer aus sind. */
    private int lerntage(Erledigt daten, LocalDate heute) {
        return !lernenSichtbar() ? 0 : (int) LernSerie.erfuellteTage(daten.lernen()).stream().filter(t -> !t.isAfter(heute)).count();
    }

    /** Der Wochenrückblick wurde geschlossen: in dieser Kalenderwoche nicht mehr zeigen. */
    public void rueckblickGeschlossen(Long profilId) {
        einstellungen.datenSetzen(profilId, WOCHE, WochenRueckblick.schluessel(kalender.heute()));
    }

    // ---------- Daten

    /** Die erledigten Vorkommen aller Einträge des Profils und die Lerneinheiten darunter. */
    private record Erledigt(List<AufgabeErledigt> alle, List<LernSerie.Einheit> lernen) { }

    private Erledigt erledigt(Long profilId) {
        Map<Long, Kalendereintrag> nachId = eintraege.findByStudiengangId(profilId).stream()
                .collect(Collectors.toMap(Kalendereintrag::getId, Function.identity()));
        if (nachId.isEmpty()) {
            return new Erledigt(List.of(), List.of());
        }
        List<AufgabeErledigt> alle = erledigte.findByEintragIdIn(nachId.keySet());
        List<LernSerie.Einheit> lernen = new ArrayList<>();
        for (AufgabeErledigt a : alle) {
            Kalendereintrag e = nachId.get(a.getEintragId());
            if (e.getArt() == KalenderArt.LERNEINHEIT) {
                lernen.add(new LernSerie.Einheit(a.getVorkommenBeginn().toLocalDate(), minuten(e),
                        e.getLernplanId() != null || e.getMaterialplanId() != null));
            }
        }
        return new Erledigt(alle, lernen);
    }

    /** Dauer eines Vorkommens laut Eintrag (über Mitternacht: bis zum Ende am nächsten Tag). shortcut: ohne Dauer-Ausnahmen einzelner Tage. */
    private static int minuten(Kalendereintrag e) {
        if (e.getBeginn() == null || e.getEnde() == null) {
            return e.getDauerMinuten() == null ? 0 : e.getDauerMinuten();
        }
        long m = Duration.between(e.getBeginn(), e.getEnde()).toMinutes();
        return (int) (m < 0 ? m + 24 * 60 : m);
    }

    private LernSerie.Ergebnis serie(Long profilId, Erledigt daten, LocalDate heute) {
        return LernSerie.berechnen(daten.lernen(), heute, einstellungen.datenLesen(profilId, REKORD).map(MotivationService::zahl).orElse(0));
    }

    /** Runde 15: misst die Größen nur sichtbarer Bereiche; die Regeln (Ziele, Stufen, Zählen) stehen in {@link Erfolge}. */
    private List<Erfolge.Abzeichen> erfolge(Long profilId, Erledigt daten, LernSerie.Ergebnis serie, LocalDate heute) {
        Set<Erfolge.Bereich> sichtbar = EnumSet.noneOf(Erfolge.Bereich.class);
        Map<Erfolge.Groesse, Integer> w = new EnumMap<>(Erfolge.Groesse.class);
        int gesamtLp = 0;
        Studiengang profil = profile.findById(profilId).orElse(null);
        if (AppBereiche.sichtbar(Navigationsziel.MODULE) && profil != null && profil.isStudiumAngelegt()) {
            sichtbar.add(Erfolge.Bereich.STUDIUM);
            Statistik st = statistik.statistikVon(profilId);
            gesamtLp = st.gesamtCp();
            List<KlausurZeile> zeilen = klausuren.klausurUebersicht(profilId, true);
            w.put(Erfolge.Groesse.LP, st.erreichteCp());
            w.put(Erfolge.Groesse.KLAUSUREN, (int) zeilen.stream().filter(z -> z.ergebnis() == Versuchsergebnis.BESTANDEN).count());
            w.put(Erfolge.Groesse.EINSER, Erfolge.einser(zeilen));
            w.put(Erfolge.Groesse.SEMESTER_OHNE_FEHLVERSUCH, Erfolge.semesterOhneFehlversuch(zeilen, profil.getAktuellesSemester()));
        }
        if (lernenSichtbar()) {
            sichtbar.add(Erfolge.Bereich.LERNEN);
            List<LernSerie.Einheit> bisHeute = daten.lernen().stream().filter(e -> !e.tag().isAfter(heute)).toList();
            w.put(Erfolge.Groesse.LERNEINHEITEN, bisHeute.size());
            w.put(Erfolge.Groesse.LERN_MINUTEN, bisHeute.stream().mapToInt(LernSerie.Einheit::minuten).sum());
            w.put(Erfolge.Groesse.SERIE, serie.aktuell());
            w.put(Erfolge.Groesse.SERIE_REKORD, serie.rekord());
            w.put(Erfolge.Groesse.LERN_WOCHEN, Erfolge.wochenAb(bisHeute, Erfolge.LERN_WOCHE_MINUTEN));
            w.put(Erfolge.Groesse.ABGEHAKT, (int) daten.alle().stream().filter(a -> !a.getVorkommenBeginn().toLocalDate().isAfter(heute)).count());
        }
        if (AppBereiche.sichtbar(Navigationsziel.ARBEIT_EINSAETZE)) {
            sichtbar.add(Erfolge.Bereich.ARBEIT);
            // shortcut: nur Einsätze der letzten drei Jahre (Serien werden je Tag aufgeklappt); bei längerer Nutzung den Zeitraum gemerkt fortschreiben
            List<LernSerie.Einheit> einsaetze = kalender.arbeitTermine(profilId, heute.minusYears(3), heute.minusDays(1)).stream()
                    .filter(t -> t.ende() != null && (t.arbeit() == null || t.arbeit().status() != ArbeitStatus.AUSGEFALLEN))
                    .map(t -> new LernSerie.Einheit(t.start().toLocalDate(), (int) Duration.between(t.start(), t.ende()).toMinutes(), false)).toList();
            w.put(Erfolge.Groesse.EINSAETZE, einsaetze.size());
            w.put(Erfolge.Groesse.ARBEIT_MINUTEN, einsaetze.stream().mapToInt(LernSerie.Einheit::minuten).sum());
            w.put(Erfolge.Groesse.ARBEIT_MONATE, Erfolge.monateAb(einsaetze, Erfolge.ARBEIT_MONAT_MINUTEN));
        }
        if (AppBereiche.sichtbar(Navigationsziel.FINANZEN)) {
            sichtbar.add(Erfolge.Bereich.FINANZEN);
            List<LebenRechnung.Buchung> buchungen = leben.buchungen(profilId);
            w.put(Erfolge.Groesse.BUCHUNGEN, buchungen.size());
            YearMonth bis = YearMonth.from(heute).minusMonths(1);
            // shortcut: höchstens drei Jahre zurück (je Monat eine Rechnung über alle Buchungen)
            YearMonth von = buchungen.stream().map(b -> YearMonth.from(b.datum())).min(YearMonth::compareTo)
                    .filter(m -> m.isAfter(bis.minusMonths(36))).orElse(bis.minusMonths(35));
            w.put(Erfolge.Groesse.BUDGET_MONATE, Erfolge.budgetMonate(buchungen, leben.budgets(profilId), von, bis));
            w.put(Erfolge.Groesse.PLUS_MONATE, Erfolge.plusMonate(buchungen, von, bis));
        }
        if (AppBereiche.sichtbar(Navigationsziel.LIFESTYLE)) {
            sichtbar.add(Erfolge.Bereich.LIFESTYLE);
            List<LaufRechnung.Lauf> laeufe = leben.laufListe(profilId, null);
            Set<LocalDate> trainingstage = new HashSet<>();
            leben.saetze(profilId).forEach(s -> trainingstage.add(s.datum()));
            laeufe.forEach(l -> trainingstage.add(l.datum()));
            w.put(Erfolge.Groesse.TRAININGSTAGE, (int) trainingstage.stream().filter(t -> !t.isAfter(heute)).count());
            w.put(Erfolge.Groesse.LAUF_KM, (int) laeufe.stream().mapToDouble(LaufRechnung.Lauf::km).sum());
            w.put(Erfolge.Groesse.GUTE_NAECHTE, Erfolge.guteNaechte(leben.schlafListe(profilId)));
            w.put(Erfolge.Groesse.WIEGEN, leben.gewichtListe(profilId).size());
        }
        ZieleService z = ziele.getIfAvailable();
        ErsteSchritte es = ersteSchritte.getIfAvailable();
        ModulService ms = module.getIfAvailable();
        if (es != null) { // Erste Schritte gehören zur ganzen App, nicht zum Bereich Ziele
            sichtbar.add(Erfolge.Bereich.PERSOENLICH);
            w.put(Erfolge.Groesse.ERSTE_SCHRITTE, es.vollstaendig(profilId) ? 1 : 0);
        }
        if (z != null && ms != null && AppBereiche.sichtbar(Navigationsziel.ZIELE)) {
            sichtbar.add(Erfolge.Bereich.PERSOENLICH);
            w.put(Erfolge.Groesse.HAKEN_TAGE, z.tageMitHaken(profilId));
            w.put(Erfolge.Groesse.GEWOHNHEIT_SERIE, z.laengsteSerie(profilId));
            w.put(Erfolge.Groesse.ZIELE_ERREICHT, z.erreichteZiele(profilId, ms.alleModule(profilId)));
            w.put(Erfolge.Groesse.REFLEXION_TAGE, z.reflexionTage(profilId));
        }
        Map<Erfolge.Erfolg, Erfolge.Gemerkt> gemerkt = new EnumMap<>(Erfolge.Erfolg.class);
        einstellungen.datenAlle(profilId, ERFOLG).forEach((name, text) -> {
            Erfolge.Gemerkt g = Erfolge.Gemerkt.lesen(text);
            try {
                if (g != null) {
                    gemerkt.put(Erfolge.Erfolg.valueOf(name), g);
                }
            } catch (IllegalArgumentException unbekannt) {
                // ein unlesbarer Wert zählt als nicht gemerkt
            }
        });
        return Erfolge.auswerten(new Erfolge.Kennzahlen(sichtbar, w, gesamtLp), gemerkt, heute);
    }

    private WochenRueckblick.Inhalt rueckblick(Long profilId, Erledigt daten, LocalDate heute) {
        LocalDate montag = WochenRueckblick.letzterMontag(heute);
        WochenRueckblick.Sichtbar s = new WochenRueckblick.Sichtbar(lernenSichtbar(), AppBereiche.sichtbar(Navigationsziel.KALENDER),
                AppBereiche.sichtbar(Navigationsziel.ARBEIT_EINSAETZE), AppBereiche.sichtbar(Navigationsziel.FINANZEN));
        List<LebenRechnung.Buchung> buchungen = s.finanzen() ? leben.buchungen(profilId) : List.of();
        BigDecimal budget = s.finanzen() ? leben.budgets(profilId).values().stream().filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add) : BigDecimal.ZERO;
        return WochenRueckblick.inhalt(woche(profilId, daten, montag, s, buchungen, budget),
                woche(profilId, daten, montag.minusWeeks(1), s, buchungen, budget), s);
    }

    private WochenRueckblick.Woche woche(Long profilId, Erledigt daten, LocalDate montag, WochenRueckblick.Sichtbar s,
                                         List<LebenRechnung.Buchung> buchungen, BigDecimal monatsBudget) {
        LocalDate sonntag = montag.plusDays(6);
        int lern = daten.lernen().stream().filter(e -> !e.tag().isBefore(montag) && !e.tag().isAfter(sonntag)).mapToInt(LernSerie.Einheit::minuten).sum();
        int erledigt = (int) daten.alle().stream().map(a -> a.getVorkommenBeginn().toLocalDate())
                .filter(t -> !t.isBefore(montag) && !t.isAfter(sonntag)).count();
        int arbeit = !s.arbeit() ? 0 : kalender.arbeitTermine(profilId, montag, sonntag).stream()
                .filter(t -> t.ende() != null && (t.arbeit() == null || t.arbeit().status() != ArbeitStatus.AUSGEFALLEN))
                .mapToInt(t -> (int) Duration.between(t.start(), t.ende()).toMinutes()).sum();
        BigDecimal budget = monatsBudget.signum() <= 0 ? null
                : monatsBudget.multiply(BigDecimal.valueOf(7)).divide(BigDecimal.valueOf(montag.lengthOfMonth()), 2, RoundingMode.HALF_UP);
        return new WochenRueckblick.Woche(montag, lern, erledigt, arbeit, WochenRueckblick.ausgaben(buchungen, montag, sonntag), budget);
    }

    /** Runde 15b: nur der nächste Schritt (ohne etwas zu merken), für die Bereichs-Übersichten. */
    @Transactional(readOnly = true)
    public NaechsterSchritt.Schritt naechsterSchritt(Long profilId) {
        return naechsterSchritt(profilId, kalender.heute());
    }

    private NaechsterSchritt.Schritt naechsterSchritt(Long profilId, LocalDate heute) {
        boolean lernplaner = AppBereiche.sichtbar(Navigationsziel.LERNPLANER);
        int ueberfaellig = lernplaner ? nachholen.ueberfaelligeZeilen(profilId).size() : 0;
        String modul = null;
        int tage = -1;
        if (lernplaner && AppBereiche.sichtbar(Navigationsziel.KLAUSUREN)) {
            for (KlausurZeile z : klausuren.aktuelleKlausuren(profilId)) { // nach Datum aufsteigend
                long bis = z.datum() == null ? -1 : ChronoUnit.DAYS.between(heute, z.datum());
                if (bis >= 0 && bis <= NaechsterSchritt.KLAUSUR_TAGE && kalender.lernplanNameFuerModul(z.modulId()).isEmpty()) {
                    modul = z.modulName();
                    tage = (int) bis;
                    break;
                }
            }
        }
        int ohneStatus = 0;
        int lohnOffen = 0;
        if (AppBereiche.sichtbar(Navigationsziel.ARBEIT_EINSAETZE)) {
            ohneStatus = (int) kalender.arbeitTermine(profilId, heute.minusDays(1), heute.minusDays(1)).stream()
                    .filter(t -> t.arbeit() != null && t.arbeit().status() == ArbeitStatus.GEPLANT).count();
            YearMonth aktuell = YearMonth.from(heute);
            lohnOffen = (int) jobs.einsatzZeilen(profilId, aktuell, JobFilter.ALLE).stream()
                    .filter(z -> !z.trenner() && z.monat() != null && z.monat().isBefore(aktuell))
                    .filter(z -> z.monatsZeile() ? z.status() != ArbeitStatus.ERHALTEN
                            : z.status() != null && StatusRegeln.wartetAufGeld(z.status(), z.datum(), heute)).count();
        }
        VertragsFrist.Stand vertrag = AppBereiche.sichtbar(Navigationsziel.FINANZEN) // Runde 15 (12)
                ? VertragsFrist.naechsterBald(leben.vertraege(profilId), heute).orElse(null) : null;
        KarriereService k = AppBereiche.sichtbar(Navigationsziel.BEWERBUNGEN) ? karriere.getIfAvailable() : null; // Runde 15: Bewerbungsfrist
        BewerbungZeile frist = k == null ? null : k.dringendeFrist(profilId).orElse(null);
        String bewerbungsZiel = k == null ? null : k.fortschritt(profilId).filter(f -> !f.erreicht())
                .map(f -> KarriereText.zielRest(f.rest(), f.ziel().zeitraum())).orElse(null);
        return NaechsterSchritt.waehlen(new NaechsterSchritt.Lage(ueberfaellig, modul, tage, ohneStatus, lohnOffen, vertrag,
                frist == null ? null : frist.firma(), frist == null ? -1 : (int) ChronoUnit.DAYS.between(k.heute(), frist.frist()),
                bewerbungsZiel));
    }

    private static boolean lernenSichtbar() {
        return AppBereiche.sichtbar(Navigationsziel.LERNPLANER) || AppBereiche.sichtbar(Navigationsziel.LERN_TIMER);
    }

    private static int zahl(String text) {
        try {
            return Integer.parseInt(text);
        } catch (NumberFormatException unbrauchbar) {
            return 0;
        }
    }
}
