package de.studienplaner.ui;

import de.studienplaner.service.ImportText;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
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
        Formularbausteine.GrundKnopf weiterMitGrund = new Formularbausteine.GrundKnopf(weiterKnopf);
        // Fehlerkonzept: Fehlt etwas, ist Weiter grau und klickbar; der Klick zeigt den Grund als Blase am Knopf.
        weiterKnopf.setOnAction(event -> {
            String fehler = weiterMitGrund.fehler();
            if (fehler != null) {
                FehlerKonzept.amKnopf(fehler, weiterMitGrund);
            } else {
                weiter.run();
            }
        });
        Button abbrechenKnopf = new Button(ImportText.ABBRECHEN);
        abbrechenKnopf.setOnAction(event -> abbrechen.run());
        HBox zeile = new HBox(8, zurueckMitGrund, weiterMitGrund, abbrechenKnopf);
        zeile.setAlignment(Pos.CENTER_LEFT);
        return new Knoepfe(zurueckMitGrund, weiterMitGrund, abbrechenKnopf, PanelFuss.fuss(zeile));
    }

    /** Der Weiter-Knopf ist die Hauptaktion, sobald er nutzbar ist; sonst bleibt er grau und klickbar, die Blase nennt den Grund. */
    static void weiterSetzen(Formularbausteine.GrundKnopf knopf, String grund) {
        knopf.setFehler(grund);
    }

}
