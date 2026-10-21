package de.studienplaner.model;

/**
 * Status eines Einsatzes (bei Lohn pro Vorkommen) oder einer Gehaltszahlung (bei Gehalt pro Monat). Kein gespeicherter
 * Eintrag bedeutet GEPLANT. Die Reihenfolge wird nicht erzwungen: Von Geplant darf man direkt auf Erhalten.
 * AUSGEFALLEN gibt es nur für Einsätze (nicht für Gehalt-Monate); er zählt in keiner Statistik.
 */
public enum ArbeitStatus {
    GEPLANT("Geplant", "Einsatz steht an"),
    FERTIG("Fertig", "Gearbeitet, noch nicht abgerechnet"),
    ABGESCHICKT("Abgeschickt", "Rechnung abgeschickt"),
    ERHALTEN("Erhalten", "Geld erhalten"),
    AUSGEFALLEN("Ausgefallen", "Wird nicht gerechnet"),
    // Nur bei Gehalt-Einsätzen: Der Tag zählt als gearbeitet, die Stunden werden im Stundenkonto gutgeschrieben.
    KRANK("Krank", "gilt als gearbeitet, Stunden werden gutgeschrieben");

    private final String anzeigename;
    private final String bedeutung;

    ArbeitStatus(String anzeigename, String bedeutung) {
        this.anzeigename = anzeigename;
        this.bedeutung = bedeutung;
    }

    /** Die Werte im Statusmenü eines Einsatzes mit Lohn (und ohne Job-Profil). */
    public static java.util.List<ArbeitStatus> fuerLohn() {
        return java.util.List.of(GEPLANT, FERTIG, ABGESCHICKT, ERHALTEN, AUSGEFALLEN);
    }

    /** Die Werte eines Einsatzes mit Gehalt: Das Gehalt wird pro Monat gezahlt, daher kein Abgeschickt und Erhalten. */
    public static java.util.List<ArbeitStatus> fuerGehaltEinsatz() {
        return java.util.List.of(GEPLANT, FERTIG, KRANK, AUSGEFALLEN);
    }

    /** Die Werte der Monatszeile "Gehalt <Monat Jahr>". */
    public static java.util.List<ArbeitStatus> fuerGehaltMonat() {
        return java.util.List.of(GEPLANT, FERTIG, ABGESCHICKT, ERHALTEN);
    }

    public String getAnzeigename() {
        return anzeigename;
    }

    /** Der Tooltip-Text zum Status. */
    public String getBedeutung() {
        return bedeutung;
    }
}
