package de.studienplaner.ui;

import de.studienplaner.service.LagenText;
import de.studienplaner.service.LagenVerschiebung;
import de.studienplaner.service.LagenVerschiebung.Art;
import de.studienplaner.service.LagenVerschiebung.Eintrag;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.VBox;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.Text;

import java.util.List;
import java.util.Optional;
import java.util.function.Function;

/**
 * Der Dialog beim Speichern eines Profils mit neuer Lage des 1. Fachsemesters: "Beim Speichern ändert sich:", eine Zeile mit Zahlen und
 * eine kleine Tabelle (Modul, Termin, Aktion, Vorher, Nachher, Datum), darunter "Weiter" oder "Abbrechen". Er entscheidet nichts; den
 * Plan rechnet der Service ({@link LagenVerschiebung}), das Formular ruft danach den Service zum Anwenden.
 */
final class LagenDialog {

    /** Bis zu so vielen Zeilen steht die Tabelle ohne Scrollen im Dialog; bei mehr scrollt nur die Tabelle. */
    static final int OHNE_SCROLLER = 8;
    /** Höhe einer Zeile und des Kopfes in px (Raster 8); gilt für {@code lagen-tabelle}. */
    static final double ZEILE = 32;
    // Zuschlag zur gemessenen Textbreite: Zellrand links und rechts, dazu Luft, weil die Messung die Schrift des Stylesheets nicht kennt.
    private static final double RAND = 28;
    private static final double LUFT = 1.15;
    private static final double SCROLLBALKEN = 20;
    private static final double MODUL_MAX = 560;

    private LagenDialog() {
    }

    /** Wahr bei "Weiter"; falsch bei "Abbrechen", Esc und Schließen. */
    static boolean bestaetigen(LagenVerschiebung.Plan plan) {
        ButtonType weiter = new ButtonType(LagenText.WEITER, ButtonBar.ButtonData.OK_DONE);
        ButtonType abbrechen = new ButtonType(LagenText.ABBRECHEN, ButtonBar.ButtonData.CANCEL_CLOSE);
        Alert abfrage = new Alert(Alert.AlertType.CONFIRMATION, "", weiter, abbrechen);
        Formularbausteine.stylen(abfrage.getDialogPane()); // Runde 10: dunkles Design auch im Dialog
        abfrage.setTitle(LagenText.TITEL);
        abfrage.setHeaderText(null);
        abfrage.getDialogPane().getStylesheets().add(LagenDialog.class.getResource("/studienplaner.css").toExternalForm());
        abfrage.getDialogPane().setContent(inhalt(plan));
        ((Button) abfrage.getDialogPane().lookupButton(weiter)).setDefaultButton(true);
        ((Button) abfrage.getDialogPane().lookupButton(abbrechen)).setDefaultButton(false);
        Optional<ButtonType> antwort = abfrage.showAndWait();
        return antwort.isPresent() && antwort.get() == weiter;
    }

    /** Der Inhalt (Maße aus dem CSS: lagen-inhalt, lagen-tabelle). */
    static Node inhalt(LagenVerschiebung.Plan plan) {
        List<Eintrag> zeilen = plan.sortiert();
        TableView<Eintrag> tabelle = new TableView<>();
        tabelle.getStyleClass().add("lagen-tabelle");
        tabelle.setFixedCellSize(ZEILE);
        tabelle.setColumnResizePolicy(TableView.UNCONSTRAINED_RESIZE_POLICY);
        tabelle.setFocusTraversable(false);
        double breite = 0;
        breite += spalte(tabelle, zeilen, LagenText.SPALTE_MODUL, Eintrag::anzeige, MODUL_MAX);
        breite += spalte(tabelle, zeilen, LagenText.SPALTE_TERMIN, Eintrag::terminText, 0);
        breite += spalte(tabelle, zeilen, LagenText.SPALTE_AKTION, Eintrag::aktionText, 0);
        breite += spalte(tabelle, zeilen, LagenText.SPALTE_VORHER, Eintrag::vonName, 0);
        breite += spalte(tabelle, zeilen, LagenText.SPALTE_NACHHER, Eintrag::nachherText, 0);
        breite += spalte(tabelle, zeilen, LagenText.SPALTE_DATUM, Eintrag::datumText, 0);
        boolean scrollt = zeilen.size() > OHNE_SCROLLER;
        breite += scrollt ? SCROLLBALKEN : 0;
        tabelle.getItems().setAll(zeilen);
        tabelle.setPrefWidth(breite + 2);
        tabelle.setMinWidth(breite + 2);
        double hoehe = (Math.min(zeilen.size(), OHNE_SCROLLER) + 1) * ZEILE + 2; // Kopf + Zeilen + Rand
        tabelle.setPrefHeight(hoehe);
        tabelle.setMinHeight(hoehe);
        tabelle.setMaxHeight(hoehe);
        int rueckt = plan.gruppe(Art.RUECKT).size();
        int anerkannt = plan.gruppe(Art.ANERKANNT).size();
        int fehlt = plan.gruppe(Art.FEHLT).size();
        VBox inhalt = new VBox(8, new Label(LagenText.EINLEITUNG), new Label(LagenText.zahlen(rueckt, anerkannt, fehlt)), tabelle);
        inhalt.getStyleClass().add("lagen-inhalt");
        return inhalt;
    }

    /** Baut eine Spalte, so breit wie ihr längster Text (Kopf eingeschlossen); {@code hoechstens} 0 = keine Grenze. Gibt die Breite zurück. */
    private static double spalte(TableView<Eintrag> tabelle, List<Eintrag> zeilen, String kopf, Function<Eintrag, String> text,
                                 double hoechstens) {
        TableColumn<Eintrag, String> spalte = new TableColumn<>(kopf);
        spalte.setSortable(false);
        spalte.setReorderable(false);
        spalte.setCellValueFactory(zelle -> new ReadOnlyStringWrapper(text.apply(zelle.getValue())));
        double schmal = breite(kopf, Font.font(Font.getDefault().getFamily(), FontWeight.BOLD, Font.getDefault().getSize()));
        for (Eintrag eintrag : zeilen) {
            schmal = Math.max(schmal, breite(text.apply(eintrag), Font.getDefault()));
        }
        double gesamt = schmal * LUFT + RAND;
        if (hoechstens > 0) {
            gesamt = Math.min(gesamt, hoechstens);
        }
        spalte.setPrefWidth(gesamt);
        spalte.setMinWidth(gesamt);
        tabelle.getColumns().add(spalte);
        return gesamt;
    }

    private static double breite(String text, Font schrift) {
        Text messer = new Text(text);
        messer.setFont(schrift);
        return messer.getLayoutBounds().getWidth();
    }
}
