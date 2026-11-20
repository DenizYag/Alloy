package de.studienplaner.service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Stufe 1 des Lernplaners, die Analyse (rein: ohne JavaFX, Spring und Datenbank; die Uhr kommt als {@code heute} herein; gleiche
 * Eingabe ergibt immer denselben Plan). Nichts wird gespeichert.
 *
 * <p>Je Modul mit Prüfungstermin: Zielzeit (LP × Stunden der Ziel-Stufe, ohne Präsenzabzug, ein Eigener Lernaufwand ersetzt sie),
 * davon schon erledigt (E) und geplant (G, Übungsblätter zählen am Fristtag und belegen keinen Zeitplatz); der Rest wird verteilt:
 * Semesterphase bis zur Intensivphase (Einheiten pro Woche nach {@link Einheitenspanne}, Lerntage nach {@link Abstandsregel}), Intensivphase
 * (letzte Wochen vor der Klausur, rückwärts von der Klausur, ohne Abstandsregel, höchstens so viele Einheiten pro Modul und Tag wie eingestellt). Für alle Module
 * zusammen gelten das Tageslimit, die Höchstzahl Module pro Tag, das Lernzeitfenster abzüglich belegter Zeiten und die lernfreien
 * Wochentage. Die früheste Prüfung wird zuerst verteilt, sie bekommt also die gemeinsamen Tage. Am Prüfungstag steht keine Einheit des
 * Moduls. Module ohne Klausur (Referat usw.) werden gleichmäßig bis zum Abgabetermin verteilt, ohne Intensivphase. Es wird nie mehr
 * geplant als das Ziel braucht.
 */
public final class LernplanAnalyse {

    /** Verlängerung der Intensivphase als Gegenmaßnahme (höchstens bis {@link #MAX_INTENSIV_WOCHEN}). */
    private static final int INTENSIV_PLUS = 2;
    private static final int MAX_INTENSIV_WOCHEN = 6;
    private static final int LIMIT_PLUS = 2;
    private static final int MAX_LIMIT = 12;
    private static final int EINHEIT_LANG = 90;

    private LernplanAnalyse() {
    }

    /**
     * Ein Modul der Eingabe.
     *
     * @param pruefung      Prüfungs- bzw. Abgabetag; null = noch kein Termin
     * @param klausur       false bei Referat, Ausarbeitung usw. (leere Prüfungsform gilt als Klausur)
     * @param eigenerStunden Eigener Lernaufwand in Stunden, ersetzt die Zielzeit; null = Rechnung
     * @param ziel          Ziel-Stufe des Moduls
     * @param erledigtMin   erledigte Minuten (Lerneinheiten und Übungsblätter mit Haken)
     * @param geplantMin    offene geplante Minuten ab heute bis zur Prüfung (Lerneinheiten, Übungsblätter am Fristtag)
     */
    public record ModulEingabe(long id, String name, int lp, LocalDate pruefung, boolean klausur, Integer eigenerStunden, Lernstufe ziel,
                               int erledigtMin, int geplantMin) { }

    /**
     * Eine belegte Zeit (Kalender, Arbeitseinsatz, Klausur).
     *
     * @param wegMin Weg zur Arbeit; nur bei {@code arbeit} wichtig (davor und danach gilt max(60, Weg)), -1 = {@link #KEIN_ABSTAND}
     * @param pause  der Termin zählt als Pause zwischen zwei Modulen ({@code KalenderArt#zaehltAlsPause})
     */
    public record Belegt(LocalDate datum, LocalTime von, LocalTime bis, int wegMin, boolean arbeit, boolean pause) {
        /** Ein Termin ohne Abstand; mit Weg größer 0 ein Arbeitseinsatz. */
        public Belegt(LocalDate datum, LocalTime von, LocalTime bis, int wegMin) {
            this(datum, von, bis, wegMin, wegMin > 0, false);
        }

        public Belegt(LocalDate datum, LocalTime von, LocalTime bis) {
            this(datum, von, bis, 0);
        }

        /** Ein ganzer Tag ohne Lernen (lernfreie Zeit): braucht keinen Abstand. */
        public static Belegt ganzerTag(LocalDate datum) {
            return new Belegt(datum, LocalTime.MIN, LocalTime.of(23, 59), KEIN_ABSTAND, false, false);
        }
    }

