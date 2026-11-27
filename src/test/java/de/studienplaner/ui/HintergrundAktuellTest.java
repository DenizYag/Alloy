package de.studienplaner.ui;

import de.studienplaner.service.Navigationsziel;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static de.studienplaner.ui.ImportAblaufTest.imFx;
import static org.assertj.core.api.Assertions.assertThat;

/** P6: Ein Ergebnis aus dem Hintergrund gilt nur, solange die Ansicht in der Szene hängt und ihr Stand unverändert ist (Neu würfeln). */
@Tag("ui")
class HintergrundAktuellTest {

    @Test
    void ergebnisNachSeitenwechselOderAenderungWirdVerworfen() throws Exception {
        imFx(() -> {
            StackPane ansicht = new StackPane();
            StackPane wurzel = new StackPane(ansicht);
            new Scene(wurzel, 200, 100);
            assertThat(HintergrundArbeit.nochAktuell(ansicht, "Stand 1", "Stand 1")).as("gleiche Seite, gleicher Stand").isTrue();
            assertThat(HintergrundArbeit.nochAktuell(ansicht, "Stand 1", "Stand 2")).as("Entwurf geändert").isFalse();
            wurzel.getChildren().clear();
            assertThat(HintergrundArbeit.nochAktuell(ansicht, "Stand 1", "Stand 1")).as("Seite gewechselt").isFalse();
        });
    }

    @Test
    void reiterwechselVerwirftNichtNurDasVerlassenDerSeite() throws Exception {
        imFx(() -> {
            // P7: Lifestyle (Oberreiter) > Finanzen (Unterreiter) > Einnahmen und Ausgaben; die ganze Seite ist der äußerste Reiter
            StackPane[] finanzAnsicht = {null};
            ReiterSeite finanzen = new ReiterSeite(java.util.List.of(
                    new ReiterSeite.Reiter("Einnahmen und Ausgaben", Navigationsziel.FINANZEN, () -> finanzAnsicht[0] = new StackPane()),
                    new ReiterSeite.Reiter("Auswertung", Navigationsziel.FINANZEN, StackPane::new)), 0, z -> { }, true);
            ReiterSeite lifestyle = new ReiterSeite(java.util.List.of(
                    new ReiterSeite.Reiter("Finanzen", Navigationsziel.FINANZEN, () -> finanzen),
                    new ReiterSeite.Reiter("Schlaf", Navigationsziel.SCHLAF, StackPane::new)), 0, z -> { });
            StackPane wurzel = new StackPane(lifestyle);
            new Scene(wurzel, 400, 300);
            javafx.scene.Node seite = HintergrundArbeit.seite(finanzAnsicht[0]);
            assertThat(seite).isSameAs(lifestyle);
            finanzen.waehlen(1);
            assertThat(finanzAnsicht[0].getScene()).as("die Ansicht selbst ist weg").isNull();
            assertThat(HintergrundArbeit.nochAufSeite(seite)).as("Reiterwechsel in Finanzen").isTrue();
            lifestyle.waehlen(1);
            assertThat(HintergrundArbeit.nochAufSeite(seite)).as("Reiterwechsel in Lifestyle").isTrue();
            wurzel.getChildren().clear();
            assertThat(HintergrundArbeit.nochAufSeite(seite)).as("Seite verlassen").isFalse();
            // ohne Reiter-Seite (schmale Tests) ist die Ansicht selbst die Seite
            StackPane allein = new StackPane();
            assertThat(HintergrundArbeit.seite(allein)).isSameAs(allein);
        });
    }
}
