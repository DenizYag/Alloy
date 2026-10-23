package de.studienplaner.service;

import de.studienplaner.model.Herkunft;
import de.studienplaner.model.ModulFeld;
import de.studienplaner.model.Semesterlage;

import java.util.Map;

/**
 * Alle weiteren Angaben eines Moduls samt Herkunft je Feld, im Service gelesen (kein LAZY in der Oberfläche).
 * {@link ModulZeile} bleibt unverändert; beides wird nicht vermischt.
 */
public record ModulDetail(Long id, Semesterlage semesterTyp, ModulInfo info, Map<ModulFeld, Herkunft> herkunft,
                          VoraussetzungenDetail voraussetzungen) {

    /** Ohne Voraussetzungen. */
    public ModulDetail(Long id, Semesterlage semesterTyp, ModulInfo info, Map<ModulFeld, Herkunft> herkunft) {
        this(id, semesterTyp, info, herkunft, VoraussetzungenDetail.LEER);
    }

    /** Die Herkunft eines Felds; null, wenn keine gespeichert ist. */
    public Herkunft herkunftVon(ModulFeld feld) {
        return herkunft.get(feld);
    }

    /** Steht in den weiteren Angaben (ohne Kürzel und Angeboten) schon etwas? Dann klappt das Formular sie auf. */
    public boolean hatWeitereAngaben() {
        return !ModulInfo.LEER.equals(new ModulInfo(null, info.studienleistung(), info.pruefungsform(),
                info.pruefungsformText(), info.pruefungMinuten(), info.muendlichMoeglich(),
                info.benotung(), info.uebungsCp(), info.praesenzStunden(), info.selbststudiumStunden(),
                info.eigenerLernaufwandStunden()));
    }
}
