package de.studienplaner.ui;

import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.lang.management.ManagementFactory;

import static de.studienplaner.ui.ImportAblaufTest.imFx;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Runde 11 (offen aus Runde 10): CPU-Last des Sternenhimmels im Leerlauf. Ein echtes Fenster in voller Größe, aber weit außerhalb des
 * Bildschirms (der Takt läuft nur in einem gezeigten Fenster und nicht in der Testruhe). Gemessen werden je 10 s ohne und mit Sternen.
 */
@Tag("ui")
class SternenHimmelMessungTest {

    static {
        try {
            Platform.startup(() -> { });
            Platform.setImplicitExit(false);
        } catch (IllegalStateException schonGestartet) {
            // Toolkit läuft schon (anderer UI-Test)
        }
    }

    @Test
    void derSternenhimmelBelastetDieCpuImLeerlaufKaum() throws Exception {
        String ruhe = System.getProperty("testruhe");
        java.util.function.BooleanSupplier bewegungVorher = Bewegung.an;
        boolean[] sterne = {false};
        Bewegung.an = () -> sterne[0];
        Stage[] fenster = new Stage[1];
        SternenHimmel[] himmel = new SternenHimmel[1];
        try {
            System.clearProperty("testruhe");
            imFx(() -> {
                himmel[0] = new SternenHimmel(1280, 820);
                fenster[0] = new Stage(StageStyle.UNDECORATED);
                fenster[0].setScene(new Scene(new StackPane(himmel[0]), 1280, 820));
                fenster[0].setX(-20_000); // nie auf dem Bildschirm
                fenster[0].setY(-20_000);
                fenster[0].show();
            });
            double ohne = messen();
            imFx(() -> {
                sterne[0] = true;
                himmel[0].laufen();
            });
            double mit = messen();
            imFx(() -> assertThat(himmel[0].laeuftFuerTest()).as("der Takt lief während der Messung").isTrue());
            String bericht = String.format(java.util.Locale.GERMAN,
                    "Sternenhimmel im Leerlauf (je 10 s, %d Kerne): ohne Sterne %.2f %%, mit Sternen %.2f %% der ganzen CPU%n",
                    Runtime.getRuntime().availableProcessors(), ohne, mit);
            java.nio.file.Files.createDirectories(java.nio.file.Path.of("target"));
            java.nio.file.Files.writeString(java.nio.file.Path.of("target/messung-sterne.txt"), bericht);
            assertThat(mit).as(bericht).isLessThan(5);
        } finally {
            if (ruhe != null) {
                System.setProperty("testruhe", ruhe);
            }
            Bewegung.an = bewegungVorher;
            imFx(() -> {
                if (fenster[0] != null) {
                    fenster[0].hide();
                }
            });
        }
    }

    /** CPU des ganzen Prozesses in Prozent aller Kerne über 10 s. */
    private static double messen() throws InterruptedException {
        com.sun.management.OperatingSystemMXBean os = (com.sun.management.OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean();
        long cpuVorher = os.getProcessCpuTime();
        long wandVorher = System.nanoTime();
        Thread.sleep(10_000); // Messfenster (kein Warten auf eine Bedingung: gemessen wird der Leerlauf selbst)
        long cpu = os.getProcessCpuTime() - cpuVorher;
        long wand = System.nanoTime() - wandVorher;
        return 100.0 * cpu / wand / Runtime.getRuntime().availableProcessors();
    }
}
