package de.studienplaner.ui;

import de.studienplaner.service.Sprache;

import de.studienplaner.service.AnsichtText;
import de.studienplaner.service.Stundenkonto;
import de.studienplaner.service.StundenkontoText;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.time.YearMonth;

/**
 * Die Statuskarte oben im Stundenkonto: Die Antwort auf "Bin ich im Plus oder Minus?". Links ein großes Zeichen (▲ Plus, ▼ Minus,
 * ● ausgeglichen), daneben "Dein Stundenkonto", die große Zahl mit Worten ("165,57 h im Minus"), EIN Satz ohne die Zahl zu wiederholen
 * und, klein und grau, bis wann gezählt wurde; rechts die Prognose zum Monatsende und was vereinbart ist. Die Texte kommen aus
 * {@link StundenkontoText}, Hintergrund und Farben aus der CSS-Datei (konto-karte, karte-plus/-minus).
 */
final class StundenkontoKarte extends HBox {

    StundenkontoKarte(Stundenkonto.Ergebnis konto, YearMonth heute) {
        int stand = konto.kontostandMinuten();
        StundenkontoText.Art art = StundenkontoText.art(stand);
        getStyleClass().addAll("konto-karte", switch (art) {
            case PLUS -> "karte-plus";
            case MINUS -> "karte-minus";
            case AUSGEGLICHEN -> "karte-null";
        });

        Label symbol = new Label(switch (art) {
            case PLUS -> "▲";
            case MINUS -> "▼";
            case AUSGEGLICHEN -> "●";
        });
        symbol.getStyleClass().addAll("karte-symbol", klasse(art));

        Label beschriftung = new Label(AnsichtText.DEIN_STUNDENKONTO);
        beschriftung.getStyleClass().add("karte-beschriftung");
        StundenkontoText.Anzeige anzeige = StundenkontoText.anzeige(stand);
        Label zahl = new Label(anzeige.zahl());
        zahl.getStyleClass().addAll("karte-zahl", klasse(art));
        HBox zahlZeile = new HBox(6, zahl);
        zahlZeile.setAlignment(Pos.BASELINE_LEFT);
        if (!anzeige.wort().isEmpty()) {
            Label wort = new Label(anzeige.wort());
            wort.getStyleClass().addAll("karte-wort", klasse(art));
            zahlZeile.getChildren().add(wort);
        }
        StatusSymbol.hinweisAn(zahlZeile, Sprache.t("Startsaldo", "Opening balance") + (konto.startsaldoMinuten() != 0 ? " (" + Stundenkonto.vorzeichenText(
                konto.startsaldoMinuten()) + ")" : "") + Sprache.t(" plus alle Differenzen der abgeschlossenen Monate.", " plus all differences of the completed months."));
        Label satz = new Label(StundenkontoText.satz(stand));
        satz.getStyleClass().add("karte-satz");
        satz.setWrapText(true);
        // der letzte abgeschlossene Monat steht in der Tabelle (neueste zuerst, der laufende Monat oben)
        YearMonth letzter = konto.monate().stream().filter(m -> !m.laufend()).map(Stundenkonto.Monat::monat).findFirst().orElse(null);
        Label gezaehlt = new Label(StundenkontoText.gezaehltBis(letzter, heute));
        gezaehlt.getStyleClass().add("karte-beschriftung");
        VBox mitte = new VBox(2, beschriftung, zahlZeile, satz, gezaehlt);
        HBox.setHgrow(mitte, Priority.ALWAYS);

        VBox fakten = new VBox(8);
        fakten.setAlignment(Pos.CENTER_LEFT);
        if (konto.laufend() != null) {
            int ende = konto.kontoVoraussichtlichMinuten();
            Label prognose = new Label(StundenkontoText.endeVoraussichtlich(konto.laufend().monat(), ende, heute));
            prognose.getStyleClass().addAll("karte-fakt", klasse(StundenkontoText.art(ende)));
            StatusSymbol.hinweisAn(prognose, Sprache.t("Stand der abgeschlossenen Monate plus die Differenz des laufenden Monats (mit den "
                    + "geplanten Einsätzen bis Monatsende).", "Position of the completed months plus the difference of the current month (with the "
                    + "planned shifts until month end)."));
            fakten.getChildren().add(prognose);
        }
        Label vereinbart = new Label(StundenkontoText.vereinbart(konto.sollProWoche(), konto.sollProMonatMinuten()));
        vereinbart.getStyleClass().add("karte-fakt");
        fakten.getChildren().add(vereinbart);
        getChildren().addAll(symbol, mitte, fakten);
    }

    private static String klasse(StundenkontoText.Art art) {
        return switch (art) {
            case PLUS -> "konto-plus";
            case MINUS -> "konto-minus";
            case AUSGEGLICHEN -> "konto-null";
        };
    }
}
