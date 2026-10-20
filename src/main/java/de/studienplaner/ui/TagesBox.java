package de.studienplaner.ui;

import de.studienplaner.service.FristDringlichkeit;
import de.studienplaner.service.KalenderService;
import de.studienplaner.service.KalenderText;
import de.studienplaner.service.TagesZeilen.TagesZeile;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static de.studienplaner.ui.Formularbausteine.abschnittskopf;
import static de.studienplaner.ui.Formularbausteine.abschnittskopfText;
import static de.studienplaner.ui.Formularbausteine.ueberschrift;

/**
 * Info-Box "Mein Tag" im Menü (Kartenoptik): Was ist an einem Tag im Kalender geplant (feste Termine, Aufgaben und
 * Fristen, Klausuren)? Mit ‹ und › blättert man einen Tag zurück oder vor, "Heute" springt zurück; beim Öffnen steht
 * immer heute. Fristen und Klausuren tragen Etiketten (FRIST, KLAUSUR) mit Dringlichkeit; wer heute etwas fällig hat,
 * sieht oben ein WARNUNG-Band. Die Daten liefert der KalenderService (keine neue Datenquelle), die Box zeigt nur an.
 * <p>
 * Die Box ist als eigene Klasse gebaut, damit hier später weitere Hinweise Platz finden (Lernplaner, Honorarrechnungen,
 * Bewerbungen); jetzt zeigt sie nur den Tag.
 */
class TagesBox extends VBox {

    static final double BREITE = 380;
    private static final DateTimeFormatter DATUM = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private final KalenderService service;
    private final Long studiengangId;
    private final VBox kopf = abschnittskopf("");
    private final MeldungBox faelligBand = Formularbausteine.meldung();
    private final VBox eintraege = new VBox(0);
    private final LocalDate heute;
    private LocalDate tag;

    /** @param imKalenderOeffnen öffnet den Kalender in der Tagesansicht auf dem angezeigten Tag */
    TagesBox(KalenderService service, Long studiengangId, Consumer<LocalDate> imKalenderOeffnen) {
        super(4);
        this.service = service;
        this.studiengangId = studiengangId;
        this.heute = service.heute();
        this.tag = heute;
        getStyleClass().addAll("karte", Leerklick.INHALTSFELD);
        setPadding(new Insets(18));
        setMinWidth(BREITE);
        setPrefWidth(BREITE);
        setMaxWidth(BREITE);

        Button zurueck = flach("‹");
        zurueck.setOnAction(event -> {
            tag = tag.minusDays(1);
            anzeigen();
        });
        Button vor = flach("›");
        vor.setOnAction(event -> {
            tag = tag.plusDays(1);
            anzeigen();
        });
        Button heuteKnopf = flach("Heute");
        heuteKnopf.setOnAction(event -> {
            tag = heute;
            anzeigen();
        });
        Region abstand = new Region();
        HBox.setHgrow(abstand, Priority.ALWAYS);
        HBox titelZeile = new HBox(2, ueberschrift("Mein Tag"), abstand, zurueck, heuteKnopf, vor);
        titelZeile.setAlignment(Pos.CENTER_LEFT);

        ScrollPane bildlauf = new ScrollPane(eintraege);
        bildlauf.setFitToWidth(true);
        bildlauf.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        bildlauf.setStyle("-fx-background-color: transparent; -fx-background: transparent;");
        VBox.setVgrow(bildlauf, Priority.ALWAYS);

        Button oeffnen = flach("Im Kalender öffnen ›");
        oeffnen.setStyle(oeffnen.getStyle() + " -fx-text-fill: #1976D2;");
        oeffnen.setOnAction(event -> imKalenderOeffnen.accept(tag));
        HBox unten = new HBox(oeffnen);
        unten.setAlignment(Pos.CENTER_RIGHT);
        getChildren().addAll(titelZeile, kopf, faelligBand, bildlauf, unten);
        anzeigen();
    }

