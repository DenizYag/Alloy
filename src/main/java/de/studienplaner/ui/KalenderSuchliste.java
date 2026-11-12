package de.studienplaner.ui;

import de.studienplaner.service.KalenderSuche;
import de.studienplaner.service.KalenderTermin;
import de.studienplaner.service.KalenderText;
import javafx.geometry.Insets;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Labeled;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.time.format.DateTimeFormatter;
import java.util.function.Consumer;

/**
 * Die Trefferliste der Kalender-Suche in der rechten Seitenleiste (feste Breite wie die Tagesliste): je Tag eine Überschrift mit Datum, darunter die Treffer;
 * ein Klick auf einen Treffer springt zu seinem Tag im Kalender. Ohne Treffer steht "Keine Einträge gefunden.", bei mehr als {@link KalenderSuche#HOECHSTENS}
 * Treffern ein Hinweis. Die Liste rechnet nicht selbst: Sie zeigt das {@link KalenderSuche.Ergebnis}.
 */
class KalenderSuchliste extends VBox {

    private static final DateTimeFormatter UHRZEIT = DateTimeFormatter.ofPattern("HH:mm");

    private final VBox treffer = new VBox(2);
    private final Consumer<java.time.LocalDate> springen;

    KalenderSuchliste(Consumer<java.time.LocalDate> springen) {
        super(8);
        this.springen = springen;
        getStyleClass().add(Leerklick.KALENDERBEREICH);
        setMinWidth(KalenderTagesliste.BREITE);
        setPrefWidth(KalenderTagesliste.BREITE);
        setMaxWidth(KalenderTagesliste.BREITE);
        ScrollPane bildlauf = new ScrollPane(treffer);
        bildlauf.setFitToWidth(true);
        bildlauf.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        VBox.setVgrow(bildlauf, Priority.ALWAYS);
        getChildren().add(bildlauf);
    }

    /** Zeigt das Ergebnis; ersetzt, was vorher dastand. */
    void zeigen(KalenderSuche.Ergebnis ergebnis) {
        treffer.getChildren().clear();
        if (ergebnis.leer()) {
            Label leer = new Label(KalenderText.SUCHE_KEIN_TREFFER);
            leer.setWrapText(true);
            leer.setPadding(new Insets(8, 0, 0, 0));
            treffer.getChildren().add(leer);
            return;
        }
        for (KalenderSuche.Tag tag : ergebnis.tage()) {
            Label kopf = new Label(KalenderText.sucheTag(tag.datum()));
            kopf.getStyleClass().add("heute-gruppe");
            treffer.getChildren().add(kopf);
            for (KalenderTermin t : tag.termine()) {
                String zeit = t.ganztaegig() ? "" : t.start().format(UHRZEIT) + " ";
                String modul = t.modulName() == null ? "" : " (" + t.modulName() + ")";
                Hyperlink zeile = new Hyperlink(zeit + (t.titel() == null ? t.artName() : t.titel()) + modul);
                zeile.setWrapText(true);
                zeile.setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
                zeile.setMaxWidth(KalenderTagesliste.BREITE - 30);
                zeile.setOnAction(event -> springen.accept(tag.datum()));
                treffer.getChildren().add(zeile);
            }
        }
        if (ergebnis.gekuerzt()) {
            Label hinweis = new Label(KalenderText.sucheGekuerzt(KalenderSuche.HOECHSTENS));
            hinweis.setWrapText(true);
            hinweis.getStyleClass().add("lern-ueberfaellig"); // orange mit Text (nie nur Farbe)
            hinweis.setPadding(new Insets(8, 0, 0, 0));
            treffer.getChildren().add(hinweis);
        }
    }

    /** Die Texte der Liste, zeilenweise (Überschriften, Treffer, Hinweise), für Tests. */
    java.util.List<String> texteFuerTest() {
        java.util.List<String> texte = new java.util.ArrayList<>();
        for (javafx.scene.Node n : treffer.getChildren()) {
            if (n instanceof Labeled l) {
                texte.add(l.getText());
            }
        }
        return texte;
    }

    /** Klickt den n-ten Treffer (0-basiert, Überschriften zählen nicht), für Tests. */
    void trefferKlickenFuerTest(int nr) {
        treffer.getChildren().stream().filter(n -> n instanceof Hyperlink).map(n -> (Hyperlink) n).skip(nr).findFirst().ifPresent(Hyperlink::fire);
    }
}
