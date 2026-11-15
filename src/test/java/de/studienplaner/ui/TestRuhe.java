package de.studienplaner.ui;

import javafx.application.Platform;
import javafx.collections.ListChangeListener;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Testruhe (Block C2, F8): Fenster der UI-Tests erscheinen nicht auf dem Bildschirm, sondern weit links oben außerhalb (-32000, -32000) und hinter allen
 * anderen. ZUSCHALTBAR, Standard AUS: Nur mit {@code -Dtestruhe=an} tut die Erweiterung etwas ({@code mvn test -Dtestruhe=an}); ohne den Schalter kehrt sie sofort
 * zurück, die Suite wird nicht langsamer. Geladen wird sie für alle Tests über {@code META-INF/services} (junit-platform.properties: autodetection).
 * Sie ändert nichts an der Größe oder am Inhalt eines Fensters; es gibt keine Maus- oder Tastaturereignisse.
 */
public final class TestRuhe implements BeforeEachCallback {

    static final String SCHALTER = "testruhe";
    private static final double AUSSEN = -32000;
    private static final AtomicBoolean BEOBACHTET = new AtomicBoolean();
    private static final AtomicInteger VERSCHOBEN = new AtomicInteger();

    static boolean an() {
        return "an".equalsIgnoreCase(System.getProperty(SCHALTER, "aus"));
    }

    /** Wie viele Fenster bisher verschoben wurden (zum Messen). */
    static int verschoben() {
        return VERSCHOBEN.get();
    }

    @Override
    public void beforeEach(ExtensionContext context) {
        if (!an() || BEOBACHTET.get()) {
            return;
        }
        try {
            Platform.runLater(() -> {
                if (BEOBACHTET.compareAndSet(false, true)) {
                    Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                        try {
                            java.nio.file.Files.writeString(java.nio.file.Path.of("target/testruhe.txt"), "Testruhe an: " + VERSCHOBEN.get() + " Fenster verschoben\n");
                        } catch (java.io.IOException e) {
                            // nur eine Messung
                        }
                    }));
                    Window.getWindows().forEach(TestRuhe::wegschieben);
                    Window.getWindows().addListener((ListChangeListener<Window>) aenderung -> {
                        while (aenderung.next()) {
                            aenderung.getAddedSubList().forEach(TestRuhe::wegschieben);
                        }
                    });
                }
            });
        } catch (IllegalStateException keinToolkit) {
            // das Toolkit läuft noch nicht (reiner Logik-Test): beim nächsten UI-Test wieder versuchen
        }
    }

    private static void wegschieben(Window fenster) {
        fenster.setX(AUSSEN);
        fenster.setY(AUSSEN);
        if (fenster instanceof Stage stage) {
            stage.toBack();
        }
        // auch nach einem späteren Zentrieren (show) wieder nach außen
        fenster.xProperty().addListener((o, a, b) -> {
            if (b.doubleValue() != AUSSEN) {
                fenster.setX(AUSSEN);
            }
        });
        fenster.yProperty().addListener((o, a, b) -> {
            if (b.doubleValue() != AUSSEN) {
                fenster.setY(AUSSEN);
            }
        });
        VERSCHOBEN.incrementAndGet();
    }
}
