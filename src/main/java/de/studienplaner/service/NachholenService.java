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
 * Lerneinheit mit Datum vor heute oder ein Übungsblatt nach seiner Abgabe, nicht abgehakt, dessen Modul noch eine Prüfung (geplanter Versuch mit Datum ab heute)
 * vor sich hat; die eine Liste liefert {@link #ueberfaellige}.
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

    /** Eine überfällige Einheit; {@code stueck} ist das Material-Stück, zu dem sie gehört (sonst null): Sein Fenster begrenzt den neuen Platz. */
    public record Ueberfaellig(Long eintragId, Long modulId, String modul, String titel, LocalDateTime beginn, int dauerMin, LocalDate pruefung,
                               MaterialPlatzierung.Stueck stueck, boolean blatt) {
        public Ueberfaellig(Long eintragId, Long modulId, String modul, String titel, LocalDateTime beginn, int dauerMin, LocalDate pruefung) {
            this(eintragId, modulId, modul, titel, beginn, dauerMin, pruefung, null, false);
        }

        public Ueberfaellig(Long eintragId, Long modulId, String modul, String titel, LocalDateTime beginn, int dauerMin, LocalDate pruefung,
                            MaterialPlatzierung.Stueck stueck) {
            this(eintragId, modulId, modul, titel, beginn, dauerMin, pruefung, stueck, false);
        }

        public LocalDate datum() {
            return beginn.toLocalDate();
        }
    }

    /** Ein Eintrag der Überfällig-Liste mit seiner Zeile für die Karte "Heute". */
    private record Treffer(TagesZeilen.TagesZeile zeile, Ueberfaellig einheit) { }

    /**
     * DIE Überfällig-Liste (einzige Stelle): Karte "Heute", Box "Lernfortschritt", Knopf, Reiter "Heute" und das Fenster "Überfälliges nachholen" leiten sich nur
     * hieraus ab. Grundlage sind die überfälligen Zeilen der Karte ({@link TagesZeilen#ueberfaellige}); dazu muss das Modul noch eine Prüfung (geplanter Versuch
     * ab heute) haben. Ein Übungsblatt steht hier als Einheit "Blatt n nachholen" (Titel der neuen Einheit, {@code beginn} = Abgabe), außer eine Einheit des
     * Blatts ist abgehakt, liegt noch vor uns oder steht selbst als überfällige Einheit in der Liste.
     */
    private List<Treffer> treffer(Long profilId) {
        LocalDate heute = lernplanService.heute();
        Map<Long, LocalDate> pruefungen = offenePruefungen(profilId, heute);
        if (pruefungen.isEmpty()) {
            return List.of();
        }
        Map<String, Long> ids = modulService.bestandVon(profilId).stream().collect(Collectors.toMap(ModulBestand::name, ModulBestand::id, (a, b) -> a));
        LocalDate letztePruefung = pruefungen.values().stream().max(LocalDate::compareTo).orElse(heute);
        List<KalenderTermin> mitMaterial = kalenderService.termineImZeitraum(profilId, heute.minusDays(RUECKBLICK_TAGE), letztePruefung);
        LocalDateTime jetzt = kalenderService.jetzt();
        List<Treffer> liste = new ArrayList<>();
        for (TagesZeilen.TagesZeile zeile : TagesZeilen.ueberfaellige(mitMaterial, jetzt)) {
            KalenderTermin t = zeile.termin();
            Long modulId = ids.get(t.modulName());
            if (modulId == null || !pruefungen.containsKey(modulId) || t.titel() == null) {
                continue;
            }
            LocalDate pruefung = pruefungen.get(modulId);
            if (t.art() == KalenderArt.LERNEINHEIT) {
                // Eine Einheit mit passendem Titel gehört zu ihrem Stück und darf nicht aus dessen Fenster hinaus (solange die Frist läuft).
                MaterialPlatzierung.Stueck stueck = MaterialZaehlung.stuecke(mitMaterial, t.modulName()).stream()
                        .filter(s -> s.arbeit() != null && t.eintragId().equals(s.arbeit().eintragId())).findFirst()
                        .map(s -> MaterialPlatzierung.Stueck.aus(s, modulId, pruefung)).orElse(null);
                liste.add(new Treffer(zeile, new Ueberfaellig(t.eintragId(), modulId, t.modulName(), t.titel(), t.start(),
                        (int) Duration.between(t.start(), t.ende()).toMinutes(), pruefung, stueck)));
                continue;
            }
            boolean inArbeit = mitMaterial.stream().anyMatch(a -> MaterialZaehlung.istArbeit(a) && t.modulName().equals(a.modulName())
                    && MaterialplanText.stueckTitel(a.titel()).filter(t.titel()::equals).isPresent()
                    && (a.aufgabeErledigt() || !a.start().isBefore(jetzt) || a.start().toLocalDate().isBefore(heute)));
            if (!inArbeit) {
                liste.add(new Treffer(zeile, new Ueberfaellig(t.eintragId(), modulId, t.modulName(), MaterialplanText.nachholTitel(t.titel()),
                        t.ende() != null ? t.ende() : t.start(), 0, pruefung, null, true)));
            }
        }
        return liste;
    }

    /** Ein Vorschlag: der neue Platz der Einheit; {@code neu} ist null, wenn es bis zur Prüfung keinen gibt, dann nennt {@code grund} warum (ein kurzer Satz). */
    public record Vorschlag(Ueberfaellig einheit, LernplanAnalyse.Einheit neu, boolean limitUeberschritten, String grund) {
        public Vorschlag(Ueberfaellig einheit, LernplanAnalyse.Einheit neu) {
            this(einheit, neu, false, null);
        }

        public Vorschlag(Ueberfaellig einheit, LernplanAnalyse.Einheit neu, boolean limitUeberschritten) {
            this(einheit, neu, limitUeberschritten, null);
        }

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

    /** Wie viele der überfälligen Einträge Übungsblätter sind ({@link #ueberfaellige}). */
    public int ueberfaelligeBlaetter(Long profilId) {
        return (int) ueberfaellige(profilId).stream().filter(Ueberfaellig::blatt).count();
    }

    /** Die Zeilen für den Abschnitt "Überfällig" der Karte "Heute": genau die Einträge von {@link #ueberfaellige}, die älteste Frist zuerst. */
    public List<TagesZeilen.TagesZeile> ueberfaelligeZeilen(Long profilId) {
        return treffer(profilId).stream().map(Treffer::zeile).toList();
    }

    /** Die überfälligen Einheiten und Blätter (als "Blatt n nachholen"), die ältesten zuerst: dieselbe Liste wie Karte, Box und Fenster. */
    public List<Ueberfaellig> ueberfaellige(Long profilId) {
        return treffer(profilId).stream().map(Treffer::einheit).sorted(Comparator.comparing(Ueberfaellig::beginn)).toList();
    }

    /**
     * Der Vorschlag ab heute ohne Überschreiten des Tageslimits (Standard), siehe {@link #vorschau(Long, Ab, boolean)}.
     */
    public List<Vorschlag> vorschau(Long profilId) {
        return vorschau(profilId, Ab.HEUTE, false).vorschlaege();
    }

    /** Ab wann nachgeholt wird (Auswahl im Fenster "Überfälliges nachholen"); Standard ist Heute. */
    public enum Ab {
        HEUTE(0), MORGEN(1), IN_3_TAGEN(3), IN_1_WOCHE(7);

        private final int tage;

        Ab(int tage) {
            this.tage = tage;
        }

        public int tage() {
            return tage;
        }
    }

    /** Die Vorschau mit dem Grund, warum heute nicht alles passt (null, wenn alles heute Platz findet oder nicht ab heute nachgeholt wird). */
    public record Vorschau(List<Vorschlag> vorschlaege, String heuteGrund) { }

    /**
     * Der Vorschlag für alle überfälligen Einheiten (ändert nichts): ab {@code ab} bis einen Tag vor die Prüfung der erste Platz, der die Regeln der
     * {@link Verteilerregeln} hält; früheste Prüfung zuerst. Jeder gefundene Platz zählt für die nächsten Einheiten als belegt. Bei "Heute" zählt nur die Zeit
     * ab jetzt; was heute nicht passt, kommt auf die ersten freien Tage danach, und {@code heuteGrund} nennt den ersten Grund. Mit {@code limitUeberschreiten} darf ab dem
     * ersten Tag der Wahl (Heute, Morgen, In 3 Tagen, In 1 Woche) das Tageslimit überschritten werden: Die freien Zeiten des ersten Tages werden zuerst genutzt
     * (Warnung am Vorschlag); Überlappung, Arbeitsabstand, Pausen und Einheiten pro Modul und Tag gelten weiter.
     */
    public Vorschau vorschau(Long profilId, Ab ab, boolean limitUeberschreiten) {
        List<Ueberfaellig> offen = ueberfaellige(profilId); // dieselbe Liste wie Karte und Box: Blätter stehen als "Blatt n nachholen" darin
        if (offen.isEmpty()) {
            return new Vorschau(List.of(), null);
        }
        LocalDate heute = lernplanService.heute();
        LocalDate startTag = heute.plusDays(ab.tage());
        LocalDate bis = offen.stream().map(Ueberfaellig::pruefung).max(LocalDate::compareTo).orElse(heute).minusDays(1);
        LernplanService.Platzkontext kontext = lernplanService.platzkontext(profilId, heute.minusDays(RUECKBLICK_TAGE), bis.isBefore(heute) ? heute : bis);
        // Die überfälligen Einheiten liegen in der Vergangenheit und stören keinen künftigen Tag; als belegt zählt, was ab heute steht.
        List<LernplanAnalyse.Einheit> andere = new ArrayList<>(kontext.einheiten().stream().filter(e -> !e.datum().isBefore(heute)).toList());
        // Heute zählt nur die Zeit ab jetzt (auf Viertelstunden aufgerundet): Davor ist der Tag vorbei.
        List<LernplanAnalyse.Belegt> belegt = new ArrayList<>(kontext.belegt());
        LocalDateTime jetzt = kalenderService.jetzt();
        int jetztMinute = (int) Math.ceil((jetzt.toLocalTime().toSecondOfDay() / 60.0) / 15) * 15;
        if (jetztMinute > 0 && ab == Ab.HEUTE) {
            belegt.add(new LernplanAnalyse.Belegt(heute, java.time.LocalTime.MIN, java.time.LocalTime.of(Math.min(jetztMinute, 24 * 60 - 1) / 60, Math.min(jetztMinute, 24 * 60 - 1) % 60)));
        }
        LocalDate limitFrei = limitUeberschreiten ? startTag : null;
        String heuteGrund = null;
        List<Vorschlag> vorschlaege = new ArrayList<>();
        List<Ueberfaellig> geordnet = offen.stream().sorted(Comparator.comparing(Ueberfaellig::pruefung).thenComparing(Ueberfaellig::beginn)).toList();
        for (Ueberfaellig u : geordnet) {
            // das Fenster: ab dem gewählten Tag (nie vor der Freigabe des Stücks) bis einen Tag vor die Prüfung; solange die Frist des Stücks noch nicht vorbei ist,
            // auch nur bis zu ihr (Abgabe-Zeitpunkt). Ist sie vorbei, wird sie nicht mehr geprüft: Das Nachholen gilt bis zur Prüfung.
            LocalDate ersterTag = u.stueck() == null || u.stueck().freigabe().isBefore(startTag) ? startTag : u.stueck().freigabe();
            boolean fristVorbei = u.stueck() != null && u.stueck().fristVorbei(jetzt);
            LocalDate bisTag = u.stueck() == null || fristVorbei ? u.pruefung().minusDays(1) : u.stueck().bis();
            List<LernplanAnalyse.Belegt> sperren = u.stueck() == null || fristVorbei ? belegt : u.stueck().mitFreigabeSperre(belegt);
            int dauer = u.blatt() ? kontext.optionen().einheitMinuten() : u.dauerMin(); // eine Einheit "Blatt n nachholen" dauert wie eine Lerneinheit
            Optional<LernplanAnalyse.Einheit> platz = bisTag.isBefore(ersterTag) ? Optional.empty()
                    : Verteilerregeln.ersterPlatz(kontext.optionen(), sperren, andere, u.modulId(), dauer, ersterTag, bisTag, false, limitFrei);
            if (ab == Ab.HEUTE && heuteGrund == null && (platz.isEmpty() || !platz.get().datum().equals(heute))) {
                heuteGrund = Verteilerregeln.grundKeinPlatz(kontext.optionen(), sperren, andere, u.modulId(), dauer, heute).orElse(null);
            }
            boolean ueber = platz.isPresent() && limitFrei != null && andere.stream().filter(e -> e.datum().equals(platz.get().datum()))
                    .mapToInt(LernplanAnalyse.Einheit::dauerMinuten).sum() + dauer > kontext.optionen().tageslimitMinuten();
            platz.ifPresent(andere::add);
            // ein Grund für das ganze gesuchte Fenster (nicht nur den ersten Tag), mit der Grenze, die wirklich gilt: Abgabe (Frist läuft) oder Prüfung
            String grund = platz.isPresent() ? null : grundOhnePlatz(u, bisTag, ersterTag, fristVorbei);
            vorschlaege.add(new Vorschlag(u, platz.orElse(null), ueber, grund));
        }
        vorschlaege.sort(Comparator.comparing(v -> v.einheit().beginn()));
        return new Vorschau(vorschlaege, heuteGrund);
    }

    /** Warum eine Einheit keinen Platz hat: Gesucht wurde vom ersten Tag bis {@code bisTag}; die Grenze ist die Abgabe, solange die Frist läuft, sonst die Prüfung. */
    private static String grundOhnePlatz(Ueberfaellig u, LocalDate bisTag, LocalDate ersterTag, boolean fristVorbei) {
        boolean leer = bisTag.isBefore(ersterTag);
        if (u.stueck() != null && !fristVorbei && bisTag.isBefore(u.pruefung().minusDays(1))) {
            return leer ? LernHeuteText.grundAbgabeVorbei(u.stueck().faellig()) : LernHeuteText.grundBisAbgabe(u.stueck().faellig());
        }
        return leer ? LernHeuteText.grundKeinTag(u.pruefung()) : LernHeuteText.grundBisPruefung(u.pruefung());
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
            LernplanAnalyse.Einheit n = v.neu();
            if (v.einheit().blatt()) { // das Blatt bleibt am Datum; für das Nachholen entsteht eine neue Einheit (zählt über ihren Titel nie zusätzlich)
                kalenderService.eintragAnlegen(profilId, new KalenderEingabe(KalenderArt.LERNEINHEIT, v.einheit().titel(), v.einheit().modulId(), null, null,
                        Set.of(n.datum().getDayOfWeek()), n.beginn(), n.ende(), n.datum(), n.datum(), null, null, null, null, null, null), true);
                anzahl++;
                continue;
            }
            Kalendereintrag e = kalenderRepository.findById(v.einheit().eintragId()).orElseThrow();
            kalenderService.eintragAendern(e.getId(), new KalenderEingabe(KalenderArt.LERNEINHEIT, e.getTitel(), e.getModul() == null ? null : e.getModul().getId(),
                    e.getKommentar(), null, Set.of(n.datum().getDayOfWeek()), n.beginn(), n.ende(), n.datum(), n.datum(), null, null, null, null, null, null), true);
            anzahl++;
        }
        return anzahl;
    }

    /** Fortschritt des aktiven Plans, heute geplante und erledigte Einheiten und die Zahl überfälliger Einheiten. */
    /** Runde 14 (B5): Klausur-Bereitschaft der eingeplanten Klausuren des aktuellen Semesters ({@link LernplanService#bereitschaft}). */
    @Transactional(readOnly = true)
    public Map<Long, KlausurBereitschaft> bereitschaft(Long profilId) {
        return lernplanService.bereitschaft(profilId);
    }

    public Fortschritt fortschritt(Long profilId) {
        return fortschritt(profilId, true);
    }

    /**
     * P5: Wie oben; ohne {@code mitUeberfaellig} bleibt die Zahl überfälliger Einträge 0 und die Liste wird nicht gerechnet (die Box „Dieses Semester“
     * zeigt sie nicht, Überfälliges steht nur in der Karte „Heute“).
     */
    public Fortschritt fortschritt(Long profilId, boolean mitUeberfaellig) {
        LocalDate heute = lernplanService.heute();
        // Dieselben Zeilen wie die Karte "Heute": Lerneinheit und Übungsblatt zählen, sofern sie sich abhaken lassen (TagesZeilen.lernzaehlung).
        TagesZeilen.Lernzaehlung heuteLernen = TagesZeilen.lernzaehlung(kalenderService.tagesZeilen(profilId, heute));
        int geplant = heuteLernen.geplant();
        int erledigt = heuteLernen.erledigt();
        int ueberfaellig = mitUeberfaellig ? ueberfaellige(profilId).size() : 0; // Einheiten und Blätter: dieselbe Liste wie Karte und Fenster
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
