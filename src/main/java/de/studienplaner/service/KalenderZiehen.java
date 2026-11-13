package de.studienplaner.service;

import de.studienplaner.model.KalenderArt;

import java.time.LocalTime;
import java.util.Optional;

/**
 * Die Regeln fürs Ziehen im Kalender (rein, ohne Spring und JavaFX): welche Einträge sich verschieben lassen und wann sich zwei Zeiten überlappen. Das
 * Raster ist das des Lern-Planers ({@link LernplanWochenplan#zielStart}); die Fenster-Sperre des Materials steht in {@link MaterialPlatzierung#fensterSperre}.
 */
public final class KalenderZiehen {

    private KalenderZiehen() {
    }

    public static final String GRUND_KLAUSUR = "Klausuren kommen aus dem Klausur-Planer und lassen sich hier nicht verschieben.";
    public static final String GRUND_ARBEIT = "Arbeit änderst du im Einsatz-Formular.";
    public static final String GRUND_ANDERE = "Dieser Eintrag lässt sich nicht verschieben.";
    public static final String GRUND_UEBERLAPPT = "Zu dieser Zeit liegt schon eine Lerneinheit.";
    public static final String GRUND_TAGESENDE = "Der Termin muss am selben Tag enden.";

    /** Der Grund, warum eine Art sich nicht ziehen lässt; leer = erlaubt (Lerneinheiten, Vorlesung, Übung, sonstige Termine). */
    public static Optional<String> grundNichtVerschiebbar(KalenderArt art) {
        return switch (art) {
            case LERNEINHEIT, VORLESUNG, UEBUNG, SONSTIGES_TERMIN -> Optional.empty();
            case KLAUSUR -> Optional.of(GRUND_KLAUSUR);
            case ARBEIT -> Optional.of(GRUND_ARBEIT);
            default -> Optional.of(GRUND_ANDERE);
        };
    }

    /** Überlappen sich die beiden Zeiten desselben Tages? Aneinanderstoßen (Ende = Beginn) ist keine Überlappung. */
    public static boolean ueberlappt(LocalTime beginn1, LocalTime ende1, LocalTime beginn2, LocalTime ende2) {
        return beginn1.isBefore(ende2) && beginn2.isBefore(ende1);
    }
}
