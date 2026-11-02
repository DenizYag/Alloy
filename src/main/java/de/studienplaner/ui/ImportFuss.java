package de.studienplaner.ui;

import de.studienplaner.service.ImportText;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

/**
 * Der Fuß jedes Schritts im Import (PanelFuss-Muster, überall gleich): "Zurück", "Weiter"
 * bzw. "Importieren" (die Hauptaktion). "Zurück" und "Weiter" ändern nie Daten, nur den Schritt.
 */
final class ImportFuss {

    private ImportFuss() {
    }

    /** Die Knöpfe des Fußes: Zurück (gesperrt im ersten Schritt, dann mit Grund), Weiter und Abbrechen. */
    record Knoepfe(Formularbausteine.GrundKnopf zurueck, Formularbausteine.GrundKnopf weiter, Button abbrechen, VBox fuss) {
    }

    static Knoepfe bauen(String weiterText, Runnable zurueck, Runnable weiter, Runnable abbrechen) {
        Button zurueckKnopf = new Button(ImportText.ZURUECK);
        zurueckKnopf.setOnAction(event -> zurueck.run());
        Formularbausteine.GrundKnopf zurueckMitGrund = new Formularbausteine.GrundKnopf(zurueckKnopf);
        zurueckMitGrund.setGrund(zurueck == null ? ImportText.ZURUECK_GRUND : null);
        Button weiterKnopf = new Button(weiterText);
        weiterKnopf.setOnAction(event -> weiter.run());
        Formularbausteine.GrundKnopf weiterMitGrund = new Formularbausteine.GrundKnopf(weiterKnopf);
        Label grund = new Label();
        grund.getStyleClass().add("fuss-grund");
        weiterMitGrund.grundSichtbarIn(grund);
        Button abbrechenKnopf = new Button(ImportText.ABBRECHEN);
        abbrechenKnopf.setOnAction(event -> abbrechen.run());
        HBox zeile = new HBox(8, zurueckMitGrund, weiterMitGrund, abbrechenKnopf);
        zeile.setAlignment(Pos.CENTER_LEFT);
        return new Knoepfe(zurueckMitGrund, weiterMitGrund, abbrechenKnopf, PanelFuss.fuss(zeile, grund)); // der Grund steht UNTER den Knöpfen, überall gleich
    }

    /** Der Weiter-Knopf ist die Hauptaktion, sobald er nutzbar ist; gesperrt bleibt er grau und nennt den Grund. */
    static void weiterSetzen(Formularbausteine.GrundKnopf knopf, String grund) {
        knopf.setGrund(grund);
        knopf.knopf().getStyleClass().remove("hauptknopf");
        if (grund == null) {
            knopf.knopf().getStyleClass().add("hauptknopf");
        }
    }

}
