package de.studienplaner.service;

import de.studienplaner.model.Herkunft;
import de.studienplaner.model.ModulFeld;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Wertung;

import java.util.Map;

/**
 * Alle Eingaben für ein neues oder geändertes Modul an einer Stelle (statt immer längerer Parameterlisten).
 *
 * @param regelsemester  Semester laut Studienplan, darf null sein (wird nicht angezeigt, nur gespeichert)
 * @param modulbereichId darf null sein
 * @param note           nur bei {@code nachgetragen} (null = "B")
 * @param kommentar      nur bei {@code nachgetragen}
 * @param wertung        null = wie der Bereich
 * @param info           die weiteren Angaben; null = beim Anlegen nichts, beim Ändern unverändert
 * @param herkunft       Herkunft für Felder, die ein Import oder die App vorschlägt (null = alles, was sich ändert, ist
 *                       MANUELL); Felder, die sich nicht ändern, behalten ihre Herkunft
 * @param voraussetzungen die verbindlichen Voraussetzungen; null = beim Anlegen keine, beim Ändern unverändert
 */
public record ModulEingabe(
        String name,
        int creditPoints,
        Integer regelsemester,
        Long modulbereichId,
        Semesterlage semesterTyp,
        boolean nachgetragen,
        Double note,
        String kommentar,
        Wertung wertung,
        ModulInfo info,
        Map<ModulFeld, Herkunft> herkunft,
        VoraussetzungenEingabe voraussetzungen) {

    /** Ohne Voraussetzungen (beim Anlegen keine, beim Ändern unverändert). */
    public ModulEingabe(String name, int creditPoints, Integer regelsemester, Long modulbereichId, Semesterlage semesterTyp,
                        boolean nachgetragen, Double note, String kommentar, Wertung wertung, ModulInfo info,
                        Map<ModulFeld, Herkunft> herkunft) {
        this(name, creditPoints, regelsemester, modulbereichId, semesterTyp, nachgetragen, note, kommentar, wertung, info,
                herkunft, null);
    }
}
