package de.studienplaner.service;

import de.studienplaner.model.KalenderArt;

/**
 * Eine Zeile der Eintragsliste; die UI zeigt nur an.
 *
 * @param eingabe die gespeicherten Werte, damit das Formular beim Bearbeiten gefüllt werden kann
 */
public record EintragZeile(
        Long id,
        String titel,
        KalenderArt art,
        String artName,
        String typName,
        Long modulId,
        String modulName,
        String zeitplanText,
        String ort,
        String wochentageText,
        String woechentlichText,
        String uhrzeitText,
        String fristText,
        String abText,
        String bisText,
        String kommentar,
        KalenderEingabe eingabe) {
}
