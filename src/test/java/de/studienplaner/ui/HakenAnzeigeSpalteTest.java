package de.studienplaner.ui;

import javafx.scene.Scene;
import javafx.scene.control.CheckBox;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableView;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Die Anzeige-Spalte "Lernplan" (Klausur-Planer): Haken nur bei Modulen im Plan, nicht klickbar, Tooltip nennt den Plan. */
@Tag("ui")
class HakenAnzeigeSpalteTest {

    @Test
    void hakenNurBeiModulenImPlanMitTooltipNichtKlickbarUndInDerSpaltenMitte() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            TableView<String> tabelle = new TableView<>();
            tabelle.getColumns().add(HakenSpalte.<String>anzeige("Lernplan", z -> z.startsWith("A"), z -> "Im Lernplan: Mein Plan"));
            tabelle.getItems().addAll("Alpha", "Beta", "Anton");
            Scene szene = new Scene(tabelle, 400, 300);
            szene.getStylesheets().add(HakenAnzeigeSpalteTest.class.getResource("/studienplaner.css").toExternalForm());
            for (int i = 0; i < 3; i++) {
                tabelle.applyCss();
                tabelle.layout();
            }
            assertThat(tabelle.getColumns().get(0).getText()).isEqualTo("Lernplan");
            List<TableCell<?, ?>> zellen = new ArrayList<>();
            for (var n : tabelle.lookupAll(".table-cell")) {
                if (n instanceof TableCell<?, ?> z && z.getTableColumn() == tabelle.getColumns().get(0) && !z.isEmpty()) {
                    zellen.add(z);
                }
            }
            assertThat(zellen).hasSize(3);
            assertThat(zellen).extracting(z -> z.getGraphic() != null).containsExactly(true, false, true);
            assertThat(zellen.get(0).getTooltip()).isNotNull();
            assertThat(zellen.get(1).getTooltip()).isNull();
            CheckBox box = (CheckBox) zellen.get(0).getGraphic();
            assertThat(box.isSelected()).isTrue();
            assertThat(box.isMouseTransparent()).isTrue();
            var zelle = zellen.get(0).localToScene(zellen.get(0).getBoundsInLocal());
            var kasten = box.localToScene(box.getBoundsInLocal());
            assertThat(kasten.getMinX() + kasten.getWidth() / 2).isCloseTo(zelle.getMinX() + zelle.getWidth() / 2,
                    org.assertj.core.data.Offset.offset(0.6));
        });
    }
}
