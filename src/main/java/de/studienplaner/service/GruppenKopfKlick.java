package de.studienplaner.service;

import de.studienplaner.service.JobService.TerminZeile;

import java.time.YearMonth;

/**
 * Reine Logik (ohne JavaFX): Was ein Klick auf die Monatsüberschrift (Gruppenkopf) der Einsätze-Tabelle bewirkt. Ein Klick auf den Kopf
 * eines anderen Monats wechselt zu diesem Monat (derselbe Weg wie die Pfeile ‹ ›); ein Klick auf den Kopf des gewählten Monats, auf
 * eine Trennzeile oder auf eine andere Zeile tut nichts.
 */
public final class GruppenKopfKlick {

    private GruppenKopfKlick() {
    }

    /** Der Monat, zu dem der Klick wechselt; {@code null}, wenn nichts passiert (gewählter Monat, keine Überschrift). */
    public static YearMonth ziel(TerminZeile zeile, YearMonth gewaehlt) {
        if (zeile == null || !zeile.istKopf() || zeile.istTrenner() || zeile.monat() == null
                || zeile.monat().equals(gewaehlt)) {
            return null;
        }
        return zeile.monat();
    }

    /** Tooltip der Überschrift: "Zu September 2026 wechseln"; beim gewählten Monat und bei anderen Zeilen {@code null}. */
    public static String tooltip(TerminZeile zeile, YearMonth gewaehlt) {
        YearMonth ziel = ziel(zeile, gewaehlt);
        return ziel == null ? null : Sprache.t("Zu " + ArbeitRechnung.monatText(ziel) + " wechseln", "Go to " + ArbeitRechnung.monatText(ziel));
    }
}
