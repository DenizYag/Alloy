package de.studienplaner.service;

import java.util.List;

/**
 * Was der Import angelegt hat (für die Anzeige danach).
 *
 * @param bestandenMitNote  bestandene Module mit Note
 * @param bestandenOhneNote bestandene Module ohne Note ("B")
 * @param module            neu angelegte Module
 * @param ergaenzteModule   vorhandene Module, in die Fehlendes ergänzt wurde (nur beim Ergänzen)
 * @param vorhandeneModule  vorhandene Module, die schon vollständig waren (nur beim Ergänzen)
 */
public record ImportErgebnis(Long profilId, String profilName, int bereiche, int module, int bestandenMitNote,
                             int bestandenOhneNote, int voraussetzungen,
                             List<ImportWarnung> warnungen, int ergaenzteModule, int vorhandeneModule) {

    /** Ohne Angaben zum Ergänzen (neues Profil oder Ersetzen). */
    public ImportErgebnis(Long profilId, String profilName, int bereiche, int module, int bestandenMitNote,
                          int bestandenOhneNote, int voraussetzungen, List<ImportWarnung> warnungen) {
        this(profilId, profilName, bereiche, module, bestandenMitNote, bestandenOhneNote, voraussetzungen, warnungen, 0, 0);
    }

    public ImportErgebnis {
        warnungen = List.copyOf(warnungen);
    }
}