    /** Wert von {@link Belegt#wegMin()} für Zeiten, vor und nach denen kein Abstand nötig ist. */
    public static final int KEIN_ABSTAND = -1;

    /**
     * @param fremde Lerneinheiten, die neben dem Vorschlag im Kalender stehen bleiben (von Hand, anderer Plan), mit ihrem Modul. Sie werden nie
     *               bewegt und stehen nicht im Ergebnis, zählen aber wie gelegte Einheiten: Module pro Tag, Einheiten pro Modul und Tag, Tageslimit
     *               und Pausen (30, 60, 180 Minuten). Ohne sie könnte ein Tag ein drittes Modul bekommen, das die Prüfung
     *               ({@link Verteilerregeln#abstandsverstoss}) dann als zu nah meldet.
     */
    public record Eingabe(LocalDate heute, LocalDate planStart, List<ModulEingabe> module, List<Belegt> belegt, LernOptionen optionen,
                          List<Einheit> fremde) {
        /** Ohne fremde Lerneinheiten. */
        public Eingabe(LocalDate heute, LocalDate planStart, List<ModulEingabe> module, List<Belegt> belegt, LernOptionen optionen) {
            this(heute, planStart, module, belegt, optionen, List.of());
        }
    }

    public enum Zustand { OHNE_TERMIN, OHNE_LP, AUF_KURS, LUECKE, DANGER }

    /** Das Ergebnis je Modul; alle Zeiten in Minuten. */
    public record ModulErgebnis(long id, String name, int lp, LocalDate pruefung, int wochenBisPruefung, long zielMin, int erledigtMin,
                                int geplantMin, int planbarMin, int abdeckungProzent, Lernstufenbewertung.Stufe istStufe, Zustand zustand,
                                List<String> warnungen, Map<LocalDate, Integer> tage) {
        public long gesamtMin() {
            return (long) erledigtMin + geplantMin + planbarMin;
        }
    }

    /** Eine Gegenmaßnahme mit berechneter Wirkung (Abdeckung aller Module in Prozent vorher und nachher). */
    public record Massnahme(Art art, int vorher, int nachher) {
        public enum Art { INTENSIV_VERLAENGERN, EINHEIT_LANG, TAGESLIMIT_ERHOEHEN, ZIEL_SENKEN }

        public int gewinn() {
            return nachher - vorher;
        }
    }

    /**
     * Der Kapazitätsbericht.
     *
     * @param zielMin               Zielzeit aller Module mit Termin
     * @param gesamtMin             erledigt + geplant + planbar (höchstens das Ziel je Modul)
     * @param tageAmLimit           Tage, an denen das Tageslimit ganz gebraucht wird
     * @param limitAuslastungProzent geplante Minuten im Verhältnis zum Tageslimit aller Lerntage bis zur letzten Prüfung
     * @param massnahmen            Gegenmaßnahmen mit Gewinn, der größte zuerst
     */
    public record Bericht(long zielMin, long gesamtMin, int abdeckungProzent, int tageAmLimit, int limitAuslastungProzent,
                          List<Massnahme> massnahmen) {
        public long fehltMin() {
            return Math.max(0, zielMin - gesamtMin);
        }
    }

    /**
     * @param einheiten alle Lerneinheiten des Vorschlags mit Tag und Uhrzeit (nach Tag und Beginn sortiert)
     */
    public record Ergebnis(List<ModulErgebnis> module, Bericht bericht, List<Einheit> einheiten) {
        public Ergebnis(List<ModulErgebnis> module, Bericht bericht) {
            this(module, bericht, List.of());
        }
    }

