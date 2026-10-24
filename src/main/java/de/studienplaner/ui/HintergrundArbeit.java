package de.studienplaner.ui;

import javafx.concurrent.Task;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.Callable;
import java.util.concurrent.Executor;
import java.util.function.Consumer;

/**
 * Lange Arbeit (PDF lesen, importieren) läuft in einem Task außerhalb des UI-Threads. Ergebnis und Fehler kommen auf dem
 * FX-Thread an, die Seite bleibt bedienbar. Der Executor ist austauschbar (Tests).
 */
final class HintergrundArbeit {

    private HintergrundArbeit() {
    }

    /** Ein eigener Hintergrund-Thread je Auftrag (läuft nicht über das Programmende hinaus). */
    static final Executor THREAD = arbeit -> {
        Thread thread = new Thread(arbeit, "stine-import");
        thread.setDaemon(true);
        thread.start();
    };

    private static final Logger LOG = LoggerFactory.getLogger(HintergrundArbeit.class);

    /**
     * Startet die Arbeit. Jeder Ausgang endet in {@code erfolg} oder {@code fehler}: auch ein Error (Throwable) in der Arbeit
     * und eine Ausnahme im Erfolgs-Rückruf. Ins Log kommen nur Klassenname und Meldung, nie der Text der Seite.
     *
     * @return der Task (der Wachhund kann ihn abbrechen)
     */
    static <T> Task<T> starten(Executor executor, Callable<T> arbeit, Consumer<T> erfolg, Consumer<Throwable> fehler) {
        Task<T> task = new Task<>() {
            @Override
            protected T call() throws Exception {
                try {
                    return arbeit.call();
                } catch (Exception e) {
                    throw e;
                } catch (Throwable t) {
                    throw new IllegalStateException(t);
                }
            }
        };
        task.setOnSucceeded(event -> {
            try {
                erfolg.accept(task.getValue());
            } catch (Throwable t) {
                melden(t, fehler);
            }
        });
        task.setOnFailed(event -> melden(task.getException(), fehler));
        executor.execute(task);
        return task;
    }

    private static void melden(Throwable grund, Consumer<Throwable> fehler) {
        Throwable ursache = grund instanceof IllegalStateException && grund.getCause() != null ? grund.getCause() : grund;
        LOG.warn("Import-Schritt fehlgeschlagen: {}", ursache == null ? "unbekannt" : ursache.getClass().getName() + ": " + ursache.getMessage());
        fehler.accept(grund);
    }
}
