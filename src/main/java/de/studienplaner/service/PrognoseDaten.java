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
 * @param offeneLp     P2: offene LP des Profils ({@link OffeneLp}), Obergrenze des Restgewichts im Zielrechner; null = ohne Grenze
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
        java.math.BigDecimal wunschNote,
        Integer offeneLp
) {
    /** Ohne Wunschnote und ohne Grenze (Tests und Rechnungen, die sie nicht brauchen). */
    public PrognoseDaten(List<Notenrechnung.Eintrag> bestanden, List<OffenesModul> offen, int lpNormal, int lpVierfach, int lpOhne,
                         List<String> hinweise, int fehlendeCp, int aktuellesSemester, String semesterName) {
        this(bestanden, offen, lpNormal, lpVierfach, lpOhne, hinweise, fehlendeCp, aktuellesSemester, semesterName, null, null);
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

    /**
     * Die offenen Module als Einträge ohne Note (für den Zielrechner), in der Reihenfolge der Tabelle. P2: zusammen höchstens
     * {@code offeneLp} LP, damit überzählige Wahlpflicht das Restgewicht nicht aufbläht.
     */
    public List<Notenrechnung.Eintrag> offeneEintraege() {
        // shortcut: gekappt wird in Tabellenreihenfolge (Regelsemester, Name); eine Wahl, welche Module zählen, gibt es nicht.
        int rest = offeneLp == null ? Integer.MAX_VALUE : offeneLp;
        List<Notenrechnung.Eintrag> liste = new java.util.ArrayList<>();
        for (OffenesModul m : offen) {
            int lp = Math.min(m.cp(), rest);
            if (lp <= 0) {
                break;
            }
            liste.add(new Notenrechnung.Eintrag(null, lp, m.faktor()));
            rest -= lp;
        }
        return liste;
    }
}
