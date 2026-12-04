package de.studienplaner.service;

import de.studienplaner.model.Modul;
import de.studienplaner.model.ModulStatus;
import de.studienplaner.model.Modulbereich;
import de.studienplaner.model.Studiengang;
import de.studienplaner.model.Versuch;
import de.studienplaner.model.Versuchsergebnis;
import org.springframework.stereotype.Service;

/**
 * Regeln rund um Prüfungsversuche: Fehlversuch eintragen, Bestehen eintragen,
 * Warnungen berechnen und neue Module mit der richtigen Versuchszahl anlegen.
 * <p>
 * Ergebnisse werden immer am GEPLANTEN Versuch des Moduls eingetragen.
 * Status, Note und Fehlversuche des Moduls ergeben sich daraus von selbst.
 * Wie StatistikService arbeitet er nur mit den übergebenen Objekten.
 * Speichern muss der Aufrufer danach selbst (innerhalb einer Transaktion).
 */
@Service
public class FehlversuchService {

    // Grenzen der deutschen Notenskala für bestandene Prüfungen.
    private static final double BESTE_NOTE = 1.0;
    private static final double SCHLECHTESTE_BESTANDENE_NOTE = 4.0;

    /**
     * Trägt am geplanten Versuch "nicht bestanden" ein. Dadurch steigen die Fehlversuche um 1.
     *
     * @throws IllegalArgumentException wenn das Modul schon bestanden ist, alle Versuche
     *                                  aufgebraucht sind oder kein Versuch geplant ist
     */
    public void registriereFehlversuch(Modul modul) {
        // Erst die Sperren prüfen (bestanden, aufgebraucht), dann den geplanten Versuch suchen.
        pruefeWeitererVersuchMoeglich(modul);
        registriereFehlversuch(modul, geplanterVersuch(modul));
    }

    /** Wie oben, aber für einen bestimmten eingeplanten Versuch (vom ModulService ausgewählt). */
    public void registriereFehlversuch(Modul modul, Versuch geplant) {
        // Erst prüfen, dann ändern: Bei einer Ablehnung bleibt das Modul unverändert.
        pruefeWeitererVersuchMoeglich(modul);
        geplant.setErgebnis(Versuchsergebnis.NICHT_BESTANDEN);
    }

    /**
     * Trägt am geplanten Versuch "bestanden" ein, mit Note oder ohne (null = "B", bestanden ohne Note).
     *
     * @throws IllegalArgumentException wenn das Modul schon bestanden ist, alle Versuche aufgebraucht
     *                                  sind, eine angegebene Note nicht zwischen 1,0 und 4,0 liegt oder
     *                                  kein Versuch geplant ist
     */
    public void markiereBestanden(Modul modul, Double note) {
        // Erst die Sperren und die Note prüfen, dann den geplanten Versuch suchen.
        pruefeWeitererVersuchMoeglich(modul);
        pruefeOptionaleNote(note);
        markiereBestanden(modul, geplanterVersuch(modul), note);
    }

    /** Wie oben, aber für einen bestimmten eingeplanten Versuch (vom ModulService ausgewählt). */
    public void markiereBestanden(Modul modul, Versuch geplant, Double note) {
        // Erst prüfen, dann ändern: Bei einer Ablehnung bleibt das Modul unverändert.
        // Gleiche Sperre wie beim Fehlversuch: nicht schon bestanden, nicht aufgebraucht.
        pruefeWeitererVersuchMoeglich(modul);
        pruefeOptionaleNote(note);
        geplant.setErgebnis(Versuchsergebnis.BESTANDEN);
        geplant.setNote(note);
    }

    /** Liefert den geplanten Versuch oder meldet, dass zuerst eingeplant werden muss. */
    private static Versuch geplanterVersuch(Modul modul) {
        Versuch geplant = modul.getGeplanterVersuch();
        if (geplant == null) {
            throw new IllegalArgumentException(Sprache.t("Bitte das Modul zuerst in einem Semester einplanen.", "Please schedule the module in a semester first."));
        }
        return geplant;
    }

    /**
     * P2: Die EINE Nummer eines Versuchs („Versuch 2 von 4“): seine Position in der Versuchsliste des Moduls
     * ({@link ModulService#VERSUCH_REIHENFOLGE}: ohne Semester zuerst, dann Semester, Termin, Id), wie in der Versuchstabelle.
     * Nicht zu verwechseln mit {@link #versuchsInfo} (welcher Versuch des Moduls als nächster ansteht).
     */
    static int versuchNummer(Modul modul, Versuch versuch) {
        return modul.getVersuche().stream().sorted(ModulService.VERSUCH_REIHENFOLGE).toList().indexOf(versuch) + 1;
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
    /**
     * Prüft, ob eine Note für "bestanden" gültig ist (1,0 bis 4,0).
     * Paket-sichtbar: Auch der ModulService nutzt sie beim Korrigieren einer Note.
     */
    static void pruefeNote(double note) {
        if (note < BESTE_NOTE || note > SCHLECHTESTE_BESTANDENE_NOTE) {
            throw new IllegalArgumentException(
                    Sprache.t("Eine bestandene Note muss zwischen 1,0 und 4,0 liegen, war aber " + note,
                            "A passing grade must be between 1.0 and 4.0, but was " + note));
        }
    }

    /**
     * Wie pruefeNote, aber die Note darf fehlen: null bedeutet "B" (bestanden ohne Note) und ist
     * immer erlaubt. Eine angegebene Note muss zwischen 1,0 und 4,0 liegen.
     */
    static void pruefeOptionaleNote(Double note) {
        if (note != null) {
            pruefeNote(note);
        }
    }

    /**
     * Prüft, ob das Modul noch einen weiteren Versuch bekommen darf: nicht bestanden
     * und Versuche nicht aufgebraucht. Paket-sichtbar (ohne "public"), damit auch der
     * ModulService sie beim Einplanen nutzen kann, ohne die Regel zu kopieren.
     */
    void pruefeWeitererVersuchMoeglich(Modul modul) {
        if (modul.getStatus() == ModulStatus.BESTANDEN) {
            throw new IllegalArgumentException(Sprache.t("Das Modul ist bereits bestanden.", "The module is already passed."));
        }
        pruefeNichtEndgueltigNichtBestanden(modul);
    }

    private static void pruefeNichtEndgueltigNichtBestanden(Modul modul) {
        if (modul.isVersucheAufgebraucht()) {
            throw new IllegalArgumentException(Sprache.t("Alle " + modul.getMaxVersuche()
                    + " Versuche sind aufgebraucht. Das Modul ist endgültig nicht bestanden.", "All " + modul.getMaxVersuche()
                    + " attempts are used up. The module is finally failed."));
        }
    }

    /**
     * Legt ein neues Modul im Studiengang an. Die Anzahl erlaubter Versuche kommt
     * aus dem Studiengang (Studiengang.erlaubteVersuche).
     *
     * @param regelsemester Semester laut Studienplan, darf null sein
     * @param modulbereich darf null sein (Modul ohne Modulbereich)
     */
    public Modul erstelleModul(Studiengang studiengang, String name, int cp, Integer regelsemester,
                               Modulbereich modulbereich) {
        Modul modul = new Modul(name, cp, regelsemester);
        modul.setMaxVersuche(studiengang.getErlaubteVersuche());

        // Die add-Methoden setzen beide Seiten der Beziehung.
        studiengang.addModul(modul);
        if (modulbereich != null) {
            modulbereich.addModul(modul);
        }
        return modul;
    }
}
