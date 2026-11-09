package de.studienplaner.service;

import de.studienplaner.model.Versuchsergebnis;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Erkennt doppelte Versuche (reine Klasse, kein Spring, kein JavaFX): Zwei Versuche desselben Moduls mit demselben Datum, demselben Termin
 * (1. oder 2.) und gleicher oder unbekannter Uhrzeit, aber in verschiedenen Semestern, sind sehr wahrscheinlich derselbe Versuch, zweimal
 * eingetragen. Gelöscht wird nie automatisch: Die Klasse liefert nur Paare (behalten, doppelt) für die Vorschau.
 * <ul>
 *   <li>Behalten wird der Versuch mit Ergebnis, dann der im Semester des Datums, dann der ältere.</li>
 *   <li>Löschbar ist der Doppelte nur, wenn er nichts Eigenes trägt (geplant, ohne Note) oder genau dasselbe Ergebnis und dieselbe Note
 *       hat wie der behaltene; weichen die Ergebnisse ab, bleibt er stehen und der Nutzer prüft selbst.</li>
 * </ul>
 */
public final class DoppelteVersuche {

    private DoppelteVersuche() {
    }

    /** Die Angaben eines Versuchs, die für den Vergleich nötig sind ({@code datumSemester}: das Semester, in dem das Datum liegt; darf null sein). */
    public record Eintrag(Long id, Long modulId, String modul, Integer semester, LocalDate datum, LocalTime uhrzeit, int termin,
                          Versuchsergebnis ergebnis, Double note, Integer datumSemester) {
    }

    /** Ein Paar: {@code behalten} bleibt, {@code doppelt} ist der mutmaßliche Doppelte; {@code loeschbar} = darf auf Wunsch gelöscht werden. */
    public record Paar(Eintrag behalten, Eintrag doppelt, boolean loeschbar) {
    }

    public static List<Paar> finden(List<Eintrag> alle) {
        Map<String, List<Eintrag>> gruppen = new LinkedHashMap<>();
        for (Eintrag e : alle) {
            if (e.datum() != null && e.semester() != null) {
                gruppen.computeIfAbsent(e.modulId() + "|" + e.datum(), k -> new ArrayList<>()).add(e);
            }
        }
        List<Paar> paare = new ArrayList<>();
        for (List<Eintrag> gruppe : gruppen.values()) {
            List<Eintrag> geordnet = new ArrayList<>(gruppe);
            geordnet.sort(RANG);
            Set<Eintrag> vergeben = new HashSet<>();
            for (Eintrag behalten : geordnet) {
                if (vergeben.contains(behalten)) {
                    continue;
                }
                for (Eintrag kandidat : geordnet) {
                    if (kandidat != behalten && !vergeben.contains(kandidat) && gleich(behalten, kandidat)) {
                        vergeben.add(kandidat);
                        paare.add(new Paar(behalten, kandidat, loeschbar(behalten, kandidat)));
                    }
                }
            }
        }
        return paare;
    }

    /** Derselbe Versuch: gleicher Termin, gleiche oder unbekannte Uhrzeit, anderes Semester. */
    private static boolean gleich(Eintrag a, Eintrag b) {
        return a.termin() == b.termin() && !a.semester().equals(b.semester())
                && (a.uhrzeit() == null || b.uhrzeit() == null || a.uhrzeit().equals(b.uhrzeit()));
    }

    private static boolean loeschbar(Eintrag behalten, Eintrag doppelt) {
        boolean nichtsEigenes = doppelt.ergebnis() == Versuchsergebnis.GEPLANT && doppelt.note() == null;
        boolean dasselbe = doppelt.ergebnis() == behalten.ergebnis() && Objects.equals(doppelt.note(), behalten.note());
        return nichtsEigenes || dasselbe;
    }

    private static final Comparator<Eintrag> RANG = Comparator
            .comparing((Eintrag e) -> e.ergebnis() == Versuchsergebnis.GEPLANT ? 1 : 0)
            .thenComparing(e -> e.semester().equals(e.datumSemester()) ? 0 : 1)
            .thenComparing(Eintrag::id, Comparator.nullsLast(Comparator.<Long>naturalOrder()));
}
