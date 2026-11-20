package de.studienplaner.service;

import de.studienplaner.service.SemesterplanBewertung.Teil;
import de.studienplaner.service.SemesterplanDaten.GruppeDaten;
import de.studienplaner.service.SemesterplanDaten.ModulPlan;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.function.LongSupplier;

/**
 * Der Verteiler des Semester-Planers (rein): wählt Module und je Modul eine Übungsgruppe. Reihenfolge der Priorität: fixierte Module, Pflichtmodule
 * (Pflichtbereich und laut Studienplan fällig; mit dem Schalter immer drin), übrige Module aus Pflichtbereichen, sonstige Module, zuletzt Wahl- und
 * Freibereiche. Harte Sperre ist NUR die Überschneidung zweier Termine, bei denen der Nutzer anwesend ist; alles andere sind Warnungen
 * ({@link SemesterplanBewertung}). Mehrere Versuche mit Startwerten (Würfeln) innerhalb eines Zeitlimits; es gewinnt der Plan mit der besten
 * Bewertung. Keine Endlosschleife: höchstens {@link #VERSUCHE} Versuche, höchstens {@link #ZEITLIMIT_MS} Millisekunden.
 */
public final class SemesterplanVerteiler {

    public static final int VERSUCHE = 200;
    public static final long ZEITLIMIT_MS = 1500;

    /** Priorität eines Moduls, oben nach unten. */
    public enum Prio { PFLICHTMODUL, PFLICHTBEREICH, SONST, WAHL_FREI }

    /** Ein gewähltes Modul mit seiner Gruppe (null = Modul ohne Gruppen). */
    public record Wahl(long modulId, Integer gruppe) { }

    /**
     * @param gefunden  false = kein Plan möglich, {@code grund} sagt warum
     * @param draussen  Sätze zu Modulen, die nicht passten (Überschneidung bei Anwesenheit, keine mögliche Gruppe)
     * @param andererGefunden false = „Neu würfeln“ fand keinen anderen gültigen Plan (der beste bisherige bleibt)
     */
    public record Ergebnis(List<Wahl> wahl, List<String> draussen, int lp, int gesamt, boolean gefunden, String grund, boolean andererGefunden) {

        public String signatur() {
            return SemesterplanVerteiler.signatur(wahl);
        }
    }

    /** Der Zeitraum für Vorlesungen ohne eigene Daten (Semesterbeginn bis Ende der Vorlesungszeit). */
    public record Zeitraum(LocalDate von, LocalDate bis) { }

    private SemesterplanVerteiler() {
    }

    public static Prio prio(SemesterplanKandidat k, int semester) {
        if (k.wahlFrei()) {
            return Prio.WAHL_FREI;
        }
        if (k.pflichtbereich()) {
            return k.regelsemester() != null && k.regelsemester() <= semester ? Prio.PFLICHTMODUL : Prio.PFLICHTBEREICH;
        }
        return Prio.SONST;
    }

    /**
     * Reihenfolge der Liste in Schritt 2: oben die wählbaren, darunter die gesperrten; je nach Bereichsreihenfolge, dann Regelsemester und Name.
     */
    public static List<SemesterplanKandidat> schritt2Reihenfolge(List<SemesterplanKandidat> kandidaten) {
        return kandidaten.stream().sorted(Comparator.comparing(SemesterplanKandidat::gesperrt)
                .thenComparingInt(SemesterplanKandidat::bereichPosition)
                .thenComparing(k -> k.regelsemester() == null ? Integer.MAX_VALUE : k.regelsemester())
                .thenComparing(SemesterplanKandidat::name, String.CASE_INSENSITIVE_ORDER)).toList();
    }

    /** Ohne fremde Uhr (App): Systemzeit. */
    public static Ergebnis planen(List<SemesterplanKandidat> kandidaten, SemesterplanDaten d, List<Lehrzeit> job, Zeitraum zeitraum, long startwert,
                                  Set<String> vermeiden) {
        return planen(kandidaten, d, job, zeitraum, startwert, vermeiden, System::currentTimeMillis);
    }

