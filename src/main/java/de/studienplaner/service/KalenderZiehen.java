package de.studienplaner.service;

import de.studienplaner.model.KalenderArt;

import java.util.Optional;

/**
 * Die Regel fürs Ziehen im Kalender (rein, ohne Spring und JavaFX): welche Einträge sich verschieben lassen. Überlappung und Abstand prüft für alle Wege
 * {@link Verteilerregeln#abstandsverstoss}; das Raster ist das des Lern-Planers ({@link LernplanWochenplan#zielStart}); die Fenster-Sperre des Materials steht in
 * {@link MaterialPlatzierung#fensterSperre}.
 */
public final class KalenderZiehen {

    private KalenderZiehen() {
    }

    public static final String GRUND_KLAUSUR = "Klausuren kommen aus dem Klausur-Planer und lassen sich hier nicht verschieben.";
    public static final String GRUND_ARBEIT = "Arbeit änderst du im Einsatz-Formular.";
    public static final String GRUND_ANDERE = "Dieser Eintrag lässt sich nicht verschieben.";
    public static final String GRUND_TAGESENDE = "Der Termin muss am selben Tag enden.";

    /** Der Grund, warum eine Art sich nicht ziehen lässt; leer = erlaubt (Lerneinheiten, Vorlesung, Übung, sonstige Termine). */
    public static Optional<String> grundNichtVerschiebbar(KalenderArt art) {
        return switch (art) {
            case LERNEINHEIT, VORLESUNG, UEBUNG, SONSTIGES_TERMIN -> Optional.empty();
            case KLAUSUR -> Optional.of(GRUND_KLAUSUR);
            case ARBEIT -> Optional.of(GRUND_ARBEIT);
            case LEHRVERANSTALTUNG, MOODLE_FRIST -> Optional.of(IcsText.IMPORT_GRUND_VERSCHIEBEN);
            default -> Optional.of(GRUND_ANDERE);
        };
    }
}
