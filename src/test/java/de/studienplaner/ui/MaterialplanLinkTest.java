package de.studienplaner.ui;

import de.studienplaner.model.ModulStatus;
import de.studienplaner.model.Semesterlage;
import de.studienplaner.model.Studiengang;
import de.studienplaner.model.Wertung;
import de.studienplaner.service.MaterialplanText;
import de.studienplaner.service.ModulZeile;
import de.studienplaner.service.Warnstufe;
import javafx.scene.Scene;
import javafx.scene.control.Hyperlink;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/** Der Link "Materialplan ›" im Modul-Panel: bei einem bestandenen Modul grau, aber klickbar (Blase "Modul ist bestanden", kein Formular). Erfundene Daten. */
@Tag("ui")
class MaterialplanLinkTest {

    private static ModulZeile zeile(ModulStatus status) {
        return new ModulZeile(1L, "Beispielmodul Alpha", 6, 2, List.of(), Semesterlage.WINTER, null, null, null, status, null, 0, 4, false,
                1, Warnstufe.KEINE, "", false, null, 0, null, Wertung.NORMAL, null);
    }

    private static Hyperlink link(VBox panel) {
        return panel.lookupAll(".hyperlink").stream().filter(n -> n instanceof Hyperlink h && MaterialplanText.LINK.equals(h.getText()))
                .map(n -> (Hyperlink) n).findFirst().orElseThrow();
    }

    private static VBox imFenster(VBox panel) {
        StackPane huelle = new StackPane(panel, Sprechblase.installieren());
        Scene szene = new Scene(huelle, 1280, 820);
        szene.getStylesheets().add(MaterialplanLinkTest.class.getResource("/studienplaner.css").toExternalForm());
        huelle.applyCss();
        huelle.layout();
        return panel;
    }

    @Test
    void beiEinemBestandenenModulIstDerLinkGrauKlickbarUndZeigtEineBlaseStattDesFormulars() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            AtomicInteger geoeffnet = new AtomicInteger();
            VBox panel = imFenster(PanelInhalte.modul(zeile(ModulStatus.BESTANDEN), null, new Studiengang("Beispielfach", 180, 6), () -> { }, () -> { },
                    geoeffnet::incrementAndGet));
            Hyperlink link = link(panel);
            long still = Statusband.gezaehlt();

            assertThat(link.getStyleClass()).as("grau, aber ein Link").contains("text-link", "text-link-gesperrt");
            assertThat(link.isDisable()).as("klickbar").isFalse();
            link.fire();
            assertThat(geoeffnet.get()).as("das Formular öffnet nicht").isZero();
            assertThat(Sprechblase.anzahl()).as("eine Blase am Link").isEqualTo(1);
            assertThat(Statusband.gezaehlt()).as("nichts im Statusband").isEqualTo(still);
            assertThat(panel.getScene().getRoot().lookupAll(".sprechblase").stream().map(n -> ((javafx.scene.control.Label) n).getText()))
                    .containsExactly(MaterialplanText.BESTANDEN);
            Sprechblase.schliessen();
        });
    }

    @Test
    void beiEinemOffenenModulOeffnetDerLinkDasFormular() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            AtomicInteger geoeffnet = new AtomicInteger();
            VBox panel = imFenster(PanelInhalte.modul(zeile(ModulStatus.OFFEN), null, new Studiengang("Beispielfach", 180, 6), () -> { }, () -> { },
                    geoeffnet::incrementAndGet));
            Hyperlink link = link(panel);
            assertThat(link.getStyleClass()).doesNotContain("text-link-gesperrt");
            link.fire();
            assertThat(geoeffnet.get()).isEqualTo(1);
            assertThat(Sprechblase.anzahl()).isZero();
        });
    }
}
