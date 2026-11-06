package de.studienplaner.service;

/**
 * Die Spalte (das Feld), die eine Warnung verursacht. Die Tabellen markieren genau diese Zelle der Zeile.
 * <p>
 * Zuordnung Warnung → Feld:
 * <ul>
 *   <li>Fall 1 "Semester ist vorbei, aber noch kein Ergebnis" → ERGEBNIS (das Ergebnis fehlt, nicht das Semester)</li>
 *   <li>Fall 2 "Ergebnis eingetragen, Semester hat noch nicht begonnen" → SEMESTER</li>
 *   <li>Fall 5 "geplant, aber späteres Semester hat schon ein Ergebnis" → ERGEBNIS</li>
 *   <li>Fall 6 "Modul wurde schon bestanden, Versuch nicht nötig" → VERSUCH</li>
 *   <li>Fall 4 "Alle Versuche verbraucht, Härtefallantrag" → VERSUCH</li>
 *   <li>Fall 7 "Termin vorbei, aber kein Ergebnis" → ERGEBNIS</li>
 *   <li>Fall 8 "Datum nicht in der Prüfungsphase" → DATUM</li>
 *   <li>"Keine Uhrzeit eingetragen" → UHRZEIT</li>
 *   <li>Pflichtbereich "erst x von y CP als Module angelegt" → CP</li>
 *   <li>"Voraussetzung fehlt: A und (B oder C)" bei einem eingeplanten Versuch → MODUL (Spalte "Modul")</li>
 *   <li>Arbeitstermin "Keine Uhrzeit, Stunden fehlen." → UHRZEIT, "Termin liegt außerhalb der Beschäftigung." → DATUM</li>
 *   <li>Job "Es gibt Termine vor dem Beginn" → SEIT, "Es gibt Termine nach dem Ende" → BIS</li>
 *   <li>Arbeitseinsatz "Keinem Job-Profil zugeordnet." → TAETIGKEIT</li>
 *   <li>Stundenkonto "Kein Einsatz und keine Buchung in diesem Monat." → IST</li>
 *   <li>Erinnerung bei einem offenen Lohn-Einsatz aus einem Vormonat ("Noch nicht abgeschickt." …) → STATUS</li>
 * </ul>
 * In Tabellen ohne eine eigene Spalte für das Feld (z. B. SEMESTER in der Klausurübersicht) wird die nächstpassende
 * Spalte markiert (Termin).
 */
public enum WarnFeld {
    SEMESTER, TERMIN, ERGEBNIS, VERSUCH, DATUM, UHRZEIT, CP, SEIT, BIS, TAETIGKEIT, IST, STATUS, MODUL
}
