package de.studienplaner.ui;

import de.studienplaner.service.KalenderTermin;
import javafx.animation.PauseTransition;
import javafx.geometry.Bounds;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.stage.Popup;
import javafx.util.Duration;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Popup mit Karten im Stil der Aufgabenkacheln (Farbstreifen, Titel, darunter "Modul · Zeit"). Es dient für
 * <ul>
 *   <li>den Chip "+n" bzw. "+n weitere" (Woche, Tag, Monat): listet die ausgeblendeten Einträge; öffnet beim
 *       Überfahren oder Klicken,</li>
 *   <li>den Marker im Zeitraster: zeigt nach etwa 150 ms die Karten des Vorkommens (START und ENDE) neben dem Marker.</li>
 * </ul>
 * Das Popup bleibt offen, solange die Maus auf dem Auslöser oder im Popup ist (etwa 150 ms Verzögerung beim
 * Verlassen). Einfacher Klick auf eine Karte wählt das Vorkommen, Doppelklick lädt den Eintrag ins Formular und
 * schließt das Popup.
 */
final class AufgabenPopup {

    private static final Duration VERZOEGERUNG = Duration.millis(150);
    private static final String KARTE_NORMAL = "-fx-background-color: -token-flaeche; -fx-border-color: transparent;"
            + " -fx-border-width: 2;";

    /**
     * Eine Karte: der Termin und der Zeittext darunter (z. B. "ab 08:00" oder "15:00–17:00"); {@code teil} ist das
     * Puzzle-Teil, wenn die Karte zu einem gehört (am START einer Aufgabe steht kein Erledigt-Kreis), sonst null.
     */
    record Zeile(KalenderTermin termin, String zeit, de.studienplaner.service.AufgabenTeile.Teil teil) {
        Zeile(KalenderTermin termin, String zeit) {
            this(termin, zeit, null);
        }
    }

    private final Popup popup = new Popup();
    private final PauseTransition schliessen = new PauseTransition(VERZOEGERUNG);
    private final PauseTransition oeffnen = new PauseTransition(VERZOEGERUNG);
    private final Node ausloeser;
    private final Supplier<List<Zeile>> zeilen;
    private final VorkommenAuswahl auswahl;
    private final Consumer<Long> bearbeiten;
    private final KachelSymbole symbole;
    private final boolean neben;
    private final Consumer<Boolean> geoeffnet;
    private boolean ueberAusloeser;
    private boolean ueberPopup;

    private AufgabenPopup(Node ausloeser, Supplier<List<Zeile>> zeilen, VorkommenAuswahl auswahl,
                          Consumer<Long> bearbeiten, KachelSymbole symbole, boolean marker,
                          Consumer<Boolean> geoeffnet) {
        this.ausloeser = ausloeser;
        this.zeilen = zeilen;
        this.auswahl = auswahl;
        this.bearbeiten = bearbeiten;
        this.symbole = symbole;
        this.neben = marker;
        this.geoeffnet = geoeffnet;
        popup.setAutoFix(true);
        popup.setOnHidden(event -> {
            if (geoeffnet != null) {
                geoeffnet.accept(false);
            }
        });
        schliessen.setOnFinished(event -> {
            if (!ueberAusloeser && !ueberPopup) {
                popup.hide();
            }
        });
        oeffnen.setOnFinished(event -> {
            if (ueberAusloeser) {
                zeigen();
            }
        });
        ausloeser.addEventHandler(javafx.scene.input.MouseEvent.MOUSE_ENTERED, event -> {
            ueberAusloeser = true;
            schliessen.stop();
            if (marker) {
                oeffnen.playFromStart(); // Marker: erst nach etwa 150 ms
            } else {
                zeigen();
            }
        });
        ausloeser.addEventHandler(javafx.scene.input.MouseEvent.MOUSE_EXITED, event -> {
            ueberAusloeser = false;
            oeffnen.stop();
            schliessen.playFromStart();
        });
        if (!marker) {
            // Der Chip öffnet auch per Klick; ein Marker hat seine eigene Klick-Aktion (Auswahl).
            ausloeser.addEventHandler(javafx.scene.input.MouseEvent.MOUSE_CLICKED, event -> {
                zeigen();
                event.consume();
            });
        }
    }

    /** Chip "+n": Popup mit den ausgeblendeten Einträgen, öffnet sofort beim Überfahren oder Klicken. */
    static void anbinden(Node chip, Supplier<List<Zeile>> zeilen, VorkommenAuswahl auswahl,
                         Consumer<Long> bearbeiten, KachelSymbole symbole) {
        new AufgabenPopup(chip, zeilen, auswahl, bearbeiten, symbole, false, null);
    }

    /**
     * Marker im Raster: Popup mit den Karten des Vorkommens neben dem Marker, nach etwa 150 ms.
     *
     * @param geoeffnet bekommt true beim Öffnen und false beim Schließen (z. B. um den Chip "+n" leuchten zu lassen)
     */
    static void anbindenAnMarker(Node marker, Supplier<List<Zeile>> zeilen, VorkommenAuswahl auswahl,
                                 Consumer<Long> bearbeiten, KachelSymbole symbole, Consumer<Boolean> geoeffnet) {
        new AufgabenPopup(marker, zeilen, auswahl, bearbeiten, symbole, true, geoeffnet);
    }

