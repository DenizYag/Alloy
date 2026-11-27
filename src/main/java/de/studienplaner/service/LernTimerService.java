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

    public LernTimer starten(Long profilId, Long modulId, OffeneSache sache) {
        if (modulId == null && (sache == null || sache.modulId() == null)) {
            throw new IllegalArgumentException(ProduktivText.MODUL_WAEHLEN);
        }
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
                einstellungen.wert(profilId, Option.POMODORO_LANGE_PAUSE));
    }

    /** Das Tagesziel in Minuten (0 = aus). */
    @Transactional(readOnly = true)
    public int tageszielMinuten(Long profilId) {
        return einstellungen.wert(profilId, Option.LERN_TAGESZIEL);
    }

    /** Heute gespeicherte Lernzeit: alle abgehakten Lerneinheiten mit Beginn heute (vom Timer oder von Hand), in Minuten. */
    @Transactional(readOnly = true)
    public int heuteGelerntMinuten(Long profilId) {
        java.time.LocalDate heute = kalender.heute();
        return kalender.termineImZeitraum(profilId, heute, heute).stream()
                .filter(t -> t.art() == KalenderArt.LERNEINHEIT && t.aufgabeErledigt() && t.ende() != null && t.start().toLocalDate().equals(heute))
                .mapToInt(t -> (int) java.time.Duration.between(t.start(), t.ende()).toMinutes()).sum();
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
        if (t.modulId() == null) {
            throw new IllegalArgumentException(ProduktivText.MODUL_WAEHLEN);
        }
        for (LernTimer.Block b : LernTimer.bloecke(ende, minuten)) {
            EintragZeile e = kalender.eintragAnlegen(t.profilId(), new KalenderEingabe(KalenderArt.LERNEINHEIT, null, t.modulId(), null, null,
                    Set.of(b.datum().getDayOfWeek()), b.von(), b.bis(), b.datum(), b.datum(), null, null, null, null, null, null), true);
            kalender.erledigtSetzen(e.id(), LocalDateTime.of(b.datum(), b.von()), true);
        }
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
}
