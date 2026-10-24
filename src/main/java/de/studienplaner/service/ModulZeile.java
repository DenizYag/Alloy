package de.studienplaner.service;

import de.studienplaner.model.ModulStatus;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Wertung;

import java.util.List;

/**
 * Ein Modul, so wie die Oberfläche es braucht: nur einfache Werte, keine Entity.
 * <p>
 * Der ModulService füllt diesen record INNERHALB seiner Transaktion. Danach braucht
 * die UI nichts mehr nachzuladen und kann keine LazyInitializationException auslösen.
 * Auch der Text zu den Versuchen ist schon fertig: Die UI zeigt ihn nur an.
 *
 * @param regelsemester Semester laut Studienplan, null wenn keine Angabe
 * @param geplanteSemester alle Semester mit einem GEPLANTEN Versuch, aufsteigend; leer = nicht eingeplant.
 *                         Ein Modul kann in mehreren verschiedenen Semestern eingeplant sein (R1).
 * @param bereichId     Id des Modulbereichs, null wenn das Modul keinem Bereich zugeordnet ist
 * @param bereichName   Name des Modulbereichs, null wenn kein Bereich
 * @param bereichFarbe  Schlüssel der wirksamen Bereichsfarbe ({@link BereichsFarbe}), null wenn kein Bereich
 * @param note          null, solange das Modul nicht bestanden ist
 * @param versuchNummer der nächste Versuch (höchstens maxVersuche); bei BESTANDEN die Nr. des bestandenen
 * @param warnstufe     KEINE, LETZTER_VERSUCH oder AUFGEBRAUCHT
 * @param versuchText   z. B. "Versuch 2 von 4", "endgültig nicht bestanden" oder bei BESTANDEN nur "2"
 * @param hatKommentar  true, wenn mindestens ein Versuch einen Kommentar hat
 * @param haertefallHinweis Hinweis auf den Härtefallantrag, wenn alle Versuche aufgebraucht sind, sonst null
 * @param nachtragbareFehlversuche so viele frühere Fehlversuche lassen sich noch nachtragen (0 = keine)
 * @param wertung       Wertung des Moduls selbst; null = wie der Bereich
 * @param wirksameWertung die Wertung, die gilt (Modul, sonst Bereich, sonst NORMAL)
 * @param bestandenSemester Semester des bestandenen Versuchs; null = nicht bestanden oder nachgetragen
 */
public record ModulZeile(
        Long id,
        String name,
        int creditPoints,
        Integer regelsemester,
        List<Integer> geplanteSemester,
        Semesterlage semesterTyp,
        Long bereichId,
        String bereichName,
        String bereichFarbe,
        ModulStatus status,
        Double note,
        int fehlversuche,
        int maxVersuche,
        boolean nachgetragen,
        int versuchNummer,
        Warnstufe warnstufe,
        String versuchText,
        boolean hatKommentar,
        String haertefallHinweis,
        int nachtragbareFehlversuche,
        Wertung wertung,
        Wertung wirksameWertung,
        Integer bestandenSemester
) {
}
