package de.studienplaner.ui;

import de.studienplaner.service.Sprache;

import de.studienplaner.service.MeldungsAblauf;
import javafx.animation.Animation;
import javafx.animation.FadeTransition;
import javafx.animation.KeyFrame;
import javafx.animation.ParallelTransition;
import javafx.animation.Timeline;
import javafx.animation.TranslateTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.util.Duration;

import java.util.Optional;

/**
 * Die EINE Meldung der ganzen App (Speichern, Löschen, Hinweise, Fehler der Tabellenbearbeitung): eine Karte als Overlay über
 * dem Inhalt am unteren Rand. Sie liegt in einer eigenen Ebene des Fensters, verschiebt also nichts und ändert die Fensterhöhe
 * nie; der feste Platz unten gehört dem Profilzähler. Sie gleitet in 200 ms von unten ein (mit Einblenden), bleibt stehen
 * (Erfolg 3 s, sonst 6 s, mit Aktion bis zum Schließen oder eigene Dauer; Dauer in {@link MeldungsAblauf}) und gleitet wieder hinaus. Eine neue Meldung ersetzt die laufende,
 * die Maus darüber hält die Zeit an, das ✕ schließt sie. Sie nimmt nie den Fokus. Farben und Maße stehen in studienplaner.css.
 */
final class Statusband {

    private static final double MAX_BREITE = 520;
    private static final double UNTEN = 44;      // Abstand zum unteren Rand: über der Leiste mit dem Profilzähler
    private static final double WEG = 28;        // so weit unter ihrem Platz startet und endet die Bewegung
    private static final Duration BEWEGUNG = Duration.millis(200);
    private static final long TAKT_MS = 100;
    /** Die Meldung nach dem PDF-Speichern mit "Ordner öffnen" (die Dauer selbst steht in {@link MeldungsAblauf}). */
    static final long DAUER_PDF_GESPEICHERT_MS = MeldungsAblauf.DAUER_PDF_GESPEICHERT_MS;

    private static final MeldungsAblauf ABLAUF = new MeldungsAblauf();
    private static final Label SYMBOL = new Label();
    private static final Label TEXT = new Label();
    // Die Aktion neben dem Text (nur bei zeigenMitAktion sichtbar), zum Beispiel "Stand übernehmen".
    private static final Hyperlink AKTION = new Hyperlink();
    private static Runnable aktionLauf;
    private static long gezaehlt;
    private static MeldungBox.Typ letzterTyp;
    private static String letzterText;
    private static long letzteDauerMs;
    private static HBox karte;
    private static Timeline takt;
    private static Animation bewegung;

    private Statusband() {
    }

    /** Wird einmal von StudienplanerFx aufgerufen: die Ebene, die über den Inhalt gelegt wird. */
    static Node installieren() {
        TEXT.setWrapText(true);
        TEXT.setMinHeight(Region.USE_PREF_SIZE);
        TEXT.setMaxWidth(MAX_BREITE - 90);
        TEXT.getStyleClass().add("meldung-text");
        HBox.setHgrow(TEXT, Priority.ALWAYS);
        Label schliessen = new Label(Symbole.ENTFERNEN);
        schliessen.getStyleClass().add("meldung-schliessen");
        schliessen.setCursor(Cursor.HAND);
        schliessen.setTooltip(TooltipFabrik.geteilt(Sprache.t("Schließen", "Close")));
        schliessen.setOnMouseClicked(event -> schliessen());

        AKTION.getStyleClass().add("meldung-aktion");
        AKTION.setOnAction(event -> {
            Runnable lauf = aktionLauf;
            schliessen();
            if (lauf != null) {
                lauf.run();
            }
        });
        Formularbausteine.sichtbar(AKTION, false);

        karte = new HBox(10, SYMBOL, TEXT, AKTION, schliessen);
        karte.getStyleClass().add("meldung-karte");
        karte.setAlignment(Pos.CENTER_LEFT);
        karte.setMaxWidth(MAX_BREITE);
        karte.setMaxHeight(Region.USE_PREF_SIZE);
        karte.setFocusTraversable(false);
        karte.setVisible(false);
        karte.setOnMouseEntered(event -> ABLAUF.pausieren());
        karte.setOnMouseExited(event -> ABLAUF.fortsetzen());

        takt = new Timeline(new KeyFrame(Duration.millis(TAKT_MS), event -> {
            if (ABLAUF.tick(TAKT_MS)) {
                bewegen(false);
            }
        }));
        takt.setCycleCount(Animation.INDEFINITE);

        StackPane ebene = new StackPane(karte);
        StackPane.setAlignment(karte, Pos.BOTTOM_CENTER);
        StackPane.setMargin(karte, new Insets(0, 0, UNTEN, 0));
        ebene.setPickOnBounds(false); // Klicks neben der Karte gehen durch zum Inhalt darunter
        return ebene;
    }

