package de.studienplaner.service;

import de.studienplaner.model.AufgabeErledigt;
import de.studienplaner.model.ArbeitStatus;
import de.studienplaner.model.KalenderArt;
import de.studienplaner.model.Kalendereintrag;
import de.studienplaner.model.Versuchsergebnis;
import de.studienplaner.repository.AufgabeErledigtRepository;
import de.studienplaner.repository.KalendereintragRepository;
import de.studienplaner.repository.StudiengangRepository;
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
import java.util.List;
import java.util.Map;
import java.util.Objects;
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
    public record MenueDaten(LernSerie.Ergebnis serie, NaechsterSchritt.Schritt schritt, List<String> neueErfolge, WochenRueckblick.Inhalt rueckblick) { }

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

    public MotivationService(KalendereintragRepository eintraege, AufgabeErledigtRepository erledigte, StudiengangRepository profile,
                             EinstellungService einstellungen, KalenderService kalender, KlausurService klausuren, StatistikService statistik,
                             JobService jobs, NachholenService nachholen, LebenService leben) {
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
        List<String> neu = new ArrayList<>();
        for (Erfolge.Abzeichen a : erfolge(profilId, daten, serie, heute)) {
            if (a.neu()) {
                einstellungen.datenSetzen(profilId, ERFOLG + a.erfolg().name(), heute.toString());
                neu.add(a.titel());
            }
        }
        if (serie.rekord() > einstellungen.datenLesen(profilId, REKORD).map(MotivationService::zahl).orElse(0)) {
            einstellungen.datenSetzen(profilId, REKORD, String.valueOf(serie.rekord()));
        }
        WochenRueckblick.Inhalt rueckblick = WochenRueckblick.zeigen(heute, einstellungen.datenLesen(profilId, WOCHE).orElse(null))
                ? rueckblick(profilId, daten, heute) : null;
        return new MenueDaten(lernenSichtbar() ? serie : null, naechsterSchritt(profilId, heute), neu, rueckblick);
    }

    /** Alle Abzeichen sichtbarer Bereiche für die Profilseite (neu erreichte stehen schon mit heutigem Datum da). */
    @Transactional(readOnly = true)
    public List<Erfolge.Abzeichen> erfolge(Long profilId) {
        LocalDate heute = kalender.heute();
        Erledigt daten = erledigt(profilId);
        return erfolge(profilId, daten, serie(profilId, daten, heute), heute);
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

    private List<Erfolge.Abzeichen> erfolge(Long profilId, Erledigt daten, LernSerie.Ergebnis serie, LocalDate heute) {
        boolean studium = AppBereiche.sichtbar(Navigationsziel.MODULE)
                && profile.findById(profilId).map(de.studienplaner.model.Studiengang::isStudiumAngelegt).orElse(false);
        int bestanden = 0;
        Statistik st = null;
        if (studium) {
            st = statistik.statistikVon(profilId);
            bestanden = (int) klausuren.klausurUebersicht(profilId, true).stream().filter(z -> z.ergebnis() == Versuchsergebnis.BESTANDEN).count();
        }
        boolean finanzen = AppBereiche.sichtbar(Navigationsziel.FINANZEN);
        boolean budgetMonat = finanzen && budgetGehalten(profilId, YearMonth.from(heute).minusMonths(1));
        int lernMinuten = daten.lernen().stream().filter(e -> !e.tag().isAfter(heute)).mapToInt(LernSerie.Einheit::minuten).sum();
        Erfolge.Kennzahlen k = new Erfolge.Kennzahlen(studium, bestanden, st == null ? 0 : st.erreichteCp(), st == null ? 0 : st.gesamtCp(),
                lernenSichtbar(), lernMinuten, serie.aktuell(), serie.rekord(), finanzen, budgetMonat);
        Map<Erfolge.Erfolg, LocalDate> gemerkt = new EnumMap<>(Erfolge.Erfolg.class);
        einstellungen.datenAlle(profilId, ERFOLG).forEach((name, datum) -> {
            try {
                gemerkt.put(Erfolge.Erfolg.valueOf(name), LocalDate.parse(datum));
            } catch (RuntimeException unbrauchbar) {
                // ein unlesbarer Wert zählt als nicht gemerkt
            }
        });
        return Erfolge.auswerten(k, gemerkt, heute);
    }

    /** Ein Monat mit mindestens einem Budget und Ausgaben, in dem keins überschritten ist. shortcut: prüft nur den Vormonat (je Menü-Aufbau). */
    private boolean budgetGehalten(Long profilId, YearMonth monat) {
        List<BudgetRechnung.Stand> stand = leben.budgetStand(profilId, monat);
        return !stand.isEmpty() && stand.stream().noneMatch(s -> s.stufe() == BudgetRechnung.Stufe.UEBER)
                && stand.stream().anyMatch(s -> s.ausgegeben().signum() > 0);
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
        return NaechsterSchritt.waehlen(new NaechsterSchritt.Lage(ueberfaellig, modul, tage, ohneStatus, lohnOffen));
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
