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
     * und eine Ausnahme im Erfolgs-Rückruf. Ins Log kommen nur Klassenname und erste eigene Stelle, nie die Meldung.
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

    /**
     * P6: Ein Ergebnis gilt nur, solange die Ansicht noch in einer Szene hängt (kein Seitenwechsel) und ihr Stand derselbe wie beim Start ist;
     * sonst wird es verworfen.
     */
    static boolean nochAktuell(javafx.scene.Node ansicht, Object standBeimStart, Object standJetzt) {
        return ansicht.getScene() != null && java.util.Objects.equals(standBeimStart, standJetzt);
    }

    /**
     * P7: Die ganze Seite um eine Ansicht: die äußerste {@link ReiterSeite} (ein Reiterwechsel darin baut die Ansicht neu, verlässt die Seite
     * aber nicht); ohne eine die Ansicht selbst. Beim Start merken, beim Ergebnis mit {@link #nochAufSeite} prüfen.
     */
    static javafx.scene.Node seite(javafx.scene.Node ansicht) {
        javafx.scene.Node seite = ansicht;
        for (javafx.scene.Node n = ansicht; n != null; n = n.getParent()) {
            if (n instanceof ReiterSeite) {
                seite = n;
            }
        }
        return seite;
    }

    /** P7: Ist die beim Start gemerkte Seite ({@link #seite}) noch gezeigt? Sonst wurde sie verlassen. */
    static boolean nochAufSeite(javafx.scene.Node seite) {
        return seite.getScene() != null;
    }

    private static void melden(Throwable grund, Consumer<Throwable> fehler) {
        Throwable ursache = grund instanceof IllegalStateException && grund.getCause() != null ? grund.getCause() : grund;
        // P6: ins Log nur Klasse und erste eigene Stelle, nie die Meldung (sie kann Dateinamen oder Daten enthalten; wie StudienplanerFx)
        LOG.warn("Hintergrund-Arbeit fehlgeschlagen: {} bei {}", ursache == null ? "unbekannt" : ursache.getClass().getName(), ursache == null ? "?"
                : java.util.Arrays.stream(ursache.getStackTrace()).filter(s -> s.getClassName().startsWith("de.studienplaner")).findFirst()
                .map(Object::toString).orElse("?"));
        fehler.accept(grund);
    }
}
