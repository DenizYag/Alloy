package de.studienplaner.service;

import de.studienplaner.model.ArbeitStatus;

/**
 * Reine Regel (ohne JavaFX): Welche Datumsfelder der Status ("Fertig am", "Abgeschickt am", "Erhalten am") sind bei welchem
 * Status frei? Die drei Felder sind im Formular immer sichtbar; Felder für Status, die noch nicht erreicht sind, sind
 * gesperrt und der Tooltip sagt, wann sie frei werden.
 * <pre>
 *   Geplant      alle gesperrt            Abgeschickt  Fertig am und Abgeschickt am frei
 *   Fertig       nur Fertig am frei       Erhalten     alle frei
 *   Ausgefallen  alle gesperrt
 * </pre>
 * Die Regeln der Werte (kein Datum in der Zukunft, Reihenfolge, nicht vor dem Einsatzdatum) bleiben im JobService.
 */
public final class StatusDatenFreigabe {

    /** Die drei Datumsfelder. */
    public enum Feld {
        FERTIG(Sprache.t("Fertig", "Done"), ArbeitStatus.FERTIG),
        ABGESCHICKT(Sprache.t("Abgeschickt", "Sent"), ArbeitStatus.ABGESCHICKT),
        ERHALTEN(Sprache.t("Erhalten", "Received"), ArbeitStatus.ERHALTEN);

        private final String statusName;
        private final ArbeitStatus status;

        Feld(String statusName, ArbeitStatus status) {
            this.statusName = statusName;
            this.status = status;
        }
    }

    /** Tooltip, wenn der Status selbst gesperrt ist (Gehalt-Job-Profil: Der Status gilt für den ganzen Monat). */
    public static final String GEHALT_GRUND = Sprache.t("Bei Gehalt-Job-Profilen gilt der Status für den ganzen Monat.",
            "For salary job profiles, the status applies to the whole month.");

    private StatusDatenFreigabe() {
    }

    /** Ist das Feld bei diesem Status frei? (null gilt wie Geplant.) */
    public static boolean frei(ArbeitStatus status, Feld feld) {
        ArbeitStatus s = status == null ? ArbeitStatus.GEPLANT : status;
        return switch (s) {
            case GEPLANT, AUSGEFALLEN, KRANK -> false;
            case FERTIG -> feld == Feld.FERTIG;
            case ABGESCHICKT -> feld != Feld.ERHALTEN;
            case ERHALTEN -> true;
        };
    }

    /** Der Grund, warum das Feld gesperrt ist (Tooltip am Wrapper); null, wenn es frei ist. */
    public static String grund(ArbeitStatus status, Feld feld) {
        if (frei(status, feld)) {
            return null;
        }
        if (status == ArbeitStatus.AUSGEFALLEN) {
            return Sprache.t("Ein ausgefallener Einsatz hat keine Daten.", "A cancelled shift has no dates.");
        }
        if (status == ArbeitStatus.KRANK) {
            return Sprache.t("Ein kranker Einsatz hat keine Daten.", "A sick shift has no dates.");
        }
        return Sprache.englisch() ? "Unlocks once the status " + feld.statusName + " is reached."
                : "Wird frei, sobald der Status " + feld.statusName + " erreicht ist.";
    }
}
