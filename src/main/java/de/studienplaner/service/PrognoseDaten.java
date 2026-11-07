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
 * @param hinweise     kurze Hinweise (Startwert, Master)
 * @param fehlendeCp   CP, die noch nicht als Module angelegt sind (0 = nichts fehlt)
 * @param aktuellesSemester das aktuelle Fachsemester aus dem Planer
 * @param semesterName Kalenderhalbjahr dazu, z. B. "S3 WiSe 26/27"
 * @param wunschNote   die Wunschnote des Profils als Notenstufe (Startwert der Zielnote); null, wenn leer oder auf keiner Stufe
 */
public record PrognoseDaten(
        List<Notenrechnung.Eintrag> bestanden,
        List<OffenesModul> offen,
        int lpNormal,
        int lpVierfach,
        int lpOhne,
        List<String> hinweise,
        int fehlendeCp,
        int aktuellesSemester,
        String semesterName,
        java.math.BigDecimal wunschNote
) {
    /** Ohne Wunschnote (Tests und Rechnungen, die sie nicht brauchen). */
    public PrognoseDaten(List<Notenrechnung.Eintrag> bestanden, List<OffenesModul> offen, int lpNormal, int lpVierfach, int lpOhne,
                         List<String> hinweise, int fehlendeCp, int aktuellesSemester, String semesterName) {
        this(bestanden, offen, lpNormal, lpVierfach, lpOhne, hinweise, fehlendeCp, aktuellesSemester, semesterName, null);
    }

    /** Ein offenes Modul für die Tabelle "Was wäre wenn". */
    public record OffenesModul(Long id, String name, int cp, int faktor, Integer regelsemester, Wertung wertung,
                         List<Integer> semester) {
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
