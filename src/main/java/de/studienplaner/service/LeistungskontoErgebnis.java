package de.studienplaner.service;

import java.math.BigDecimal;
import java.util.List;

/**
 * Das ausgelesene Leistungskonto (unveränderlich). Zahlen sind null, wenn sie im Text fehlen.
 *
 * @param studiengang      erste Zeile des Textes
 * @param bereiche         in der Reihenfolge des Textes
 * @param gesamtErreichtCp Summe in der Gesamtzeile
 * @param erforderlicheCp  die Zahl der Zeile "Erforderliche ... für Abschluss"
 * @param gesamtnote       "Gleitende Gesamtnote" (nur zur Kontrolle)
 */
public record LeistungskontoErgebnis(String studiengang, List<Bereich> bereiche, BigDecimal gesamtErreichtCp,
                                     BigDecimal erforderlicheCp, BigDecimal gesamtnote, List<ImportWarnung> warnungen) {

    public LeistungskontoErgebnis {
        bereiche = List.copyOf(bereiche);
        warnungen = List.copyOf(warnungen);
    }

    /** Ein Bereich mit Mindestpunkten ("Zum Bestehen ..."), erreichten Punkten und Status der Summenzeile. */
    public record Bereich(String name, BigDecimal mindestCp, BigDecimal erreichtCp, String status, List<Modul> module,
                          int zeile) {
        public Bereich {
            module = List.copyOf(module);
        }
    }

    /** Ein Moduleintrag. cp und note stehen nur bei einem Ergebnis; ohneNote = "b" (bestanden ohne Note). */
    public record Modul(String kuerzel, String titel, boolean unvollstaendig, BigDecimal cp, BigDecimal note,
                        boolean ohneNote, String status, int zeile) {
        public boolean istBestanden() {
            return "Bestanden".equalsIgnoreCase(status);
        }

        public boolean istOffen() {
            return "Offen".equalsIgnoreCase(status);
        }
    }
}