    public static Ergebnis analysiere(Eingabe eingabe) {
        Rechnung r = rechne(eingabe);
        int vorher = r.abdeckung();
        List<Massnahme> massnahmen = new ArrayList<>();
        LernOptionen o = eingabe.optionen();
        if (o.intensivWochen() < MAX_INTENSIV_WOCHEN) {
            massnahmen.add(variante(eingabe, Massnahme.Art.INTENSIV_VERLAENGERN, vorher,
                    o.mitIntensivWochen(Math.min(MAX_INTENSIV_WOCHEN, o.intensivWochen() + INTENSIV_PLUS)), null));
        }
        if (o.einheitMinuten() < EINHEIT_LANG) {
            massnahmen.add(variante(eingabe, Massnahme.Art.EINHEIT_LANG, vorher, o.mitEinheit(EINHEIT_LANG), null));
        }
        if (o.tageslimitStunden() < MAX_LIMIT) {
            massnahmen.add(variante(eingabe, Massnahme.Art.TAGESLIMIT_ERHOEHEN, vorher,
                    o.mitTageslimit(Math.min(MAX_LIMIT, o.tageslimitStunden() + LIMIT_PLUS)), null));
        }
        if (eingabe.module().stream().anyMatch(m -> m.ziel() != Lernstufe.ROOKIE)) {
            massnahmen.add(variante(eingabe, Massnahme.Art.ZIEL_SENKEN, vorher, o, m -> stufeTiefer(m)));
        }
        massnahmen.removeIf(m -> m.gewinn() <= 0);
        massnahmen.sort(Comparator.comparingInt(Massnahme::gewinn).reversed());
        return new Ergebnis(r.module(), new Bericht(r.zielMin(), r.gesamtMin(), vorher, r.tageAmLimit(), r.auslastung(), massnahmen),
                r.einheiten());
    }

    private static ModulEingabe stufeTiefer(ModulEingabe m) {
        Lernstufe tiefer = m.ziel() == Lernstufe.NERD ? Lernstufe.BOSS : Lernstufe.ROOKIE;
        return new ModulEingabe(m.id(), m.name(), m.lp(), m.pruefung(), m.klausur(), m.eigenerStunden(), tiefer, m.erledigtMin(),
                m.geplantMin());
    }

    private static Massnahme variante(Eingabe e, Massnahme.Art art, int vorher, LernOptionen optionen,
                                      java.util.function.UnaryOperator<ModulEingabe> aenderung) {
        List<ModulEingabe> module = aenderung == null ? e.module() : e.module().stream().map(aenderung).toList();
        int nachher = rechne(new Eingabe(e.heute(), e.planStart(), module, e.belegt(), optionen, e.fremde())).abdeckung();
        return new Massnahme(art, vorher, nachher);
    }

    // ------------------------------------------------------------------------------------------------ Rechnung

    private record Rechnung(List<ModulErgebnis> module, long zielMin, long gesamtMin, int tageAmLimit, int auslastung,
                            List<Einheit> einheiten) {
        int abdeckung() {
            return zielMin <= 0 ? 0 : (int) Math.min(100, Math.round(gesamtMin * 100.0 / zielMin));
        }
    }

    /** Eine gelegte Einheit: Beginn in Minuten seit Mitternacht und Dauer. */
    record Gelegt(long modulId, int start, int dauer) { }

    /** Eine Lerneinheit des Vorschlags mit Tag, Uhrzeit (Minuten seit Mitternacht) und Dauer. */
    public record Einheit(long modulId, LocalDate datum, int startMinute, int dauerMinuten) {
        public java.time.LocalTime beginn() {
            return java.time.LocalTime.of(startMinute / 60, startMinute % 60);
        }

        public java.time.LocalTime ende() {
            int ende = Math.min(startMinute + dauerMinuten, 24 * 60 - 1);
            return java.time.LocalTime.of(ende / 60, ende % 60);
        }
    }

    /** Pause zwischen zwei Einheiten desselben Moduls in Minuten. */
    static final int PAUSE_GLEICHES_MODUL = 30;
    /** Pause beim Wechsel zum 2. Modul des Tages (auch zum nächsten Modul nach einem Termin, der als Pause zählt). */
    static final int PAUSE_ZWEITES_MODUL = 60;
    /** Pause beim Wechsel zum 3. Modul des Tages. */
    static final int PAUSE_DRITTES_MODUL = 180;
    /** Mindestabstand vor und nach einem Arbeitseinsatz; ist der Weg länger, gilt der Weg. */
    static final int ARBEIT_ABSTAND = 60;

    private static int minute(LocalTime zeit) {
        return zeit.getHour() * 60 + zeit.getMinute();
    }

    /** Abstand vor und nach einer belegten Zeit: nur die Arbeit hat einen (der größere von {@link #ARBEIT_ABSTAND} und Weg). */
    private static int abstand(Belegt b) {
        return b.arbeit() ? Math.max(ARBEIT_ABSTAND, b.wegMin()) : 0;
    }

