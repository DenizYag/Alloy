package de.studienplaner.service;

import de.studienplaner.model.EssenEintrag;
import de.studienplaner.model.SchritteEintrag;
import de.studienplaner.repository.EssenEintragRepository;
import de.studienplaner.repository.SchritteEintragRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Lifestyle über den Bereich Leben hinaus: Kalorien-Tracker, Schritte, Körper mit Körperfett und Bewegung, Übersicht. Rechnen tun
 * {@link Ernaehrung}, {@link Schritte}, {@link KoerperRechner} und {@link LifestyleKennzahlen}; dieser Dienst speichert nur und loggt nichts.
 */
@Service
@Transactional
public class LifestyleService {

    private static final String ZIEL = "ERNAEHRUNG_ZIEL";
    private static final String MASSE = "KOERPER_MASSE";
    private static final String BEWEGUNG = "KOERPER_BEWEGUNG";
    public static final String HAND = "HAND";
    public static final String APPLE = "APPLE";

    public record SchritteZeile(Long id, LocalDate datum, int schritte, String quelle) { }

    /** Maße für das Körperfett; null = nicht angegeben. */
    public record Masse(Double koerperfett, Double bauchCm, Double halsCm, Double huefteCm) { }

    /** Die Bewegung, wie der Nutzer sie gesetzt hat; null = aus den Daten vorschlagen. */
    public record BewegungWahl(KoerperRechner.Alltag alltag, Integer schritte, Integer kraftMinuten, Integer cardioMinuten) { }

    public record ImportZahlen(int neu, int geaendert) { }

    private final EssenEintragRepository essen;
    private final SchritteEintragRepository schritte;
    private final LebenService leben;
    private final EinstellungService einstellungen;

    public LifestyleService(EssenEintragRepository essen, SchritteEintragRepository schritte, LebenService leben, EinstellungService einstellungen,
                            org.springframework.beans.factory.ObjectProvider<JobService> jobs) {
        this.jobs = jobs;
        this.essen = essen;
        this.schritte = schritte;
        this.leben = leben;
        this.einstellungen = einstellungen;
    }

    private final org.springframework.beans.factory.ObjectProvider<JobService> jobs;

    /**
     * Runde 9 (F2): Hinweise der Seite Arbeit für „Auf einen Blick“ (Werkstudent nach den tatsächlichen Stunden). Ob der Bereich Arbeit sichtbar
     * ist, entscheidet die Oberfläche ({@code AppBereiche.sichtbar}); ohne JobService leer.
     */
    public List<LifestyleKennzahlen.Hinweis> arbeitHinweise(Long profilId) {
        JobService j = jobs.getIfAvailable();
        return j == null ? List.of() : j.werkstudentHinweise(profilId).stream()
                .map(t -> new LifestyleKennzahlen.Hinweis(LifestyleKennzahlen.Art.ACHTUNG, Sprache.t("Arbeit", "Work"), t, Navigationsziel.ARBEIT_EINSAETZE)).toList();
    }

    /** Ein Satz für „Auf einen Blick“, nur wenn diesen Monat ein Budget überschritten ist ({@link BudgetRechnung#uebersichtSatz}). */
    public List<LifestyleKennzahlen.Hinweis> budgetHinweise(Long profilId) {
        return BudgetRechnung.uebersichtSatz(leben.budgetStand(profilId, java.time.YearMonth.from(heute())))
                .map(t -> List.of(new LifestyleKennzahlen.Hinweis(LifestyleKennzahlen.Art.ACHTUNG, Sprache.t("Finanzen", "Finances"), t, Navigationsziel.FINANZEN)))
                .orElse(List.of());
    }

    public LocalDate heute() {
        return leben.heute();
    }

    // ---------------------------------------------------------------- Ernährung