    /** Gibt es die Meldung? (Ohne sie, etwa in Tests, passiert nichts.) */
    static boolean aktiv() {
        return karte != null;
    }

    /** Zeigt eine Meldung und ersetzt die laufende. Ein leerer Text schließt sie. */
    static void zeigen(MeldungBox.Typ typ, String text) {
        zeigen(typ, text, null, null, null, MeldungsAblauf.dauer(MeldungsAblauf.Art.valueOf(typ.name()), text));
    }

    /**
     * Eine Meldung mit einer Aktion ({@code aktionText} als Link neben dem Text). Sie bleibt stehen, bis der Nutzer sie schließt oder die
     * Aktion wählt; die Aktion läuft nach dem Schließen.
     */
    static void zeigenMitAktion(MeldungBox.Typ typ, String text, String aktionText, String aktionTipp, Runnable aktion) {
        zeigen(typ, text, aktionText, aktionTipp, aktion, MeldungsAblauf.DAUERHAFT);
    }

    /** Wie {@link #zeigenMitAktion(MeldungBox.Typ, String, String, String, Runnable)}, aber sie geht nach {@code dauerMs} von selbst. */
    static void zeigenMitAktion(MeldungBox.Typ typ, String text, String aktionText, String aktionTipp, Runnable aktion, long dauerMs) {
        zeigen(typ, text, aktionText, aktionTipp, aktion, dauerMs);
    }

    /** Die Dauer der zuletzt gezeigten Meldung in Millisekunden (auch ohne Fenster, für Tests). */
    static long letzteDauerMs() {
        return letzteDauerMs;
    }

    /** Wie oft eine Meldung gezeigt wurde (auch ohne Fenster, etwa in Tests): Wer wissen will, ob ein Ablauf selbst gemeldet hat, vergleicht. */
    static long gezaehlt() {
        return gezaehlt;
    }

    /** Die Art der zuletzt gezeigten Meldung (null = noch keine). */
    static MeldungBox.Typ letzterTyp() {
        return letzterTyp;
    }

    /** Der Text der zuletzt gezeigten Meldung (null = noch keine). */
    static String letzterText() {
        return letzterText;
    }

    private static void zeigen(MeldungBox.Typ typ, String text, String aktionText, String aktionTipp, Runnable aktion, long dauerMs) {
        gezaehlt++;
        letzterTyp = typ;
        letzterText = text;
        letzteDauerMs = dauerMs;
        if (karte == null) {
            return;
        }
        Optional<MeldungsAblauf.Meldung> meldung = ABLAUF.zeigen(MeldungsAblauf.Art.valueOf(typ.name()), text, dauerMs);
        aktionLauf = meldung.isPresent() ? aktion : null;
        AKTION.setText(aktionText == null ? "" : aktionText);
        AKTION.setTooltip(aktionTipp == null ? null : TooltipFabrik.geteilt(aktionTipp));
        Formularbausteine.sichtbar(AKTION, meldung.isPresent() && aktion != null);
        if (meldung.isEmpty()) {
            bewegen(false);
            return;
        }
        for (MeldungBox.Typ art : MeldungBox.Typ.values()) {
            karte.getStyleClass().remove("meldung-" + art.name().toLowerCase());
        }
        karte.getStyleClass().add("meldung-" + typ.name().toLowerCase());
        SYMBOL.setText(typ == MeldungBox.Typ.HINWEIS ? "ⓘ" : typ.symbol());
        SYMBOL.getStyleClass().setAll("meldung-symbol");
        TEXT.setText(text);
        bewegen(true);
        takt.playFromStart();
    }

    private static void schliessen() {
        ABLAUF.schliessen();
        bewegen(false);
    }

    /** Gleitet ein (von unten, mit Einblenden) oder hinaus; eine laufende Bewegung geht von ihrem jetzigen Stand weiter. */
    private static void bewegen(boolean ein) {
        if (bewegung != null) {
            bewegung.stop();
        }
        if (!ein && !karte.isVisible()) {
            takt.stop();
            return;
        }
        if (!karte.isVisible()) {
            karte.setTranslateY(WEG);
            karte.setOpacity(0);
            karte.setVisible(true);
        }
        TranslateTransition schieben = new TranslateTransition(BEWEGUNG, karte);
        schieben.setToY(ein ? 0 : WEG);
        FadeTransition blenden = new FadeTransition(BEWEGUNG, karte);
        blenden.setToValue(ein ? 1 : 0);
        ParallelTransition beides = new ParallelTransition(schieben, blenden);
        if (!ein) {
            takt.stop();
            beides.setOnFinished(event -> karte.setVisible(false));
        }
        bewegung = beides;
        beides.play();
    }
}
