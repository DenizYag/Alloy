package de.studienplaner.ui;

import javafx.application.Platform;
import javafx.scene.control.Tooltip;
import javafx.util.Duration;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

@org.junit.jupiter.api.Tag("ui")
class TooltipFabrikTest {

    @Test
    void tooltipsErscheinenNachEinerHalbenSekundeUndBleibenLange() throws Exception {
        try {
            Platform.startup(() -> { });
            Platform.setImplicitExit(false);
        } catch (IllegalStateException schonGestartet) {
            // läuft schon
        } catch (Throwable keinToolkit) {
            assumeTrue(false);
        }
        Tooltip[] tipps = new Tooltip[2];
        CountDownLatch fertig = new CountDownLatch(1);
        Platform.runLater(() -> {
            tipps[0] = TooltipFabrik.neu("Text");
            tipps[1] = TooltipFabrik.neu();
            fertig.countDown();
        });
        assertThat(fertig.await(60, TimeUnit.SECONDS)).isTrue();
        for (Tooltip tipp : tipps) {
            assertThat(tipp.getShowDelay()).isEqualTo(Duration.millis(500));
            assertThat(tipp.getShowDuration().toSeconds()).isGreaterThanOrEqualTo(10);
        }
        assertThat(tipps[0].getText()).isEqualTo("Text");
    }
}