    @Transactional(readOnly = true)
    public List<Ernaehrung.Eintrag> essen(Long profilId) {
        return essen.findByStudiengangId(profilId).stream()
                .map(e -> new Ernaehrung.Eintrag(e.getId(), e.getDatum(), e.getName(), e.getKcal(), zahl(e.getEiweiss()), zahl(e.getKohlenhydrate()),
                        zahl(e.getFett())))
                .sorted(Comparator.comparing(Ernaehrung.Eintrag::datum).thenComparing(Ernaehrung.Eintrag::id)).toList();
    }

    /** @throws IllegalArgumentException bei fehlenden oder unmöglichen Werten */
    public Long essenSpeichern(Long profilId, Long id, LocalDate datum, String name, Integer kcal, Double eiweiss, Double kohlenhydrate, Double fett) {
        Ernaehrung.fehler(name, kcal).ifPresent(f -> {
            throw new IllegalArgumentException(f);
        });
        for (Double g : new Double[] {eiweiss, kohlenhydrate, fett}) {
            if (g != null && (g < 0 || g > 2000)) {
                throw new IllegalArgumentException(Sprache.t("Die Gramm liegen zwischen 0 und 2000.", "Grams must be between 0 and 2000."));
            }
        }
        if (datum == null) {
            throw new IllegalArgumentException(Sprache.t("Wähle das Datum.", "Choose the date."));
        }
        EssenEintrag e = id == null ? new EssenEintrag(profilId) : essen.findById(id).orElseThrow(() -> new IllegalArgumentException(Sprache.t("Den Eintrag gibt es nicht mehr.", "The entry no longer exists.")));
        e.setDatum(datum);
        e.setName(name.strip().length() > 200 ? name.strip().substring(0, 200) : name.strip());
        e.setKcal(kcal);
        e.setEiweiss(dezimal(eiweiss));
        e.setKohlenhydrate(dezimal(kohlenhydrate));
        e.setFett(dezimal(fett));
        return essen.save(e).getId();
    }

    /**
     * Übernimmt Gegessenes aus Dateien: Ein Tag aus Apple Health ersetzt den Apple-Eintrag desselben Tages; sonst ist ein Eintrag mit gleichem
     * Tag, Namen und Kalorien schon da und wird übersprungen.
     */
    public ImportZahlen essenImportieren(Long profilId, List<Ernaehrung.Eintrag> liste) {
        ImportZahlen z = essenUebernehmen(profilId, liste);
        leben.importMerken(profilId, "Ernährung", ImportVerlauf.zahlenText(z.neu() + z.geaendert(), 0));
        return z;
    }

    private ImportZahlen essenUebernehmen(Long profilId, List<Ernaehrung.Eintrag> liste) {
        List<EssenEintrag> vorhanden = new java.util.ArrayList<>(essen.findByStudiengangId(profilId));
        int neu = 0;
        int geaendert = 0;
        for (Ernaehrung.Eintrag e : liste) {
            if (Ernaehrung.fehler(e.name(), e.kcal()).isPresent()) {
                continue;
            }
            Optional<EssenEintrag> gleich = vorhanden.stream().filter(v -> v.getDatum().equals(e.datum()) && v.getName().equalsIgnoreCase(e.name())
                    && (ErnaehrungImport.APPLE_NAME.equals(e.name()) || v.getKcal() == e.kcal())).findFirst();
            if (gleich.isPresent()) {
                if (ErnaehrungImport.APPLE_NAME.equals(e.name()) && gleich.get().getKcal() != e.kcal()) {
                    essenSpeichern(profilId, gleich.get().getId(), e.datum(), e.name(), e.kcal(), e.eiweiss(), e.kohlenhydrate(), e.fett());
                    geaendert++;
                }
                continue;
            }
            Long id = essenSpeichern(profilId, null, e.datum(), e.name(), e.kcal(), e.eiweiss(), e.kohlenhydrate(), e.fett());
            essen.findById(id).ifPresent(vorhanden::add);
            neu++;
        }
        return new ImportZahlen(neu, geaendert);
    }

