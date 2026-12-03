package de.studienplaner.ui;

import de.studienplaner.service.LebenRechnung;
import de.studienplaner.service.LebenService;
import de.studienplaner.service.VertragText;
import de.studienplaner.service.VertragsFrist;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.function.Consumer;

/**
 * Finanzen, Reiter „Verträge“: alle Verträge (monatliche Buchungen mit Laufzeit) als Karten mit Betrag, Laufzeit, Kündigungsfrist und dem Badge
 * „kündbar bis“ (Warnung ab {@link VertragsFrist#WARN_TAGE} Tagen vorher). ✎ öffnet die Buchung in „Einnahmen und Ausgaben“. Rechnet nichts selbst.
 */
final class VertragAnsicht extends ScrollPane {

    VertragAnsicht(LebenService dienst, Long profilId, Consumer<Long> bearbeiten) {
        VBox karten = new VBox(8);
        karten.setPadding(new Insets(15));
        karten.getChildren().add(Formularbausteine.ueberschrift(VertragText.REITER));
        var staende = VertragsFrist.staende(dienst.vertraege(profilId), dienst.heute());
        if (staende.isEmpty()) {
            Label leer = new Label(VertragText.LEER);
            leer.setWrapText(true);
            leer.getStyleClass().add("optionen-erklaerung");
            karten.getChildren().add(leer);
        }
        for (VertragsFrist.Stand s : staende) {
            karten.getChildren().add(karte(dienst, s, bearbeiten));
        }
        setContent(karten);
        setFitToWidth(true);
    }

    private static VBox karte(LebenService dienst, VertragsFrist.Stand s, Consumer<Long> bearbeiten) {
        VertragsFrist.Vertrag v = s.vertrag();
        Label name = new Label(v.name());
        name.getStyleClass().add("leben-wert");
        Label badge = new Label((s.bald() ? Symbole.WARNUNG + " " : "") + s.text());
        badge.getStyleClass().addAll("badge", s.bald() ? "badge-warnung" : "badge-gedaempft");
        if (s.bald()) {
            javafx.scene.control.Tooltip.install(badge, TooltipFabrik.neu(VertragText.baldTooltip()));
        }
        Button knopf = Formularbausteine.symbolKnopf(Symbole.BEARBEITEN, VertragText.BEARBEITEN, Formularbausteine.SYMBOL_GRAU);
        knopf.setOnAction(e -> bearbeiten.accept(v.id()));
        Region luecke = new Region();
        HBox.setHgrow(luecke, Priority.ALWAYS);
        HBox kopf = new HBox(8, name, luecke, badge, knopf);
        kopf.setAlignment(Pos.CENTER_LEFT);
        Label zeile = new Label(VertragText.betragMonat(LebenRechnung.euro(dienst.vertragBetrag(v.id()), false)) + "  ·  "
                + VertragText.laufzeitBis(s.laufzeitEnde()) + "  ·  " + VertragText.frist(v.frist()));
        zeile.setWrapText(true);
        zeile.getStyleClass().add("optionen-erklaerung");
        VBox karte = new VBox(4, kopf, zeile);
        karte.getStyleClass().add("glas-karte");
        karte.setPadding(new Insets(8, 12, 8, 12));
        return karte;
    }
}