    /** Der Rang des Moduls unter den Modulen des Tages (1 = zuerst gelegt); ein neues Modul steht hinter allen. */
    static int rang(Tag tag, long modulId) {
        if (tag == null) {
            return 1;
        }
        int i = 1;
        for (long id : tag.proModul.keySet()) {
            if (id == modulId) {
                return i;
            }
            i++;
        }
        return i;
    }

    /** Der früheste Platz für eine Einheit des Moduls ohne Modul-Kontext (nur für Tests des Abstands zu Terminen). */
    static int slot(LocalDate datum, LernOptionen o, List<Belegt> belegt, Tag tag, int einheit) {
        return slot(datum, o, belegt, tag, einheit, Long.MIN_VALUE);
    }

    /**
     * Der früheste Platz für eine Einheit eines Moduls an einem Tag: im Lernzeitfenster, mit dem Arbeitsabstand zu Arbeitseinsätzen und
     * den Pausen zu schon gelegten Einheiten (gleiches Modul 30, 2. Modul 60, 3. Modul 180 Minuten; liegt dazwischen ein Termin, der
     * als Pause zählt, genügen 60). Beginn in Minuten seit Mitternacht; -1 = kein Platz.
     */
    static int slot(LocalDate datum, LernOptionen o, List<Belegt> belegt, Tag tag, int einheit, long modulId) {
        int von = o.fensterBeginn() * 60;
        int bis = o.fensterEnde() * 60;
        List<Belegt> heute = belegt.stream().filter(b -> b.datum().equals(datum)).toList();
        java.util.TreeSet<Integer> kandidaten = new java.util.TreeSet<>();
        kandidaten.add(von);
        for (Belegt b : heute) {
            kandidaten.add(minute(b.bis()) + abstand(b));
        }
        if (tag != null) {
            for (Gelegt g : tag.gelegt) {
                for (int pause : new int[]{PAUSE_GLEICHES_MODUL, PAUSE_ZWEITES_MODUL, PAUSE_DRITTES_MODUL}) {
                    kandidaten.add(g.start() + g.dauer() + pause);
                }
            }
        }
        int meinRang = rang(tag, modulId);
        for (int k : kandidaten) {
            if (k >= von && k + einheit <= bis && frei(k, einheit, modulId, meinRang, heute, tag)) {
                return k;
            }
        }
        return -1;
    }

    static boolean frei(int k, int einheit, long modulId, int meinRang, List<Belegt> heute, Tag tag) {
        int t = k + einheit;
        for (Belegt b : heute) {
            int ab = abstand(b);
            if (k < minute(b.bis()) + ab && t > minute(b.von()) - ab) {
                return false;
            }
        }
        if (tag == null) {
            return true;
        }
        for (Gelegt g : tag.gelegt) {
            int gEnde = g.start() + g.dauer();
            int pause;
            if (g.modulId() == modulId) {
                pause = PAUSE_GLEICHES_MODUL;
            } else {
                pause = Math.max(meinRang, rang(tag, g.modulId())) >= 3 ? PAUSE_DRITTES_MODUL : PAUSE_ZWEITES_MODUL;
                int von = gEnde <= k ? gEnde : t;
                int bis = gEnde <= k ? k : g.start();
                if (pause > PAUSE_ZWEITES_MODUL && heute.stream().anyMatch(b -> b.pause() && minute(b.von()) >= von && minute(b.bis()) <= bis)) {
                    pause = PAUSE_ZWEITES_MODUL;
                }
            }
            if (k < gEnde + pause && t > g.start() - pause) {
                return false;
            }
        }
        return true;
    }

    /** Belegung eines Tages durch die schon verteilten Module (die Module in der Reihenfolge, in der sie zuerst gelegt wurden). */
    static final class Tag {
        /** So viele Einträge am Anfang von {@link #gelegt} sind fremde Lerneinheiten (nicht Teil des Vorschlags). */
        int fremd;
        int fremdMinuten;
        int minuten;
        final Map<Long, Integer> proModul = new java.util.LinkedHashMap<>();
        final List<Gelegt> gelegt = new ArrayList<>();
    }

