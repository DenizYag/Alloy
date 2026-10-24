package de.studienplaner.ui;

import javafx.concurrent.Task;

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

    static <T> void starten(Executor executor, Callable<T> arbeit, Consumer<T> erfolg, Consumer<Throwable> fehler) {
        Task<T> task = new Task<>() {
            @Override
            protected T call() throws Exception {
                return arbeit.call();
            }
        };
        task.setOnSucceeded(event -> erfolg.accept(task.getValue()));
        task.setOnFailed(event -> fehler.accept(task.getException()));
        executor.execute(task);
    }
}