    public void essenLoeschen(Long id) {
        essen.deleteById(id);
    }

    @Transactional(readOnly = true)
    public Map.Entry<Ernaehrung.Ziel, Double> ziel(Long profilId) {
        return einstellungen.datenLesen(profilId, ZIEL).flatMap(Ernaehrung::ausText).orElse(Map.entry(Ernaehrung.Ziel.HALTEN, 0.5));
    }

    public void zielSetzen(Long profilId, Ernaehrung.Ziel ziel, double kgJeWoche) {
        if (kgJeWoche < 0 || kgJeWoche > 1.5) {
            throw new IllegalArgumentException(Sprache.t("Wähle 0 bis 1,5 kg je Woche.", "Choose 0 to 1.5 kg per week."));
        }
        einstellungen.datenSetzen(profilId, ZIEL, Ernaehrung.alsText(ziel, kgJeWoche));
    }

    /** Das Tagesziel in kcal; leer, solange Körperdaten oder Gewicht fehlen. */
    @Transactional(readOnly = true)
    public Optional<Integer> tagesziel(Long profilId) {
        Map.Entry<Ernaehrung.Ziel, Double> z = ziel(profilId);
        return koerperErgebnis(profilId).map(k -> Ernaehrung.tagesziel(k.gesamt(), z.getKey(), z.getValue()));
    }

    /** Hinweis zum Ziel (zu schnell, zu wenig) mit dem neuesten Gewicht; leer, wenn alles passt oder das Tagesziel fehlt. */
    @Transactional(readOnly = true)
    public Optional<String> zielHinweis(Long profilId) {
        Optional<Integer> t = tagesziel(profilId);
        List<LebenRechnung.Gewicht> g = leben.gewichtListe(profilId);
        if (t.isEmpty() || g.isEmpty()) {
            return Optional.empty();
        }
        Map.Entry<Ernaehrung.Ziel, Double> z = ziel(profilId);
        return Ernaehrung.zielHinweis(z.getKey(), z.getValue(), g.get(g.size() - 1).kg(), t.get());
    }

    // ---------------------------------------------------------------- Schritte

    @Transactional(readOnly = true)
    public List<SchritteZeile> schritte(Long profilId) {
        return schritte.findByStudiengangId(profilId).stream().map(s -> new SchritteZeile(s.getId(), s.getDatum(), s.getSchritte(), s.getQuelle()))
                .sorted(Comparator.comparing(SchritteZeile::datum).reversed()).toList();
    }

    @Transactional(readOnly = true)
    public List<Schritte.Tag> schritteListe(Long profilId) {
        return schritte(profilId).stream().map(s -> new Schritte.Tag(s.datum(), s.schritte())).toList();
    }

    /** Ein Tag hat höchstens einen Eintrag: Speichern für einen Tag mit Eintrag ersetzt ihn. */
    public void schritteSpeichern(Long profilId, LocalDate datum, Integer anzahl) {
        Schritte.fehler(anzahl).ifPresent(f -> {
            throw new IllegalArgumentException(f);
        });
        if (datum == null) {
            throw new IllegalArgumentException(Sprache.t("Wähle das Datum.", "Choose the date."));
        }
        setzen(profilId, datum, anzahl, HAND);
    }

    public void schritteLoeschen(Long id) {
        schritte.deleteById(id);
    }

    /** Übernimmt Tage aus Apple Health; ein Tag von Hand wird nicht überschrieben. */
    public ImportZahlen schritteImportieren(Long profilId, List<Schritte.Tag> tage) {
        ImportZahlen z = schritteUebernehmen(profilId, tage);
        leben.importMerken(profilId, "Schritte", ImportVerlauf.zahlenText(z.neu() + z.geaendert(), 0));
        return z;
    }

    /** Was ein Apple-Health-Import übernommen hat (neu oder aktualisiert), je Art. */
    public record AppleZahlen(int schritte, int essen, int gewichte, int naechte) {
        public int summe() {
            return schritte + essen + gewichte + naechte;
        }

