package de.studienplaner.ui;

import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.layout.HBox;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import java.util.function.IntPredicate;

/**
 * Die Schrittanzeige oben in einem Ablauf (Import, Lernplan): eine Reihe Knöpfe "1 Name", fertige mit Haken, der aktuelle hervorgehoben,
 * nicht erreichbare grau mit dem Grund als Tooltip (der Klick tut dann nichts). Gleiches Aussehen überall (CSS import-schritt-*).
 */
final class SchrittAnzeige extends HBox {

    private final List<Button> knoepfe = new ArrayList<>();

    SchrittAnzeige(int anzahl, IntConsumer klick) {
        super(6);
        setPadding(new Insets(12, 15, 0, 15));
        for (int i = 0; i < anzahl; i++) {
            int index = i;
            Button knopf = new Button();
            knopf.getStyleClass().add("import-schritt");
            knopf.setOnAction(event -> klick.accept(index));
            knoepfe.add(knopf);
            getChildren().add(knopf);
        }
    }

    List<Button> knoepfe() {
        return knoepfe;
    }

    /**
     * @param text      Beschriftung eines Schritts (Index, fertig)
     * @param sperrGrund warum der Schritt nicht erreichbar ist; null = erreichbar
     */
    void aktualisieren(int aktuell, IntPredicate fertig, IntFunction<String> sperrGrund, BiFunction<Integer, Boolean, String> text) {
        for (int i = 0; i < knoepfe.size(); i++) {
            Button knopf = knoepfe.get(i);
            boolean istAktuell = i == aktuell;
            String grund = istAktuell ? null : sperrGrund.apply(i);
            knopf.setText(text.apply(i, !istAktuell && fertig.test(i)));
            knopf.getStyleClass().removeAll("import-schritt-aktiv", "import-schritt-fertig", "import-schritt-gesperrt");
            if (istAktuell) {
                knopf.getStyleClass().add("import-schritt-aktiv");
            } else if (grund != null) {
                knopf.getStyleClass().add("import-schritt-gesperrt");
            } else if (fertig.test(i)) {
                knopf.getStyleClass().add("import-schritt-fertig");
            }
            knopf.setTooltip(grund == null ? null : TooltipFabrik.geteilt(grund));
        }
    }
}
