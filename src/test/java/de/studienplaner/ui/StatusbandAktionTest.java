package de.studienplaner.ui;

import de.studienplaner.service.MeldungsAblauf;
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

    /** Eigene Dauer nur, wer sie angibt: die anderen Meldungen behalten 3 s, 6 s und "bis zum Schließen". */
    @Test
    void eigeneDauerAendertDieAnderenMeldungenNicht() throws Exception {
        CompletableFuture<Void> fertig = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                Statusband.zeigenMitAktion(MeldungBox.Typ.ERFOLG, "PDF gespeichert", "Ordner öffnen", "Tipp", () -> { },
                        MeldungsAblauf.DAUER_PDF_GESPEICHERT_MS);
                assertThat(Statusband.letzteDauerMs()).isEqualTo(15_000);
                Statusband.zeigen(MeldungBox.Typ.ERFOLG, "Gespeichert");
                assertThat(Statusband.letzteDauerMs()).isEqualTo(3000);
                Statusband.zeigen(MeldungBox.Typ.FEHLER, "Fehler");
                assertThat(Statusband.letzteDauerMs()).isEqualTo(6000);
                Statusband.zeigenMitAktion(MeldungBox.Typ.WARNUNG, "Es fehlen Daten", "Stand übernehmen", "Tipp", () -> { });
                assertThat(Statusband.letzteDauerMs()).isEqualTo(MeldungsAblauf.DAUERHAFT);
                fertig.complete(null);
            } catch (Throwable fehler) {
                fertig.completeExceptionally(fehler);
            }
        });
        fertig.get(30, TimeUnit.SECONDS);
    }
}