    /**
     * @param kandidaten die Module aus Schritt 2 (gesperrte und abgewählte werden übersprungen)
     * @param startwert  0 = erster Vorschlag in der Reihenfolge der Bereiche; jeder andere Wert würfelt
     * @param vermeiden  Signaturen von Plänen, die „Neu würfeln“ nicht noch einmal zeigen soll
     */
    public static Ergebnis planen(List<SemesterplanKandidat> kandidaten, SemesterplanDaten d, List<Lehrzeit> job, Zeitraum zeitraum, long startwert,
                                  Set<String> vermeiden, LongSupplier uhr) {
        List<SemesterplanKandidat> pool = new ArrayList<>();
        for (SemesterplanKandidat k : kandidaten) {
            ModulPlan mp = d.modul(k.modulId()).orElse(null);
            boolean fixiert = mp != null && mp.modulFixiert && mp.gewaehlt;
            boolean imPlan = mp == null || mp.imPlan;
            boolean zuGross = d.hoechsteLp > 0 && k.lp() > d.hoechsteLp;
            if (!k.gesperrt() && (fixiert || (imPlan && !zuGross))) {
                pool.add(k);
            }
        }
        if (pool.isEmpty()) {
            return new Ergebnis(List.of(), List.of(), 0, 0, false, SemesterplanText.KEINE_MODULE, true);
        }
        long ende = uhr.getAsLong() + ZEITLIMIT_MS;
        Versuch bester = null;
        Versuch besterNeuer = null;
        for (int versuch = 0; versuch < VERSUCHE; versuch++) {
            if (versuch > 0 && uhr.getAsLong() > ende) {
                break;
            }
            boolean wuerfeln = startwert != 0 || versuch > 0;
            Random zufall = new Random(startwert * 1_000_003L + versuch);
            Versuch v = einVersuch(pool, d, job, zeitraum, wuerfeln ? zufall : null);
            if (bester == null || v.wert > bester.wert) {
                bester = v;
            }
            if (!vermeiden.contains(signatur(v.wahl)) && (besterNeuer == null || v.wert > besterNeuer.wert)) {
                besterNeuer = v;
            }
            if (!wuerfeln && vermeiden.isEmpty()) {
                break; // der erste Vorschlag ist fest: gleiche Eingaben, gleicher Plan
            }
        }
        boolean anderer = besterNeuer != null;
        Versuch gewaehlt = anderer ? besterNeuer : bester;
        if (gewaehlt.wahl.isEmpty()) {
            String grund = gewaehlt.draussen.isEmpty() ? SemesterplanText.KEIN_MODUL_PASST : String.join(" ", gewaehlt.draussen);
            return new Ergebnis(List.of(), gewaehlt.draussen, 0, 0, false, grund, anderer);
        }
        return new Ergebnis(gewaehlt.wahl, gewaehlt.draussen, gewaehlt.lp, gewaehlt.gesamt, true, null, anderer);
    }

    private record Versuch(List<Wahl> wahl, List<String> draussen, int lp, int gesamt, double wert) { }

