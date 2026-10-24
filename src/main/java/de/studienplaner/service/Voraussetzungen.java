package de.studienplaner.service;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Reine Regeln (ohne JavaFX und Datenbank) für verbindliche Voraussetzungen: Innerhalb einer Gruppe gilt ODER, zwischen den
 * Gruppen UND, zusätzlich optional "mindestens X CP bestanden". Beispiele: IGMO = [SE1] UND [IKON]; WI-BA = [Seminar ODER WI 5]
 * UND mindestens 120 CP. Selbstverweis, doppelte Ziele, fremde Module und eine unmögliche CP-Schwelle werden abgelehnt;
 * Kreise (A braucht B, B braucht A) sind erlaubt und werden nur gemeldet ({@link #bildetKreis}).
 */
public final class Voraussetzungen {

    public static final int MAX_CP = 1000;

    /** Eine Gruppe mit den Ids ihrer Zielmodule (ODER). */
    public record Gruppe(List<Long> zielIds) { }

    /**
     * Ein unerfüllter Teil: entweder eine Gruppe (zielIds, keines davon erfüllt) oder die CP-Schwelle (mindestCp, bisher
     * erreichteCp; zielIds leer).
     */
    public record Teil(List<Long> zielIds, Integer mindestCp, Integer erreichteCp) {
        public boolean istSchwelle() {
            return mindestCp != null;
        }
    }

    /**
     * Der Stand des Planers, gegen den die Voraussetzungen geprüft werden.
     *
     * @param bestanden            Ids der bestandenen Module
     * @param fruehesteEinplanung  je Modul das kleinste Semester eines eingeplanten (noch nicht bestandenen) Versuchs
     * @param modulCp              die CP (bzw. LP) je Modul
     * @param erreichteCp          Startwert des Profils plus CP aller bestandenen Module
     */
    public record Planerstand(Set<Long> bestanden, Map<Long, Integer> fruehesteEinplanung, Map<Long, Integer> modulCp,
                              int erreichteCp) { }

    private Voraussetzungen() {
    }

    /** Ohne Gruppen: leere Liste; leere Gruppen fallen weg (sie verlangen nichts). */
    public static List<List<Long>> bereinigt(List<List<Long>> gruppen) {
        List<List<Long>> ergebnis = new ArrayList<>();
        if (gruppen != null) {
            for (List<Long> gruppe : gruppen) {
                if (gruppe != null && !gruppe.isEmpty()) {
                    ergebnis.add(List.copyOf(gruppe));
                }
            }
        }
        return ergebnis;
    }

    /**
     * Prüft die (bereinigten) Eingaben.
     *
     * @param modulId       das Modul selbst (null beim Anlegen)
     * @param profilModule  die Ids aller Module des Profils
     * @throws IllegalArgumentException mit deutscher Meldung
     */
    public static void pruefen(Long modulId, List<List<Long>> gruppen, Integer mindestCp, Set<Long> profilModule) {
        Set<Long> gesehen = new HashSet<>();
        for (List<Long> gruppe : gruppen) {
            for (Long ziel : gruppe) {
                if (modulId != null && modulId.equals(ziel)) {
                    throw new IllegalArgumentException(VoraussetzungText.SELBSTVERWEIS);
                }
                if (!profilModule.contains(ziel)) {
                    throw new IllegalArgumentException(VoraussetzungText.FREMDES_PROFIL);
                }
                if (!gesehen.add(ziel)) {
                    throw new IllegalArgumentException(VoraussetzungText.DOPPELT);
                }
            }
        }
        if (mindestCp != null && (mindestCp < 1 || mindestCp > MAX_CP)) {
            throw new IllegalArgumentException(VoraussetzungText.schwelleBereich());
        }
    }

    /**
     * Würde dieses Modul mit den neuen Zielen einen Kreis bilden (ein Ziel braucht über beliebig viele Schritte wieder dieses
     * Modul)? Nur zur Meldung, nie zum Ablehnen.
     *
     * @param ziele für jedes Modul die Ids seiner Zielmodule (alle Gruppen zusammen), ohne die neuen Ziele von {@code modulId}
     */
    public static boolean bildetKreis(Long modulId, Collection<Long> neueZiele, Map<Long, Set<Long>> ziele) {
        if (modulId == null) {
            return false; // ein noch nicht gespeichertes Modul kann niemandes Ziel sein
        }
        Set<Long> besucht = new HashSet<>();
        Deque<Long> offen = new ArrayDeque<>(neueZiele);
        while (!offen.isEmpty()) {
            Long aktuell = offen.pop();
            if (modulId.equals(aktuell)) {
                return true;
            }
            if (besucht.add(aktuell)) {
                offen.addAll(ziele.getOrDefault(aktuell, Set.of()));
            }
        }
        return false;
    }

    /**
     * Die unerfüllten Teile beim Einplanen in {@code zielSemester}: Ein Zielmodul gilt als erfüllt, wenn es bestanden ist ODER in
     * einem STRENG früheren Semester eingeplant ist (dasselbe oder ein späteres Semester zählt nicht). Die CP-Schwelle zählt die
     * erreichten CP (Startwert plus bestandene) plus die CP der in früheren Semestern eingeplanten Module.
     */
    public static List<Teil> fehlend(List<Gruppe> gruppen, Integer mindestCp, Planerstand stand, int zielSemester) {
        Set<Long> erfuellt = new HashSet<>(stand.bestanden());
        int cp = stand.erreichteCp();
        for (Map.Entry<Long, Integer> eintrag : stand.fruehesteEinplanung().entrySet()) {
            if (eintrag.getValue() < zielSemester && !stand.bestanden().contains(eintrag.getKey())) {
                erfuellt.add(eintrag.getKey());
                cp += stand.modulCp().getOrDefault(eintrag.getKey(), 0);
            }
        }
        return fehlend(gruppen, mindestCp, erfuellt, cp);
    }

    /**
     * Die unerfüllten Teile. Eine Gruppe ist erfüllt, wenn EIN Zielmodul erfüllt ist (ODER); eine leere Gruppe verlangt nichts.
     * Die Schwelle ist erfüllt, wenn die erreichten CP mindestens so groß sind.
     *
     * @param erfuelltIds  die Ids der erfüllten Zielmodule
     * @param erreichteCp  die bisher erreichten CP
     */
    public static List<Teil> fehlend(List<Gruppe> gruppen, Integer mindestCp, Set<Long> erfuelltIds, int erreichteCp) {
        List<Teil> fehlt = new ArrayList<>();
        for (Gruppe gruppe : gruppen) {
            if (!gruppe.zielIds().isEmpty() && gruppe.zielIds().stream().noneMatch(erfuelltIds::contains)) {
                fehlt.add(new Teil(gruppe.zielIds(), null, null));
            }
        }
        if (mindestCp != null && erreichteCp < mindestCp) {
            fehlt.add(new Teil(List.of(), mindestCp, erreichteCp));
        }
        return fehlt;
    }
}
