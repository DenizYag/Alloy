package de.studienplaner.ui;

import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.control.Hyperlink;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/** "Stand übernehmen" in der Meldung: Der Link erscheint nur bei einer Meldung mit Aktion und führt sie aus (A4v-4). */
@Tag("ui")
class StatusbandAktionTest {

    static {
        try {
            Platform.startup(() -> { });
            Platform.setImplicitExit(false);
        } catch (IllegalStateException schonGestartet) {
            // Toolkit läuft schon (anderer UI-Test)
        }
    }

    @Test
    void derLinkFuehrtDieAktionAusUndErscheintNurMitAktion() throws Exception {
        CompletableFuture<Void> fertig = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                Node ebene = Statusband.installieren();
                Hyperlink link = (Hyperlink) ebene.lookup(".meldung-aktion");
                assertThat(link.isVisible()).as("ohne Meldung").isFalse();
                AtomicInteger aufrufe = new AtomicInteger();
                Statusband.zeigenMitAktion(MeldungBox.Typ.WARNUNG, "Es fehlen Daten", "Stand übernehmen", "Tipp", aufrufe::incrementAndGet);
                assertThat(link.isVisible() && link.isManaged()).isTrue();
                assertThat(link.getText()).isEqualTo("Stand übernehmen");
                link.fire();
                assertThat(aufrufe).hasValue(1);
                // Eine gewöhnliche Meldung hat keinen Link und führt nichts aus.
                Statusband.zeigen(MeldungBox.Typ.ERFOLG, "Beispielfach Gamma");
                assertThat(link.isVisible()).isFalse();
                link.fire();
                assertThat(aufrufe).hasValue(1);
                fertig.complete(null);
            } catch (Throwable fehler) {
                fertig.completeExceptionally(fehler);
            }
        });
        fertig.get(30, TimeUnit.SECONDS);
    }
}
