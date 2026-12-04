package de.studienplaner.service;

import de.studienplaner.model.ArbeitStatus;

import java.time.LocalDate;

/**
 * Die Datumsangaben der Status eines Einsatzes (bzw. einer Gehaltszahlung): seit wann Fertig, wann abgeschickt, wann
 * erhalten. Ein Datum fehlt (null), wenn der Status übersprungen oder zurückgesetzt wurde. Reine Logik ohne Datenbank.
 */
public record StatusDaten(LocalDate fertigAm, LocalDate abgeschicktAm, LocalDate erhaltenAm) {

    public static final StatusDaten LEER = new StatusDaten(null, null, null);

    /**
     * Die Daten nach dem Setzen eines Status: Das Datum des neuen Status ist heute; die Daten SPÄTERER Status werden
     * gelöscht (Zurücksetzen auf einen früheren Status). Überspringt man einen Status (Geplant direkt Erhalten),
     * bleiben die übersprungenen Daten leer; frühere Daten, die schon da waren, bleiben. Geplant und Ausgefallen haben
     * keine Daten.
     */
    /**
     * Die Daten, die zu einem Status passen: Die Daten SPÄTERER Status werden geleert (Fertig hat nur "Fertig am",
     * Abgeschickt "Fertig am" und "Abgeschickt am", Erhalten alle drei; Geplant und Ausgefallen keines).
     */
    public static StatusDaten bereinigen(StatusDaten d, ArbeitStatus status) {
        return switch (status) {
            case GEPLANT, AUSGEFALLEN, KRANK -> LEER;
            case FERTIG -> new StatusDaten(d.fertigAm(), null, null);
            case ABGESCHICKT -> new StatusDaten(d.fertigAm(), d.abgeschicktAm(), null);
            case ERHALTEN -> d;
        };
    }

    /**
     * Prüft die Daten eines Einsatzes (FEHLER-Text; null = in Ordnung): kein Datum in der Zukunft; die Reihenfolge
     * Fertig am ≤ Abgeschickt am ≤ Erhalten am (nur zwischen gesetzten Daten); Fertig am nicht vor dem Einsatzdatum.
     *
     * @param einsatzDatum Datum des Einsatzes (bei einem Gehalt-Monat der Monatsanfang)
     */
    public static String pruefen(StatusDaten d, LocalDate einsatzDatum, LocalDate heute) {
        for (LocalDate datum : new LocalDate[] {d.fertigAm(), d.abgeschicktAm(), d.erhaltenAm()}) {
            if (datum != null && datum.isAfter(heute)) {
                return Sprache.t("Ein Datum darf nicht in der Zukunft liegen.", "A date must not be in the future.");
            }
        }
        if (d.fertigAm() != null && einsatzDatum != null && d.fertigAm().isBefore(einsatzDatum)) {
            return Sprache.t("Fertig am darf nicht vor dem Einsatz liegen.", "Done on must not be before the shift.");
        }
        if (d.fertigAm() != null && d.abgeschicktAm() != null && d.fertigAm().isAfter(d.abgeschicktAm())) {
            return Sprache.t("Fertig am darf nicht nach Abgeschickt am liegen.", "Done on must not be after Sent on.");
        }
        if (d.abgeschicktAm() != null && d.erhaltenAm() != null && d.abgeschicktAm().isAfter(d.erhaltenAm())) {
            return Sprache.t("Abgeschickt am darf nicht nach Erhalten am liegen.", "Sent on must not be after Received on.");
        }
        if (d.fertigAm() != null && d.abgeschicktAm() == null && d.erhaltenAm() != null
                && d.fertigAm().isAfter(d.erhaltenAm())) {
            return Sprache.t("Fertig am darf nicht nach Erhalten am liegen.", "Done on must not be after Received on.");
        }
        return null;
    }

    /**
     * Die Daten nach dem Wechsel des Status im Formular: Der neue Status bekommt heute als Datum, wenn er noch keins hat;
     * die Daten späterer Status werden geleert; vorhandene frühere Daten bleiben.
     */
    public static StatusDaten nachWechsel(StatusDaten d, ArbeitStatus neu, LocalDate heute) {
        StatusDaten mitHeute = switch (neu) {
            case FERTIG -> new StatusDaten(d.fertigAm() != null ? d.fertigAm() : heute, d.abgeschicktAm(), d.erhaltenAm());
            case ABGESCHICKT -> new StatusDaten(d.fertigAm(), d.abgeschicktAm() != null ? d.abgeschicktAm() : heute,
                    d.erhaltenAm());
            case ERHALTEN -> new StatusDaten(d.fertigAm(), d.abgeschicktAm(), d.erhaltenAm() != null ? d.erhaltenAm() : heute);
            case GEPLANT, AUSGEFALLEN, KRANK -> d;
        };
        return bereinigen(mitHeute, neu);
    }

    public static StatusDaten setzen(StatusDaten alt, ArbeitStatus neu, LocalDate heute) {
        return switch (neu) {
            case GEPLANT, AUSGEFALLEN, KRANK -> LEER;
            case FERTIG -> new StatusDaten(heute, null, null);
            case ABGESCHICKT -> new StatusDaten(alt.fertigAm(), heute, null);
            case ERHALTEN -> new StatusDaten(alt.fertigAm(), alt.abgeschicktAm(), heute);
        };
    }

    /**
     * Klammert die Daten nach unten: Kein Datum liegt vor der Untergrenze (dem Tag des Einsatzes bzw. dem Monatsanfang), und
     * die Reihenfolge Fertig ≤ Abgeschickt ≤ Erhalten stimmt: Zu frühe Daten rücken auf die Untergrenze bzw. auf das vorige
     * Datum. Fehlende Daten bleiben leer, nichts wird gelöscht und nie ein Fehler gemeldet.
     */
    public static StatusDaten klammern(StatusDaten d, LocalDate untergrenze) {
        LocalDate fertig = spaeter(d.fertigAm(), untergrenze);
        LocalDate abgeschickt = spaeter(spaeter(d.abgeschicktAm(), untergrenze), fertig);
        LocalDate erhalten = spaeter(spaeter(d.erhaltenAm(), untergrenze), abgeschickt != null ? abgeschickt : fertig);
        return new StatusDaten(fertig, abgeschickt, erhalten);
    }

    private static LocalDate spaeter(LocalDate datum, LocalDate mindestens) {
        return datum != null && mindestens != null && datum.isBefore(mindestens) ? mindestens : datum;
    }
}