    /**
     * Die beste Verteilung für die gewählte Intensivphase oder eine kürzere (ab 2 Wochen): Die Verteilung ist ein Greedy-Verfahren,
     * bei dem sich Module Tage teilen; so kann eine längere Intensivphase im Einzelfall weniger ergeben. Die Abdeckung wächst darum
     * mit den Wochen nie ab, bei Gleichstand gilt die gewählte Dauer.
     */
    private static Rechnung rechne(Eingabe e) {
        Rechnung beste = rechneMit(e);
        for (int w = e.optionen().intensivWochen() - 1; w >= 2; w--) {
            Rechnung andere = rechneMit(new Eingabe(e.heute(), e.planStart(), e.module(), e.belegt(), e.optionen().mitIntensivWochen(w), e.fremde()));
            if (andere.abdeckung() > beste.abdeckung()) {
                beste = andere;
            }
        }
        return beste;
    }

    /**
     * Der erste Durchgang legt höchstens zwei Module pro Tag; ein drittes Modul kommt nur im zweiten Durchgang dazu, wenn das Ziel
     * sonst verfehlt wird und die Option 3 erlaubt.
     */
    private static Rechnung rechneMit(Eingabe e) {
        int erlaubt = e.optionen().maxModuleProTag();
        if (erlaubt <= 2) {
            return rechneDurchgang(e);
        }
        Rechnung zwei = rechneDurchgang(new Eingabe(e.heute(), e.planStart(), e.module(), e.belegt(), e.optionen().mitMaxModule(2), e.fremde()));
        return zwei.gesamtMin() >= zwei.zielMin() ? zwei : rechneDurchgang(e);
    }

