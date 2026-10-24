package de.studienplaner.service;

import de.studienplaner.model.Herkunft;
import de.studienplaner.model.ModulFeld;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Wertung;

import java.util.Map;

/**
 * Ein vorhandenes Modul, wie der Import es sieht (gelesen im Service, damit die Oberfläche nichts Träges anfasst).
 *
 * @param versuche           alle Versuche des Moduls
 * @param bestandene         davon mit Ergebnis "bestanden"
 * @param geplanteVersuche   davon im Semesterplan (mit Semester)
 * @param hatVoraussetzungen steht am Modul schon eine verbindliche Voraussetzung (Module oder Mindestpunkte)?
 */
public record ModulBestand(Long id, String kuerzel, String name, int cp, Integer regelsemester, Long bereichId, Semesterlage lage,
                           boolean nachgetragen, int versuche, int bestandene, int geplanteVersuche, boolean hatVoraussetzungen,
                           ModulInfo info, Map<ModulFeld, Herkunft> herkunft, Wertung wertung) {

    public ModulBestand {
        herkunft = Map.copyOf(herkunft);
    }
}
