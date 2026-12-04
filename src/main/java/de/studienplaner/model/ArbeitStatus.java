package de.studienplaner.model;

import de.studienplaner.service.Sprache;

/**
 * Status eines Einsatzes (bei Lohn pro Vorkommen) oder einer Gehaltszahlung (bei Gehalt pro Monat). Kein gespeicherter
 * Eintrag bedeutet GEPLANT. Die Reihenfolge wird nicht erzwungen: Von Geplant darf man direkt auf Erhalten.
 * AUSGEFALLEN gibt es nur für Einsätze (nicht für Gehalt-Monate); er zählt in keiner Statistik.
 */
public enum ArbeitStatus {
    GEPLANT(Sprache.t("Geplant", "Planned"), Sprache.t("Einsatz steht an", "Shift is coming up")),
    FERTIG(Sprache.t("Fertig", "Done"), Sprache.t("Gearbeitet, noch nicht abgerechnet", "Worked, not yet invoiced")),
    ABGESCHICKT(Sprache.t("Abgeschickt", "Sent"), Sprache.t("Rechnung abgeschickt", "Invoice sent")),
    ERHALTEN(Sprache.t("Erhalten", "Received"), Sprache.t("Geld erhalten", "Money received")),
    AUSGEFALLEN(Sprache.t("Ausgefallen", "Cancelled"), Sprache.t("Wird nicht gerechnet", "Not counted")),
    // Nur bei Gehalt-Einsätzen: Der Tag zählt als gearbeitet, die Stunden werden im Stundenkonto gutgeschrieben.
    KRANK(Sprache.t("Krank", "Sick"), Sprache.t("gilt als gearbeitet, Stunden werden gutgeschrieben", "counts as worked, hours are credited"));

    private final String anzeigename;
    private final String bedeutung;

    ArbeitStatus(String anzeigename, String bedeutung) {
        this.anzeigename = anzeigename;
        this.bedeutung = bedeutung;
    }

    public String getAnzeigename() {
        return anzeigename;
    }

    /** Der Tooltip-Text zum Status. */
    public String getBedeutung() {
        return bedeutung;
    }
}
