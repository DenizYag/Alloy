package de.studienplaner.ui;

import de.studienplaner.service.JobService.JobZeile;
import javafx.scene.Node;

import java.util.List;

/**
 * Ein Formular im rechten Feld der Einsatz-Ansicht (Einsatz-Formular oder Formular einer Gehaltszahlung). Die Seite
 * braucht nur das, was für "Änderungen speichern?" und das Anzeigen nötig ist.
 */
interface TrackerFormular {

    /** Der Knoten, der im rechten Feld steht. */
    Node knoten();

    /** Hat der Nutzer seit dem Öffnen etwas geändert? */
    boolean hatAenderungen();

    /** Speichert wie der Knopf; true = gelungen. */
    boolean speichern();

    /** Id des bearbeiteten Eintrags; null, wenn das Formular keinen Eintrag bearbeitet. */
    default Long bearbeiteteEintragId() {
        return null;
    }

    /** Die Job-Profile haben sich geändert (nur das Einsatz-Formular braucht sie). */
    default void jobsSetzen(List<JobZeile> jobs) {
    }
}
