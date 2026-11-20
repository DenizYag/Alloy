package de.studienplaner.service;

import de.studienplaner.service.LernplanAnalyse.Belegt;
import de.studienplaner.service.LernplanAnalyse.Einheit;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;

/**
 * "Neu mischen" im Wochenplan (reine Klasse, kein Spring, kein JavaFX): Die Lerneinheiten eines Vorschlags kommen mit einem Zufall (Startwert) auf andere
 * Tage <b>derselben Woche</b> (Montag bis Sonntag, ab Planstart), die Anzahl je Modul und die Dauer bleiben, die Stunden jeder Woche auch. Jede neue Lage hält alle Regeln der {@link Verteilerregeln} (Lernzeit, lernfreie Tage, Arbeitsabstand,
 * Pausen, Module und Einheiten pro Tag, Tageslimit) und liegt vor der Prüfung ihres Moduls. Feste Einheiten (zum Beispiel Material-Stücke mit ihrem
 * Fenster) bleiben liegen. Gleicher Startwert gibt dieselbe Verteilung.
 */
public final class LernplanMischer {

    /** Wie oft ein Startwert abgewandelt wird, bis alle Einheiten ohne Regelverstoß liegen. */
    static final int VERSUCHE = 12;

    private LernplanMischer() {
    }

    /**
     * Mischt die beweglichen Einheiten.
     *
     * @param einheiten alle Einheiten des Vorschlags
     * @param fest      Einheiten, die nicht bewegt werden (kommen in {@code einheiten} vor)
     * @param pruefung  der Prüfungstag je Modul (fehlt er, gilt der letzte Tag des Vorschlags als Grenze)
     * @param ab        der erste mögliche Tag (heute oder Planstart)
     * @return die gemischte Liste, oder leer, wenn keine andere Verteilung möglich ist (jede Einheit hat dann denselben Tag wie vorher oder ein Platz fehlt)
     */
    public static Optional<List<Einheit>> mische(LernOptionen o, List<Belegt> belegt, List<Einheit> einheiten, Set<Einheit> fest,
                                                 Map<Long, LocalDate> pruefung, LocalDate ab, long startwert) {
        return mische(o, belegt, einheiten, fest, pruefung, ab, startwert, List.of());
    }

    /**
     * Wie oben; {@code fremde} sind Lerneinheiten, die neben dem Vorschlag im Kalender stehen bleiben (von Hand, anderer Plan). Sie werden nie
     * bewegt und stehen nicht im Ergebnis, zählen aber bei jeder Platzsuche wie gelegte Einheiten (Module pro Tag, Limit, Pausen).
     */
    public static Optional<List<Einheit>> mische(LernOptionen o, List<Belegt> belegt, List<Einheit> einheiten, Set<Einheit> fest,
                                                 Map<Long, LocalDate> pruefung, LocalDate ab, long startwert, List<Einheit> fremde) {
        List<Einheit> beweglich = new ArrayList<>(einheiten.stream().filter(e -> !fest.contains(e)).toList());
        if (beweglich.isEmpty()) {
            return Optional.empty();
        }
        LocalDate letzter = einheiten.stream().map(Einheit::datum).max(LocalDate::compareTo).orElse(ab);
        for (int versuch = 0; versuch < VERSUCHE; versuch++) {
            Random zufall = new Random(startwert + 7919L * versuch);
            List<Einheit> reihenfolge = new ArrayList<>(beweglich);
            Collections.shuffle(reihenfolge, zufall);
            List<Einheit> ergebnis = new ArrayList<>(einheiten.stream().filter(fest::contains).toList());
            boolean alleGesetzt = true;
            for (Einheit alt : reihenfolge) {
                LocalDate bis = pruefung.containsKey(alt.modulId()) && pruefung.get(alt.modulId()) != null ? pruefung.get(alt.modulId()).minusDays(1) : letzter;
                List<LocalDate> tage = new ArrayList<>(wochentage(alt.datum(), ab, bis));
                Collections.shuffle(tage, zufall);
                Optional<Einheit> platz = Optional.empty();
                for (LocalDate tag : tage) {
                    List<Einheit> andere = ergebnis;
                    if (!fremde.isEmpty()) {
                        andere = new ArrayList<>(ergebnis);
                        andere.addAll(fremde);
                    }
                    platz = Verteilerregeln.ersterPlatz(o, belegt, andere, alt.modulId(), alt.dauerMinuten(), tag, tag, false);
                    if (platz.isPresent()) {
                        break;
                    }
                }
                if (platz.isEmpty()) {
                    alleGesetzt = false;
                    break;
                }
                ergebnis.add(platz.get());
            }
            if (alleGesetzt && andereTage(einheiten, ergebnis)) {
                return Optional.of(ergebnis);
            }
        }
        return Optional.empty();
    }

    /**
     * Die Tage, auf die eine Einheit wechseln darf: nur die ihrer eigenen Woche (Montag bis Sonntag), nicht vor {@code ab} (Planstart) und nicht nach {@code bis}.
     * So bleiben die Stunden jeder Woche gleich und nichts wandert in eine andere Woche. Liegt kein Tag der Woche im Bereich, bleibt der eigene Tag.
     */
    static List<LocalDate> wochentage(LocalDate datum, LocalDate ab, LocalDate bis) {
        LocalDate montag = datum.minusDays(datum.getDayOfWeek().getValue() - 1L);
        LocalDate von = montag.isBefore(ab) ? ab : montag;
        LocalDate letzter = montag.plusDays(6).isAfter(bis) ? bis : montag.plusDays(6);
        List<LocalDate> tage = von.isAfter(letzter) ? List.of() : von.datesUntil(letzter.plusDays(1)).toList();
        return tage.isEmpty() ? List.of(datum) : tage;
    }

    /** Hat sich mindestens ein Teil der Einheiten auf einen anderen Tag verlegt (verglichen wird je Modul und Tag die Zahl der Einheiten)? */
    static boolean andereTage(List<Einheit> vorher, List<Einheit> nachher) {
        return !zaehle(vorher).equals(zaehle(nachher));
    }

    private static Map<String, Integer> zaehle(List<Einheit> einheiten) {
        Map<String, Integer> karte = new HashMap<>();
        einheiten.forEach(e -> karte.merge(e.modulId() + "|" + e.datum(), 1, Integer::sum));
        return karte;
    }
}
