package de.studienplaner.service;

import de.studienplaner.service.LernplanAnalyse.Einheit;
import de.studienplaner.service.LernplanAnalyse.ModulErgebnis;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Die Tabelle "Dein Plan" in Schritt 3 (rein): je Modul im Plan die Zahl der Einheiten, die Stunden und ob eine Intensivphase vorkommt,
 * dazu die Summe. Die Zahlen sind genau die des Wochenplans (dieselben Einheiten der Analyse). "Intensivphase Ja" gilt, wenn das Modul
 * eine Klausur hat und der Plan in den letzten Wochen vor der Prüfung (Option) Einheiten hat; das Datum ist der Beginn dieser Phase, nie
 * vor dem Planstart (liegt die Prüfung nah am Planstart, ist der ganze Plan intensiv).
 */
public record LernplanUebersicht(List<Zeile> zeilen, int einheiten, int minuten) {

    /** @param intensivAb Beginn der Intensivphase; null = keine */
    public record Zeile(String modul, int einheiten, int minuten, LocalDate intensivAb) {
    }

    public static LernplanUebersicht von(LernplanAnalyse.Ergebnis ergebnis, Map<Long, Boolean> klausur, LernOptionen optionen,
                                         LocalDate planStart) {
        List<Zeile> zeilen = new ArrayList<>();
        int summeEinheiten = 0;
        int summeMinuten = 0;
        for (ModulErgebnis m : ergebnis.module()) {
            if (LernplanStatus.von(m) == null) {
                continue;
            }
            List<Einheit> seine = ergebnis.einheiten().stream().filter(e -> e.modulId() == m.id()).toList();
            int minuten = seine.stream().mapToInt(Einheit::dauerMinuten).sum();
            LocalDate ab = null;
            if (klausur.getOrDefault(m.id(), true) && m.pruefung() != null) {
                LocalDate phase = m.pruefung().minusWeeks(optionen.intensivWochen());
                LocalDate beginn = phase.isBefore(planStart) ? planStart : phase;
                if (seine.stream().anyMatch(e -> !e.datum().isBefore(beginn))) {
                    ab = beginn;
                }
            }
            zeilen.add(new Zeile(m.name(), seine.size(), minuten, ab));
            summeEinheiten += seine.size();
            summeMinuten += minuten;
        }
        return new LernplanUebersicht(List.copyOf(zeilen), summeEinheiten, summeMinuten);
    }
}
