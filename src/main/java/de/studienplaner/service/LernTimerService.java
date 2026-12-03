package de.studienplaner.service;

import de.studienplaner.model.KalenderArt;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Der Lern-Timer (Block G): offene Sachen von heute und überfällige (Lerneinheiten, Übungsblätter, Folien und andere abhakbare Einträge), der
 * laufende Zustand (ein Timer für die ganze App, gespeichert in {@code einstellung} als DATEN_TIMER, damit er einen Absturz überlebt) und das
 * Speichern: Die gelernte Zeit wird als Lerneinheit mit der echten Dauer eingetragen und abgehakt (so zählt sie im Lernfortschritt des Moduls);
 * mit „Fertig“ wird die gewählte Sache abgehakt, mit „Bis Seite/Aufgabe x“ steht der Stand an ihr.
 */
@Service
@Transactional
public class LernTimerService {

    /** Eine offene Sache für das Dropdown des Timers. */
    public record OffeneSache(Long eintragId, LocalDateTime beginn, String titel, String artName, Long modulId, String modulName, String stand,
                              boolean ueberfaellig) { }

    static final String SCHLUESSEL = "TIMER";

    private final KalenderService kalender;
    private final EinstellungService einstellungen;
    private final ModulService module;
    private final Clock uhr;

    public LernTimerService(KalenderService kalender, EinstellungService einstellungen, ModulService module, ObjectProvider<Clock> uhr) {
        this.kalender = kalender;
        this.einstellungen = einstellungen;
        this.module = module;
        this.uhr = uhr.getIfAvailable(Clock::systemDefaultZone);
    }

    public long jetztMillis() {
        return uhr.millis();
    }

    /** Jetzt als Ortszeit (für das Ende der gelernten Zeit). */
    public LocalDateTime jetzt() {
        return LocalDateTime.now(uhr);
    }

    /** Offene Sachen: heute fällig oder heute geplant, dann überfällige; keine Klausuren, nichts Erledigtes, jede nur einmal. */
    @Transactional(readOnly = true)
    public List<OffeneSache> offeneSachen(Long profilId) {
        List<OffeneSache> liste = new ArrayList<>();
        Set<String> gesehen = new HashSet<>();
        sammeln(liste, gesehen, kalender.tagesZeilen(profilId, kalender.heute()), false);
        sammeln(liste, gesehen, kalender.ueberfaelligeZeilen(profilId), true);
        return liste;
    }

    private void sammeln(List<OffeneSache> liste, Set<String> gesehen, List<TagesZeilen.TagesZeile> zeilen, boolean ueberfaellig) {
        for (TagesZeilen.TagesZeile z : zeilen) {
            KalenderTermin t = z.termin();
            if (t.art() == null || t.art() == KalenderArt.KLAUSUR || !t.art().hatErledigtHaken() || t.aufgabeErledigt() || t.eintragId() == null
                    || t.eintragId() < 0 || !gesehen.add(t.eintragId() + "|" + t.start())) {
                continue;
            }
            liste.add(new OffeneSache(t.eintragId(), t.start(), t.titel(), t.artName(), kalender.modulVon(t.eintragId()).orElse(null), t.modulName(),
                    kalender.lernStand(t.eintragId()).orElse(null), ueberfaellig));
        }
    }

    // ---------- Zustand (einer für die App)

    @Transactional(readOnly = true)
    public Optional<LernTimer> timer() {
        return einstellungen.datenLesen(null, SCHLUESSEL).map(LernTimer::aus);
    }

    /** Runde 15: ohne Modul (freie Lernzeit, Aufgabe ohne Modul) startet er auch; die Sache bringt ihr Modul mit. */
    public LernTimer starten(Long profilId, Long modulId, OffeneSache sache) {
        LernTimer t = LernTimer.starten(profilId, sache != null && sache.modulId() != null ? sache.modulId() : modulId,
                sache == null ? null : sache.eintragId(), sache == null ? null : sache.beginn(), jetztMillis());
        merken(t);
        return t;
    }

    public LernTimer pausieren(LernTimer t) {
        return merken(t.pausieren(jetztMillis()));
    }

    public LernTimer fortsetzen(LernTimer t) {
        return merken(t.fortsetzen(jetztMillis()));
    }