    private static Versuch einVersuch(List<SemesterplanKandidat> pool, SemesterplanDaten d, List<Lehrzeit> job, Zeitraum zeitraum, Random zufall) {
        List<SemesterplanKandidat> reihe = new ArrayList<>(pool);
        if (zufall != null) {
            Collections.shuffle(reihe, zufall);
        }
        // stabil sortieren: fixierte zuerst, dann nach Priorität; innerhalb einer Priorität bleibt die (gewürfelte) Reihenfolge
        reihe.sort(Comparator.comparing((SemesterplanKandidat k) -> fixiert(d, k) ? 0 : 1).thenComparing(k -> prio(k, d.semester)));
        List<Wahl> wahl = new ArrayList<>();
        List<Teil> teile = new ArrayList<>();
        List<String> draussen = new ArrayList<>();
        int lp = 0;
        for (SemesterplanKandidat k : reihe) {
            ModulPlan mp = d.modulOderNeuOhneAnlegen(k.modulId());
            boolean pflicht = fixiert(d, k) || (d.pflichtImmer && prio(k, d.semester) == Prio.PFLICHTMODUL);
            if (!pflicht && (wahl.size() >= d.hoechstensModule || lp >= d.mindestLp)) {
                continue;
            }
            List<Teil> vorlesung = vorlesungTeile(mp, zeitraum);
            if (konflikt(vorlesung, teile)) {
                draussen.add(SemesterplanText.vorlesungUeberschneidet(k.name()));
                continue;
            }
            List<GruppeDaten> gruppen = moeglicheGruppen(mp);
            if (gruppen.isEmpty() && !mp.gruppen.isEmpty()) {
                draussen.add(SemesterplanText.keineMoeglicheGruppe(k.name()));
                continue;
            }
            Integer gruppe = null;
            List<Teil> gruppenTeile = List.of();
            if (!gruppen.isEmpty()) {
                double besterWert = Double.NEGATIVE_INFINITY;
                for (GruppeDaten g : gruppen) {
                    List<Teil> gt = gruppenTeile(mp, g, zeitraum);
                    if (konflikt(gt, teile) || konflikt(gt, vorlesung)) {
                        continue;
                    }
                    List<Teil> probe = new ArrayList<>(teile);
                    probe.addAll(vorlesung);
                    probe.addAll(gt);
                    double wert = SemesterplanBewertung.gesamt(SemesterplanBewertung.werte(probe, d.wuensche), d.wuensche) - 10.0 * jobTreffer(gt, job)
                            + (zufall == null ? 0 : zufall.nextDouble() * 15);
                    if (wert > besterWert) {
                        besterWert = wert;
                        gruppe = g.nummer;
                        gruppenTeile = gt;
                    }
                }
                if (gruppe == null) {
                    draussen.add(SemesterplanText.alleGruppenUeberschneiden(k.name()));
                    continue;
                }
            }
            wahl.add(new Wahl(k.modulId(), gruppe));
            teile.addAll(vorlesung);
            teile.addAll(gruppenTeile);
            lp += k.lp();
        }
        int gesamt = SemesterplanBewertung.gesamt(SemesterplanBewertung.werte(teile, d.wuensche), d.wuensche);
        double wert = gesamt - 10.0 * jobTreffer(teile, job);
        if (lp < d.mindestLp) {
            wert -= (d.mindestLp - lp) * 5.0;
        } else if (lp > d.mindestLp * 1.2) {
            wert -= lp - d.mindestLp * 1.2;
        }
        return new Versuch(wahl, draussen, lp, gesamt, wert);
    }

    private static boolean fixiert(SemesterplanDaten d, SemesterplanKandidat k) {
        return d.modul(k.modulId()).map(m -> m.modulFixiert && m.gewaehlt).orElse(false);
    }

    /** Die Gruppen, aus denen der Verteiler wählen darf: „Möglich“, nicht abgelehnt; ist die Gruppe fixiert, nur sie. */
    static List<GruppeDaten> moeglicheGruppen(ModulPlan mp) {
        if (mp.gruppeFixiert && mp.gruppe != null) {
            return mp.gruppeMitNummer(mp.gruppe).map(List::of).orElse(List.of());
        }
        return mp.gruppen.stream().filter(g -> g.moeglich && !g.abgelehnt()).toList();
    }

    /** Die Termine eines Plans (gewählte Gruppen und Vorlesungen) für Wochenplan und Bewertung. */
    public static List<Teil> teile(List<Wahl> wahl, SemesterplanDaten d, Zeitraum zeitraum) {
        List<Teil> teile = new ArrayList<>();
        for (Wahl w : wahl) {
            ModulPlan mp = d.modulOderNeuOhneAnlegen(w.modulId());
            teile.addAll(vorlesungTeile(mp, zeitraum));
            mp.gruppeMitNummer(w.gruppe()).ifPresent(g -> teile.addAll(gruppenTeile(mp, g, zeitraum)));
        }
        return teile;
    }