    private static Rechnung rechneDurchgang(Eingabe e) {
        LernOptionen o = e.optionen();
        LocalDate start = e.planStart().isBefore(e.heute()) ? e.heute() : e.planStart();
        Map<LocalDate, Tag> tage = new HashMap<>();
        // Fremde Lerneinheiten liegen schon (in der Reihenfolge ihrer Uhrzeit): Sie zählen bei Modulen, Limit und Pausen, kommen aber nicht ins Ergebnis.
        e.fremde().stream().filter(f -> !f.datum().isBefore(start)).sorted(Comparator.comparing(Einheit::datum).thenComparingInt(Einheit::startMinute))
                .forEach(f -> {
                    Tag tag = tage.computeIfAbsent(f.datum(), d -> new Tag());
                    tag.gelegt.add(new Gelegt(f.modulId(), f.startMinute(), f.dauerMinuten()));
                    tag.fremd++;
                    tag.fremdMinuten += f.dauerMinuten();
                    tag.minuten += f.dauerMinuten();
                    tag.proModul.merge(f.modulId(), f.dauerMinuten(), Integer::sum);
                });
        List<ModulEingabe> sortiert = e.module().stream()
                .sorted(Comparator.comparing((ModulEingabe m) -> m.pruefung() == null ? LocalDate.MAX : m.pruefung())
                        .thenComparing(Comparator.comparingLong(LernplanAnalyse::restbedarf).reversed())
                        .thenComparingLong(ModulEingabe::id))
                .toList();
        List<ModulErgebnis> ergebnisse = new ArrayList<>();
        long summeZiel = 0;
        long summeGesamt = 0;
        LocalDate letztePruefung = null;

        for (ModulEingabe m : sortiert) {
            if (m.pruefung() == null) {
                ergebnisse.add(leer(m, Zustand.OHNE_TERMIN, List.of(LernplanText.WARN_OHNE_TERMIN)));
                continue;
            }
            if (m.lp() <= 0) {
                ergebnisse.add(leer(m, Zustand.OHNE_LP, List.of(LernplanText.warnOhneLp())));
                continue;
            }
            long ziel = Lernstufenbewertung.zielMinuten(m.lp(), m.ziel(), m.eigenerStunden());
            long rookie = Lernstufenbewertung.zielMinuten(m.lp(), Lernstufe.ROOKIE, m.eigenerStunden());
            long fehlt = Math.max(0, ziel - m.erledigtMin() - m.geplantMin());
            int einheit = o.einheitMinuten();
            int einheitenNoetig = (int) ((fehlt + einheit - 1) / einheit);

            LocalDate pruefung = m.pruefung();
            LocalDate intensivStart = m.klausur() ? maxDatum(start, pruefung.minusWeeks(o.intensivWochen())) : pruefung;
            Map<LocalDate, Integer> modulTage = new TreeMap<>();
            int platziert = 0;
            if (einheitenNoetig > 0) {
                platziert += semesterphase(m, start, intensivStart, einheitenNoetig, o, e.belegt(), tage, modulTage);
                platziert += intensivphase(m, start, intensivStart, pruefung, einheitenNoetig - platziert, o, e.belegt(), tage,
                        modulTage);
                // Reicht beides nicht, wird der Rest rückwärts über den ganzen Zeitraum bis zum Planstart aufgefüllt: eine längere
                // Intensivphase darf so nie weniger Zeit ergeben als eine kürzere (die Wochen-Obergrenze der Semesterphase gilt dort nicht).
                if (m.klausur()) {
                    platziert += intensivphase(m, start, start, pruefung, einheitenNoetig - platziert, o, e.belegt(), tage, modulTage);
                }
            }
            int planbar = platziert * einheit;
            long gesamt = (long) m.erledigtMin() + m.geplantMin() + planbar;
            boolean danger = Lernstufenbewertung.dangerZone(gesamt, (long) m.erledigtMin() + m.geplantMin(), rookie, e.heute(), pruefung);
            Zustand zustand = danger ? Zustand.DANGER : gesamt < ziel ? Zustand.LUECKE : Zustand.AUF_KURS;
            Lernstufenbewertung.Stufe ist = Lernstufenbewertung.bewerte(gesamt, m.lp());
            List<String> warnungen = new ArrayList<>();
            if (danger) {
                warnungen.add(LernplanText.DANGER_GRUND);
            } else if (zustand == Zustand.LUECKE) {
                warnungen.add(LernplanText.fehltBis(ziel - gesamt, m.eigenerStunden() == null ? m.ziel() : null));
            }
            if (ist == Lernstufenbewertung.Stufe.MEHR_ALS_NERD) {
                warnungen.add(LernplanText.MEHR_ALS_NERD);
            }
            if (m.klausur() == false) {
                warnungen.add(LernplanText.OHNE_KLAUSUR_HINWEIS);
            }
            int abdeckung = ziel <= 0 ? 0 : (int) Math.min(100, Math.round(gesamt * 100.0 / ziel));
            int wochen = (int) Math.max(0, ChronoUnit.DAYS.between(start, pruefung) / 7);
            ergebnisse.add(new ModulErgebnis(m.id(), m.name(), m.lp(), pruefung, wochen, ziel, m.erledigtMin(), m.geplantMin(), planbar,
                    abdeckung, ist, zustand, List.copyOf(warnungen), modulTage));
            summeZiel += ziel;
            summeGesamt += Math.min(ziel, gesamt);
            if (letztePruefung == null || pruefung.isAfter(letztePruefung)) {
                letztePruefung = pruefung;
            }
        }
        int amLimit = (int) tage.values().stream().filter(t -> t.minuten + einheitMin(o) > o.tageslimitMinuten()).count();
        int auslastung = 0;
        if (letztePruefung != null) {
            long lerntage = start.datesUntil(letztePruefung).filter(d -> !o.istFrei(d.getDayOfWeek())).count();
            long geplant = tage.values().stream().mapToLong(t -> t.minuten - t.fremdMinuten).sum(); // nur der Vorschlag
            auslastung = lerntage == 0 ? 0 : (int) Math.round(geplant * 100.0 / (lerntage * o.tageslimitMinuten()));
        }
        List<ModulErgebnis> nachId = new ArrayList<>(ergebnisse);
        nachId.sort(Comparator.comparingLong(ModulErgebnis::id));
        List<Einheit> einheiten = new ArrayList<>();
        tage.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(eintrag -> eintrag.getValue().gelegt.stream()
                .skip(eintrag.getValue().fremd) // fremde Lerneinheiten gehören nicht zum Vorschlag
                .sorted(Comparator.comparingInt(Gelegt::start).thenComparingLong(Gelegt::modulId))
                .forEach(g -> einheiten.add(new Einheit(g.modulId(), eintrag.getKey(), g.start(), g.dauer()))));
        return new Rechnung(List.copyOf(nachId), summeZiel, summeGesamt, amLimit, auslastung, List.copyOf(einheiten));
    }

