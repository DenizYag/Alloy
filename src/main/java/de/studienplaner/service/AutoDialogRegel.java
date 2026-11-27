package de.studienplaner.service;

import java.util.Optional;

/**
 * Runde 14: Beim Öffnen eines Profils oder des Menüs erscheint höchstens EIN automatischer Dialog (rein, ohne JavaFX und Spring).
 * Der Monatsabschluss geht vor dem Wochenrückblick; der andere wartet bis zum nächsten Öffnen (er gilt erst nach dem Schließen als
 * gesehen und bleibt so fällig). Neue Erfolge sind nie ein Dialog (Statusband); der Semester-Rückblick kommt nur nach einer Nutzeraktion
 * und gehört nicht zu dieser Regel.
 */
public final class AutoDialogRegel {

    /** Die automatischen Dialoge, in der Reihenfolge ihres Vorrangs. */
    public enum Dialog { MONATSABSCHLUSS, WOCHENRUECKBLICK }

    private AutoDialogRegel() {
    }

    /**
     * Welcher Dialog jetzt erscheint (leer = keiner).
     *
     * @param monatsabschluss die Checkliste zum Monatsende ist fällig (nur beim Öffnen eines Profils)
     * @param wochenRueckblick der Wochenrückblick ist fällig
     * @param schonOffen ein automatischer Dialog ist noch offen
     */
    public static Optional<Dialog> waehlen(boolean monatsabschluss, boolean wochenRueckblick, boolean schonOffen) {
        if (schonOffen) {
            return Optional.empty();
        }
        if (monatsabschluss) {
            return Optional.of(Dialog.MONATSABSCHLUSS);
        }
        return wochenRueckblick ? Optional.of(Dialog.WOCHENRUECKBLICK) : Optional.empty();
    }
}