        /** „Schritte: 30 Tage, Gewicht: 4 Werte, Schlaf: 12 Nächte, Ernährung: keine Daten“ (Ernährung zuletzt, fehlt am häufigsten) */
        public String text(AppleHealthImport.Gesamt g) {
            return "Schritte: " + teil(g.schritte().isEmpty(), schritte, " Tage") + ", Gewicht: " + teil(g.gewichte().isEmpty(), gewichte, " Werte")
                    + ", Schlaf: " + teil(g.naechte().isEmpty(), naechte, " Nächte") + ", Ernährung: " + teil(g.essen().isEmpty(), essen, " Tage");
        }

        private static String teil(boolean keineDaten, int zahl, String einheit) {
            return keineDaten ? "keine Daten" : zahl == 0 ? "nichts Neues" : zahl + einheit;
        }
    }

    /**
     * Alles aus einem Apple-Health-Export auf einmal: Schritte, Gegessenes, Gewicht und Schlaf. Fehlt eine Art im Export, bleibt sie leer (kein
     * Fehler). Doppelte erkennt jede Art selbst; ein Eintrag von Hand wird nie überschrieben.
     */
    public AppleZahlen appleHealthImportieren(Long profilId, AppleHealthImport.Gesamt g) {
        ImportZahlen s = schritteUebernehmen(profilId, g.schritte());
        ImportZahlen e = essenUebernehmen(profilId, g.essen());
        LebenService.ImportZahlen w = leben.gewichteImportieren(profilId, g.gewichte());
        LebenService.ImportZahlen n = leben.naechteImportieren(profilId, g.naechte());
        AppleZahlen z = new AppleZahlen(s.neu() + s.geaendert(), e.neu() + e.geaendert(), w.neu(), n.neu());
        leben.importMerken(profilId, "Apple Health", z.text(g));
        return z;
    }

    private ImportZahlen schritteUebernehmen(Long profilId, List<Schritte.Tag> tage) {
        Map<LocalDate, SchritteEintrag> vorhanden = new java.util.HashMap<>();
        schritte.findByStudiengangId(profilId).forEach(s -> vorhanden.put(s.getDatum(), s));
        int neu = 0;
        int geaendert = 0;
        for (Schritte.Tag t : tage) {
            if (Schritte.fehler(t.schritte()).isPresent()) {
                continue;
            }
            SchritteEintrag alt = vorhanden.get(t.datum());
            if (alt == null) {
                setzen(profilId, t.datum(), t.schritte(), APPLE);
                neu++;
            } else if (APPLE.equals(alt.getQuelle()) && alt.getSchritte() != t.schritte()) {
                alt.setSchritte(t.schritte());
                schritte.save(alt);
                geaendert++;
            }
        }
        return new ImportZahlen(neu, geaendert);
    }

    private void setzen(Long profilId, LocalDate datum, int anzahl, String quelle) {
        SchritteEintrag s = schritte.findByStudiengangId(profilId).stream().filter(e -> e.getDatum().equals(datum)).findFirst()
                .orElseGet(() -> new SchritteEintrag(profilId));
        s.setDatum(datum);
        s.setSchritte(anzahl);
        s.setQuelle(quelle);
        schritte.save(s);
    }

    // ---------------------------------------------------------------- Körper

    @Transactional(readOnly = true)
    public Masse masse(Long profilId) {
        String[] t = einstellungen.datenLesen(profilId, MASSE).orElse(";;;").split(";", -1);
        try {
            return new Masse(dbl(t[0]), dbl(t[1]), dbl(t[2]), dbl(t[3]));
        } catch (RuntimeException unlesbar) {
            return new Masse(null, null, null, null);
        }
    }