    /** Kleiner, flacher Knopf ohne grauen Standardhintergrund. */
    private static Button flach(String text) {
        Button knopf = new Button(text);
        knopf.setStyle("-fx-background-color: transparent; -fx-padding: 2 8 2 8; -fx-cursor: hand;");
        knopf.setOnMouseEntered(event -> knopf.setStyle(
                knopf.getStyle().replace("transparent", "#EEF3FA")));
        knopf.setOnMouseExited(event -> knopf.setStyle(
                knopf.getStyle().replace("#EEF3FA", "transparent")));
        return knopf;
    }

    /** "Heute · Fr 16.10.2026", sonst "Mo 19.10.2026". */
    static String kopfText(LocalDate tag, LocalDate heute) {
        String text = KalenderText.kurz(tag.getDayOfWeek()) + " " + DATUM.format(tag);
        return tag.equals(heute) ? "Heute · " + text : text;
    }

    /** "Heute fällig: Übungsblatt 1 (bis 23:59), Physik-Klausur (12:30)" oder leer. */
    static String faelligText(List<TagesZeile> zeilen, LocalDateTime jetzt) {
        List<String> teile = new ArrayList<>();
        for (TagesZeile z : zeilen) {
            FristDringlichkeit.Frist frist = z.frist(jetzt);
            if (frist != null && frist.stufe() == FristDringlichkeit.Stufe.HEUTE) {
                String name = z.termin().istKlausur() ? z.termin().modulName() + "-Klausur" : z.titel();
                teile.add(name + " (" + z.zeitKurz() + ")");
            }
        }
        return teile.isEmpty() ? "" : "Heute fällig: " + String.join(", ", teile);
    }

    private void anzeigen() {
        abschnittskopfText(kopf, kopfText(tag, heute));
        LocalDateTime jetzt = service.jetzt();
        List<TagesZeile> zeilen = service.tagesZeilen(studiengangId, tag);
        // Das Band erscheint nur beim Blick auf heute.
        faelligBand.zeigen(MeldungBox.Typ.WARNUNG, tag.equals(heute) ? faelligText(zeilen, jetzt) : "");
        eintraege.getChildren().clear();
        if (zeilen.isEmpty()) {
            Label leer = new Label("Für diesen Tag ist nichts geplant.");
            leer.setStyle(Formularbausteine.GRAUER_TEXT);
            leer.setPadding(new Insets(8, 0, 0, 0));
            eintraege.getChildren().add(leer);
            return;
        }
        for (TagesZeile z : zeilen) {
            eintraege.getChildren().add(zeile(z, jetzt));
        }
    }

    /** Eine Zeile auf weißem Grund: 4 px Farbstreifen, Titel 14 px fett, darunter Etikett und Zeit · Modul · Ort. */
    private static VBox zeile(TagesZeile z, LocalDateTime jetzt) {
        Region streifen = new Region();
        streifen.setMinWidth(4);
        streifen.setPrefWidth(4);
        streifen.setStyle("-fx-background-color: " + KalenderMonatsansicht.farbe(z.art()) + ";");
        Label titel = new Label(z.titel());
        titel.setStyle("-fx-font-weight: bold; -fx-font-size: 14px;");
        titel.setWrapText(true);
        Label detail = new Label(z.detailText());
        detail.setStyle("-fx-text-fill: #757575; -fx-font-size: 12px;");
        detail.setWrapText(true);
        FristDringlichkeit.Frist frist = z.frist(jetzt);
        Label pille = FristEtikett.neu();
        FristEtikett.anwenden(pille, frist);
        HBox unten = new HBox(6, pille, detail);
        unten.setAlignment(Pos.CENTER_LEFT);
        VBox text = new VBox(2, titel, unten);
        HBox.setHgrow(text, Priority.ALWAYS);
        HBox inhalt = new HBox(8, streifen, text);
        inhalt.setPadding(new Insets(8, 4, 8, 0));
        inhalt.setStyle(FristEtikett.hintergrund(frist));
        Region linie = new Region();
        linie.setMinHeight(1);
        linie.setPrefHeight(1);
        linie.setMaxHeight(1);
        linie.setStyle("-fx-background-color: #EEEEEE;");
        return new VBox(inhalt, linie);
    }
}
