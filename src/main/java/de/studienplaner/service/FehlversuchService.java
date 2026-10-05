package de.studienplaner.service;

import de.studienplaner.model.Modul;
import de.studienplaner.model.ModulStatus;
import de.studienplaner.model.Studiengang;
import de.studienplaner.model.Themenbereich;
import org.springframework.stereotype.Service;

/**
 * Regeln rund um Prüfungsversuche: Fehlversuch eintragen, Bestehen eintragen,
 * Warnungen berechnen und neue Module mit der richtigen Versuchszahl anlegen.
 * <p>
 * Wie StatistikService arbeitet er nur mit den übergebenen Objekten.
 * Speichern muss der Aufrufer danach selbst über das Repository.
 */
@Service
public class FehlversuchService {

    // Grenzen der deutschen Notenskala für bestandene Prüfungen.
    private static final double BESTE_NOTE = 1.0;
    private static final double SCHLECHTESTE_BESTANDENE_NOTE = 4.0;

    /** Zählt einen weiteren Fehlversuch und setzt das Modul auf "nicht bestanden". */
    public void registriereFehlversuch(Modul modul) {
        modul.setFehlversuche(modul.getFehlversuche() + 1);
        modul.setStatus(ModulStatus.NICHT_BESTANDEN);
    }

    /**
     * Trägt das Bestehen mit Note ein.
     *
     * @throws IllegalArgumentException wenn die Note nicht zwischen 1,0 und 4,0 liegt
     */
    public void markiereBestanden(Modul modul, double note) {
        // Erst prüfen, dann ändern: Bei einer falschen Note bleibt das Modul unverändert.
        if (note < BESTE_NOTE || note > SCHLECHTESTE_BESTANDENE_NOTE) {
            throw new IllegalArgumentException(
                    "Eine bestandene Note muss zwischen 1,0 und 4,0 liegen, war aber " + note);
        }
        modul.setNote(note);
        modul.setStatus(ModulStatus.BESTANDEN);
    }

    /** Fasst zusammen, welcher Versuch ansteht und ob gewarnt werden muss. */
    public Versuchsinfo versuchsInfo(Modul modul) {
        // Die eigentliche Regel steht schon im Modul, wir nutzen sie nur.
        Warnstufe warnung;
        if (modul.isVersucheAufgebraucht()) {
            warnung = Warnstufe.AUFGEBRAUCHT;
        } else if (modul.isLetzterVersuch()) {
            warnung = Warnstufe.LETZTER_VERSUCH;
        } else {
            warnung = Warnstufe.KEINE;
        }
        return new Versuchsinfo(modul.getFehlversuche() + 1, modul.getMaxVersuche(), warnung);
    }

    /**
     * Legt ein neues Modul im Studiengang an. Die Anzahl erlaubter Versuche kommt
     * aus dem Studiengang (statt der festen 3 im Modul).
     *
     * @param themenbereich darf null sein (Modul ohne Themenbereich)
     */
    public Modul erstelleModul(Studiengang studiengang, String name, int cp, int semester,
                               Themenbereich themenbereich) {
        Modul modul = new Modul(name, cp, semester);
        modul.setMaxVersuche(studiengang.getStandardFehlversuche());

        // Die add-Methoden setzen beide Seiten der Beziehung.
        studiengang.addModul(modul);
        if (themenbereich != null) {
            themenbereich.addModul(modul);
        }
        return modul;
    }
}