    /** @throws IllegalArgumentException bei unmöglichen Werten */
    public void masseSetzen(Long profilId, Masse m) {
        if (m.koerperfett() != null && (m.koerperfett() < 3 || m.koerperfett() > 60)) {
            throw new IllegalArgumentException(Sprache.t("Das Körperfett liegt zwischen 3 und 60 %.", "Body fat must be between 3 and 60 %."));
        }
        for (Double cm : new Double[] {m.bauchCm(), m.halsCm(), m.huefteCm()}) {
            if (cm != null && (cm < 20 || cm > 250)) {
                throw new IllegalArgumentException(Sprache.t("Die Maße liegen zwischen 20 und 250 cm.", "Measurements must be between 20 and 250 cm."));
            }
        }
        einstellungen.datenSetzen(profilId, MASSE, String.join(";", txt(m.koerperfett()), txt(m.bauchCm()), txt(m.halsCm()), txt(m.huefteCm())));
    }

    @Transactional(readOnly = true)
    public BewegungWahl bewegungWahl(Long profilId) {
        String[] t = einstellungen.datenLesen(profilId, BEWEGUNG).orElse(";;;").split(";", -1);
        try {
            return new BewegungWahl(t[0].isEmpty() ? null : KoerperRechner.Alltag.valueOf(t[0]), ganz(t[1]), ganz(t[2]), ganz(t[3]));
        } catch (RuntimeException unlesbar) {
            return new BewegungWahl(null, null, null, null);
        }
    }

    public void bewegungSetzen(Long profilId, BewegungWahl b) {
        for (Integer w : new Integer[] {b.schritte(), b.kraftMinuten(), b.cardioMinuten()}) {
            if (w != null && (w < 0 || w > Schritte.MAX)) {
                throw new IllegalArgumentException(Sprache.t("Der Wert ist zu groß.", "The value is too large."));
            }
        }
        if (b.kraftMinuten() != null && b.kraftMinuten() > 2000 || b.cardioMinuten() != null && b.cardioMinuten() > 2000) {
            throw new IllegalArgumentException(Sprache.t("Höchstens 2000 Minuten je Woche.", "At most 2000 minutes per week."));
        }
        einstellungen.datenSetzen(profilId, BEWEGUNG, String.join(";", b.alltag() == null ? "" : b.alltag().name(), txt(b.schritte()),
                txt(b.kraftMinuten()), txt(b.cardioMinuten())));
    }

    /** Der Vorschlag aus den Daten (Kraft-Tage, Läufe, Schritte der letzten Wochen). */
    @Transactional(readOnly = true)
    public KoerperRechner.Bewegung vorschlag(Long profilId) {
        BewegungWahl w = bewegungWahl(profilId);
        return KoerperRechner.vorschlag(w.alltag() == null ? KoerperRechner.Alltag.SITZEND : w.alltag(), leben.saetze(profilId),
                leben.laufListe(profilId, null), schritteListe(profilId), heute());
    }

    /** Die Bewegung, mit der gerechnet wird: gesetzte Werte, sonst der Vorschlag. */
    @Transactional(readOnly = true)
    public KoerperRechner.Bewegung bewegung(Long profilId) {
        BewegungWahl w = bewegungWahl(profilId);
        KoerperRechner.Bewegung v = vorschlag(profilId);
        return new KoerperRechner.Bewegung(v.alltag(), w.schritte() == null ? v.schritteJeTag() : w.schritte(),
                w.kraftMinuten() == null ? v.kraftMinutenJeWoche() : w.kraftMinuten(), w.cardioMinuten() == null ? v.cardioMinutenJeWoche() : w.cardioMinuten());
    }