    static List<Teil> vorlesungTeile(ModulPlan mp, Zeitraum zeitraum) {
        List<Teil> teile = new ArrayList<>();
        for (SemesterplanDaten.ZeitDaten z : mp.vorlesung) {
            Lehrzeit l = z.lehrzeit(zeitraum.von(), zeitraum.bis());
            if (l != null) {
                teile.add(new Teil(mp.modulId, null, l, mp.anwesendVorlesung));
            }
        }
        return teile;
    }

    static List<Teil> gruppenTeile(ModulPlan mp, GruppeDaten g, Zeitraum zeitraum) {
        List<Teil> teile = new ArrayList<>();
        for (SemesterplanDaten.ZeitDaten z : g.zeiten) {
            Lehrzeit l = z.lehrzeit(zeitraum.von(), zeitraum.bis());
            if (l != null) {
                teile.add(new Teil(mp.modulId, g.nummer, l, mp.anwesendUebung));
            }
        }
        return teile;
    }

    /** Die harte Sperre: ein neuer Termin mit Anwesenheit überschneidet einen vorhandenen mit Anwesenheit. */
    public static boolean konflikt(List<Teil> neu, List<Teil> vorhanden) {
        for (Teil a : neu) {
            if (!a.anwesend()) {
                continue;
            }
            for (Teil b : vorhanden) {
                if (b.anwesend() && a.zeit().ueberschneidet(b.zeit())) {
                    return true;
                }
            }
        }
        return false;
    }

    private static int jobTreffer(List<Teil> teile, List<Lehrzeit> job) {
        int treffer = 0;
        for (Teil t : teile) {
            for (Lehrzeit j : job) {
                if (t.zeit().ueberschneidet(j)) {
                    treffer++;
                    break;
                }
            }
        }
        return treffer;
    }

    /**
     * „Abgelehnt“: die beste andere mögliche Gruppe des Moduls zum übrigen Plan (keine abgelehnte, keine Überschneidung bei Anwesenheit); leer,
     * wenn es keine gibt.
     */
    public static Optional<Integer> besteAndereGruppe(SemesterplanDaten d, long modulId, List<Wahl> wahl, List<Lehrzeit> job, Zeitraum zeitraum) {
        ModulPlan mp = d.modulOderNeuOhneAnlegen(modulId);
        List<Teil> andere = teile(wahl.stream().filter(w -> w.modulId() != modulId).toList(), d, zeitraum);
        List<Teil> vorlesung = vorlesungTeile(mp, zeitraum);
        Integer beste = null;
        double besterWert = Double.NEGATIVE_INFINITY;
        for (GruppeDaten g : mp.gruppen) {
            if (!g.moeglich || g.abgelehnt() || (mp.gruppe != null && g.nummer == mp.gruppe)) {
                continue;
            }
            List<Teil> gt = gruppenTeile(mp, g, zeitraum);
            if (konflikt(gt, andere) || konflikt(gt, vorlesung)) {
                continue;
            }
            List<Teil> probe = new ArrayList<>(andere);
            probe.addAll(vorlesung);
            probe.addAll(gt);
            double wert = SemesterplanBewertung.gesamt(SemesterplanBewertung.werte(probe, d.wuensche), d.wuensche) - 10.0 * jobTreffer(gt, job);
            if (wert > besterWert) {
                besterWert = wert;
                beste = g.nummer;
            }
        }
        return Optional.ofNullable(beste);
    }

    /** „Modul:Gruppe“ sortiert: gleiche Wahl, gleiche Signatur. */
    public static String signatur(List<Wahl> wahl) {
        return wahl.stream().map(w -> w.modulId() + ":" + w.gruppe()).sorted().reduce((a, b) -> a + "," + b).orElse("");
    }
}
