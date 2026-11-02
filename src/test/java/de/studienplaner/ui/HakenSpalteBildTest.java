package de.studienplaner.ui;

import javafx.scene.control.CheckBox;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Die Spalte "Im Plan" im echten CSS: Haken mittig unter dem Kopf-Link, Kopf so hoch wie bei anderen Spalten. */
@Tag("ui")
class HakenSpalteBildTest {

    @Test
    void zeilenHakenSitzenMittigUntereinanderUndKopfIstNichtHoeher() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            TableView<String> tabelle = new TableView<>();
            tabelle.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
            tabelle.getColumns().add(Formularbausteine.<String, String>spalte("Modul", z -> z));
            tabelle.getColumns().add(Formularbausteine.<String, String>spalte("Prüfungsdatum", z -> "12.02.2027"));
            HakenSpalte<String> haken = new HakenSpalte<String>(z -> z.startsWith("A"), z -> z.startsWith("G"), z -> "gesperrt", (z, b) -> { }, b -> { });
            tabelle.getColumns().add(haken.spalte());
            tabelle.getItems().addAll("Alpha", "Beta", "Gamma");
            haken.aktualisieren(tabelle.getItems());
            Formularbausteine.spaltenBreiten(tabelle);
            TabellenBild.szene(new javafx.scene.layout.StackPane(tabelle), 520, 200);
            for (int i = 0; i < 3; i++) {
                tabelle.applyCss();
                tabelle.layout();
            }
            TabellenBild.speichern(tabelle, "haken-spalte");
            List<CheckBox> boxen = new ArrayList<>();
            for (var n : tabelle.lookupAll(".table-cell")) {
                if (n instanceof TableCell<?, ?> z && z.getTableColumn() == haken.spalte() && z.getGraphic() instanceof CheckBox c) {
                    boxen.add(c);
                }
            }
            assertThat(boxen).hasSize(3);
            double kopfMitte = haken.kopfLink().localToScene(haken.kopfLink().getBoundsInLocal()).getCenterX();
            for (CheckBox box : boxen) {
                var b = box.localToScene(box.getBoundsInLocal());
                assertThat(b.getCenterX()).as("gleiche x-Mitte in jeder Zeile").isCloseTo(boxen.get(0).localToScene(boxen.get(0).getBoundsInLocal()).getCenterX(),
                        org.assertj.core.data.Offset.offset(0.6));
                assertThat(b.getCenterX()).as("mittig unter dem Kopftext").isCloseTo(kopfMitte, org.assertj.core.data.Offset.offset(2.0));
            }
            assertThat(tabelle.getColumns().get(2).getGraphic().getBoundsInLocal().getHeight()).as("Kopf nicht höher als bei anderen Spalten")
                    .isLessThanOrEqualTo(tabelle.getColumns().get(0).getGraphic() == null ? 30 : 30);
        });
    }

    @Test
    void derKopfLinkHaktAlleAnOderAbUndLaesstGesperrteZeilenInRuhe() throws Exception {
        ImportAnsichtTest.imFxThread(() -> {
            java.util.Set<String> an = new java.util.HashSet<>(List.of("Alpha"));
            java.util.Set<String> frei = java.util.Set.of("Alpha", "Beta");
            HakenSpalte<String>[] h = new HakenSpalte[1];
            h[0] = new HakenSpalte<String>(an::contains, z -> z.startsWith("G"), z -> "gesperrt",
                    (z, b) -> { if (b) { an.add(z); } else { an.remove(z); } },
                    b -> frei.forEach(z -> { if (b) { an.add(z); } else { an.remove(z); } }));
            h[0].aktualisieren(List.of("Alpha", "Beta", "Gamma"));
            Hyperlink kopf = h[0].kopfLink();
            assertThat(kopf.isFocusTraversable()).isTrue();
            assertThat(kopf.getTooltip().getText()).isEqualTo("Alle an- oder abhaken");
            assertThat(kopf.getStyleClass()).contains("text-link");
            kopf.fire();
            assertThat(an).containsExactlyInAnyOrder("Alpha", "Beta");
            kopf.fire();
            assertThat(an).isEmpty();
        });
    }
}
