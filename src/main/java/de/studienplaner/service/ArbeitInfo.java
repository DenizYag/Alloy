package de.studienplaner.service;

import de.studienplaner.model.ArbeitStatus;

/**
 * Zusatzangaben eines Arbeitseinsatzes im Kalender (nur bei der Art ARBEIT): zu welcher Job-Profil er gehört und welchen
 * Status der Einsatz hat. Bei Gehalt-Job-Profilen hat der Einsatz keinen eigenen Status (er liegt am Monat): dann ist
 * {@code status} null und es gibt kein Statussymbol. Ohne Job-Profil ist {@code jobId} null.
 *
 * @param jobId   Id der Job-Profil; null = "Ohne Job-Profil"
 * @param jobName Name des Job-Profils; null ohne Job-Profil
 * @param gehalt  true bei einer Gehalt-Job-Profil
 * @param status  Status des Einsatzes; null bei Gehalt-Job-Profile
 * @param daten   Datumsangaben des Status (fertig, abgeschickt, erhalten)
 * @param titel   der eigene Titel des Einsatzes (kann leer sein; dann zeigen Kalender und Listen den Namen der Job-Profil)
 * @param wegMinuten Weg zur Arbeit in Minuten aus dem Job-Profil; null = nicht angegeben
 */
public record ArbeitInfo(Long jobId, String jobName, boolean gehalt, ArbeitStatus status, StatusDaten daten,
                         String titel, Integer wegMinuten) {

    /** Ohne Wegzeit. */
    public ArbeitInfo(Long jobId, String jobName, boolean gehalt, ArbeitStatus status, StatusDaten daten, String titel) {
        this(jobId, jobName, gehalt, status, daten, titel, null);
    }

    /** Ohne Datumsangaben und eigenen Titel. */
    public ArbeitInfo(Long jobId, String jobName, boolean gehalt, ArbeitStatus status) {
        this(jobId, jobName, gehalt, status, StatusDaten.LEER, "");
    }

    /** Zeigt der Kalender für diesen Einsatz ein Statussymbol? */
    public boolean hatStatusSymbol() {
        return status != null;
    }

    /** Die Ebene der Statusregeln: Gehalt, Lohn oder ohne Job-Profil. */
    public StatusRegeln.Ebene ebene() {
        return gehalt ? StatusRegeln.Ebene.EINSATZ_GEHALT
                : jobId == null ? StatusRegeln.Ebene.EINSATZ_OHNE_PROFIL : StatusRegeln.Ebene.EINSATZ_LOHN;
    }

    /** Die Werte im Statusmenü bei diesem Datum (aus den StatusRegeln). */
    public java.util.List<ArbeitStatus> statusWerte(java.time.LocalDate datum, java.time.LocalDate heute) {
        return StatusRegeln.erlaubt(ebene(), datum, heute);
    }

    /** Ausgefallen: wird durchgestrichen und gedämpft, zählt nirgends. */
    public boolean ausgefallen() {
        return status == ArbeitStatus.AUSGEFALLEN;
    }

    /** Zeile für den Tooltip der Kachel: "Job-Profil: Kellner · Fertig" bzw. "Ohne Job-Profil · Geplant". */
    public String tooltipZeile() {
        String job = jobName == null ? Sprache.t("Ohne Job-Profil", "No job profile") : Sprache.t("Job-Profil: ", "Job profile: ") + jobName;
        String zeile = hatStatusSymbol() ? job + " · " + status.getAnzeigename() : job;
        // Altbestand ohne Job-Profil: die zentrale Warnung steht auch im Tooltip der Kachel.
        return jobName == null ? zeile + "\n⚠ " + ArbeitRechnung.KEINE_TAETIGKEIT : zeile;
    }
}