    /**
     * P3: Der Stand beim Start der App. Lief der Timer noch (Absturz; beim normalen Beenden wird er pausiert), zählt er nur bis zum
     * letzten Sichern und ist danach pausiert.
     */
    public Optional<LernTimer> nachStart() {
        return timer().map(t -> t.laeuft() ? merken(t.bisZuletztGesichert()) : t);
    }

    /** P3: Zwischenstand eines laufenden Timers sichern (jede Minute): die Zeit bis jetzt zählt auch nach einem Absturz. */
    public LernTimer sichern(LernTimer t) {
        long jetzt = jetztMillis();
        return t.laeuft() ? merken(t.pausieren(jetzt).fortsetzen(jetzt)) : t;
    }

    private LernTimer merken(LernTimer t) {
        einstellungen.datenSetzen(null, SCHLUESSEL, t.alsText());
        return t;
    }

    /** Stopp ohne Speichern (oder nach dem Speichern): der Zustand ist weg. */
    public void verwerfen() {
        einstellungen.datenSetzen(null, SCHLUESSEL, null);
    }

    /** Die Module für „Lernzeit“: nur nicht bestandene (für bestandene legt der Kalender keine Lerneinheit an). */
    @Transactional(readOnly = true)
    public List<ModulZeile> lernModule(Long profilId) {
        return module.alleModule(profilId).stream().filter(m -> m.status() != de.studienplaner.model.ModulStatus.BESTANDEN).toList();
    }

    // ---------- Runde 14 (B6): Pomodoro und Tagesziel

    /** Die Pomodoro-Zeiten des Profils (Optionen). */
    @Transactional(readOnly = true)
    public Pomodoro pomodoro(Long profilId) {
        return new Pomodoro(einstellungen.wert(profilId, Option.POMODORO_FOKUS), einstellungen.wert(profilId, Option.POMODORO_PAUSE),
                einstellungen.wert(profilId, Option.POMODORO_LANGE_PAUSE), einstellungen.wert(profilId, Option.POMODORO_RUNDEN));
    }

    /** Runde 15: die Optionen, die das Zahnrad im Lern-Timer einstellt (dieselben wie in den Einstellungen). */
    public static final List<Option> TIMER_OPTIONEN = List.of(Option.POMODORO_FOKUS, Option.POMODORO_PAUSE, Option.POMODORO_LANGE_PAUSE,
            Option.POMODORO_RUNDEN, Option.LERN_TAGESZIEL);

    @Transactional(readOnly = true)
    public int timerOption(Long profilId, Option option) {
        return einstellungen.wert(profilId, option);
    }

    /** Speichert eine der {@link #TIMER_OPTIONEN} (nur erlaubte Werte, sonst {@link IllegalArgumentException}). */
    public void timerOptionSetzen(Long profilId, Option option, int wert) {
        if (!TIMER_OPTIONEN.contains(option)) {
            throw new IllegalArgumentException("Keine Einstellung des Lern-Timers.");
        }
        einstellungen.setzen(profilId, option, wert);
    }

    /** Das Tagesziel in Minuten (0 = aus). */
    @Transactional(readOnly = true)
    public int tageszielMinuten(Long profilId) {
        return einstellungen.wert(profilId, Option.LERN_TAGESZIEL);
    }

    /**
     * Heute gespeicherte Lernzeit: alle abgehakten Lerneinheiten mit Beginn heute (vom Timer oder von Hand) und die freie Lernzeit des Timers
     * (Termin „Lernzeit“ ohne Modul, Runde 15), in Minuten.
     */
    @Transactional(readOnly = true)
    public int heuteGelerntMinuten(Long profilId) {
        java.time.LocalDate heute = kalender.heute();
        return lernzeiten(profilId, heute, heute).stream().mapToInt(Lernzeitauswertung.Lernzeit::minuten).sum();
    }

    /** Der Name des Moduls für die Meldung. */
    @Transactional(readOnly = true)
    public String modulName(Long profilId, Long modulId) {
        return modulId == null ? "" : module.alleModule(profilId).stream().filter(m -> m.id().equals(modulId)).map(ModulZeile::name).findFirst().orElse("");
    }

