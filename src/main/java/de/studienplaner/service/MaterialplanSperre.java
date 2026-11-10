package de.studienplaner.service;

import de.studienplaner.model.ModulStatus;

/**
 * Wann darf ein Materialplan geöffnet werden? Nur bei {@link ModulStatus#OFFEN} (Anzeige "Offen"; ob das Modul schon in ein Semester
 * eingeplant ist, ändert nichts, einen Status "Geplant" gibt es nicht). Bei "Bestanden" und "Nicht bestanden" bleibt der Link grau.
 * Bereits gespeicherte Pläne bleiben unberührt; gelöscht wird hier nichts.
 */
public final class MaterialplanSperre {

    /** Das Ergebnis: erlaubt, oder der Grund der Sperre. */
    public enum Zustand {
        ERLAUBT, BESTANDEN, NICHT_BESTANDEN
    }

    private MaterialplanSperre() {
    }

    public static Zustand von(ModulStatus status) {
        return switch (status == null ? ModulStatus.OFFEN : status) {
            case OFFEN -> Zustand.ERLAUBT;
            case BESTANDEN -> Zustand.BESTANDEN;
            case NICHT_BESTANDEN -> Zustand.NICHT_BESTANDEN;
        };
    }

    public static boolean erlaubt(ModulStatus status) {
        return von(status) == Zustand.ERLAUBT;
    }

    /** Der Satz der Blase am grauen Link; bei {@link Zustand#ERLAUBT} {@code null}. */
    public static String grund(Zustand zustand) {
        return switch (zustand) {
            case ERLAUBT -> null;
            case BESTANDEN -> MaterialplanText.BESTANDEN;
            case NICHT_BESTANDEN -> MaterialplanText.NICHT_BESTANDEN;
        };
    }
}