    private void zeigen() {
        if (popup.isShowing()) {
            return;
        }
        VBox inhalt = new VBox(4);
        inhalt.setPadding(new Insets(6));
        inhalt.setStyle("-fx-background-color: -token-hover; -fx-border-color: -gruppe-aktuell-grund; -fx-border-width: 1;"
                + " -fx-effect: dropshadow(gaussian, rgba(0,0,0,0.3), 8, 0, 0, 2);");
        inhalt.setMinWidth(230);
        for (Zeile zeile : zeilen.get()) {
            inhalt.getChildren().add(karte(zeile));
        }
        inhalt.setOnMouseEntered(event -> {
            ueberPopup = true;
            schliessen.stop();
        });
        inhalt.setOnMouseExited(event -> {
            ueberPopup = false;
            schliessen.playFromStart();
        });
        popup.getContent().setAll(inhalt);
        Bounds grenzen = ausloeser.localToScreen(ausloeser.getBoundsInLocal());
        if (neben) {
            popup.show(ausloeser, grenzen.getMaxX() + 4, grenzen.getMinY());
        } else {
            popup.show(ausloeser, grenzen.getMinX(), grenzen.getMaxY());
        }
        if (geoeffnet != null) {
            geoeffnet.accept(true);
        }
    }

    private Node karte(Zeile zeile) {
        KalenderTermin termin = zeile.termin();
        Region streifen = new Region();
        streifen.setMinWidth(5);
        streifen.setPrefWidth(5);
        streifen.setStyle("-fx-background-color: " + KalenderMonatsansicht.streifenFarbe(termin.art()) + ";");
        Label titel = new Label(termin.titel());
        titel.setGraphic(KalenderSymbole.symbol(termin.art(), ListenFarben.TITEL));
        titel.setGraphicTextGap(3);
        titel.setFont(Font.font(null, FontWeight.BOLD, 11));
        titel.setEllipsisString("…");
        titel.setMinWidth(0);
        String modul = termin.modulName();
        Label zeit = new Label(modul != null && !modul.isBlank() ? modul + " · " + zeile.zeit() : zeile.zeit());
        zeit.setStyle("-fx-font-size: 10px; -fx-text-fill: -token-text-grau;");
        zeit.setEllipsisString("…");
        zeit.setMinWidth(0);
        VBox texte = new VBox(2, titel, zeit);
        texte.setAlignment(Pos.CENTER_LEFT);
        texte.setPadding(new Insets(6, 12, 6, 12));
        texte.setMouseTransparent(true);
        HBox.setHgrow(texte, Priority.ALWAYS);
        if (termin.abgehakt()) {
            texte.setOpacity(AufgabenTeil.DAEMPFUNG);
            titel.getStyleClass().add("erledigt-titel");
        }
        HBox karte = new HBox(streifen, texte);
        // Ganz rechts: der Erledigt-Kreis (nicht am START einer Aufgabe); nach dem Umschalten schließt das Popup.
        Node symbol = zeile.teil() != null
                ? symbole.fuer(zeile.teil(), KalenderMonatsansicht.textFarbe(termin.art()), 16)
                : symbole.fuer(termin, Tokenfarbe.hex("-token-text"), 16);
        if (symbol != null) {
            symbol.addEventHandler(javafx.scene.input.MouseEvent.MOUSE_CLICKED, event -> popup.hide());
            HBox.setMargin(symbol, new Insets(0, 8, 0, 0));
            karte.getChildren().add(symbol);
            karte.setAlignment(Pos.CENTER_LEFT);
        }
        karte.setMinHeight(44);
        karte.setPrefWidth(230);
        // Titel und Zeit können mit "…" gekürzt sein: der Tooltip zeigt alles.
        javafx.scene.control.Tooltip.install(karte, TooltipFabrik.geteilt(de.studienplaner.service.KalenderText.tooltip(termin, null)));

        // Konstanter 2-px-Rand: Die Auswahl ändert die Größe nicht.
        String key = VorkommenAuswahl.schluessel(termin);
        boolean[] zustand = new boolean[2];
        Runnable darstellen = () -> karte.setStyle("-fx-background-color: " + (zustand[1] ? "-token-hover" : "-token-flaeche")
                + "; -fx-border-color: " + (zustand[0] ? "-token-akzent" : "transparent") + "; -fx-border-width: 2;");
        auswahl.anmelden(karte, key, g -> {
            zustand[0] = g;
            darstellen.run();
        }, h -> { });
        karte.setOnMouseEntered(event -> {
            zustand[1] = true;
            darstellen.run();
        });
        karte.setOnMouseExited(event -> {
            zustand[1] = false;
            darstellen.run();
        });
        // Einfacher Klick wählt das Vorkommen, Doppelklick lädt den Eintrag ins Formular und schließt das Popup.
        karte.setOnMouseClicked(event -> {
            if (event.getClickCount() == 2) {
                popup.hide();
                bearbeiten.accept(termin.eintragId());
            } else {
                auswahl.waehlen(key);
            }
            event.consume();
        });
        return karte;
    }
}
