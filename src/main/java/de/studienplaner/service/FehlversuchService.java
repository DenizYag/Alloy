package de.studienplaner.service;

import de.studienplaner.model.Modul;
import de.studienplaner.model.ModulStatus;
import de.studienplaner.model.Studiengang;
import de.studienplaner.model.Modulbereich;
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

    /**
     * Zählt einen weiteren Fehlversuch und setzt das Modul auf "nicht bestanden".
     *
     * @throws IllegalArgumentException wenn das Modul schon bestanden ist
     *                                  oder alle Versuche aufgebraucht sind
     */
    public void registriereFehlversuch(Modul modul) {
        // Erst prüfen, dann ändern: Bei einer Ablehnung bleibt das Modul unverändert.
        if (modul.getStatus() == ModulStatus.BESTANDEN) {
            throw new IllegalArgumentException("Das Modul ist bereits bestanden.");
        }
        pruefeNichtEndgueltigNichtBestanden(modul);
        modul.setFehlversuche(modul.getFehlversuche() + 1);
        modul.setStatus(ModulStatus.NICHT_BESTANDEN);
    }

    /**
     * Trägt das Bestehen mit Note ein.
     *
     * @throws IllegalArgumentException wenn alle Versuche aufgebraucht sind
     *                                  oder die Note nicht zwischen 1,0 und 4,0 liegt
     */
    public void markiereBestanden(Modul modul, double note) {
        // Erst prüfen, dann ändern: Bei einer Ablehnung bleibt das Modul unverändert.
        pruefeNichtEndgueltigNichtBestanden(modul);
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
        // Math.min: Die Nummer geht nie über maxVersuche hinaus, es gibt also kein
        // "Versuch Nr. 5 von 4". Ob es endgültig vorbei ist, sagt die Warnstufe AUFGEBRAUCHT.
        int versuchNummer = Math.min(modul.getFehlversuche() + 1, modul.getMaxVersuche());
        return new Versuchsinfo(versuchNummer, modul.getMaxVersuche(), warnung);
    }

    /** Wirft eine Ausnahme, wenn das Modul alle Versuche verbraucht hat (endgültig nicht bestanden). */
    private static void pruefeNichtEndgueltigNichtBestanden(Modul modul) {
        if (modul.isVersucheAufgebraucht()) {
            throw new IllegalArgumentException("Alle " + modul.getMaxVersuche()
                    + " Versuche sind aufgebraucht. Das Modul ist endgültig nicht bestanden.");
        }
    }

    /**
     * Legt ein neues Modul im Studiengang an. Die Anzahl erlaubter Versuche kommt
     * aus dem Studiengang (Studiengang.erlaubteVersuche).
     *
     * @param modulbereich darf null sein (Modul ohne Modulbereich)
     */
    public Modul erstelleModul(Studiengang studiengang, String name, int cp, int semester,
                               Modulbereich modulbereich) {
        Modul modul = new Modul(name, cp, semester);
        modul.setMaxVersuche(studiengang.getErlaubteVersuche());

        // Die add-Methoden setzen beide Seiten der Beziehung.
        studiengang.addModul(modul);
        if (modulbereich != null) {
            modulbereich.addModul(modul);
        }
        return modul;
    }
}