    /** Das Ergebnis mit dem neuesten Gewicht; leer, solange Größe, Alter, Geschlecht oder Gewicht fehlen. */
    @Transactional(readOnly = true)
    public Optional<KoerperRechner.Ergebnis> koerperErgebnis(Long profilId) {
        LebenService.Koerper k = leben.koerper(profilId);
        List<LebenRechnung.Gewicht> g = leben.gewichtListe(profilId);
        if (k.groesseCm() == null || k.alter() == null || k.geschlecht() == null || g.isEmpty()) {
            return Optional.empty();
        }
        Masse m = masse(profilId);
        double kg = g.get(g.size() - 1).kg();
        return Optional.of(KoerperRechner.rechnen(new KoerperRechner.Angaben(kg, k.groesseCm(), k.alter(), k.geschlecht(), m.koerperfett(),
                m.bauchCm(), m.halsCm(), m.huefteCm()), bewegung(profilId)));
    }

    // ---------------------------------------------------------------- Übersicht

    private static final String GRENZEN = "LIFESTYLE_GRENZEN";

    /** Runde 8: Was für den Nutzer gut ist (Zahnrad „Auf einen Blick“); ohne Eintrag {@link LifestyleKennzahlen.Grenzen#STANDARD}. */
    @Transactional(readOnly = true)
    public LifestyleKennzahlen.Grenzen grenzen(Long profilId) {
        return LifestyleKennzahlen.Grenzen.ausText(einstellungen.datenLesen(profilId, GRENZEN).orElse(null));
    }

    /** Speichert die Grenzen; unmögliche Werte werden nicht gespeichert (IllegalArgumentException mit dem Grund). */
    public void grenzenSetzen(Long profilId, LifestyleKennzahlen.Grenzen g) {
        g.fehler().ifPresent(f -> {
            throw new IllegalArgumentException(f);
        });
        einstellungen.datenSetzen(profilId, GRENZEN, g.alsText());
    }

    @Transactional(readOnly = true)
    public LifestyleKennzahlen.Eingabe uebersicht(Long profilId) {
        return new LifestyleKennzahlen.Eingabe(heute(), leben.gewichtListe(profilId), leben.zielgewicht(profilId).orElse(null),
                leben.schlafListe(profilId), leben.saetze(profilId), leben.laufListe(profilId, null), leben.buchungen(profilId),
                Ernaehrung.tage(essen(profilId)), tagesziel(profilId).orElse(null), schritteListe(profilId), koerperErgebnis(profilId).orElse(null),
                leben.plaene(profilId, LebenService.KREDIT).stream().map(LebenService.PlanZeile::kredit).toList(),
                leben.plaene(profilId, LebenService.SPARPLAN).stream().map(LebenService.PlanZeile::sparplan).toList(), grenzen(profilId));
    }

    // ---------------------------------------------------------------- Hilfen

    private static Double zahl(BigDecimal b) {
        return b == null ? null : b.doubleValue();
    }

    private static BigDecimal dezimal(Double d) {
        return d == null ? null : BigDecimal.valueOf(d).setScale(1, RoundingMode.HALF_UP);
    }

    private static Double dbl(String t) {
        return t == null || t.isEmpty() ? null : Double.valueOf(t);
    }

    private static Integer ganz(String t) {
        return t == null || t.isEmpty() ? null : Integer.valueOf(t);
    }

    private static String txt(Object o) {
        return o == null ? "" : o.toString();
    }

    /** Runde 10 (4.9): Ernährungsform und Unverträglichkeiten aus den Stammdaten als eine Zeile (leer ohne Angaben). Nie in Logs. */
    @Transactional(readOnly = true)
    public java.util.Optional<String> ernaehrungText(Long profilId) {
        Stammdaten.Mehr m = leben.stammdaten(profilId).mehr();
        java.util.List<String> teile = new java.util.ArrayList<>();
        if (m.ernaehrung() != null) {
            teile.add(m.ernaehrung().toString());
        }
        if (m.unvertraeglich() != null) {
            teile.add(Sprache.t("verträgt nicht: ", "intolerant to: ") + m.unvertraeglich());
        }
        return teile.isEmpty() ? java.util.Optional.empty() : java.util.Optional.of(String.join(" · ", teile));
    }
}