    /**
     * Speichert die gelernte Zeit im Profil, in dem der Timer lief: je Tag eine Lerneinheit, die am Stopp endet (echte Minuten, abgehakt).
     *
     * @param ende   der Stopp
     * @param fertig die gewählte offene Sache abhaken
     * @param stand  „Bis Seite/Aufgabe x“ an der gewählten Sache (leer = nichts)
     * @return die gespeicherten Minuten
     */
    public int speichern(LernTimer t, LocalDateTime ende, int minuten, boolean fertig, String stand) {
        lernzeitEintragen(t.profilId(), t.modulId(), ende, minuten);
        if (t.eintragId() != null) {
            if (fertig && t.beginn() != null) {
                kalender.erledigtSetzen(t.eintragId(), t.beginn(), true);
            }
            if (stand != null && !stand.isBlank()) {
                kalender.lernStandSetzen(t.eintragId(), stand);
            }
        }
        verwerfen();
        return minuten;
    }

    /**
     * Trägt gelernte Zeit ein, die am {@code ende} endet: mit Modul je Tag eine abgehakte Lerneinheit, ohne Modul ein Termin „Lernzeit“ (Runde 15).
     * Der Zustand des Timers bleibt unberührt (Runde 15: auch der Lernmodus der Karteikarten trägt so ein).
     */
    public void lernzeitEintragen(Long profilId, Long modulId, LocalDateTime ende, int minuten) {
        boolean mitModul = modulId != null; // Runde 15: ohne Modul wird es ein Termin „Lernzeit“ (eine Lerneinheit braucht ein Modul)
        for (LernTimer.Block b : LernTimer.bloecke(ende, minuten)) {
            EintragZeile e = kalender.eintragAnlegen(profilId, new KalenderEingabe(mitModul ? KalenderArt.LERNEINHEIT : KalenderArt.SONSTIGES_TERMIN,
                    mitModul ? null : ProduktivText.LERNZEIT, modulId, null, null, Set.of(b.datum().getDayOfWeek()), b.von(), b.bis(), b.datum(),
                    b.datum(), null, null, null, null, null, null), true);
            if (mitModul) {
                kalender.erledigtSetzen(e.id(), LocalDateTime.of(b.datum(), b.von()), true);
            }
        }
    }

    // ---------- Runde 15 (10, 11): Lernzeit über das Semester

    /**
     * Die gespeicherte Lernzeit im Zeitraum: alle abgehakten Lerneinheiten (vom Timer, aus Plänen oder von Hand) und die freie Lernzeit
     * (Termin „Lernzeit“ ohne Modul), je Vorkommen mit Beginn und Minuten.
     */
    @Transactional(readOnly = true)
    public List<Lernzeitauswertung.Lernzeit> lernzeiten(Long profilId, java.time.LocalDate von, java.time.LocalDate bis) {
        return kalender.termineImZeitraum(profilId, von, bis).stream()
                .filter(t -> (t.art() == KalenderArt.LERNEINHEIT && t.aufgabeErledigt()
                        || t.art() == KalenderArt.SONSTIGES_TERMIN && ProduktivText.LERNZEIT.equals(t.titel()))
                        && t.ende() != null && !t.start().toLocalDate().isBefore(von) && !t.start().toLocalDate().isAfter(bis))
                .map(t -> new Lernzeitauswertung.Lernzeit(t.start(), (int) java.time.Duration.between(t.start(), t.ende()).toMinutes())).toList();
    }

    /** Heatmap und beste Lernzeiten des laufenden Semesters (bis heute). */
    @Transactional(readOnly = true)
    public Lernzeitauswertung.Ergebnis semesterAuswertung(Long profilId) {
        java.time.LocalDate heute = kalender.heute();
        SemesterDatum.Zeitraum semester = SemesterDatum.zeitraumZuDatum(heute);
        java.time.LocalDate bis = semester.bis().isBefore(heute) ? semester.bis() : heute;
        return Lernzeitauswertung.auswerten(lernzeiten(profilId, semester.von(), bis), semester.von(), semester.bis());
    }

    /** Lernminuten je Tag im laufenden Semester (jeder Tag, auch 0), Daten für die Heatmap. */
    @Transactional(readOnly = true)
    public java.util.Map<java.time.LocalDate, Integer> lernminutenJeTag(Long profilId) {
        SemesterDatum.Zeitraum semester = SemesterDatum.zeitraumZuDatum(kalender.heute());
        return Lernzeitauswertung.minutenJeTag(lernzeiten(profilId, semester.von(), semester.bis()), semester.von(), semester.bis());
    }
}
