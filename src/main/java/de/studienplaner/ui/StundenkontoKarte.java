package de.studienplaner.ui;

import de.studienplaner.service.Stundenkonto;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/**
 * Die Statuskarte oben im Stundenkonto: Die Antwort auf "Bin ich im Plus oder Minus?". Links ein großes Zeichen (▲ Plus, ▼ Minus,
 * ● ausgeglichen), daneben die Beschriftung, die große Zahl und ein Satz in Klartext; rechts die Prognose zum Monatsende und
 * was vereinbart ist. Hintergrund und Farben kommen aus der CSS-Datei (konto-karte, karte-plus/-minus).
 */
final class StundenkontoKarte extends HBox {

    StundenkontoKarte(Stundenkonto.Ergebnis konto) {
        int stand = konto.kontostandMinuten();
        getStyleClass().add("konto-karte");
        Stundenkonto.Vorzeichen vorzeichen = Stundenkonto.vorzeichen(stand);
        getStyleClass().add(switch (vorzeichen) {
            case PLUS -> "karte-plus";
            case MINUS -> "karte-minus";
            case NULL -> "karte-null";
        });

        Label symbol = new Label(switch (vorzeichen) {
            case PLUS -> "▲";
            case MINUS -> "▼";
            case NULL -> "●";
        });
        symbol.getStyleClass().addAll("karte-symbol", klasse(vorzeichen));

        Label beschriftung = new Label("Stand der abgeschlossenen Monate");
        beschriftung.getStyleClass().add("karte-beschriftung");
        Label zahl = StundenkontoBlock.wert(stand, true, "");
        zahl.getStyleClass().add("karte-zahl");
        StatusSymbol.hinweisAn(zahl, "Startsaldo" + (konto.startsaldoMinuten() != 0 ? " (" + Stundenkonto.vorzeichenText(
                konto.startsaldoMinuten()) + ")" : "") + " plus alle Differenzen der abgeschlossenen Monate.");
        Label satz = new Label(Stundenkonto.klartext(stand));
        satz.getStyleClass().add("karte-satz");
        satz.setWrapText(true);
        VBox mitte = new VBox(2, beschriftung, zahl, satz);
        HBox.setHgrow(mitte, Priority.ALWAYS);

        VBox fakten = new VBox(8);
        fakten.setAlignment(Pos.CENTER_LEFT);
        if (konto.laufend() != null) {
            int ende = konto.kontoVoraussichtlichMinuten();
            Label wert = StundenkontoBlock.wert(ende, true, "");
            wert.getStyleClass().add("karte-fakt-wert");
            StatusSymbol.hinweisAn(wert, "Stand der abgeschlossenen Monate plus die Differenz des laufenden Monats (mit den "
                    + "geplanten Einsätzen bis Monatsende).");
            fakten.getChildren().add(fakt(Stundenkonto.endeBeschriftung(konto.laufend().monat()), wert));
        }
        Label vereinbart = new Label(Stundenkonto.vereinbartWert(konto.sollProWoche(), konto.sollProMonatMinuten()));
        vereinbart.getStyleClass().add("karte-fakt-wert");
        fakten.getChildren().add(fakt("Vereinbart", vereinbart));
        getChildren().addAll(symbol, mitte, fakten);
    }

    private static String klasse(Stundenkonto.Vorzeichen vorzeichen) {
        return switch (vorzeichen) {
            case PLUS -> "konto-plus";
            case MINUS -> "konto-minus";
            case NULL -> "konto-null";
        };
    }

    private static VBox fakt(String name, Label wert) {
        Label beschriftung = new Label(name);
        beschriftung.getStyleClass().add("karte-fakt-name");
        return new VBox(0, beschriftung, wert);
    }
}
