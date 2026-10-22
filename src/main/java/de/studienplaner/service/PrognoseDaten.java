package de.studienplaner.service;

import de.studienplaner.model.Wertung;

import java.util.List;

/**
 * Alles, was die Seite Prognose zum Rechnen und Anzeigen braucht (fertig vom PrognoseService).
 *
 * @param bestanden    die bestandenen Module mit LP, Note und Faktor
 * @param offen        die noch nicht bestandenen Module mit Faktor größer 0 (der "Rest")
 * @param lpNormal     LP der angelegten Module, die normal zählen
 * @param lpVierfach   LP der angelegten Module, die vierfach zählen
 * @param lpOhne       LP der angelegten Module, die nicht zählen
 * @param hinweise     kurze Hinweise (Wertung nicht gesetzt, fehlende CP, Startwert, Master)
 * @param ohneWertungNamen Namen der Module, bei denen weder Modul noch Bereich eine Wertung haben
 */
public record PrognoseDaten(
        List<Notenrechnung.Eintrag> bestanden,
        List<OffenesModul> offen,
        int lpNormal,
        int lpVierfach,
        int lpOhne,
        List<String> hinweise,
        List<String> ohneWertungNamen
) {
    /** Ein offenes Modul für die Tabelle "Was wäre wenn". */
    public record OffenesModul(Long id, String name, int cp, int faktor, Integer regelsemester, boolean wertungGesetzt,
                         Wertung wertung) {
    }

    /** Anzahl der Module, die in die Gesamtnote eingehen (mit Note und Gewicht). */
    public int moduleMitNote() {
        return (int) bestanden.stream().filter(Notenrechnung.Eintrag::zaehlt).count();
    }

    /** CP dieser Module. */
    public int lpMitNote() {
        return bestanden.stream().filter(Notenrechnung.Eintrag::zaehlt).mapToInt(Notenrechnung.Eintrag::lp).sum();
    }

    /** Die offenen Module als Einträge ohne Note (für den Zielrechner). */
    public List<Notenrechnung.Eintrag> offeneEintraege() {
        return offen.stream().map(m -> new Notenrechnung.Eintrag(null, m.cp(), m.faktor())).toList();
    }
}
