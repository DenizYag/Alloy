package de.studienplaner.ui;

import de.studienplaner.service.FehlerProtokoll;
import de.studienplaner.service.NavigationText;
import javafx.application.Platform;

/** Fängt unerwartete Fehler aller Threads: ins Log (nur Klasse und Stelle) und ins Statusband. Wirft selbst nie. */
public final class FehlerFaenger {

    private FehlerFaenger() {
    }

    public static void installieren() {
        Thread.setDefaultUncaughtExceptionHandler((thread, fehler) -> {
            try {
                org.slf4j.LoggerFactory.getLogger(FehlerFaenger.class).error("Unerwarteter Fehler: {}", FehlerProtokoll.kurz(fehler));
                Platform.runLater(() -> {
                    try {
                        Statusband.zeigen(MeldungBox.Typ.FEHLER, NavigationText.UNERWARTET);
                    } catch (Throwable ignoriert) {
                        // der Fänger darf nie selbst werfen
                    }
                });
            } catch (Throwable ignoriert) {
                // dito
            }
        });
    }
}