    /** Was dem Ziel eines Moduls noch fehlt (bei gleicher Prüfung kommt das Modul mit dem größeren Rest zuerst). */
    private static long restbedarf(ModulEingabe m) {
        if (m.pruefung() == null || m.lp() <= 0) {
            return 0;
        }
        return Math.max(0, Lernstufenbewertung.zielMinuten(m.lp(), m.ziel(), m.eigenerStunden()) - m.erledigtMin() - m.geplantMin());
    }

    private static int einheitMin(LernOptionen o) {
        return o.einheitMinuten();
    }

    private static ModulErgebnis leer(ModulEingabe m, Zustand zustand, List<String> warnungen) {
        return new ModulErgebnis(m.id(), m.name(), m.lp(), m.pruefung(), 0, 0, m.erledigtMin(), m.geplantMin(), 0, 0,
                Lernstufenbewertung.Stufe.NICHT_GEPLANT, zustand, warnungen, new TreeMap<>());
    }

    private static LocalDate maxDatum(LocalDate a, LocalDate b) {
        return a.isAfter(b) ? a : b;
    }

    /** Freie Minuten des Lernzeitfensters an einem Tag, nach Abzug aller belegten Zeiten. */
    static int freieMinuten(LocalDate datum, LernOptionen o, List<Belegt> belegt) {
        int von = o.fensterBeginn() * 60;
        int bis = o.fensterEnde() * 60;
        List<int[]> teile = new ArrayList<>();
        for (Belegt b : belegt) {
            if (b.datum().equals(datum)) {
                int s = Math.max(von, b.von().getHour() * 60 + b.von().getMinute());
                int t = Math.min(bis, b.bis().getHour() * 60 + b.bis().getMinute());
                if (t > s) {
                    teile.add(new int[]{s, t});
                }
            }
        }
        teile.sort(Comparator.comparingInt(a -> a[0]));
        int belegtMin = 0;
        int ende = von;
        for (int[] teil : teile) {
            int s = Math.max(teil[0], ende);
            if (teil[1] > s) {
                belegtMin += teil[1] - s;
                ende = teil[1];
            }
        }
        return Math.max(0, bis - von - belegtMin);
    }

    /** Passt noch eine Einheit des Moduls auf diesen Tag (Limit, Fenster, Module pro Tag, Einheiten pro Modul und Tag)? */
    private static boolean passt(LocalDate datum, ModulEingabe m, LernOptionen o, List<Belegt> belegt, Map<LocalDate, Tag> tage) {
        if (o.istFrei(datum.getDayOfWeek())) {
            return false;
        }
        int einheit = o.einheitMinuten();
        Tag tag = tage.get(datum);
        int benutzt = tag == null ? 0 : tag.minuten;
        int imModul = tag == null ? 0 : tag.proModul.getOrDefault(m.id(), 0);
        int module = tag == null ? 0 : tag.proModul.size();
        if (imModul == 0 && module >= o.maxModuleProTag()) {
            return false;
        }
        if (imModul + einheit > o.einheitenProModulTag() * einheit || benutzt + einheit > o.tageslimitMinuten()) {
            return false;
        }
        return slot(datum, o, belegt, tag, einheit, m.id()) >= 0;
    }

    private static void lege(LocalDate datum, ModulEingabe m, LernOptionen o, List<Belegt> belegt, Map<LocalDate, Tag> tage,
                             Map<LocalDate, Integer> modulTage) {
        Tag tag = tage.computeIfAbsent(datum, d -> new Tag());
        tag.gelegt.add(new Gelegt(m.id(), slot(datum, o, belegt, tag, o.einheitMinuten(), m.id()), o.einheitMinuten()));
        tag.minuten += o.einheitMinuten();
        tag.proModul.merge(m.id(), o.einheitMinuten(), Integer::sum);
        modulTage.merge(datum, o.einheitMinuten(), Integer::sum);
    }

    private static final DayOfWeek[][] MUSTER = {
            {}, {DayOfWeek.WEDNESDAY}, {DayOfWeek.MONDAY, DayOfWeek.THURSDAY},
            {DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY}};

