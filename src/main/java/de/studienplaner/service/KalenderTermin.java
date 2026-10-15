package de.studienplaner.service;

import de.studienplaner.model.KalenderArt;
import de.studienplaner.model.KalenderTyp;

import java.time.LocalDateTime;

/**
 * Ein konkreter Termin im Kalender (Ergebnis von KalenderService.termineImZeitraum).
 *
 * @param ende     null bei Folien (nur ein Verfügbar-Zeitpunkt)
 * @param hatFrist true, wenn der Termin eine Frist als Ende hat
 * @param serieId  Id des Eintrags, aus dem der Termin entstanden ist
 */
public record KalenderTermin(
        Long eintragId,
        String titel,
        KalenderArt art,
        String artName,
        KalenderTyp typ,
        String modulName,
        String ort,
        LocalDateTime start,
        LocalDateTime ende,
        boolean hatFrist,
        Long serieId,
        String zeitText) {
}
