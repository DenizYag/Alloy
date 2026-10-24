package de.studienplaner.service;

import java.util.List;

/**
 * Was der Import angelegt hat (für die Anzeige danach).
 *
 * @param bestandenMitNote  bestandene Module mit Note
 * @param bestandenOhneNote bestandene Module ohne Note ("B")
 * @param dublettenHinweis  Hinweis auf ein früheres Importprofil (null, wenn es keines gab)
 */
public record ImportErgebnis(Long profilId, String profilName, int bereiche, int module, int bestandenMitNote,
                             int bestandenOhneNote, int voraussetzungen, String dublettenHinweis,
                             List<ImportWarnung> warnungen) {

    public ImportErgebnis {
        warnungen = List.copyOf(warnungen);
    }
}
