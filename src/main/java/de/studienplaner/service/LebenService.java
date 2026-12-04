package de.studienplaner.service;

import de.studienplaner.model.FinanzEintrag;
import de.studienplaner.model.GewichtEintrag;
import de.studienplaner.model.SchlafEintrag;
import de.studienplaner.model.TrainingSatz;
import de.studienplaner.model.VertragDanach;
import de.studienplaner.model.VertragKuendigung;
import de.studienplaner.repository.FinanzEintragRepository;
import de.studienplaner.repository.GewichtEintragRepository;
import de.studienplaner.repository.SchlafEintragRepository;
import de.studienplaner.repository.TrainingSatzRepository;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/**
 * Bereich Leben (Block H): Gewicht, Schlaf, Training (nur Import), Körperdaten und Finanzen eines Profils. Alle Werte bleiben lokal; dieser
 * Dienst loggt nichts. Rechnen tut {@link LebenRechnung}, Lesen der Importdatei {@link TrainingImport}.
 */
@Service
@Transactional
public class LebenService {

    public record GewichtZeile(Long id, LocalDate datum, double kg) { }

    public record SchlafZeile(Long id, LocalDate datum, LocalTime einschlafen, LocalTime aufwachen, Integer qualitaet, int dauer) { }

    /** Körperdaten für den Rechner; null = noch nicht eingetragen. */
    public record Koerper(Integer groesseCm, Integer alter, LebenRechnung.Geschlecht geschlecht, LebenRechnung.Aktivitaet aktivitaet) {
        public boolean vollstaendig() {
            return groesseCm != null && alter != null && geschlecht != null && aktivitaet != null;
        }
    }

    public record ImportZahlen(int neu, int doppelt) { }

    // bleibt deutsch: Kategorienamen werden gespeichert und mit Buchungen verglichen
    public static final List<String> STANDARD_KATEGORIEN = List.of("Miete", "Essen", "Lernmaterial", "Mobilität", "Freizeit", "Job", "Sonstiges");
    public static final BigDecimal BETRAG_MAX = new BigDecimal("1000000");
    private static final String KOERPER = "KOERPER";
    private static final String ZUORDNUNG = "FITNESS_ZUORDNUNG";

    private final GewichtEintragRepository gewichte;
    private final SchlafEintragRepository schlaf;
    private final TrainingSatzRepository training;
    private final FinanzEintragRepository finanzen;
    private final EinstellungService einstellungen;
    private final de.studienplaner.repository.LaufEintragRepository laeufe;
    private final de.studienplaner.repository.FinanzPlanRepository plaene;
    private final Clock uhr;
    private final de.studienplaner.repository.ImportProtokollRepository protokoll;
    private final de.studienplaner.repository.FinanzRegelRepository regeln;
    private final de.studienplaner.repository.FinanzMerkerRepository merker;

