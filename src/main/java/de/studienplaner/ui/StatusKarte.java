package de.studienplaner.ui;

import de.studienplaner.service.EinleseZustand;
import de.studienplaner.service.ImportText;
import javafx.animation.FadeTransition;
import javafx.animation.PauseTransition;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

/**
 * Die Karte, die zeigt, wie das Einlesen eines Import-Schritts steht: Ladekreis, grüner Haken mit Ergebnis oder rotes Kreuz mit
 * einer Fehlermeldung. Sie zeigt nur an, was der {@link EinleseZustand} sagt; die Mindestdauer des Ladens regelt er. Beim Wechsel
 * der Art wird kurz überblendet.
 */
final class StatusKarte extends StackPane {

    private static final Duration UEBERBLENDEN = Duration.millis(150);

    private final EinleseZustand zustand;
    private final String fehlerTipp;
    private final PauseTransition nachladen = new PauseTransition();
    private EinleseZustand.Art angezeigt;
    private String angezeigterText = "";
    private Runnable geaendert = () -> { };
    private Runnable erneut;

    /** @param fehlerTipp der Satz, was der Nutzer bei einem Fehler tun kann */
    StatusKarte(EinleseZustand zustand, String fehlerTipp) {
        this.zustand = zustand;
        this.fehlerTipp = fehlerTipp;
        getStyleClass().add("status-karte");
        setAlignment(Pos.CENTER_LEFT);
        nachladen.setOnFinished(e -> aktualisieren());
        aktualisieren();
    }

    /** Bei einem zu langen Lesen zeigt die Karte "Erneut versuchen" und ruft das hier. */
    void erneutBei(Runnable aktion) {
        this.erneut = aktion;
    }

    /** Wird gerufen, wenn sich die angezeigte Art ändert (auch durch das Ende der Mindestdauer des Ladens). */
    void beiAenderung(Runnable aktion) {
        this.geaendert = aktion;
    }

    /** Zeigt den aktuellen Zustand; ist ein Ergebnis noch zurückgehalten, kommt es nach der Restzeit von selbst. */
    void aktualisieren() {
        // Der Zeitgeber wird VOR dem frühen Ausstieg gesetzt: Kommt ein Ergebnis während der Mindestdauer, ändert sich die Anzeige
        // noch nicht, muss aber später von selbst wechseln (Ursache des hängenden "Wird gelesen" beim schnellen Leistungskonto).
        long wechselIn = zustand.naechsterWechselMs();
        if (wechselIn > 0) {
            nachladen.setDuration(Duration.millis(wechselIn));
            nachladen.playFromStart();
        } else {
            nachladen.stop();
        }
        EinleseZustand.Art art = zustand.art();
        String text = zustand.text();
        if (art == angezeigt && text.equals(angezeigterText)) {
            return;
        }
        boolean wechsel = art != angezeigt;
        angezeigt = art;
        angezeigterText = text;
        if (wechsel) {
            geaendert.run();
        }
        getStyleClass().removeAll("status-ok", "status-fehler");
        getChildren().clear();
        switch (art) {
            case LAEDT -> getChildren().add(laden());
            case FERTIG -> {
                getStyleClass().add("status-ok");
                getChildren().add(fertig(text));
            }
            case FEHLER -> {
                getStyleClass().add("status-fehler");
                getChildren().add(fehler(text));
            }
            default -> { }
        }
        if (wechsel && art != EinleseZustand.Art.LEER) {
            FadeTransition blende = new FadeTransition(UEBERBLENDEN, this);
            blende.setFromValue(0.0);
            blende.setToValue(1.0);
            blende.play();
        }
    }

    private static HBox laden() {
        ProgressIndicator kreis = new ProgressIndicator();
        kreis.getStyleClass().add("status-lade");
        Label text = new Label(ImportText.WIRD_GELESEN);
        text.getStyleClass().add("status-text");
        HBox zeile = new HBox(10, kreis, text);
        zeile.setAlignment(Pos.CENTER_LEFT);
        return zeile;
    }

    private static HBox fertig(String ergebnis) {
        return zeile(Symbole.ERLEDIGT, "status-ok", ImportText.ERFOLG, "status-titel", ImportText.WEITER_HINWEIS, ergebnis);
    }

    private HBox fehler(String meldung) {
        HBox zeile = zeile(Symbole.ENTFERNEN, "status-fehler", meldung, "status-text", fehlerTipp, null);
        if (zustand.zuLang() && erneut != null) {
            Button knopf = new Button(ImportText.ERNEUT_VERSUCHEN);
            knopf.setOnAction(e -> erneut.run());
            zeile.getChildren().add(knopf);
        }
        return zeile;
    }

    private static HBox zeile(String zeichen, String art, String kopf, String kopfStil, String zweite, String dritte) {
        Label kreis = new Label(zeichen);
        kreis.getStyleClass().addAll("status-kreis", art);
        Label oben = text(kopf, kopfStil);
        VBox spalte = new VBox(2, oben, text(zweite, "status-text"));
        if (dritte != null && !dritte.isBlank()) {
            spalte.getChildren().add(text(dritte, "status-ergebnis"));
        }
        HBox zeile = new HBox(12, kreis, spalte);
        zeile.setAlignment(Pos.CENTER_LEFT);
        return zeile;
    }

    private static Label text(String inhalt, String stil) {
        Label label = new Label(inhalt);
        label.getStyleClass().add(stil);
        label.setWrapText(true);
        label.setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
        return label;
    }

    EinleseZustand.Art angezeigtFuerTest() {
        return angezeigt;
    }
}
