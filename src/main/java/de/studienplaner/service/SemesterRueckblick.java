package de.studienplaner.service;

import de.studienplaner.model.Versuchsergebnis;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Runde 14 (B7): die Bilanz eines abgeschlossenen Semesters für den Rückblick nach dem Erhöhen (rein). Bestandene Module und ihre LP, der Schnitt
 * der bestandenen Module des Semesters (nur über {@link Notenrechnung#gesamtnote}, mit Wertung), gelernte Zeit und Fehlversuche.
 *
 * @param schnitt     Ø Note des Semesters; null ohne benotetes bestandenes Modul
 * @param lernMinuten abgehakte Lernzeit im Halbjahr des Semesters
 */
public record SemesterRueckblick(int semester, int bestandene, int lp, BigDecimal schnitt, int lernMinuten, int fehlversuche) {

    /** Ein Versuch des Semesters mit den Angaben seines Moduls ({@code faktor} aus der Wertung). */
    public record Ergebnis(long modulId, Versuchsergebnis ergebnis, Double note, int lp, int faktor) {
    }

    public static SemesterRueckblick von(int semester, List<Ergebnis> versuche, int lernMinuten) {
        Set<Long> bestanden = new HashSet<>();
        List<Notenrechnung.Eintrag> noten = new ArrayList<>();
        int lp = 0;
        int fehl = 0;
        for (Ergebnis e : versuche) {
            if (e.ergebnis() == Versuchsergebnis.NICHT_BESTANDEN) {
                fehl++;
            } else if (e.ergebnis() == Versuchsergebnis.BESTANDEN && bestanden.add(e.modulId())) {
                lp += Math.max(0, e.lp());
                noten.add(Notenrechnung.Eintrag.von(e.note(), e.lp(), e.faktor()));
            }
        }
        return new SemesterRueckblick(semester, bestanden.size(), lp, Notenrechnung.gesamtnote(noten).orElse(null), Math.max(0, lernMinuten), fehl);
    }

    /** Gab es in dem Semester überhaupt etwas? Sonst zeigt der Dialog nur den Hinweis. */
    public boolean leer() {
        return bestandene == 0 && fehlversuche == 0 && lernMinuten == 0;
    }
}