    public LebenService(GewichtEintragRepository gewichte, SchlafEintragRepository schlaf, TrainingSatzRepository training,
                        FinanzEintragRepository finanzen, EinstellungService einstellungen,
                        de.studienplaner.repository.LaufEintragRepository laeufe,
                        de.studienplaner.repository.FinanzPlanRepository plaene, ObjectProvider<Clock> uhr,
                        de.studienplaner.repository.ImportProtokollRepository protokoll,
                        de.studienplaner.repository.FinanzRegelRepository regeln,
                        de.studienplaner.repository.FinanzMerkerRepository merker, ObjectProvider<JobService> jobs) {
        this.jobs = jobs;
        this.merker = merker;
        this.protokoll = protokoll;
        this.regeln = regeln;
        this.plaene = plaene;
        this.laeufe = laeufe;
        this.gewichte = gewichte;
        this.schlaf = schlaf;
        this.training = training;
        this.finanzen = finanzen;
        this.einstellungen = einstellungen;
        this.uhr = uhr.getIfAvailable(Clock::systemDefaultZone);
    }

    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.SUPPORTS)
    public LocalDate heute() {
        return LocalDate.now(uhr);
    }

    // ---------------------------------------------------------------- Letzte Importe

    /** So viele Importe bleiben je Profil gespeichert (die Übersicht zeigt je Art die letzten drei). */
    static final int VERLAUF_MAX = 60;

    /** Merkt sich einen Import für die Übersicht (Art und Zahlen, nie Dateiname oder Inhalt). */
    public ImportZahlen gemerkt(Long profilId, String art, ImportZahlen z) {
        importMerken(profilId, art, ImportVerlauf.zahlenText(z.neu(), z.doppelt()));
        return z;
    }

    /** Eigene Tabelle (import_protokoll): ein langer Text oder viele Importe lassen den Import nie scheitern. Ältere über VERLAUF_MAX fallen weg. */
    public void importMerken(Long profilId, String art, String text) {
        merken(profilId, new de.studienplaner.model.ImportProtokoll(profilId, java.time.LocalDateTime.now(uhr), art, text));
    }

    private void merken(Long profilId, de.studienplaner.model.ImportProtokoll eintrag) {
        protokoll.save(eintrag);
        List<de.studienplaner.model.ImportProtokoll> alle = protokoll.findByStudiengangIdOrderByZeitDescIdDesc(profilId);
        if (alle.size() > VERLAUF_MAX) {
            protokoll.deleteAll(alle.subList(VERLAUF_MAX, alle.size()));
        }
    }

    /** Alle gemerkten Importe, neuester zuerst. */
    @Transactional(readOnly = true)
    public List<ImportVerlauf.Eintrag> importVerlauf(Long profilId) {
        return protokoll.findByStudiengangIdOrderByZeitDescIdDesc(profilId).stream()
                .map(p -> new ImportVerlauf.Eintrag(p.getZeit(), p.getArt(), p.getText() == null ? "" : p.getText(),
                        p.getKonto() == null ? p.getArt() : p.getKonto(), p.getVon() == null ? null : FinanzMuster.zeitraumText(p.getVon(), p.getBis())))
                .toList();
    }

    /** Ein importierter Kontoauszug für die Liste auf der Finanzseite: Konto, Monat (erster bis letzter Buchungstag) und wann. */
    public record Auszug(String konto, LocalDate von, LocalDate bis, java.time.LocalDateTime zeit, String text) { }

    /** Die letzten {@code anzahl} Kontoauszug-Importe (mit Konto und Zeitraum), neuester zuerst. */
    @Transactional(readOnly = true)
    public List<Auszug> auszuege(Long profilId, int anzahl) {
        return protokoll.findByStudiengangIdOrderByZeitDescIdDesc(profilId).stream().filter(p -> p.getKonto() != null && p.getVon() != null)
                .limit(anzahl).map(p -> new Auszug(p.getKonto(), p.getVon(), p.getBis(), p.getZeit(), p.getText() == null ? "" : p.getText())).toList();
    }

    public java.time.LocalDateTime jetzt() {
        return java.time.LocalDateTime.now(uhr);
    }

    // ---------------------------------------------------------------- Gewicht

    @Transactional(readOnly = true)
    public List<GewichtZeile> gewichte(Long profilId) {
        return gewichte.findByStudiengangId(profilId).stream().map(g -> new GewichtZeile(g.getId(), g.getDatum(), g.getKg().doubleValue()))
                .sorted(Comparator.comparing(GewichtZeile::datum).reversed()).toList();
    }

    public List<LebenRechnung.Gewicht> gewichtListe(Long profilId) {
        return gewichte(profilId).stream().map(g -> new LebenRechnung.Gewicht(g.datum(), g.kg())).toList();
    }

    /** Hinweis vor dem Speichern (mehr als 3 kg zum letzten Eintrag); leer = kein Hinweis. */
    @Transactional(readOnly = true)
    public Optional<String> gewichtHinweis(Long profilId, Long id, LocalDate datum, double kg) {
        return LebenRechnung.gewichtHinweis(gewichte(profilId).stream().filter(g -> !g.id().equals(id))
                .map(g -> new LebenRechnung.Gewicht(g.datum(), g.kg())).toList(), datum, kg);
    }

    /** @throws IllegalArgumentException bei unmöglichem Gewicht oder ohne Datum */
    public Long gewichtSpeichern(Long profilId, Long id, LocalDate datum, double kg) {
        if (datum == null) {
            throw new IllegalArgumentException(Sprache.t("Wähle ein Datum.", "Choose a date."));
        }
        LebenRechnung.gewichtFehler(kg).ifPresent(f -> {
            throw new IllegalArgumentException(f);
        });
        GewichtEintrag e = id == null ? new GewichtEintrag(profilId) : gewichte.findById(id).orElseThrow(LebenService::fehlt);
        e.setDatum(datum);
        e.setKg(BigDecimal.valueOf(kg).setScale(1, RoundingMode.HALF_UP));
        return gewichte.save(e).getId();
    }

    /** Gewichte aus Apple Health: ein Tag, der schon ein Gewicht hat, bleibt unverändert; unmögliche Werte fallen weg. */
    public ImportZahlen gewichteImportieren(Long profilId, List<AppleHealthImport.Gewicht> liste) {
        Set<LocalDate> tage = new HashSet<>();
        gewichte.findByStudiengangId(profilId).forEach(g -> tage.add(g.getDatum()));
        int neu = 0;
        int doppelt = 0;
        for (AppleHealthImport.Gewicht g : liste) {
            if (LebenRechnung.gewichtFehler(g.kg()).isPresent() || !tage.add(g.datum())) {
                doppelt++;
                continue;
            }
            gewichtSpeichern(profilId, null, g.datum(), g.kg());
            neu++;
        }
        return new ImportZahlen(neu, doppelt);
    }

    public void gewichtLoeschen(Long id) {
        gewichte.deleteById(id);
    }

    /** Das Zielgewicht (optional); leer = keins. */
    @Transactional(readOnly = true)
    public Optional<Double> zielgewicht(Long profilId) {
        return einstellungen.datenLesen(profilId, "ZIELGEWICHT").flatMap(t -> {
            try {
                return Optional.of(Double.parseDouble(t));
            } catch (NumberFormatException unlesbar) {
                return Optional.empty();
            }
        });
    }

    /** null löscht das Ziel. @throws IllegalArgumentException bei unmöglichem Gewicht */
    public void zielgewichtSetzen(Long profilId, Double kg) {
        if (kg != null) {
            LebenRechnung.gewichtFehler(kg).ifPresent(f -> {
                throw new IllegalArgumentException(f);
            });
        }
        einstellungen.datenSetzen(profilId, "ZIELGEWICHT", kg == null ? null : String.valueOf(LebenRechnung.runden(kg, 1)));
    }

    // ---------------------------------------------------------------- Schlaf

    @Transactional(readOnly = true)
    public List<SchlafZeile> naechte(Long profilId) {
        return schlaf.findByStudiengangId(profilId).stream()
                .map(s -> new SchlafZeile(s.getId(), s.getDatum(), s.getEinschlafen(), s.getAufwachen(), s.getQualitaet(),
                        LebenRechnung.dauer(s.getEinschlafen(), s.getAufwachen())))
                .sorted(Comparator.comparing(SchlafZeile::datum).reversed()).toList();
    }

    public List<LebenRechnung.Schlaf> schlafListe(Long profilId) {
        return naechte(profilId).stream().map(s -> new LebenRechnung.Schlaf(s.datum(), s.einschlafen(), s.aufwachen(), s.qualitaet())).toList();
    }

    public Long schlafSpeichern(Long profilId, Long id, LocalDate datum, LocalTime einschlafen, LocalTime aufwachen, Integer qualitaet) {
        if (datum == null || einschlafen == null || aufwachen == null) {
            throw new IllegalArgumentException(Sprache.t("Gib Datum, Einschlafen und Aufwachen an.", "Enter the date, bedtime and wake-up time."));
        }
        if (qualitaet != null && (qualitaet < 1 || qualitaet > 5)) {
            throw new IllegalArgumentException(Sprache.t("Die Qualität liegt zwischen 1 und 5.", "The quality is between 1 and 5."));
        }
        if (einschlafen.equals(aufwachen)) {
            throw new IllegalArgumentException(Sprache.t("Einschlafen und Aufwachen sind gleich.", "Bedtime and wake-up time are the same."));
        }
        SchlafEintrag e = id == null ? new SchlafEintrag(profilId) : schlaf.findById(id).orElseThrow(LebenService::fehlt);
        e.setDatum(datum);
        e.setEinschlafen(einschlafen);
        e.setAufwachen(aufwachen);
        e.setQualitaet(qualitaet);
        return schlaf.save(e).getId();
    }

    /** Nächte aus Apple Health: eine Nacht, die schon eingetragen ist (gleicher Abend), bleibt unverändert. */
    public ImportZahlen naechteImportieren(Long profilId, List<AppleHealthImport.Nacht> liste) {
        Set<LocalDate> abende = new HashSet<>();
        schlaf.findByStudiengangId(profilId).forEach(n -> abende.add(n.getDatum()));
        int neu = 0;
        int doppelt = 0;
        for (AppleHealthImport.Nacht n : liste) {
            if (n.einschlafen().equals(n.aufwachen()) || !abende.add(n.datum())) {
                doppelt++;
                continue;
            }
            schlafSpeichern(profilId, null, n.datum(), n.einschlafen(), n.aufwachen(), null);
            neu++;
        }
        return new ImportZahlen(neu, doppelt);
    }

    public void schlafLoeschen(Long id) {
        schlaf.deleteById(id);
    }

    // ---------------------------------------------------------------- Training

    @Transactional(readOnly = true)
    public List<LebenRechnung.Satz> saetze(Long profilId) {
        return training.findByStudiengangId(profilId).stream()
                .map(t -> new LebenRechnung.Satz(t.getDatum(), t.getUebung(), t.getGewichtKg().doubleValue(), t.getWiederholungen(), t.getSaetze(),
                        t.getDauerMin()))
                .sorted(Comparator.comparing(LebenRechnung.Satz::datum)).toList();
    }

    /**
     * Übernimmt die gelesenen Sätze; schon vorhandene (gleicher Tag, Übung, Gewicht, Wiederholungen) werden nicht doppelt angelegt. Ein Export
     * enthält immer den ganzen Tag: Stehen darin mehr Sätze als gespeichert (Import mitten im Training, später noch einmal), gilt die größere Zahl.
     */
    public ImportZahlen importieren(Long profilId, List<TrainingImport.Eintrag> eintraege) {
        return gemerkt(profilId, "Training", saetzeUebernehmen(profilId, eintraege));
    }

    private ImportZahlen saetzeUebernehmen(Long profilId, List<TrainingImport.Eintrag> eintraege) {
        Map<String, TrainingSatz> vorhanden = new HashMap<>();
        training.findByStudiengangId(profilId).forEach(t -> vorhanden.putIfAbsent(t.getSchluessel(), t));
        int neu = 0;
        int doppelt = 0;
        for (TrainingImport.Eintrag e : eintraege) {
            TrainingSatz alt = vorhanden.get(e.schluessel());
            if (alt != null) {
                if (e.saetze() > alt.getSaetze()) {
                    alt.setSaetze(e.saetze());
                    training.save(alt);
                    neu++;
                } else {
                    doppelt++;
                }
                continue;
            }
            TrainingSatz s = new TrainingSatz(profilId);
            s.setDatum(e.datum());
            s.setUebung(e.uebung());
            s.setGewichtKg(BigDecimal.valueOf(e.kg()).setScale(2, RoundingMode.HALF_UP));
            s.setWiederholungen(e.wiederholungen());
            s.setSaetze(e.saetze());
            s.setSchluessel(e.schluessel());
            training.save(s);
            vorhanden.put(e.schluessel(), s);
            neu++;
        }
        return new ImportZahlen(neu, doppelt);
    }

    /**
     * Ein Satz von Hand (Seite Kraft). Gibt es am Tag schon dieselbe Übung mit demselben Gewicht und denselben Wiederholungen, zählen die Sätze
     * dazu (kein zweiter Eintrag). Unmögliche Werte werden abgelehnt.
     */
    public void satzSpeichern(Long profilId, LocalDate datum, String uebung, double kg, int wiederholungen, int saetze) {
        satzSpeichern(profilId, datum, uebung, kg, wiederholungen, saetze, null);
    }

    /** Wie oben mit der Dauer der Einheit in Minuten (freiwillig, 1 bis 600); sie gilt für den ganzen Tag. */
    public void satzSpeichern(Long profilId, LocalDate datum, String uebung, double kg, int wiederholungen, int saetze, Integer dauerMin) {
        if (dauerMin != null && (dauerMin < 1 || dauerMin > 600)) {
            throw new IllegalArgumentException(Sprache.t("Die Dauer liegt zwischen 1 und 600 Minuten.", "The duration is between 1 and 600 minutes."));
        }
        if (datum == null || uebung == null || uebung.isBlank()) {
            throw new IllegalArgumentException(Sprache.t("Gib Datum und Übung an.", "Enter the date and exercise."));
        }
        if (kg < 0 || kg > 500) {
            throw new IllegalArgumentException(Sprache.t("Das Gewicht liegt zwischen 0 und 500 kg.", "The weight is between 0 and 500 kg."));
        }
        if (wiederholungen < 1 || wiederholungen > 100 || saetze < 1 || saetze > 20) {
            throw new IllegalArgumentException(Sprache.t("Wiederholungen 1 bis 100, Sätze 1 bis 20.", "Repetitions 1 to 100, sets 1 to 20."));
        }
        TrainingImport.Eintrag e = new TrainingImport.Eintrag(datum, uebung.strip(), kg, wiederholungen, saetze);
        Optional<TrainingSatz> gleich = training.findByStudiengangId(profilId).stream().filter(t -> e.schluessel().equals(t.getSchluessel())).findFirst();
        if (gleich.isPresent()) {
            gleich.get().setSaetze(gleich.get().getSaetze() + saetze);
        } else {
            saetzeUebernehmen(profilId, List.of(e));
        }
        if (dauerMin != null) {
            training.findByStudiengangId(profilId).stream().filter(t -> t.getDatum().equals(datum)).forEach(t -> t.setDauerMin(dauerMin));
        }
    }

    /** Wie viele der Einträge schon vorhanden sind (Vorschau; mit mindestens so vielen Sätzen wie in der Datei). */
    @Transactional(readOnly = true)
    public int doppelte(Long profilId, List<TrainingImport.Eintrag> eintraege) {
        Map<String, Integer> vorhanden = new HashMap<>();
        training.findByStudiengangId(profilId).forEach(t -> vorhanden.merge(t.getSchluessel(), t.getSaetze(), Math::max));
        return (int) eintraege.stream().filter(e -> vorhanden.getOrDefault(e.schluessel(), 0) >= e.saetze()).count();
    }

    /** Löscht das importierte Training eines Tages. @return gelöschte Einträge */
    public int trainingLoeschen(Long profilId, LocalDate datum) {
        List<TrainingSatz> weg = training.findByStudiengangId(profilId).stream().filter(t -> t.getDatum().equals(datum)).toList();
        training.deleteAll(weg);
        return weg.size();
    }

    @Transactional(readOnly = true)
    public Optional<String> zuordnung(Long profilId) {
        return einstellungen.datenLesen(profilId, ZUORDNUNG);
    }

    public void zuordnungMerken(Long profilId, String text) {
        if (text != null && text.length() <= EinstellungService.DATEN_MAX) {
            einstellungen.datenSetzen(profilId, ZUORDNUNG, text);
        }
    }

    // ---------------------------------------------------------------- Finanz-Prognose (Kredite und Sparpläne)

    public static final String KREDIT = "KREDIT";
    public static final String SPARPLAN = "SPARPLAN";
    private static final String KREDIT_EXTRA = "KREDIT_EXTRA";

    /**
     * Ein Kredit oder Sparplan.
     *
     * @param betrag       Kredit: Restschuld; Sparplan: Zielbetrag (null = kein Ziel)
     * @param startkapital nur Sparplan
     * @param zinsProzent  Sollzins bzw. Rendite im Jahr
     * @param monatlich    Rate bzw. Sparrate
     */
    public record PlanZeile(Long id, String art, String name, Double betrag, double startkapital, double zinsProzent, double monatlich,
                            FinanzPrognose.Anlageart anlageart, double kaufkosten, double laufendeKosten) {
        public PlanZeile(Long id, String art, String name, Double betrag, double startkapital, double zinsProzent, double monatlich) {
            this(id, art, name, betrag, startkapital, zinsProzent, monatlich, null);
        }

        public PlanZeile(Long id, String art, String name, Double betrag, double startkapital, double zinsProzent, double monatlich,
                         FinanzPrognose.Anlageart anlageart) {
            this(id, art, name, betrag, startkapital, zinsProzent, monatlich, anlageart, 0, 0);
        }

        public FinanzPrognose.Kredit kredit() {
            return new FinanzPrognose.Kredit(name, betrag == null ? 0 : betrag, zinsProzent, monatlich);
        }

        public FinanzPrognose.Sparplan sparplan() {
            return new FinanzPrognose.Sparplan(name, betrag, startkapital, zinsProzent, monatlich, kaufkosten, laufendeKosten);
        }
    }

    /** Name des Sparplans, den der Depot-Import anlegt und bei jedem weiteren Import auf den neuen Stand bringt. */
    public static final String DEPOT_PLAN = "Trade Republic";

    /**
     * Übernimmt einen Depot-Export als Sparplan „Trade Republic“: Startkapital = eingezahlt (Käufe minus Verkäufe), Sparrate = Schnitt der Käufe je
     * Monat. Gibt es den Plan schon, werden nur diese zwei Werte ersetzt (Rendite, Anlageart und Kosten bleiben); sonst neu mit den Vorschlägen
     * für einen ETF. Derselbe Export noch einmal ändert nichts. @return true, wenn der Plan neu ist
     */
    public boolean depotUebernehmen(Long profilId, DepotImport.Ergebnis e) {
        Optional<PlanZeile> da = plaene(profilId, SPARPLAN).stream().filter(p -> DEPOT_PLAN.equalsIgnoreCase(p.name())).findFirst();
        FinanzPrognose.Anlageart etf = FinanzPrognose.Anlageart.ETF;
        if (da.isPresent()) {
            PlanZeile p = da.get();
            planSpeichern(profilId, p.id(), SPARPLAN, p.name(), p.betrag(), e.netto(), p.zinsProzent(), e.jeMonat(), p.anlageart(), p.kaufkosten(),
                    p.laufendeKosten());
        } else {
            planSpeichern(profilId, null, SPARPLAN, DEPOT_PLAN, null, e.netto(), etf.rendite(), e.jeMonat(), etf, etf.kaufkosten(), etf.laufendeKosten());
        }
        importMerken(profilId, "Depot", Sprache.t(e.kaeufe() + " Käufe, eingezahlt " + FinanzPrognose.euro(e.netto()) + ", im Schnitt "
                + FinanzPrognose.euro(e.jeMonat()) + " je Monat", e.kaeufe() + " purchases, paid in " + FinanzPrognose.euro(e.netto())
                + ", on average " + FinanzPrognose.euro(e.jeMonat()) + " a month"));
        return da.isEmpty();
    }

    /** Die Kredite bzw. Sparpläne des Profils in der Reihenfolge des Anlegens. */
    @Transactional(readOnly = true)
    public List<PlanZeile> plaene(Long profilId, String art) {
        return plaene.findByStudiengangId(profilId).stream().filter(p -> p.getArt().equals(art))
                .sorted(Comparator.comparing(de.studienplaner.model.FinanzPlan::getId))
                .map(p -> new PlanZeile(p.getId(), p.getArt(), p.getName(), p.getBetrag() == null ? null : p.getBetrag().doubleValue(),
                        p.getStartkapital() == null ? 0 : p.getStartkapital().doubleValue(), p.getZinsProzent() == null ? 0 : p.getZinsProzent().doubleValue(),
                        p.getMonatlich() == null ? 0 : p.getMonatlich().doubleValue(), anlageart(p.getAnlageart()),
                        p.getKaufkosten() == null ? 0 : p.getKaufkosten().doubleValue(), p.getLaufendeKosten() == null ? 0 : p.getLaufendeKosten().doubleValue()))
                .toList();
    }

    private static FinanzPrognose.Anlageart anlageart(String text) {
        try {
            return text == null ? null : FinanzPrognose.Anlageart.valueOf(text);
        } catch (IllegalArgumentException unbekannt) {
            return null;
        }
    }

    /**
     * Legt an (id null) oder ändert. Unmögliche Werte werden nicht gespeichert (Regeln in {@link FinanzPrognose}).
     *
     * @throws IllegalArgumentException ohne Namen oder bei unmöglichen Werten (zum Beispiel eine Rate, die die Zinsen nicht deckt)
     */
    public Long planSpeichern(Long profilId, Long id, String art, String name, Double betrag, double startkapital, double zinsProzent, double monatlich) {
        return planSpeichern(profilId, id, art, name, betrag, startkapital, zinsProzent, monatlich, null);
    }

    /** Wie oben, mit der Anlageart eines Sparplans (null = keine); Kosten bleiben, wie sie sind (neu: 0). */
    public Long planSpeichern(Long profilId, Long id, String art, String name, Double betrag, double startkapital, double zinsProzent, double monatlich,
                              FinanzPrognose.Anlageart anlageart) {
        de.studienplaner.model.FinanzPlan alt = id == null ? null : plaene.findById(id).orElse(null);
        return planSpeichern(profilId, id, art, name, betrag, startkapital, zinsProzent, monatlich, anlageart,
                alt == null || alt.getKaufkosten() == null ? 0 : alt.getKaufkosten().doubleValue(),
                alt == null || alt.getLaufendeKosten() == null ? 0 : alt.getLaufendeKosten().doubleValue());
    }

    /** Wie oben, mit den Kosten eines Sparplans (je Kauf in €, laufend in % im Jahr). */
    public Long planSpeichern(Long profilId, Long id, String art, String name, Double betrag, double startkapital, double zinsProzent, double monatlich,
                              FinanzPrognose.Anlageart anlageart, double kaufkosten, double laufendeKosten) {
        String n = name == null ? "" : name.strip();
        if (n.isEmpty() || n.length() > 60) {
            throw new IllegalArgumentException(Sprache.t("Gib einen Namen an (höchstens 60 Zeichen).", "Enter a name (at most 60 characters)."));
        }
        Optional<String> fehler = KREDIT.equals(art) ? FinanzPrognose.kreditFehler(betrag == null ? 0 : betrag, zinsProzent, monatlich)
                : FinanzPrognose.sparFehler(betrag, startkapital, zinsProzent, monatlich).or(() -> FinanzPrognose.kostenFehler(kaufkosten, laufendeKosten, monatlich));
        fehler.ifPresent(f -> {
            throw new IllegalArgumentException(f);
        });
        de.studienplaner.model.FinanzPlan p = id == null ? new de.studienplaner.model.FinanzPlan(profilId, KREDIT.equals(art) ? KREDIT : SPARPLAN)
                : plaene.findById(id).orElseThrow(LebenService::fehlt);
        p.setName(n);
        p.setBetrag(betrag == null ? null : BigDecimal.valueOf(betrag).setScale(2, RoundingMode.HALF_UP));
        p.setStartkapital(BigDecimal.valueOf(startkapital).setScale(2, RoundingMode.HALF_UP));
        p.setZinsProzent(BigDecimal.valueOf(zinsProzent).setScale(2, RoundingMode.HALF_UP));
        p.setMonatlich(BigDecimal.valueOf(monatlich).setScale(2, RoundingMode.HALF_UP));
        p.setAnlageart(KREDIT.equals(art) || anlageart == null ? null : anlageart.name());
        p.setKaufkosten(KREDIT.equals(art) ? null : BigDecimal.valueOf(kaufkosten).setScale(2, RoundingMode.HALF_UP));
        p.setLaufendeKosten(KREDIT.equals(art) ? null : BigDecimal.valueOf(laufendeKosten).setScale(2, RoundingMode.HALF_UP));
        return plaene.save(p).getId();
    }

    public void planLoeschen(Long id) {
        plaene.deleteById(id);
    }

    /** Runde 15 (13): das Zieldatum eines Sparplans (leer = keins). */
    @Transactional(readOnly = true)
    public Optional<LocalDate> planZielDatum(Long id) {
        return id == null ? Optional.empty() : plaene.findById(id).map(de.studienplaner.model.FinanzPlan::getZielDatum);
    }

    /** Runde 15 (13): setzt das Zieldatum (null entfernt es); ab dem ersten Setzen zählen Umbuchungen „Sparen“ zum Fortschritt. */
    public void planZielDatumSetzen(Long id, LocalDate datum) {
        de.studienplaner.model.FinanzPlan p = plaene.findById(id).orElseThrow(LebenService::fehlt);
        p.setZielDatum(datum, heute());
        plaene.save(p);
    }

    /**
     * Runde 15 (13): Fortschritt eines Sparziels (Zielbetrag und Datum nötig, sonst leer): Startbetrag plus Umbuchungen „Sparen“ seit dem Beginn
     * (Ausgaben zählen plus, Einnahmen minus). Hinweis: Hat ein Profil mehrere Sparziele, zählen dieselben Umbuchungen für jedes.
     */
    @Transactional(readOnly = true)
    public Optional<SparzielRechnung.Stand> sparziel(Long profilId, Long planId) {
        de.studienplaner.model.FinanzPlan p = plaene.findById(planId).orElse(null);
        if (p == null || !SPARPLAN.equals(p.getArt()) || p.getBetrag() == null || p.getZielDatum() == null) {
            return Optional.empty();
        }
        LocalDate ab = p.getZielBeginn() == null ? p.getZielDatum() : p.getZielBeginn();
        double gespart = finanzen.findByStudiengangId(profilId).stream()
                .filter(f -> FinanzKategorien.SPAREN.equalsIgnoreCase(f.getRubrik()) && f.getDatum() != null && !f.getDatum().isBefore(ab))
                .mapToDouble(f -> (f.isEinnahme() ? -1 : 1) * f.getBetrag().doubleValue()).sum();
        return Optional.of(SparzielRechnung.stand(p.getBetrag().doubleValue(), p.getStartkapital() == null ? 0 : p.getStartkapital().doubleValue(), gespart,
                p.getMonatlich() == null ? 0 : p.getMonatlich().doubleValue(), p.getZielDatum(), heute()));
    }

    /** Der Zusatzbetrag, den der Nutzer monatlich in die Kredite stecken will (0 = keiner). */
    @Transactional(readOnly = true)
    public double kreditExtra(Long profilId) {
        try {
            return einstellungen.datenLesen(profilId, KREDIT_EXTRA).map(Double::parseDouble).orElse(0.0);
        } catch (NumberFormatException unlesbar) {
            return 0;
        }
    }

    public void kreditExtraSetzen(Long profilId, double extra) {
        if (extra < 0 || extra > 1_000_000) {
            throw new IllegalArgumentException(Sprache.t("Der Zusatzbetrag liegt zwischen 0 und 1.000.000 €.", "The extra amount is between 0 and 1,000,000 €."));
        }
        einstellungen.datenSetzen(profilId, KREDIT_EXTRA, extra == 0 ? null : String.valueOf(FinanzPrognose.cent(extra)));
    }

    // ---------------------------------------------------------------- Laufen

    public record LaufZeile(Long id, LocalDate datum, double km, int sekunden) {
        public LaufRechnung.Lauf lauf() {
            return new LaufRechnung.Lauf(datum, km, sekunden);
        }
    }

    /** Alle Läufe, der neueste zuerst. */
    @Transactional(readOnly = true)
    public List<LaufZeile> laeufe(Long profilId) {
        return laeufe.findByStudiengangId(profilId).stream()
                .map(l -> new LaufZeile(l.getId(), l.getDatum(), l.getKm().doubleValue(), l.getSekunden()))
                .sorted(Comparator.comparing(LaufZeile::datum).thenComparing(LaufZeile::id).reversed()).toList();
    }

    /** Die Läufe für die Rechnung; {@code ohne} lässt den bearbeiteten Lauf aus (null = alle). */
    @Transactional(readOnly = true)
    public List<LaufRechnung.Lauf> laufListe(Long profilId, Long ohne) {
        return laeufe(profilId).stream().filter(l -> !l.id().equals(ohne)).map(LaufZeile::lauf).toList();
    }

    /** @throws IllegalArgumentException ohne Datum oder bei unmöglichen Werten (Strecke, Zeit, Tempo) */
    public Long laufSpeichern(Long profilId, Long id, LocalDate datum, double km, int sekunden) {
        if (datum == null) {
            throw new IllegalArgumentException(Sprache.t("Wähle ein Datum.", "Choose a date."));
        }
        LaufRechnung.fehler(km, sekunden).ifPresent(f -> {
            throw new IllegalArgumentException(f);
        });
        de.studienplaner.model.LaufEintrag e = id == null ? new de.studienplaner.model.LaufEintrag(profilId)
                : laeufe.findById(id).orElseThrow(LebenService::fehlt);
        e.setDatum(datum);
        e.setKm(BigDecimal.valueOf(km).setScale(2, RoundingMode.HALF_UP));
        e.setSekunden(sekunden);
        return laeufe.save(e).getId();
    }

    /**
     * Übernimmt Läufe aus Dateien (GPX, TCX, Strava-Export). Ein Lauf am selben Tag mit gleicher Strecke (±20 m) ist schon da: Er wird nicht
     * doppelt angelegt, bekommt aber die Zeit aus der Datei (seit Runde 5 die Bewegungszeit statt der Zeit mit Pausen) und die Strecke, wenn er
     * noch keine hat. Unmögliche Werte werden übersprungen.
     */
    public ImportZahlen laufImportieren(Long profilId, List<LaufImport.Gelesen> liste) {
        List<de.studienplaner.model.LaufEintrag> gespeichert = new java.util.ArrayList<>(laeufe.findByStudiengangId(profilId));
        int neu = 0;
        int doppelt = 0;
        for (LaufImport.Gelesen g : liste) {
            if (LaufRechnung.fehler(g.km(), g.sekunden()).isPresent()) {
                doppelt++;
                continue;
            }
            Optional<de.studienplaner.model.LaufEintrag> da = gespeichert.stream()
                    .filter(l -> l.getDatum().equals(g.datum()) && Math.abs(l.getKm().doubleValue() - g.km()) <= 0.02).findFirst();
            if (da.isPresent()) {
                de.studienplaner.model.LaufEintrag l = da.get();
                l.setSekunden(g.sekunden());
                if (l.getStrecke() == null && !g.punkte().isEmpty()) {
                    l.setStrecke(LaufImport.alsText(g.punkte()));
                }
                doppelt++;
                continue;
            }
            de.studienplaner.model.LaufEintrag e = new de.studienplaner.model.LaufEintrag(profilId);
            e.setDatum(g.datum());
            e.setKm(BigDecimal.valueOf(g.km()).setScale(2, RoundingMode.HALF_UP));
            e.setSekunden(g.sekunden());
            e.setStrecke(g.punkte().isEmpty() ? null : LaufImport.alsText(g.punkte()));
            gespeichert.add(laeufe.save(e));
            neu++;
        }
        merken(profilId, new de.studienplaner.model.ImportProtokoll(profilId, java.time.LocalDateTime.now(uhr), "Laufen",
                ImportVerlauf.zahlenText(neu, doppelt)).auszug(null, liste.stream().map(LaufImport.Gelesen::datum).min(LocalDate::compareTo).orElse(null),
                liste.stream().map(LaufImport.Gelesen::datum).max(LocalDate::compareTo).orElse(null)));
        return new ImportZahlen(neu, doppelt);
    }

    private static final String KARTE = "LAUF_KARTE";

    /** Soll unter der Strecke eine Karte aus dem Internet stehen (OpenStreetMap)? Seit Runde 6 an, bis der Nutzer sie ausschaltet. */
    @Transactional(readOnly = true)
    public boolean karteAn(Long profilId) {
        return einstellungen.datenLesen(profilId, KARTE).map(w -> !"0".equals(w)).orElse(true);
    }

    public void karteSetzen(Long profilId, boolean an) {
        einstellungen.datenSetzen(profilId, KARTE, an ? "1" : "0");
    }

    /** Die Linie der Strecke eines Laufs; leer, wenn er von Hand eingetragen wurde. */
    @Transactional(readOnly = true)
    public List<double[]> strecke(Long laufId) {
        return laeufe.findById(laufId).map(l -> LaufImport.ausText(l.getStrecke())).orElse(List.of());
    }

    public void laufLoeschen(Long id) {
        laeufe.deleteById(id);
    }

    // ---------------------------------------------------------------- Körper

    @Transactional(readOnly = true)
    public Koerper koerper(Long profilId) {
        String[] t = einstellungen.datenLesen(profilId, KOERPER).orElse(";;;").split(";", -1);
        // Runde 8: eine Quelle für das Alter: mit Geburtsdatum (Stammdaten) zählt es, sonst die frühere Angabe
        Optional<Integer> alter = stammdaten(profilId).alter(heute());
        try {
            return new Koerper(t[0].isEmpty() ? null : Integer.valueOf(t[0]), alter.orElse(t[1].isEmpty() ? null : Integer.valueOf(t[1])),
                    t[2].isEmpty() ? null : LebenRechnung.Geschlecht.valueOf(t[2]), t[3].isEmpty() ? null : LebenRechnung.Aktivitaet.valueOf(t[3]));
        } catch (RuntimeException unlesbar) {
            return new Koerper(null, null, null, null);
        }
    }

    /** @throws IllegalArgumentException bei unmöglichen Werten (Größe 100 bis 250 cm, Alter 14 bis 120) */
    public void koerperSetzen(Long profilId, Koerper k) {
        if (k.groesseCm() != null) {
            LebenRechnung.groesseFehler(k.groesseCm()).ifPresent(f -> {
                throw new IllegalArgumentException(f);
            });
        }
        if (k.alter() != null && (k.alter() < 14 || k.alter() > 120)) {
            throw new IllegalArgumentException(Sprache.t("Das Alter liegt zwischen 14 und 120 Jahren.", "The age is between 14 and 120 years."));
        }
        einstellungen.datenSetzen(profilId, KOERPER, String.join(";", k.groesseCm() == null ? "" : k.groesseCm().toString(),
                k.alter() == null ? "" : k.alter().toString(), k.geschlecht() == null ? "" : k.geschlecht().name(),
                k.aktivitaet() == null ? "" : k.aktivitaet().name()));
    }

    // ---------------------------------------------------------------- Runde 8: Stammdaten (Einstellungen › Stammdaten)

    private static final String STAMM = Stammdaten.PRAEFIX;

    /** Die Angaben zur Person; Leeres ist null. Nie in Logs. */
    @Transactional(readOnly = true)
    public Stammdaten stammdaten(Long profilId) {
        Map<String, String> m = new HashMap<>();
        for (String feld : Stammdaten.LEER.alsTexte().keySet()) {
            einstellungen.datenLesen(profilId, STAMM + feld).ifPresent(w -> m.put(feld, w));
        }
        return Stammdaten.ausTexten(m);
    }

    // Runde 9: Brutto aus den Job-Profilen (fehlt JobService, etwa in schmalen Tests, gilt das gespeicherte Brutto)
    private final ObjectProvider<JobService> jobs;

    /** Runde 9 (F1): Ist das Brutto von Hand eingetragen? Alte Angaben ohne Merkmal gelten als von Hand. */
    public static boolean bruttoVonHand(Stammdaten s) {
        return s.bruttoJahr() != null && !Boolean.FALSE.equals(s.bruttoVonHand());
    }

    /** Runde 9 (F1): Brutto eines Jahres aus den Job-Profilen; leer ohne Job-Profil. */
    @Transactional(readOnly = true)
    public Optional<Double> bruttoAusJobs(Long profilId, int jahr) {
        JobService j = jobs.getIfAvailable();
        return j == null ? Optional.empty() : j.bruttoJahr(profilId, jahr);
    }

    /** Runde 9 (F1): die Stammdaten mit dem Brutto, das gilt: von Hand oder aus den Job-Profilen. Alle Rechnungen nehmen diese. */
    @Transactional(readOnly = true)
    public Stammdaten stammdatenWirksam(Long profilId, int jahr) {
        Stammdaten s = stammdaten(profilId);
        return bruttoVonHand(s) ? s : bruttoAusJobs(profilId, jahr).map(s::mitBrutto).orElse(s);
    }

    /** Runde 9 (F1): Netto-Schätzung eines Jahres ({@link NettoRechnung}); ändern sich die Stammdaten, ändert sich das Ergebnis sofort. */
    @Transactional(readOnly = true)
    public Optional<NettoRechnung.Netto> netto(Long profilId, int jahr) {
        Stammdaten s = stammdatenWirksam(profilId, jahr);
        return s.bruttoJahr() == null ? Optional.empty()
                : Optional.of(NettoRechnung.jahr(s.bruttoJahr(), bruttoMonate(profilId, jahr), s, jahr, heute()));
    }

    /** P1: auf wie viele Monate sich das Brutto verteilt: aus den Job-Profilen die Monate mit Beschäftigung, von Hand 12. */
    private int bruttoMonate(Long profilId, int jahr) {
        JobService j = jobs.getIfAvailable();
        return j == null || bruttoVonHand(stammdaten(profilId)) ? 12 : j.bruttoMonate(profilId, jahr);
    }

    // ---------- Lohneingang-Abgleich (Arbeit ↔ Finanzen); die Regel steht in LohnAbgleich

    /**
     * Die Lohn- und Gehaltseingänge der Job-Profile des Filters im Monat. Zugeordnet wird über alle Job-Profile und den Vor- und Folgemonat,
     * damit eine Buchung nie zwei Job-Monaten gehört. Nur Buchungen bis heute; nichts wird gesetzt (das tut erst der Klick in der Arbeit).
     */
    @Transactional(readOnly = true)
    public List<LohnAbgleich.Eingang> lohnEingaenge(Long profilId, java.time.YearMonth monat, JobFilter filter) {
        JobService j = jobs.getIfAvailable();
        if (j == null) {
            return List.of();
        }
        List<JobService.JobZeile> alle = j.jobsListe(profilId);
        List<LohnAbgleich.Erwartung> erwartungen = new java.util.ArrayList<>();
        for (JobService.JobZeile job : alle) {
            for (int d = -1; d <= 1; d++) {
                java.time.YearMonth m = monat.plusMonths(d);
                BigDecimal soll = j.monatsStatistik(profilId, m, JobFilter.job(job.id())).gesamt();
                if (soll.signum() > 0) {
                    erwartungen.add(new LohnAbgleich.Erwartung(job.id(), m, soll));
                }
            }
        }
        List<FinanzEintrag> eintraege = finanzen.findByStudiengangId(profilId);
        List<LebenRechnung.Buchung> bisHeute = buchungen(eintraege, null).stream().filter(b -> !b.datum().isAfter(heute())).toList();
        // Runde 13b: eine zugeordnete Buchung gehört nur ihrem Job-Profil (die Regel steht in LohnAbgleich)
        Map<Long, Long> jobJeBuchung = new HashMap<>();
        eintraege.stream().filter(f -> f.getJobId() != null).forEach(f -> jobJeBuchung.put(f.getId(), f.getJobId()));
        List<LohnAbgleich.Treffer> treffer = LohnAbgleich.zuordnen(erwartungen, bisHeute, jobJeBuchung);
        List<LohnAbgleich.Eingang> eingaenge = new java.util.ArrayList<>();
        for (JobService.JobZeile job : alle) {
            if (!filter.passtJob(job.id())) {
                continue;
            }
            LohnAbgleich.fuer(treffer, job.id(), monat).ifPresent(t -> {
                boolean gehalt = job.verguetung() == de.studienplaner.model.Verguetung.GEHALT;
                boolean markierbar = gehalt && j.monatsStatus(job.id(), monat) != de.studienplaner.model.ArbeitStatus.ERHALTEN
                        && StatusRegeln.kannSetzen(StatusRegeln.Ebene.MONAT_GEHALT, de.studienplaner.model.ArbeitStatus.ERHALTEN, monat.atDay(1),
                        heute()) == null;
                eingaenge.add(new LohnAbgleich.Eingang(job.id(), job.name(), monat, t.buchung().datum(), t.buchung().betrag(), t.abweichung(),
                        markierbar));
            });
        }
        return eingaenge;
    }

    // ---------- Runde 13b: Lohn-Einnahme einem Job-Profil zuordnen und offene Posten abgleichen (Regeln: LohnAbgleich, LohnTeilsumme)

    /** Die Job-Profile zur Wahl (leer, wenn es den Arbeit-Dienst nicht gibt); Runde 13c (P5): nur die Namen, eine Abfrage. */
    @Transactional(readOnly = true)
    public List<JobService.JobName> jobProfile(Long profilId) {
        JobService j = jobs.getIfAvailable();
        return j == null ? List.of() : j.jobNamen(profilId);
    }

    /** Das Job-Profil einer Buchung; null = keins. */
    @Transactional(readOnly = true)
    public Long jobVon(Long profilId, Long buchungId) {
        return eigene(profilId, buchungId).getJobId();
    }

    /** Lohn oder Gehalt: eine Einnahme der Kategorie „Job“, die keine monatliche Planung ist (wie {@link LohnAbgleich#kandidat}). */
    private static boolean lohnEinnahme(FinanzEintrag f) {
        return f.isEinnahme() && !f.isMonatlich() && f.getRubrik() != null && LohnAbgleich.KATEGORIE.equalsIgnoreCase(f.getRubrik().strip());
    }

    /** Der Absender einer Buchung, wie die Kategorien ihn lernen; leer ohne erkennbaren Empfänger. */
    private static Optional<String> absender(FinanzEintrag f) {
        String text = f.getNotiz() == null || f.getNotiz().isBlank() ? f.getRubrik() : f.getNotiz();
        return FinanzKategorien.regelSchluessel(text, FinanzKategorien.EMPFAENGER);
    }

    /** Gelernt: Absender → Job-Profil (nur Job-Profile, die es noch gibt). */
    private Map<String, Long> gelernteJobs(Long profilId) {
        Set<Long> da = new HashSet<>(jobProfile(profilId).stream().map(JobService.JobName::id).toList());
        Map<String, Long> m = new HashMap<>();
        for (de.studienplaner.model.FinanzMerker x : merker.findByStudiengangIdAndArt(profilId, de.studienplaner.model.FinanzMerker.LOHN_JOB)) {
            try {
                Long id = Long.valueOf(x.getWert());
                if (da.contains(id)) {
                    m.put(x.getSchluessel(), id);
                }
            } catch (NumberFormatException kaputt) {
                // ein unlesbarer Merker zählt nicht
            }
        }
        return m;
    }

    /** Eine Lohn-Einnahme ohne Job-Profil bekommt das gelernte ihres Absenders; sonst bleibt alles. */
    private static void gelerntenJobSetzen(FinanzEintrag f, Map<String, Long> gelernt) {
        if (f.getJobId() == null && lohnEinnahme(f)) {
            absender(f).map(gelernt::get).ifPresent(f::setJobId);
        }
    }

    /**
     * Ordnet eine Lohn-Einnahme einem Job-Profil zu (null nimmt die Zuordnung) und merkt sich das für ihren Absender: Neue Einnahmen desselben
     * Absenders bekommen es beim Speichern und beim Import. Ein anderes Job-Profil öffnet den Abgleich wieder.
     */
    public void jobZuordnen(Long profilId, Long buchungId, Long jobId) {
        FinanzEintrag f = eigene(profilId, buchungId);
        if (jobId != null && !lohnEinnahme(f)) {
            throw new IllegalArgumentException(LohnBudgetText.NUR_JOB_EINNAHME);
        }
        if (jobId != null && jobProfile(profilId).stream().noneMatch(j -> j.id().equals(jobId))) {
            throw new IllegalArgumentException(Sprache.t("Das Job-Profil wurde nicht gefunden.", "The job profile was not found."));
        }
        if (!java.util.Objects.equals(f.getJobId(), jobId)) {
            f.setJobId(jobId);
            f.setLohnAbgeglichen(false);
            finanzen.save(f);
        }
        absender(f).ifPresent(schluessel -> {
            merker.deleteAll(merker.findByStudiengangIdAndArt(profilId, de.studienplaner.model.FinanzMerker.LOHN_JOB).stream()
                    .filter(x -> x.getSchluessel().equals(schluessel)).toList());
            if (jobId != null) {
                merker.save(new de.studienplaner.model.FinanzMerker(profilId, de.studienplaner.model.FinanzMerker.LOHN_JOB, schluessel, jobId.toString()));
            }
        });
    }

    /** Zugeordnet, bis heute gebucht und noch nicht abgeglichen; älteste zuerst. */
    private List<FinanzEintrag> offeneZuordnungen(Long profilId) {
        return finanzen.findByStudiengangId(profilId).stream()
                .filter(f -> f.getJobId() != null && !f.isLohnAbgeglichen() && lohnEinnahme(f) && !f.getDatum().isAfter(heute()))
                .sorted(Comparator.comparing(FinanzEintrag::getDatum).thenComparing(FinanzEintrag::getId)).toList();
    }

    /** Die Job-Profile einer Vergütungsart (Nummern). */
    private Set<Long> jobIds(JobService j, Long profilId, de.studienplaner.model.Verguetung art) {
        return new HashSet<>(j.jobsListe(profilId).stream().filter(z -> z.verguetung() == art).map(JobService.JobZeile::id).toList());
    }

    /**
     * Gehalt: Jeder zugeordnete, noch offene Eingang setzt den Monat des Eingangs ({@link LohnAbgleich#monatDesEingangs}) auf Erhalten, mit dem
     * Buchungsdatum als „Erhalten am“ (der Weg des Statusmenüs, {@link JobService#gehaltErhaltenAm}). Ist der Monat schon Erhalten, gilt der Eingang
     * als abgeglichen; geht es nicht (etwa nicht beschäftigt), bleibt er offen.
     *
     * @return die Meldungen fürs Statusband (ohne Betrag)
     */
    public List<String> gehaltAbgleichen(Long profilId) {
        JobService j = jobs.getIfAvailable();
        if (j == null) {
            return List.of();
        }
        Set<Long> gehalt = jobIds(j, profilId, de.studienplaner.model.Verguetung.GEHALT);
        List<String> meldungen = new java.util.ArrayList<>();
        for (FinanzEintrag f : offeneZuordnungen(profilId)) {
            if (!gehalt.contains(f.getJobId())) {
                continue;
            }
            java.time.YearMonth monat = LohnAbgleich.monatDesEingangs(f.getDatum());
            boolean schon = j.monatsStatus(f.getJobId(), monat) == de.studienplaner.model.ArbeitStatus.ERHALTEN;
            if (schon || j.gehaltErhaltenAm(f.getJobId(), monat, f.getDatum())) {
                if (!schon) {
                    meldungen.add(LohnBudgetText.gehaltMarkiert(monat));
                }
                f.setLohnAbgeglichen(true);
                finanzen.save(f);
            }
        }
        return meldungen;
    }

    /** Lohn: die zugeordneten, noch offenen Eingänge (älteste zuerst); den Vorschlag holt {@link #lohnVorschlag} jeweils frisch. */
    @Transactional(readOnly = true)
    public List<Long> lohnOffen(Long profilId) {
        JobService j = jobs.getIfAvailable();
        if (j == null) {
            return List.of();
        }
        Set<Long> lohn = jobIds(j, profilId, de.studienplaner.model.Verguetung.LOHN);
        return offeneZuordnungen(profilId).stream().filter(f -> lohn.contains(f.getJobId())).map(FinanzEintrag::getId).toList();
    }

    /** Der Abgleich einer zugeordneten Lohn-Einnahme: alle offenen Posten des Jobs bis zum Buchungstag und die vorgeschlagenen; leer, wenn nichts offen ist. */
    @Transactional(readOnly = true)
    public Optional<LohnTeilsumme.Vorschlag> lohnVorschlag(Long profilId, Long buchungId) {
        FinanzEintrag f = eigene(profilId, buchungId);
        JobService j = jobs.getIfAvailable();
        if (j == null || f.getJobId() == null || f.isLohnAbgeglichen() || !lohnEinnahme(f)) {
            return Optional.empty();
        }
        Optional<JobService.JobZeile> job = j.jobsListe(profilId).stream().filter(z -> z.id().equals(f.getJobId())).findFirst();
        if (job.isEmpty() || job.get().verguetung() != de.studienplaner.model.Verguetung.LOHN) {
            return Optional.empty();
        }
        List<LohnTeilsumme.Posten> offen = j.offeneLohnPosten(f.getJobId(), f.getDatum());
        return offen.isEmpty() ? Optional.empty() : Optional.of(new LohnTeilsumme.Vorschlag(f.getId(), f.getJobId(), job.get().name(), f.getDatum(),
                f.getBetrag(), offen, LohnTeilsumme.suchen(offen, f.getBetrag())));
    }

    /**
     * „Übernehmen“: Die gewählten Posten werden Erhalten, mit dem Buchungsdatum als „Erhalten am“ (der Weg des Einsatz-Formulars,
     * {@link JobService#statusMitDatenSetzen}); danach fragt die App bei diesem Eingang nicht wieder. Nur Posten, die noch offen sind, zählen.
     *
     * @return wie viele Einsätze gesetzt wurden
     */
    public int lohnUebernehmen(Long profilId, Long buchungId, List<LohnTeilsumme.Posten> gewaehlt) {
        FinanzEintrag f = eigene(profilId, buchungId);
        JobService j = jobs.getIfAvailable();
        if (j == null || f.getJobId() == null) {
            throw new IllegalArgumentException(LohnBudgetText.KEINE_OFFENEN);
        }
        Set<String> offen = new HashSet<>(j.offeneLohnPosten(f.getJobId(), f.getDatum()).stream().map(p -> p.eintragId() + "|" + p.vorkommen()).toList());
        List<LohnTeilsumme.Posten> gueltig = gewaehlt.stream().filter(p -> offen.contains(p.eintragId() + "|" + p.vorkommen())).toList();
        if (gueltig.isEmpty()) {
            throw new IllegalArgumentException(LohnBudgetText.KEINE_WAHL);
        }
        for (LohnTeilsumme.Posten p : gueltig) {
            StatusDaten daten = StatusDaten.setzen(j.statusDatenAm(p.eintragId(), p.vorkommen()), de.studienplaner.model.ArbeitStatus.ERHALTEN, f.getDatum());
            j.statusMitDatenSetzen(p.eintragId(), p.vorkommen(), de.studienplaner.model.ArbeitStatus.ERHALTEN, daten);
        }
        f.setLohnAbgeglichen(true);
        finanzen.save(f);
        return gueltig.size();
    }

    /** „Gehört nicht dazu“: Die App fragt bei diesem Eingang nicht wieder (die Zuordnung bleibt). */
    public void lohnAbgleichBeenden(Long profilId, Long buchungId) {
        FinanzEintrag f = eigene(profilId, buchungId);
        f.setLohnAbgeglichen(true);
        finanzen.save(f);
    }

    // ---------- Budget je Ausgaben-Kategorie (einstellung DATEN_BUDGET_<kategorie klein>, bleibt beim Zurücksetzen); Rechnung in BudgetRechnung

    private static final String BUDGET = "BUDGET_";

    /**
     * Die Ausgaben-Kategorien mit ihrem Monatsbudget (null = keins): die Standard-Kategorien ohne „Job“, dann alle, in denen es eine Ausgabe gibt
     * (ohne Umbuchung und Sparen), alphabetisch.
     */
    @Transactional(readOnly = true)
    public Map<String, BigDecimal> budgets(Long profilId) {
        return budgets(finanzen.findByStudiengangId(profilId), einstellungen.datenAlle(profilId, BUDGET));
    }

    /** P5: aus schon geladenen Einträgen und gespeicherten Werten (Schlüssel klein → Betrag), ohne weitere Abfrage. */
    private static Map<String, BigDecimal> budgets(List<FinanzEintrag> alle, Map<String, String> gespeichert) {
        Set<String> namen = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        STANDARD_KATEGORIEN.stream().filter(k -> !LohnAbgleich.KATEGORIE.equals(k)).forEach(namen::add);
        alle.stream().filter(f -> !f.isEinnahme() && FinanzKategorien.zaehlt(f.getRubrik())).forEach(f -> namen.add(f.getRubrik().strip()));
        Map<String, BigDecimal> budgets = new java.util.LinkedHashMap<>();
        namen.forEach(k -> budgets.put(k, Optional.ofNullable(gespeichert.get(BudgetRechnung.schluessel(k))).map(BigDecimal::new).orElse(null)));
        return budgets;
    }

    private Optional<BigDecimal> budget(Long profilId, String kategorie) {
        return einstellungen.datenLesen(profilId, BUDGET + BudgetRechnung.schluessel(kategorie)).map(BigDecimal::new);
    }

    /** Speichert die Budgets (null = keins, löscht den Wert); ein ungültiges Budget wird nicht gespeichert (IllegalArgumentException mit Grund). */
    public void budgetsSetzen(Long profilId, Map<String, BigDecimal> budgets) {
        budgets.values().forEach(b -> BudgetRechnung.fehler(b).ifPresent(f -> {
            throw new IllegalArgumentException(f);
        }));
        budgets.forEach((k, b) -> einstellungen.datenSetzen(profilId, BUDGET + BudgetRechnung.schluessel(k),
                b == null ? null : b.setScale(2, RoundingMode.HALF_UP).toPlainString()));
    }

    /** Stand der Budgets im Monat über alle Konten ({@link LebenRechnung#monat}, ohne Umbuchung und Sparen). */
    @Transactional(readOnly = true)
    public List<BudgetRechnung.Stand> budgetStand(Long profilId, java.time.YearMonth monat) {
        return budgetStand(finanzen.findByStudiengangId(profilId), einstellungen.datenAlle(profilId, BUDGET), monat);
    }

    private static List<BudgetRechnung.Stand> budgetStand(List<FinanzEintrag> alle, Map<String, String> gespeichert, java.time.YearMonth monat) {
        return BudgetRechnung.stand(budgets(alle, gespeichert), LebenRechnung.monat(buchungen(alle, null), monat).ausgabenJeRubrik());
    }

    /** Speichert die Angaben; unmögliche Werte werden nicht gespeichert (IllegalArgumentException mit dem Grund). */
    public void stammdatenSetzen(Long profilId, Stammdaten s) {
        s.fehler(heute()).ifPresent(f -> {
            throw new IllegalArgumentException(f);
        });
        s.alsTexte().forEach((feld, wert) -> einstellungen.datenSetzen(profilId, STAMM + feld, wert));
    }

    // ---------------------------------------------------------------- Runde 8: Steuern

    /** Gelernte Zuordnungen: Schlüssel des Empfängers → Steuerposten. */
    @Transactional(readOnly = true)
    public Map<String, SteuerRechnung.Posten> steuerGelernt(Long profilId) {
        Map<String, SteuerRechnung.Posten> m = new HashMap<>();
        for (de.studienplaner.model.FinanzMerker x : merker.findByStudiengangIdAndArt(profilId, de.studienplaner.model.FinanzMerker.STEUER)) {
            try {
                m.put(x.getSchluessel(), SteuerRechnung.Posten.valueOf(x.getWert()));
            } catch (IllegalArgumentException | NullPointerException unbekannt) {
                // ein unbekannter Posten zählt nicht
            }
        }
        return m;
    }

    /** Ordnet eine Buchung einem Posten zu und lernt das für alle Buchungen desselben Empfängers (wie die Kategorien). */
    public void steuerZuordnen(Long profilId, Long buchungId, SteuerRechnung.Posten posten) {
        FinanzEintrag f = eigene(profilId, buchungId);
        String text = f.getNotiz() == null || f.getNotiz().isBlank() ? f.getRubrik() : f.getNotiz();
        String schluessel = FinanzMuster.schluessel(text);
        de.studienplaner.model.FinanzMerker m = merker.findByStudiengangIdAndArt(profilId, de.studienplaner.model.FinanzMerker.STEUER).stream()
                .filter(x -> x.getSchluessel().equals(schluessel)).findFirst()
                .orElseGet(() -> new de.studienplaner.model.FinanzMerker(profilId, de.studienplaner.model.FinanzMerker.STEUER, schluessel, null));
        m.setWert(posten.name());
        merker.save(m);
    }

    /**
     * Die Ausgaben eines Jahres auf einem Konto mit ihrem Posten (auch ohne Posten, dann KEINE und nicht gelernt). P1: monatliche Buchungen
     * zählen in jedem Monat, ausgerollt wie in der Monatsansicht ({@link LebenRechnung#monat}).
     */
    @Transactional(readOnly = true)
    public List<SteuerRechnung.Zuordnung> steuerBuchungen(Long profilId, int jahr, String konto) {
        Map<String, SteuerRechnung.Posten> gelernt = steuerGelernt(profilId);
        List<LebenRechnung.Buchung> alle = buchungen(profilId, konto);
        return java.util.stream.IntStream.rangeClosed(1, 12).boxed()
                .flatMap(m -> LebenRechnung.monat(alle, java.time.YearMonth.of(jahr, m)).buchungen().stream()).filter(b -> !b.einnahme())
                .sorted(Comparator.comparing(LebenRechnung.Buchung::datum).reversed()) // neueste zuerst wie bisher
                .map(b -> SteuerRechnung.zuordnen(b, gelernt).orElse(new SteuerRechnung.Zuordnung(b, SteuerRechnung.Posten.KEINE, false))).toList();
    }

    /** Die Jahre mit Buchungen auf einem Konto, neuestes zuerst; ohne Buchungen das laufende Jahr. */
    @Transactional(readOnly = true)
    public List<Integer> steuerJahre(Long profilId, String konto) {
        List<Integer> j = FinanzMuster.jahre(buchungen(profilId, konto));
        return j.isEmpty() ? List.of(heute().getYear()) : j;
    }

    /** Die ganze Rechnung der Seite Steuern ({@link SteuerRechnung#rechnen}). */
    @Transactional(readOnly = true)
    public SteuerRechnung.Ergebnis steuer(Long profilId, int jahr, String konto) {
        return SteuerRechnung.rechnen(jahr, stammdatenWirksam(profilId, jahr), bruttoMonate(profilId, jahr), steuerBuchungen(profilId, jahr, konto));
    }

    // ---------------------------------------------------------------- Finanzen

    @Transactional(readOnly = true)
    public List<LebenRechnung.Buchung> buchungen(Long profilId) {
        return buchungen(finanzen.findByStudiengangId(profilId), null);
    }

    /** Die Buchungen eines Kontos (null = alle) aus schon geladenen Einträgen, neueste zuerst. */
    private static List<LebenRechnung.Buchung> buchungen(List<FinanzEintrag> alle, String konto) {
        return alle.stream().filter(f -> konto == null || konto.equals(f.getKonto()))
                .map(LebenService::buchung)
                .sorted(Comparator.comparing(LebenRechnung.Buchung::datum).reversed()).toList();
    }

    /** P5: was die Finanzseite beim Neuladen braucht, aus EINEM Lesen der Einträge: Farben, Buchungen des Kontos (null = alle) und Kategorien. */
    /** Runde 13c (P5): dazu die Konten und die Umbuchungs-Vorschläge aus demselben Lesen der Buchungen; Runde 15: Buchung → Job-Profil. */
    public record Finanzseite(Map<String, Integer> kategorieFarben, List<LebenRechnung.Buchung> buchungen, List<String> kategorien,
                              java.time.YearMonth monat, List<BudgetRechnung.Stand> budgets, List<String> konten,
                              List<Umbuchungen.Paar> umbuchungen, Map<Long, Long> jobJeBuchung) { }

    /**
     * Dazu der Stand der Budgets im Monat (über alle Konten). {@code monat} null = der Monat der neuesten Buchung, höchstens heute
     * ({@link FinanzMuster#stand}); so braucht die Seite beim Öffnen kein eigenes Lesen der Buchungen.
     */
    @Transactional(readOnly = true)
    public Finanzseite finanzseite(Long profilId, String konto, java.time.YearMonth monat) {
        List<FinanzEintrag> alle = finanzen.findByStudiengangId(profilId);
        java.time.YearMonth m = monat != null ? monat : java.time.YearMonth.from(FinanzMuster.stand(buchungen(alle, null), heute()));
        return new Finanzseite(kategorieFarben(alle), buchungen(alle, konto), kategorien(alle), m,
                budgetStand(alle, einstellungen.datenAlle(profilId, BUDGET), m), konten(alle),
                offenePaare(profilId, alle).stream().filter(p -> !p.sicher()).toList(),
                alle.stream().filter(f -> f.getJobId() != null).collect(java.util.stream.Collectors.toMap(FinanzEintrag::getId, FinanzEintrag::getJobId)));
    }

    private static LebenRechnung.Buchung buchung(FinanzEintrag f) {
        // Runde 8: Einnahmen sind nie Fixkosten (auch wenn ein früherer Klick auf den Spaltenkopf den Haken gesetzt hat)
        boolean fix = FinanzFix.darfFix(f.isEinnahme()) && f.isFix();
        return new LebenRechnung.Buchung(f.getId(), f.getDatum(), f.getBetrag(), f.isEinnahme(), f.getRubrik(), f.getNotiz(), f.isMonatlich(),
                fix, fix ? f.getBuendel() : null, fix ? f.getBuendelRhythmus() : null, f.isMonatlich() ? f.getMonatlichBis() : null);
    }

    /**
     * Runde 8: die EINE Stelle, an der eine Buchung ihre Kategorie bekommt. Enthält die neue Kategorie „Fix“ ({@link FinanzFix#kategorieIstFix}),
     * bekommt eine Ausgabe den Haken „Fix“; von Hand nimmt man ihn wieder (er kommt erst mit der nächsten Kategorie-Änderung zurück).
     */
    private static void rubrikSetzen(FinanzEintrag f, String kategorie) {
        boolean neu = !kategorie.equals(f.getRubrik());
        f.setRubrik(kategorie);
        if (neu && FinanzFix.kategorieIstFix(kategorie) && FinanzFix.darfFix(f.isEinnahme())) {
            f.setFix(true);
        }
    }

    // ---------- Runde 7: Fixkosten (Haken „Fix“ und Bündel); die Regeln stehen in FinanzFix

    /** Setzt oder nimmt den Haken „Fix“; ohne Haken fällt die Buchung auch aus ihrem Bündel. */
    public void fixSetzen(Long profilId, Long buchungId, boolean fix) {
        FinanzEintrag f = eigene(profilId, buchungId);
        if (fix && !FinanzFix.darfFix(f.isEinnahme())) {
            throw new IllegalArgumentException(Sprache.t("Einnahmen sind keine Fixkosten.", "Income is not a fixed cost."));
        }
        f.setFix(fix);
        if (!fix) {
            f.setBuendel(null);
            f.setBuendelRhythmus(null);
        }
        finanzen.save(f);
    }

    /**
     * Führt Buchungen zu einem Bündel zusammen (alle bekommen den Haken „Fix“, den Namen und den Rhythmus). Ein schon vorhandenes Bündel mit
     * dem Namen nimmt sie auf und behält den neuen Rhythmus für alle. @return Anzahl der Buchungen
     */
    public int buendeln(Long profilId, List<Long> buchungIds, String name, FinanzMuster.Rhythmus rhythmus) {
        FinanzFix.nameFehler(name).ifPresent(f -> {
            throw new IllegalArgumentException(f);
        });
        if (rhythmus == null) {
            throw new IllegalArgumentException(Sprache.t("Wähle den Rhythmus.", "Choose the interval."));
        }
        String n = name.strip();
        List<FinanzEintrag> dazu = new java.util.ArrayList<>(buchungIds.stream().map(id -> eigene(profilId, id)).toList());
        finanzen.findByStudiengangId(profilId).stream().filter(f -> n.equalsIgnoreCase(f.getBuendel()) && !buchungIds.contains(f.getId()))
                .forEach(dazu::add);
        if (dazu.stream().anyMatch(f -> !FinanzFix.darfFix(f.isEinnahme()))) {
            throw new IllegalArgumentException(Sprache.t("Einnahmen sind keine Fixkosten.", "Income is not a fixed cost."));
        }
        for (FinanzEintrag f : dazu) {
            f.setFix(true);
            f.setBuendel(n);
            f.setBuendelRhythmus(rhythmus.name());
        }
        finanzen.saveAll(dazu);
        return buchungIds.size();
    }

    /**
     * Runde 9 (D2): ein neues Bündel aus diesen Buchungen, sofort gespeichert, mit dem vorläufigen Namen „Bündel (1)“ (nächste freie Nummer)
     * und monatlich; Name und Rhythmus ändert man danach am Bündel. @return der Name
     */
    public String buendelNeu(Long profilId, List<Long> buchungIds) {
        String name = FinanzFix.freierName(FinanzFix.buendel(buchungen(profilId)).stream().map(FinanzFix.Buendel::name).toList());
        buendeln(profilId, buchungIds, name, FinanzMuster.Rhythmus.MONATLICH);
        return name;
    }

    /** Runde 9 (D2): nimmt Buchungen aus ihrem Bündel; sie bleiben Fix. Ist ein Bündel danach leer, gibt es es nicht mehr. */
    public void ausBuendel(Long profilId, List<Long> buchungIds) {
        List<FinanzEintrag> raus = buchungIds.stream().map(id -> eigene(profilId, id)).toList();
        raus.forEach(f -> {
            f.setBuendel(null);
            f.setBuendelRhythmus(null);
        });
        finanzen.saveAll(raus);
    }

    /** Benennt ein Bündel um und setzt seinen Rhythmus (alle Buchungen des Bündels). */
    public void buendelAendern(Long profilId, String alt, String neu, FinanzMuster.Rhythmus rhythmus) {
        FinanzFix.nameFehler(neu).ifPresent(f -> {
            throw new IllegalArgumentException(f);
        });
        // Runde 9: ein anderer Bündelname würde zwei Bündel still zusammenlegen
        if (!neu.strip().equalsIgnoreCase(alt) && finanzen.findByStudiengangId(profilId).stream().anyMatch(f -> neu.strip().equalsIgnoreCase(f.getBuendel()))) {
            throw new IllegalArgumentException(Sprache.t("Ein Bündel mit diesem Namen gibt es schon.", "A bundle with this name already exists."));
        }
        List<FinanzEintrag> drin = finanzen.findByStudiengangId(profilId).stream().filter(f -> alt != null && alt.equalsIgnoreCase(f.getBuendel())).toList();
        drin.forEach(f -> {
            f.setBuendel(neu.strip());
            if (rhythmus != null) {
                f.setBuendelRhythmus(rhythmus.name());
            }
        });
        finanzen.saveAll(drin);
    }

    /** Löst ein Bündel auf; die Buchungen bleiben Fix. */
    public void buendelAufloesen(Long profilId, String name) {
        List<FinanzEintrag> drin = finanzen.findByStudiengangId(profilId).stream().filter(f -> name != null && name.equalsIgnoreCase(f.getBuendel())).toList();
        drin.forEach(f -> {
            f.setBuendel(null);
            f.setBuendelRhythmus(null);
        });
        finanzen.saveAll(drin);
    }

    private FinanzEintrag eigene(Long profilId, Long id) {
        FinanzEintrag f = finanzen.findById(id).orElseThrow(LebenService::fehlt);
        if (!f.getStudiengangId().equals(profilId)) {
            throw fehlt();
        }
        return f;
    }

    public Long buchungSpeichern(Long profilId, Long id, LocalDate datum, BigDecimal betrag, boolean einnahme, String kategorie, String notiz,
                                 boolean monatlich) {
        return buchungSpeichern(profilId, id, datum, betrag, einnahme, kategorie, notiz, monatlich, null);
    }

    /** Wie oben mit Konto: null lässt ein vorhandenes Konto stehen (neue Einträge ohne Konto). */
    public Long buchungSpeichern(Long profilId, Long id, LocalDate datum, BigDecimal betrag, boolean einnahme, String kategorie, String notiz,
                                 boolean monatlich, String konto) {
        return buchungSpeichern(profilId, id, datum, betrag, einnahme, kategorie, notiz, monatlich, konto, null);
    }

    /** P7: Wie oben mit „Läuft bis“ (nur bei monatlich, letzter Monat inklusive; null = ohne Ende). */
    public Long buchungSpeichern(Long profilId, Long id, LocalDate datum, BigDecimal betrag, boolean einnahme, String kategorie, String notiz,
                                 boolean monatlich, String konto, LocalDate monatlichBis) {
        if (datum == null) {
            throw new IllegalArgumentException(Sprache.t("Wähle ein Datum.", "Choose a date."));
        }
        if (betrag == null || betrag.signum() <= 0 || betrag.compareTo(BETRAG_MAX) > 0) {
            throw new IllegalArgumentException(Sprache.t("Der Betrag liegt über 0 und höchstens bei 1.000.000 €.", "The amount is above 0 and at most 1,000,000 €."));
        }
        if (betrag.scale() > 2 && betrag.stripTrailingZeros().scale() > 2) {
            throw new IllegalArgumentException(Sprache.t("Beträge haben höchstens zwei Nachkommastellen.", "Amounts have at most two decimal places."));
        }
        String kat = kategorie == null ? "" : kategorie.strip();
        if (kat.isEmpty() || kat.length() > 60) {
            throw new IllegalArgumentException(Sprache.t("Wähle eine Kategorie (höchstens 60 Zeichen).", "Choose a category (at most 60 characters)."));
        }
        String n = notiz == null ? null : notiz.strip();
        if (n != null && n.length() > 200) {
            throw new IllegalArgumentException(Sprache.t("Die Notiz ist zu lang (höchstens 200 Zeichen).", "The note is too long (at most 200 characters)."));
        }
        if (monatlich && monatlichBis != null && java.time.YearMonth.from(monatlichBis).isBefore(java.time.YearMonth.from(datum))) {
            throw new IllegalArgumentException(LebenRechnung.ABO_ENDE_ZU_FRUEH);
        }
        FinanzEintrag f = id == null ? new FinanzEintrag(profilId) : finanzen.findById(id).orElseThrow(LebenService::fehlt);
        f.setDatum(datum);
        f.setBetrag(betrag.setScale(2, RoundingMode.HALF_UP));
        f.setEinnahme(einnahme);
        if (einnahme) {
            f.setFix(false); // Runde 8: Einnahmen sind keine Fixkosten
        }
        if (id != null && !kat.equals(f.getRubrik())) {
            f.setKategorieVonHand(true); // Runde 9: im Formular geändert = von Hand
        }
        rubrikSetzen(f, kat);
        f.setNotiz(n == null || n.isEmpty() ? null : n);
        f.setMonatlich(monatlich);
        f.setMonatlichBis(monatlich ? monatlichBis : null);
        if (konto != null && !konto.isBlank()) {
            f.setKonto(konto.strip().length() > 60 ? konto.strip().substring(0, 60) : konto.strip());
        }
        // Runde 13b: ein Job-Profil gibt es nur bei Lohn-Einnahmen; eine neue bekommt das gelernte ihres Absenders
        if (!lohnEinnahme(f)) {
            f.setJobId(null);
        } else if (id == null) {
            gelerntenJobSetzen(f, gelernteJobs(profilId));
        }
        return finanzen.save(f).getId();
    }

    // ---------- Runde 15 (12): Verträge

    /** Alle Verträge des Profils (monatliche Buchungen mit Laufzeit); Name wie „Wer“. */
    @Transactional(readOnly = true)
    public List<VertragsFrist.Vertrag> vertraege(Long profilId) {
        return finanzen.findByStudiengangId(profilId).stream().filter(f -> f.isMonatlich() && f.isVertrag()).map(LebenService::vertrag).toList();
    }

    /**
     * Runde 17: die Werte des Vertragsfensters zu einer Buchung. Altdaten (Laufzeit in Monaten) werden umgerechnet; eine Buchung ohne Vertrag
     * (Vorschlag „Laufzeit fehlt“) bekommt Vorgaben: Beginn = Datum, jederzeit kündbar mit 1 Monat Frist, danach monatlich.
     */
    @Transactional(readOnly = true)
    public VertragsFrist.Daten vertragDaten(Long profilId, Long id) {
        FinanzEintrag f = eigene(profilId, id);
        String name = f.getNotiz() != null && !f.getNotiz().isBlank() ? f.getNotiz() : FinanzMuster.wer(f.getRubrik());
        FinanzMuster.Rhythmus r = VertragsFrist.rhythmus(f.getVertragRhythmus());
        java.math.BigDecimal zahlung = VertragsFrist.zahlung(f.getBetrag(), f.getVertragZahlung(), r);
        if (!f.isVertrag()) {
            return new VertragsFrist.Daten(name, zahlung, r, f.getRubrik(), f.getDatum(), null, VertragKuendigung.EIN_MONAT, VertragDanach.MONATLICH);
        }
        VertragsFrist.Vertrag v = vertrag(f);
        return new VertragsFrist.Daten(name, zahlung, r, f.getRubrik(), v.beginn(), v.mindestBis(),
                f.getVertragKuendigung() != null ? f.getVertragKuendigung() : VertragsFrist.kuendigungAus(f.getVertragFrist()),
                f.getVertragDanach() != null ? f.getVertragDanach() : VertragsFrist.danachAus(f.getVertragVerlaengerung()));
    }

    /**
     * Runde 17: speichert das Vertragsfenster in die EINE monatliche Buchung (id null = neue, ab dem Beginn). Die Buchung trägt den Monatsanteil,
     * Datum, Konto, Art und „Läuft bis“ einer vorhandenen bleiben. Unmögliche Werte werfen (nichts gespeichert). @return die Id der Buchung
     */
    public Long vertragSpeichern(Long profilId, Long id, VertragsFrist.Daten d) {
        VertragsFrist.fehler(d).ifPresent(grund -> {
            throw new IllegalArgumentException(grund);
        });
        FinanzEintrag alt = id == null ? null : eigene(profilId, id);
        Long neu = buchungSpeichern(profilId, id, alt == null ? d.beginn() : alt.getDatum(), VertragsFrist.monatsanteil(d.betrag(), d.rhythmus()),
                alt != null && alt.isEinnahme(), d.kategorie(), d.name(), true, null, alt == null ? null : alt.getMonatlichBis());
        FinanzEintrag f = finanzen.findById(neu).orElseThrow(LebenService::fehlt);
        boolean monatlich = d.rhythmus() == FinanzMuster.Rhythmus.MONATLICH;
        f.setVertragNeu(d.beginn(), d.mindestBis(), d.kuendigung(), d.danach(), monatlich ? null : d.rhythmus().name(), monatlich ? null : d.betrag());
        finanzen.save(f);
        return neu;
    }

    /** Runde 17: nimmt die Vertragsdaten von der Buchung; die Buchung selbst bleibt. */
    public void vertragEntfernen(Long profilId, Long id) {
        FinanzEintrag f = eigene(profilId, id);
        f.setVertragNeu(null, null, null, null, null, null);
        finanzen.save(f);
    }

    /** Der Monatsbetrag eines Vertrags (ohne Vorzeichen); 0, wenn die Buchung fehlt. */
    @Transactional(readOnly = true)
    public java.math.BigDecimal vertragBetrag(Long id) {
        return finanzen.findById(id).map(f -> f.getBetrag().abs()).orElse(java.math.BigDecimal.ZERO);
    }

    private static final String VERTRAG_AUS = "VERTRAG_AUSGEBLENDET_";

    /** Runde 16: mögliche Verträge ({@link VertragErkennung}) ohne die ausgeblendeten; nichts wird gespeichert. */
    @Transactional(readOnly = true)
    public List<VertragErkennung.Vorschlag> vertragVorschlaege(Long profilId) {
        java.util.Set<Long> ids = new java.util.HashSet<>();
        vertraege(profilId).forEach(v -> ids.add(v.id()));
        return VertragErkennung.erkennen(buchungen(profilId), ids, einstellungen.datenAlle(profilId, VERTRAG_AUS).keySet(), heute());
    }

    /** Merkt einen Vorschlag dauerhaft als ausgeblendet (je Profil); Buchungen bleiben unberührt. */
    public void vertragVorschlagAusblenden(Long profilId, String schluessel) {
        if (VERTRAG_AUS.length() + schluessel.length() + EinstellungService.DATEN_PRAEFIX.length() <= 190) {
            einstellungen.datenSetzen(profilId, VERTRAG_AUS + schluessel, "1");
        }
    }

    /** Übernimmt eine erkannte Zahlung als monatlichen Eintrag ab dem Monat nach der letzten Zahlung; liefert dessen Id. */
    public Long vertragVorschlagUebernehmen(Long profilId, VertragErkennung.Vorschlag v) {
        return buchungSpeichern(profilId, null, v.letzte().plusMonths(1), v.betrag(), false, v.rubrik(), v.notiz(), true);
    }

    private static VertragsFrist.Vertrag vertrag(FinanzEintrag f) {
        String text = f.getNotiz() != null && !f.getNotiz().isBlank() ? f.getNotiz() : f.getRubrik();
        LocalDate beginn = f.getVertragBeginn() != null ? f.getVertragBeginn() : f.getDatum();
        if (f.getVertragKuendigung() == null) { // Altdaten (Runde 15): Monate, der Vertrag rechnet sie in „Mindestlaufzeit bis“ um
            return new VertragsFrist.Vertrag(f.getId(), FinanzMuster.wer(text), beginn, f.getVertragLaufzeit(),
                    f.getVertragFrist() == null ? 0 : f.getVertragFrist(), f.getVertragVerlaengerung() == null ? 1 : f.getVertragVerlaengerung(),
                    f.getMonatlichBis());
        }
        return new VertragsFrist.Vertrag(f.getId(), FinanzMuster.wer(text), beginn, f.getVertragMindestBis(), VertragsFrist.dauer(f.getVertragKuendigung()),
                VertragsFrist.monate(f.getVertragDanach() == null ? VertragDanach.MONATLICH : f.getVertragDanach()), f.getMonatlichBis());
    }

    /** Macht eine monatliche Buchung zum Vertrag; {@code laufzeit} null entfernt ihn. Unmögliche Werte werfen (nichts gespeichert). */
    public void vertragSetzen(Long id, LocalDate beginn, Integer laufzeit, Integer frist, Integer verlaengerung) {
        FinanzEintrag f = finanzen.findById(id).orElseThrow(LebenService::fehlt);
        if (laufzeit != null) {
            if (!f.isMonatlich()) {
                throw new IllegalArgumentException(Sprache.t("Nur monatliche Einträge können ein Vertrag sein.", "Only monthly entries can be a contract."));
            }
            VertragsFrist.pruefen(laufzeit, frist == null ? 0 : frist, verlaengerung == null ? 1 : verlaengerung);
        }
        f.setVertrag(beginn, laufzeit, frist == null ? 0 : frist, verlaengerung == null ? 1 : verlaengerung);
        finanzen.save(f);
    }

    /** Die Buchungen eines Kontos (null = alle Konten). */
    @Transactional(readOnly = true)
    public List<LebenRechnung.Buchung> buchungen(Long profilId, String konto) {
        return buchungen(finanzen.findByStudiengangId(profilId), konto);
    }

    /** Die Namen aller Konten des Profils, alphabetisch. */
    @Transactional(readOnly = true)
    /** Runde 9: die Hinweise „Infos zu deiner Situation“ (Vermögensaufbau) für ein Konto (null = alle) und die gewählten Sparpläne. */
    public List<VermoegenTipps.Tipp> vermoegenTipps(Long profilId, String konto, List<PlanZeile> sparplaene) {
        List<LebenRechnung.Buchung> b = buchungen(profilId, konto);
        java.time.YearMonth jetzt = java.time.YearMonth.from(heute());
        // Runde 10: BAföG, Kindergeld, Unterhalt aus den Stammdaten, wenn sie nicht im Kontoauszug stehen
        FinanzMuster.Schnitt schnitt = ZusatzEinnahmen.mit(FinanzMuster.schnitt(b, jetzt, 3), zusatzEinnahmen(profilId));
        return VermoegenTipps.tipps(schnitt, FinanzMuster.gespart(b, jetzt, 3), FinanzMuster.wiederkehrend(b, heute()), sparplaene,
                plaene(profilId, KREDIT).stream().map(PlanZeile::kredit).toList(), stammdaten(profilId), heute().getYear());
    }

    /** Runde 10 (4.6): bei Kredite der später zurückzuzahlende Teil des BAföG als Hinweis; leer ohne BAföG. */
    @Transactional(readOnly = true)
    public Optional<String> bafoegDarlehenText(Long profilId) {
        Stammdaten.Mehr m = stammdaten(profilId).mehr();
        if (m.bafoegBetrag() == null || m.bafoegBetrag() <= 0) {
            return Optional.empty();
        }
        double darlehen = m.bafoegBetrag() * m.darlehenProzent() / 100;
        String deckel = FinanzPrognose.euro(SteuerWerte.foerderung(heute().getYear()).bafoegDeckel());
        return Optional.of(Sprache.t("BAföG: davon " + FinanzPrognose.euro(darlehen) + " je Monat als Darlehen. Zurück zahlst du später höchstens "
                + deckel + ", zinslos, ab fünf Jahre nach der Förderungshöchstdauer.",
                "BAföG: of this " + FinanzPrognose.euro(darlehen) + " a month is a loan. You repay at most " + deckel
                + " later, interest-free, starting five years after the maximum funding period."));
    }

    /** Runde 10: Einnahmen je Monat aus den Stammdaten, die nicht im Kontoauszug stehen ({@link ZusatzEinnahmen}, eine Regel). */
    @Transactional(readOnly = true)
    public BigDecimal zusatzEinnahmen(Long profilId) {
        return ZusatzEinnahmen.jeMonat(stammdaten(profilId), buchungen(profilId), heute());
    }

    public List<String> konten(Long profilId) {
        return konten(finanzen.findByStudiengangId(profilId));
    }

    private static List<String> konten(List<FinanzEintrag> alle) {
        return alle.stream().map(de.studienplaner.model.FinanzEintrag::getKonto).filter(java.util.Objects::nonNull)
                .distinct().sorted(String.CASE_INSENSITIVE_ORDER).toList();
    }

    /**
     * Übernimmt die Buchungen eines Kontoauszugs in ein Konto: Ausgabe oder Einnahme nach dem Vorzeichen, Kategorie nach den Regeln
     * ({@link KontoauszugLeser#rubrik}), Text als Notiz. Schon importierte (gleicher Schlüssel im selben Konto) werden übersprungen.
     */
    public ImportZahlen kontoauszugImportieren(Long profilId, String konto, KontoauszugLeser.Ergebnis auszug) {
        // Runde 12 (R10-8): der IBAN-Teil des eigenen Kontos kommt aus dem Auszug, wenn das Konto noch keinen hat und kein anderes ihn trägt
        String teil = auszug.eigenerIbanTeil();
        String k = konto == null ? "" : konto.strip();
        Map<String, String> teile = kontoIbanTeile(profilId);
        if (teil != null && !k.isEmpty() && k.length() <= 60 && !teile.containsKey(k) && !teile.containsValue(teil)) {
            merker.save(new de.studienplaner.model.FinanzMerker(profilId, de.studienplaner.model.FinanzMerker.KONTO_IBAN, k, teil));
        }
        return kontoauszugImportieren(profilId, konto, auszug.buchungen());
    }

    public ImportZahlen kontoauszugImportieren(Long profilId, String konto, List<KontoauszugLeser.Buchung> liste) {
        String k = konto == null ? "" : konto.strip();
        if (k.isEmpty() || k.length() > 60) {
            throw new IllegalArgumentException(Sprache.t("Gib dem Konto einen Namen (höchstens 60 Zeichen).", "Give the account a name (at most 60 characters)."));
        }
        Map<String, String> gelernt = gelernteKategorien(profilId);
        Map<String, Long> gelernteJobs = gelernteJobs(profilId); // Runde 13b
        java.util.Collection<String> eigene = kontoIbanTeile(profilId).values();
        List<LebenRechnung.Buchung> bisher = buchungen(profilId); // Runde 7: Vorbilder für Fix und Bündel
        Set<String> vorhanden = new HashSet<>();
        Map<String, FinanzEintrag> schonDa = new java.util.HashMap<>();
        finanzen.findByStudiengangId(profilId).stream().filter(f -> k.equals(f.getKonto()) && f.getImportSchluessel() != null)
                .forEach(f -> {
                    vorhanden.add(f.getImportSchluessel());
                    schonDa.put(f.getImportSchluessel(), f);
                });
        int neu = 0;
        int doppelt = 0;
        Map<String, Integer> jeSchluessel = new HashMap<>();
        for (KontoauszugLeser.Buchung b : liste) {
            // P1: gleiche Buchungen in einer Datei sind echt; ab der zweiten mit laufender Nummer (die erste behält den alten Schlüssel)
            int nr = jeSchluessel.merge(b.schluessel(), 1, Integer::sum);
            String schluessel = nr == 1 ? b.schluessel() : b.schluessel() + "#" + nr;
            if (b.betrag().abs().compareTo(BETRAG_MAX) > 0 || !vorhanden.add(schluessel)) {
                // Runde 10 (1.3): eine schon vorhandene Zeile (Altbestand ohne IBAN-Teil) erkennt die Umbuchung beim erneuten Import
                FinanzEintrag alt = schonDa.get(schluessel);
                if (alt != null && !alt.isKategorieVonHand() && Umbuchungen.eigenes(b.ibanTeil(), eigene)
                        && !FinanzKategorien.UMBUCHUNG.equalsIgnoreCase(alt.getRubrik())) {
                    rubrikSetzen(alt, FinanzKategorien.UMBUCHUNG);
                    finanzen.save(alt);
                }
                doppelt++;
                continue;
            }
            de.studienplaner.model.FinanzEintrag f = new de.studienplaner.model.FinanzEintrag(profilId);
            f.setDatum(b.datum());
            f.setBetrag(b.betrag().abs().setScale(2, RoundingMode.HALF_UP));
            f.setEinnahme(b.betrag().signum() > 0);
            // Runde 9: Gegenseite ist ein eigenes Konto (IBAN-Teil) = Umbuchung; sonst gelernt, sonst die feste Regel
            rubrikSetzen(f, Umbuchungen.eigenes(b.ibanTeil(), eigene) ? FinanzKategorien.UMBUCHUNG
                    : FinanzKategorien.vorschlag(b.text(), gelernt).orElse(KontoauszugLeser.rubrik(b.text())));
            String notiz = Umbuchungen.ohneIban(b.text()); // die IBAN der Gegenseite wird nie gespeichert
            f.setNotiz(notiz.length() > 200 ? notiz.substring(0, 200) : notiz);
            f.setMonatlich(false);
            f.setKonto(k);
            f.setImportSchluessel(schluessel);
            // Runde 7: gleiche Zahlung wie eine Fix-Buchung (Empfänger, Betrag ± 15 %) wird auch Fix und kommt in ihr Bündel
            FinanzFix.vorbild(b.text(), f.getBetrag(), f.isEinnahme(), bisher).filter(v -> FinanzFix.darfFix(f.isEinnahme())).ifPresent(v -> {
                f.setFix(true);
                f.setBuendel(v.buendel());
                f.setBuendelRhythmus(v.rhythmus());
            });
            gelerntenJobSetzen(f, gelernteJobs);
            finanzen.save(f);
            neu++;
        }
        umbuchungenAbgleichen(profilId); // Runde 9: auch rückwirkend für schon importierte Buchungen
        LocalDate von = liste.stream().map(KontoauszugLeser.Buchung::datum).min(LocalDate::compareTo).orElse(null);
        LocalDate bis = liste.stream().map(KontoauszugLeser.Buchung::datum).max(LocalDate::compareTo).orElse(null);
        merken(profilId, new de.studienplaner.model.ImportProtokoll(profilId, java.time.LocalDateTime.now(uhr), "Kontoauszug",
                ImportVerlauf.zahlenText(neu, doppelt)).auszug(k, von, bis));
        return new ImportZahlen(neu, doppelt);
    }

    /** Löscht ein Konto mit allen seinen Buchungen (die Oberfläche fragt vorher nach). @return gelöschte Buchungen */
    public int kontoLoeschen(Long profilId, String konto) {
        List<de.studienplaner.model.FinanzEintrag> weg = finanzen.findByStudiengangId(profilId).stream().filter(f -> konto != null && konto.equals(f.getKonto())).toList();
        finanzen.deleteAll(weg);
        return weg.size();
    }

    /** Benennt ein Konto in allen Buchungen um. @return geänderte Buchungen */
    public int kontoUmbenennen(Long profilId, String alt, String neu) {
        String n = neu == null ? "" : neu.strip();
        if (n.isEmpty() || n.length() > 60) {
            throw new IllegalArgumentException(Sprache.t("Gib dem Konto einen Namen (höchstens 60 Zeichen).", "Give the account a name (at most 60 characters)."));
        }
        List<de.studienplaner.model.FinanzEintrag> betroffen = finanzen.findByStudiengangId(profilId).stream().filter(f -> alt.equals(f.getKonto())).toList();
        betroffen.forEach(f -> f.setKonto(n));
        finanzen.saveAll(betroffen);
        return betroffen.size();
    }

    public void buchungLoeschen(Long id) {
        finanzen.deleteById(id);
    }

    /** Die gelernten Kategorien: Empfänger-Schlüssel → Kategorie. */
    @Transactional(readOnly = true)
    public Map<String, String> gelernteKategorien(Long profilId) {
        Map<String, String> m = new java.util.HashMap<>();
        regeln.findByStudiengangId(profilId).forEach(r -> m.put(r.getSchluessel(), r.getKategorie()));
        return m;
    }

    // ---------- Runde 9: Umbuchungen zwischen eigenen Konten

    /** Die IBAN-Teile der eigenen Konten: Kontoname → 8 Zeichen. */
    @Transactional(readOnly = true)
    public Map<String, String> kontoIbanTeile(Long profilId) {
        Map<String, String> m = new java.util.TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        merker.findByStudiengangIdAndArt(profilId, de.studienplaner.model.FinanzMerker.KONTO_IBAN).forEach(x -> m.put(x.getSchluessel(), x.getWert()));
        return m;
    }

    /**
     * Setzt den IBAN-Teil eines eigenen Kontos (Eingabe „DE12…3456“ oder die ganze IBAN; gespeichert werden nur 8 Zeichen); leer = keiner. Danach
     * werden alle Buchungen neu abgeglichen. @return wie viele Buchungen dadurch Umbuchung wurden
     */
    public int kontoIbanSetzen(Long profilId, String konto, String eingabe) {
        Umbuchungen.fehler(eingabe).ifPresent(f -> {
            throw new IllegalArgumentException(f);
        });
        merker.deleteAll(merker.findByStudiengangIdAndArt(profilId, de.studienplaner.model.FinanzMerker.KONTO_IBAN).stream()
                .filter(x -> x.getSchluessel().equalsIgnoreCase(konto)).toList());
        Optional<String> teil = Umbuchungen.teil(eingabe);
        teil.ifPresent(t -> merker.save(new de.studienplaner.model.FinanzMerker(profilId, de.studienplaner.model.FinanzMerker.KONTO_IBAN, konto, t)));
        return bestandAbgleichen(profilId);
    }

    /** Merker (DATEN_, bleibt beim Zurücksetzen): der Altbestand wurde einmal abgeglichen. */
    static final String ABGLEICH_MERKER = "UMBUCHUNG_ABGLEICH_V1";

    /**
     * Runde 10 (1.3): beim ersten Öffnen von Finanzen nach dem Update einmal {@link #bestandAbgleichen}; danach nie wieder von selbst
     * (bei jeder Änderung der Konten und mit „Neu prüfen“ läuft er erneut). @return geänderte Buchungen
     */
    public int finanzenGeoeffnet(Long profilId) {
        if (einstellungen.datenLesen(profilId, ABGLEICH_MERKER).isPresent()) {
            return 0;
        }
        int n = bestandAbgleichen(profilId);
        einstellungen.datenSetzen(profilId, ABGLEICH_MERKER, "1");
        return n;
    }

    /**
     * Runde 10 (1.3): gleicht alle Buchungen ab, auch alte ohne IBAN-Teil. Erst die Textregeln (Umbuchung, Übertrag, Sparplan, Depot) für
     * Buchungen, deren Kategorie die App selbst gesetzt hat (nie von Hand, nie eine gelernte Entscheidung), dann die Paare aus
     * Gegenbuchungen ({@link #umbuchungenAbgleichen}: eindeutig still, sonst Vorschlag). @return geänderte Buchungen
     */
    public int bestandAbgleichen(Long profilId) {
        Map<String, String> gelernt = gelernteKategorien(profilId);
        int n = 0;
        for (FinanzEintrag f : finanzen.findByStudiengangId(profilId)) {
            String t = f.getNotiz() == null || f.getNotiz().isBlank() ? f.getRubrik() : f.getNotiz();
            String regel = KontoauszugLeser.rubrik(t);
            boolean zaehltNicht = FinanzKategorien.UMBUCHUNG.equals(regel) || FinanzKategorien.SPAREN.equals(regel);
            if (zaehltNicht && !f.isKategorieVonHand() && !regel.equalsIgnoreCase(f.getRubrik())
                    && FinanzKategorien.vorschlag(t, gelernt).isEmpty()) {
                rubrikSetzen(f, regel);
                finanzen.save(f);
                n++;
            }
        }
        return n + umbuchungenAbgleichen(profilId);
    }

    /** War die Kategorie automatisch (feste Regel, „Sonstiges“ oder gelernt)? Eine Entscheidung von Hand ändert die App nie. */
    private static boolean automatisch(FinanzEintrag f, Map<String, String> gelernt) {
        if (f.isKategorieVonHand()) {
            return false;
        }
        String t = f.getNotiz() == null || f.getNotiz().isBlank() ? f.getRubrik() : f.getNotiz();
        return f.getRubrik().equals(KontoauszugLeser.rubrik(t)) || "Sonstiges".equals(f.getRubrik())
                || FinanzKategorien.vorschlag(t, gelernt).map(f.getRubrik()::equals).orElse(false);
    }

    /**
     * Die Paare aus Gegenbuchungen auf zwei eigenen Konten, bei denen noch eine Seite keine Umbuchung ist. Mit dabei sind nur Buchungen mit
     * automatischer Kategorie oder schon Umbuchung (so findet eine Seite, die der IBAN-Teil erkannt hat, ihre Gegenbuchung).
     */
    private List<Umbuchungen.Paar> offenePaare(Long profilId) {
        return offenePaare(profilId, finanzen.findByStudiengangId(profilId));
    }

    private List<Umbuchungen.Paar> offenePaare(Long profilId, List<FinanzEintrag> alle) {
        Map<String, String> gelernt = gelernteKategorien(profilId);
        Set<Long> schon = new HashSet<>();
        List<Umbuchungen.Seite> seiten = new java.util.ArrayList<>();
        for (FinanzEintrag f : alle) {
            boolean umbuchung = FinanzKategorien.UMBUCHUNG.equalsIgnoreCase(f.getRubrik());
            if (f.getKonto() != null && (umbuchung || automatisch(f, gelernt))) {
                if (umbuchung) {
                    schon.add(f.getId());
                }
                seiten.add(new Umbuchungen.Seite(f.getId(), f.getKonto(), f.getDatum(), f.isEinnahme() ? f.getBetrag() : f.getBetrag().negate()));
            }
        }
        return Umbuchungen.paare(seiten).stream().filter(p -> !schon.contains(p.raus().id()) || !schon.contains(p.rein().id())).toList();
    }

    /** Setzt alle sicheren Paare auf „Umbuchung“ (still, weil eindeutig). @return Anzahl der geänderten Buchungen */
    public int umbuchungenAbgleichen(Long profilId) {
        int n = 0;
        for (Umbuchungen.Paar p : offenePaare(profilId)) {
            if (p.sicher()) {
                for (Long id : List.of(p.raus().id(), p.rein().id())) {
                    FinanzEintrag f = eigene(profilId, id);
                    if (!FinanzKategorien.UMBUCHUNG.equalsIgnoreCase(f.getRubrik())) {
                        rubrikSetzen(f, FinanzKategorien.UMBUCHUNG);
                        finanzen.save(f);
                        n++;
                    }
                }
            }
        }
        return n;
    }

    /** Nicht eindeutige Paare: ein Vorschlag (orange, ein Klick bestätigt), keine stille Änderung. */
    @Transactional(readOnly = true)
    public List<Umbuchungen.Paar> umbuchungVorschlaege(Long profilId) {
        return offenePaare(profilId).stream().filter(p -> !p.sicher()).toList();
    }

    /** Bestätigt einen Vorschlag: beide Seiten werden Umbuchung (wie von Hand, die App lernt den Empfänger). */
    public void umbuchungBestaetigen(Long profilId, Umbuchungen.Paar p) {
        for (Long id : List.of(p.raus().id(), p.rein().id())) {
            if (!FinanzKategorien.UMBUCHUNG.equalsIgnoreCase(eigene(profilId, id).getRubrik())) {
                kategorieSetzen(profilId, id, FinanzKategorien.UMBUCHUNG);
            }
        }
    }

    /** Die Kategorie, die die App für einen Buchungstext vorschlägt: gelernt, sonst die feste Regel, sonst „Sonstiges“. */
    @Transactional(readOnly = true)
    public String kategorieVorschlag(Long profilId, String text) {
        return FinanzKategorien.vorschlag(text, gelernteKategorien(profilId)).orElse(KontoauszugLeser.rubrik(text));
    }

    /**
     * Gibt einer Buchung eine Kategorie und lernt sie ({@link FinanzKategorien}): Die neue Regel ist so allgemein wie möglich (gleicher Empfänger),
     * aber genauer als eine Regel mit anderer Kategorie, die bisher gegriffen hat. Nur die allgemeine Regel (erstes Lernen für einen Empfänger)
     * verteilt sich auf andere Buchungen, deren Kategorie automatisch war (feste Regel, „Sonstiges“ oder gelernt). Eine Korrektur ändert nur diese
     * Buchung und gilt mit ihrer genaueren Regel für künftige Importe; so kann man jede zugeordnete Buchung einzeln ändern, ohne die anderen
     * umzuwerfen. @return wie viele andere Buchungen dazukamen
     */
    public int kategorieSetzen(Long profilId, Long buchungId, String kategorie) {
        FinanzKategorien.fehler(kategorie).ifPresent(f -> {
            throw new IllegalArgumentException(f);
        });
        String kat = kategorie.strip();
        FinanzEintrag eintrag = finanzen.findById(buchungId).orElseThrow(LebenService::fehlt);
        String text = eintrag.getNotiz() == null || eintrag.getNotiz().isBlank() ? eintrag.getRubrik() : eintrag.getNotiz();
        rubrikSetzen(eintrag, kat);
        eintrag.setKategorieVonHand(true); // Runde 9: von Hand gewinnt immer
        Map<String, String> vorher = gelernteKategorien(profilId);
        int stufe = FinanzKategorien.neueStufe(text, vorher, kat);
        Optional<String> schluessel = FinanzKategorien.regelSchluessel(text, stufe);
        if (schluessel.isEmpty()) {
            return 0; // ohne Empfänger nichts zu lernen
        }
        de.studienplaner.model.FinanzRegel regel = regeln.findByStudiengangId(profilId).stream().filter(r -> r.getSchluessel().equals(schluessel.get()))
                .findFirst().orElseGet(() -> new de.studienplaner.model.FinanzRegel(profilId, schluessel.get(), kat));
        regel.setKategorie(kat);
        regeln.save(regel);
        if (stufe > FinanzKategorien.EMPFAENGER) {
            return 0; // eine Korrektur: nur diese Buchung (die genauere Regel gilt für künftige Importe)
        }
        Map<String, String> nachher = gelernteKategorien(profilId);
        int weitere = 0;
        for (FinanzEintrag f : finanzen.findByStudiengangId(profilId)) {
            if (f.getId().equals(buchungId)) {
                continue;
            }
            String t = f.getNotiz() == null || f.getNotiz().isBlank() ? f.getRubrik() : f.getNotiz();
            boolean automatisch = automatisch(f, vorher);
            Optional<FinanzKategorien.Treffer> neu = FinanzKategorien.treffer(t, nachher);
            if (automatisch && neu.isPresent() && neu.get().schluessel().equals(schluessel.get()) && !kat.equals(f.getRubrik())) {
                rubrikSetzen(f, kat);
                weitere++;
            }
        }
        return weitere;
    }

    // ---------- Runde 8: Größte Ausgaben umbenennen oder entfernen (bleibt gespeichert)

    /** Umbenannte Einträge der größten Ausgaben: ursprünglicher Name → neuer Name. */
    @Transactional(readOnly = true)
    public Map<String, String> ausgabenNamen(Long profilId) {
        Map<String, String> m = new java.util.HashMap<>();
        merker.findByStudiengangIdAndArt(profilId, de.studienplaner.model.FinanzMerker.NAME).forEach(x -> m.put(x.getSchluessel(), x.getWert()));
        return m;
    }

    /** Entfernte Einträge der größten Ausgaben (ursprüngliche Namen). */
    @Transactional(readOnly = true)
    public Set<String> ausgabenOhne(Long profilId) {
        Set<String> s = new java.util.HashSet<>();
        merker.findByStudiengangIdAndArt(profilId, de.studienplaner.model.FinanzMerker.AUS).forEach(x -> s.add(x.getSchluessel()));
        return s;
    }

    /** Benennt einen Eintrag der größten Ausgaben um; leer oder gleich dem ursprünglichen Namen nimmt die Umbenennung zurück. */
    public void ausgabeUmbenennen(Long profilId, String name, String neu) {
        String n = neu == null ? "" : neu.strip();
        if (n.length() > 60) {
            throw new IllegalArgumentException(Sprache.t("Höchstens 60 Zeichen.", "At most 60 characters."));
        }
        List<de.studienplaner.model.FinanzMerker> da = merker.findByStudiengangIdAndArt(profilId, de.studienplaner.model.FinanzMerker.NAME).stream()
                .filter(x -> x.getSchluessel().equals(name)).toList();
        merker.deleteAll(da);
        if (!n.isEmpty() && !n.equals(name)) {
            merker.save(new de.studienplaner.model.FinanzMerker(profilId, de.studienplaner.model.FinanzMerker.NAME, name, n));
        }
    }

    /** Entfernt einen Eintrag aus den größten Ausgaben (die Buchungen bleiben); der nächstgrößte rückt nach. */
    public void ausgabeEntfernen(Long profilId, String name) {
        if (!ausgabenOhne(profilId).contains(name)) {
            merker.save(new de.studienplaner.model.FinanzMerker(profilId, de.studienplaner.model.FinanzMerker.AUS, name, null));
        }
    }

    /** Holt alle entfernten Einträge der größten Ausgaben zurück. */
    public void ausgabenZurueckholen(Long profilId) {
        merker.deleteAll(merker.findByStudiengangIdAndArt(profilId, de.studienplaner.model.FinanzMerker.AUS));
    }

    /** Die Standard-Kategorien und alle benutzten, alphabetisch. */
    @Transactional(readOnly = true)
    public List<String> kategorien(Long profilId) {
        return kategorien(finanzen.findByStudiengangId(profilId));
    }

    private static List<String> kategorien(List<FinanzEintrag> eintraege) {
        Set<String> alle = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        alle.addAll(STANDARD_KATEGORIEN);
        alle.addAll(List.of(FinanzKategorien.UMBUCHUNG, FinanzKategorien.SPAREN)); // Runde 9: zählen nirgends mit, wählbar wie jede Kategorie
        eintraege.forEach(f -> alle.add(f.getRubrik()));
        return List.copyOf(alle);
    }

    /** Runde 7: die Farbe jeder Kategorie ({@link FinanzKategorien#farben}): Standard zuerst, dann eigene nach der ersten Buchung. */
    @Transactional(readOnly = true)
    public Map<String, Integer> kategorieFarben(Long profilId) {
        return kategorieFarben(finanzen.findByStudiengangId(profilId));
    }

    private static Map<String, Integer> kategorieFarben(List<FinanzEintrag> eintraege) {
        List<String> eigene = eintraege.stream()
                .sorted(Comparator.comparing(de.studienplaner.model.FinanzEintrag::getId, Comparator.nullsLast(Comparator.naturalOrder())))
                .map(de.studienplaner.model.FinanzEintrag::getRubrik).toList();
        return FinanzKategorien.farben(STANDARD_KATEGORIEN, eigene);
    }

    /** Benennt eine Kategorie in allen Einträgen um. @return geänderte Einträge */
    public int kategorieUmbenennen(Long profilId, String alt, String neu) {
        String n = neu == null ? "" : neu.strip();
        if (n.isEmpty() || n.length() > 60) {
            throw new IllegalArgumentException(Sprache.t("Der neue Name fehlt oder ist zu lang (höchstens 60 Zeichen).", "The new name is missing or too long (at most 60 characters)."));
        }
        int anzahl = 0;
        for (FinanzEintrag f : finanzen.findByStudiengangId(profilId)) {
            if (f.getRubrik().equals(alt)) {
                rubrikSetzen(f, n);
                anzahl++;
            }
        }
        // Das Budget geht mit, wenn die neue Kategorie noch keins hat
        Optional<BigDecimal> budget = budget(profilId, alt);
        if (budget.isPresent() && budget(profilId, n).isEmpty() && !BudgetRechnung.schluessel(alt).equals(BudgetRechnung.schluessel(n))) {
            einstellungen.datenSetzen(profilId, BUDGET + BudgetRechnung.schluessel(n), budget.get().toPlainString());
            einstellungen.datenSetzen(profilId, BUDGET + BudgetRechnung.schluessel(alt), null);
        }
        return anzahl;
    }

    private static IllegalArgumentException fehlt() {
        return new IllegalArgumentException(Sprache.t("Der Eintrag wurde nicht gefunden.", "The entry was not found."));
    }
}