    /** Verteilt Einheiten wochenweise in [start, ende); gibt die Zahl der gelegten Einheiten zurück. */
    private static int semesterphase(ModulEingabe m, LocalDate start, LocalDate ende, int noetig, LernOptionen o, List<Belegt> belegt,
                                     Map<LocalDate, Tag> tage, Map<LocalDate, Integer> modulTage) {
        long tageAnzahl = ChronoUnit.DAYS.between(start, ende);
        if (tageAnzahl <= 0) {
            return 0;
        }
        Einheitenspanne spanne = Einheitenspanne.von(m.lp());
        double wochen = Math.max(1.0, tageAnzahl / 7.0);
        int proWoche = (int) Math.min(spanne.max(), Math.max(spanne.min(), Math.ceil(noetig / wochen)));
        int platziert = 0;
        LocalDate wochenStart = start.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        while (wochenStart.isBefore(ende) && platziert < noetig) {
            int soll = Math.min(proWoche, noetig - platziert);
            int lerntage = Math.min(soll, Abstandsregel.MAX_LERNTAGE);
            List<LocalDate> gewaehlt = besteTage(m, wochenStart, start, ende, lerntage, o, belegt, tage);
            int i = 0;
            int versuche = 0;
            int grenze = soll * gewaehlt.size();
            while (soll > 0 && !gewaehlt.isEmpty() && versuche < grenze) {
                LocalDate tag = gewaehlt.get(i % gewaehlt.size());
                i++;
                versuche++;
                if (passt(tag, m, o, belegt, tage)) {
                    lege(tag, m, o, belegt, tage, modulTage);
                    platziert++;
                    soll--;
                }
            }
            wochenStart = wochenStart.plusWeeks(1);
        }
        return platziert;
    }

    /** Wählt das Muster (verschoben um 0 bis 6 Tage) mit den meisten brauchbaren Tagen; Abstand ist durch die Muster gesichert. */
    private static List<LocalDate> besteTage(ModulEingabe m, LocalDate wochenStart, LocalDate start, LocalDate ende, int anzahl,
                                             LernOptionen o, List<Belegt> belegt, Map<LocalDate, Tag> tage) {
        List<LocalDate> beste = List.of();
        for (int verschiebung = 0; verschiebung < 7; verschiebung++) {
            List<LocalDate> kandidat = new ArrayList<>();
            for (DayOfWeek tag : MUSTER[anzahl]) {
                LocalDate datum = wochenStart.plusDays((tag.getValue() - 1L + verschiebung) % 7);
                if (!datum.isBefore(start) && datum.isBefore(ende) && passt(datum, m, o, belegt, tage)) {
                    kandidat.add(datum);
                }
            }
            // bei gleicher Zahl gewinnt das Muster mit den meisten freien Minuten
            if (kandidat.size() > beste.size() || (kandidat.size() == beste.size() && freieSumme(kandidat, o, belegt) > freieSumme(beste, o, belegt))) {
                beste = kandidat;
            }
        }
        return beste;
    }

    private static int freieSumme(List<LocalDate> tage, LernOptionen o, List<Belegt> belegt) {
        return tage.stream().mapToInt(d -> freieMinuten(d, o, belegt)).sum();
    }

    /** Füllt die Intensivphase rückwärts vom Tag vor der Prüfung bis zum Beginn der Phase. */
    private static int intensivphase(ModulEingabe m, LocalDate start, LocalDate intensivStart, LocalDate pruefung, int rest,
                                     LernOptionen o, List<Belegt> belegt, Map<LocalDate, Tag> tage,
                                     Map<LocalDate, Integer> modulTage) {
        int platziert = 0;
        for (LocalDate tag = pruefung.minusDays(1); rest > 0 && !tag.isBefore(maxDatum(start, intensivStart)); tag = tag.minusDays(1)) {
            while (rest > 0 && passt(tag, m, o, belegt, tage)) {
                lege(tag, m, o, belegt, tage, modulTage);
                rest--;
                platziert++;
            }
        }
        return platziert;
    }

    /** Alle Lerntage eines Moduls als Menge (Hilfe für Tests). */
    public static Set<LocalDate> lerntage(ModulErgebnis m) {
        return new HashSet<>(m.tage().keySet());
    }
}
