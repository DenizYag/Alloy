package de.studienplaner.ui;

import de.studienplaner.service.EffizienzText;
import de.studienplaner.service.Monatsabschluss;
import de.studienplaner.service.Navigationsziel;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;

/**
 * Phase 2 (11): die Checkliste zum Monatsende als kleines Fenster (das Menü bleibt, wie es ist). Jeder Punkt: ✓ (erledigt) oder ○ (offen),
 * der Satz, „Öffnen ›“ (führt über den einen Wechselweg hin) und ein Knopf zum Abhaken von Hand. „Für diesen Monat schließen“ merkt sich das;
 * „Später“ fragt beim nächsten Start wieder. Was erledigt ist, entscheidet {@link Monatsabschluss}.
 */
final class MonatsabschlussDialog {

    /** Was das Fenster braucht: der frische Stand, das Merken und der Wechsel. */
    interface Aktionen {
        Monatsabschluss.Stand stand();

        void merken(String eintrag, boolean an);

        void gehen(Navigationsziel ziel);
    }

    private final Stage fenster = new Stage();
    private final Aktionen aktionen;
    private final VBox punkte = new VBox(8);
    private final Label titel = Formularbausteine.ueberschrift("");
    private final Label stand = Formularbausteine.grauerText("");

    private MonatsabschlussDialog(Aktionen aktionen) {
        this.aktionen = aktionen;
    }

    static MonatsabschlussDialog zeigen(Window besitzer, Aktionen aktionen) {
        MonatsabschlussDialog d = fuerTest(aktionen);
        if (besitzer != null) {
            d.fenster.initOwner(besitzer);
            d.fenster.initModality(Modality.WINDOW_MODAL);
        }
        d.fenster.show();
        return d;
    }

    /** Ist das Fenster noch offen? */
    boolean offen() {
        return fenster.isShowing();
    }

    /** Für Tests: aufbauen, ohne zu zeigen. */
    static MonatsabschlussDialog fuerTest(Aktionen aktionen) {
        MonatsabschlussDialog d = new MonatsabschlussDialog(aktionen);
        d.aufbauen();
        return d;
    }

    private void aufbauen() {
        Button schliessen = new Button(EffizienzText.ABSCHLUSS_SCHLIESSEN);
        schliessen.getStyleClass().add("hauptknopf");
        schliessen.setOnAction(e -> {
            aktionen.merken(Monatsabschluss.ZU, true);
            fenster.close();
        });
        Button spaeter = new Button(EffizienzText.ABSCHLUSS_SPAETER);
        spaeter.setOnAction(e -> fenster.close());
        HBox knoepfe = new HBox(8, schliessen, spaeter);
        knoepfe.setAlignment(Pos.CENTER_LEFT);
        VBox inhalt = new VBox(12, new VBox(2, titel, stand), punkte, knoepfe);
        inhalt.setPadding(new Insets(16));
        inhalt.setPrefWidth(520);
        Scene szene = new Scene(new StackPane(inhalt, Sprechblase.installieren()));
        szene.getStylesheets().add(getClass().getResource("/studienplaner.css").toExternalForm());
        szene.setOnKeyPressed(e -> {
            if (e.getCode() == javafx.scene.input.KeyCode.ESCAPE) {
                fenster.close();
            }
        });
        fenster.setScene(szene);
        FensterRahmen.einrichten(fenster); // Runde 15: eigene Titelleiste statt der Windows-Leiste
        fenster.setResizable(false);
        neuZeichnen();
    }

    private void neuZeichnen() {
        Monatsabschluss.Stand s = aktionen.stand();
        String name = EffizienzText.abschlussTitel(s.monat());
        titel.setText(name);
        fenster.setTitle(name);
        stand.setText(EffizienzText.abschlussStand(s.erledigt(), s.punkte().size()));
        punkte.getChildren().clear();
        for (Monatsabschluss.Punkt p : s.punkte()) {
            Label zeichen = new Label(p.erledigt() ? Symbole.ERLEDIGT : Symbole.OFFEN);
            zeichen.getStyleClass().add(p.erledigt() ? "abschluss-erledigt" : "abschluss-offen");
            zeichen.setMinWidth(Region.USE_PREF_SIZE);
            Label satz = new Label(p.text());
            satz.setWrapText(true);
            satz.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(satz, Priority.ALWAYS);
            HBox zeile = new HBox(8, zeichen, satz, HilfeLink.aktion(EffizienzText.ABSCHLUSS_OEFFNEN, () -> {
                fenster.close();
                aktionen.gehen(p.ziel());
            }));
            if (!p.erledigt() || p.vonHand()) { // von Hand abhaken (oder den eigenen Haken wieder entfernen); was die Daten sagen, bleibt
                Button haken = Formularbausteine.symbolKnopf(p.vonHand() ? Symbole.ZURUECK : Symbole.ERLEDIGT,
                        p.vonHand() ? EffizienzText.ABSCHLUSS_ZURUECK : EffizienzText.ABSCHLUSS_ABHAKEN, "aktion-bearbeiten");
                haken.setOnAction(e -> {
                    aktionen.merken(p.art().name(), !p.vonHand());
                    neuZeichnen();
                });
                zeile.getChildren().add(haken);
            }
            zeile.setAlignment(Pos.CENTER_LEFT);
            punkte.getChildren().add(zeile);
        }
        fenster.sizeToScene();
    }

    /** Für Tests: die Zahl der gezeigten Punkte. */
    int punkteFuerTest() {
        return punkte.getChildren().size();
    }
}
