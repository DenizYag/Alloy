package de.studienplaner.service;

import de.studienplaner.model.KalenderArt;
import de.studienplaner.model.Kalendereintrag;
import de.studienplaner.model.Versuchsergebnis;
import de.studienplaner.repository.KalendereintragRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Heute und Nachholen im Lern-Planer: Was ist überfällig, wohin ließe es sich verschieben, wie weit ist der aktive Plan? Überfällig ist eine
 * Lerneinheit mit Datum vor heute, die nicht abgehakt ist und deren Modul noch eine Prüfung (geplanter Versuch mit Datum ab heute) vor sich hat.
 * {@link #vorschau} liest nur; {@link #verschieben} ändert nur, was der Nutzer bestätigt hat (Datum und Uhrzeit der Einheit, sonst nichts).
 */
@Service
@Transactional(readOnly = true)
public class NachholenService {

    /** Wie weit zurück nach überfälligen Einheiten gesucht wird. */
    static final int RUECKBLICK_TAGE = 180;

    private final LernplanService lernplanService;
    private final KalenderService kalenderService;
    private final KlausurService klausurService;
    private final ModulService modulService;
    private final KalendereintragRepository kalenderRepository;

    public NachholenService(LernplanService lernplanService, KalenderService kalenderService, KlausurService klausurService, ModulService modulService,
                            KalendereintragRepository kalenderRepository) {
        this.lernplanService = lernplanService;
        this.kalenderService = kalenderService;
        this.klausurService = klausurService;
        this.modulService = modulService;
        this.kalenderRepository = kalenderRepository;
    }

    /** Eine überfällige Einheit. */
    public record Ueberfaellig(Long eintragId, Long modulId, String modul, String titel, LocalDateTime beginn, int dauerMin, LocalDate pruefung) {
        public LocalDate datum() {
            return beginn.toLocalDate();
        }
    }

    /** Ein Vorschlag: der neue Platz der Einheit; {@code neu} ist null, wenn es bis zur Prüfung keinen gibt. */
    public record Vorschlag(Ueberfaellig einheit, LernplanAnalyse.Einheit neu) {
        public LocalDateTime neuBeginn() {
            return neu == null ? null : LocalDateTime.of(neu.datum(), neu.beginn());
        }
    }

    /** Der Fortschritt des aktiven Plans mit der Lage von heute. */
    public record Fortschritt(boolean aktiverPlan, String planName, int prozent, int erledigtMin, int geplantMin, int ueberfaellig, int heuteGeplant,
                              int heuteErledigt) {
        public String text() {
            return aktiverPlan ? LernHeuteText.fortschritt(prozent, erledigtMin, geplantMin) : LernHeuteText.BOX_KEIN_PLAN;
        }
    }

    /** Je Modul mit noch offener Prüfung der früheste Prüfungstag ab heute. */
    private Map<Long, LocalDate> offenePruefungen(Long profilId, LocalDate heute) {
        Map<Long, LocalDate> pruefungen = new java.util.HashMap<>();
        for (KlausurZeile z : klausurService.klausurUebersicht(profilId, false)) {
            if (z.ergebnis() == Versuchsergebnis.GEPLANT && z.datum() != null && !z.datum().isBefore(heute)) {
                pruefungen.merge(z.modulId(), z.datum(), (a, b) -> a.isBefore(b) ? a : b);
            }
        }
        return pruefungen;
    }

    /** Die überfälligen Einheiten, die ältesten zuerst. */
    public List<Ueberfaellig> ueberfaellige(Long profilId) {
        LocalDate heute = lernplanService.heute();
        Map<Long, LocalDate> pruefungen = offenePruefungen(profilId, heute);
        if (pruefungen.isEmpty()) {
            return List.of();
        }
        Map<String, Long> ids = modulService.bestandVon(profilId).stream().collect(Collectors.toMap(ModulBestand::name, ModulBestand::id, (a, b) -> a));
        List<Ueberfaellig> liste = new ArrayList<>();
        for (KalenderTermin t : kalenderService.termineImZeitraum(profilId, heute.minusDays(RUECKBLICK_TAGE), heute.minusDays(1))) {
            Long modulId = ids.get(t.modulName());
            if (t.art() == KalenderArt.LERNEINHEIT && !t.aufgabeErledigt() && t.ende() != null && modulId != null && pruefungen.containsKey(modulId)) {
                liste.add(new Ueberfaellig(t.eintragId(), modulId, t.modulName(), t.titel(), t.start(), (int) Duration.between(t.start(), t.ende()).toMinutes(),
                        pruefungen.get(modulId)));
            }
        }
        liste.sort(Comparator.comparing(Ueberfaellig::beginn));
        return liste;
    }

    /**
     * Der Vorschlag für alle überfälligen Einheiten (ändert nichts): ab morgen bis einen Tag vor die Prüfung der erste Platz, der die Regeln der
     * {@link Verteilerregeln} hält; früheste Prüfung zuerst. Jeder gefundene Platz zählt für die nächsten Einheiten als belegt.
     */
    public List<Vorschlag> vorschau(Long profilId) {
        List<Ueberfaellig> offen = ueberfaellige(profilId);
        if (offen.isEmpty()) {
            return List.of();
        }
        LocalDate heute = lernplanService.heute();
        LocalDate bis = offen.stream().map(Ueberfaellig::pruefung).max(LocalDate::compareTo).orElse(heute).minusDays(1);
        LernplanService.Platzkontext kontext = lernplanService.platzkontext(profilId, heute.minusDays(RUECKBLICK_TAGE), bis.isBefore(heute) ? heute : bis);
        // Die überfälligen Einheiten liegen in der Vergangenheit und stören keinen künftigen Tag; als belegt zählt nur, was ab morgen steht.
        List<LernplanAnalyse.Einheit> andere = new ArrayList<>(kontext.einheiten().stream().filter(e -> e.datum().isAfter(heute)).toList());
        List<Vorschlag> vorschlaege = new ArrayList<>();
        List<Ueberfaellig> geordnet = offen.stream().sorted(Comparator.comparing(Ueberfaellig::pruefung).thenComparing(Ueberfaellig::beginn)).toList();
        for (Ueberfaellig u : geordnet) {
            Optional<LernplanAnalyse.Einheit> platz = u.pruefung().minusDays(1).isBefore(heute.plusDays(1)) ? Optional.empty()
                    : Verteilerregeln.ersterPlatz(kontext.optionen(), kontext.belegt(), andere, u.modulId(), u.dauerMin(), heute.plusDays(1),
                    u.pruefung().minusDays(1), false);
            platz.ifPresent(andere::add);
            vorschlaege.add(new Vorschlag(u, platz.orElse(null)));
        }
        vorschlaege.sort(Comparator.comparing(v -> v.einheit().beginn()));
        return vorschlaege;
    }

    /**
     * Verschiebt die bestätigten Einheiten an ihren neuen Platz (nur Datum und Uhrzeit des Eintrags; Modul, Titel, Kommentar, Plan und alles andere
     * bleiben). Vorschläge ohne Platz werden übersprungen. @return wie viele verschoben wurden
     */
    @Transactional
    public int verschieben(Long profilId, List<Vorschlag> bestaetigt) {
        int anzahl = 0;
        for (Vorschlag v : bestaetigt) {
            if (v.neu() == null) {
                continue;
            }
            Kalendereintrag e = kalenderRepository.findById(v.einheit().eintragId()).orElseThrow();
            LernplanAnalyse.Einheit n = v.neu();
            kalenderService.eintragAendern(e.getId(), new KalenderEingabe(KalenderArt.LERNEINHEIT, e.getTitel(), e.getModul() == null ? null : e.getModul().getId(),
                    e.getKommentar(), null, Set.of(n.datum().getDayOfWeek()), n.beginn(), n.ende(), n.datum(), n.datum(), null, null, null, null, null, null), true);
            anzahl++;
        }
        return anzahl;
    }

    /** Fortschritt des aktiven Plans, heute geplante und erledigte Einheiten und die Zahl überfälliger Einheiten. */
    public Fortschritt fortschritt(Long profilId) {
        LocalDate heute = lernplanService.heute();
        // Dieselben Zeilen wie die Karte "Heute": Lerneinheit und Übungsblatt zählen, sofern sie sich abhaken lassen (TagesZeilen.lernzaehlung).
        TagesZeilen.Lernzaehlung heuteLernen = TagesZeilen.lernzaehlung(kalenderService.tagesZeilen(profilId, heute));
        int geplant = heuteLernen.geplant();
        int erledigt = heuteLernen.erledigt();
        int ueberfaellig = ueberfaellige(profilId).size();
        Optional<LernplanPlan> aktiv = lernplanService.plaene(profilId).stream().filter(LernplanPlan::aktiv).findFirst();
        if (aktiv.isEmpty()) {
            return new Fortschritt(false, null, 0, 0, 0, ueberfaellig, geplant, erledigt);
        }
        int e = aktiv.get().module().stream().mapToInt(LernplanPlan.ModulFortschritt::erledigtMin).sum();
        int g = aktiv.get().module().stream().mapToInt(LernplanPlan.ModulFortschritt::geplantMin).sum();
        int prozent = g <= 0 ? 0 : (int) Math.min(100, Math.round(e * 100.0 / g));
        return new Fortschritt(true, aktiv.get().name(), prozent, e, g, ueberfaellig, geplant, erledigt);
    }
}
