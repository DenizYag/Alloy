package de.studienplaner.ui;

import de.studienplaner.model.ModulStatus;
import de.studienplaner.model.Studiengang;
import de.studienplaner.service.ModulZeile;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.value.ObservableBooleanValue;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.Spinner;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.control.Tooltip;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;

import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Kleine Bausteine, die mehrere Ansichten brauchen: Überschriften, Formularraster,
 * Zahlenfelder und Tabellenspalten. So steht derselbe Code nur einmal im Projekt.
 */
final class Formularbausteine {

    // Höchstens drei Ziffern; leer ist erlaubt, damit man ein Feld löschen und neu tippen kann.
    private static final String NUR_ZIFFERN = "\\d{0,3}";
    // Eingabefelder werden höchstens so breit, damit Formulare kompakt bleiben.
    private static final double MAX_FELDBREITE = 400;
    // Feste Breite der Aktionsspalte mit ✎ und ✕.
    private static final double AKTIONS_BREITE = 70;
    // Höchstbreite der Knopfzeile in Formularen (Speichern, Abbrechen ... Löschen).
    private static final double FORMULAR_KNOPF_BREITE = 560;

    private Formularbausteine() {
        // Nur statische Methoden, kein Objekt nötig.
    }

    /**
     * Sicherheitsabfrage vor gefährlichen Aktionen wie Löschen.
     * "Abbrechen" ist der Standardknopf: Wer nur Enter drückt, löst nichts aus.
     *
     * @return true nur, wenn der Benutzer ausdrücklich bestätigt hat
     */
    static boolean bestaetigen(String titel, String text, String bestaetigenText) {
        ButtonType ja = new ButtonType(bestaetigenText, ButtonBar.ButtonData.OK_DONE);
        ButtonType abbrechen = new ButtonType("Abbrechen", ButtonBar.ButtonData.CANCEL_CLOSE);

        Alert abfrage = new Alert(Alert.AlertType.CONFIRMATION, text, ja, abbrechen);
        abfrage.setTitle(titel);
        abfrage.setHeaderText(null);

        // JavaFX macht OK_DONE normalerweise zum Standardknopf. Wir drehen das um
        // und geben "Abbrechen" beim Öffnen auch den Fokus.
        Button jaKnopf = (Button) abfrage.getDialogPane().lookupButton(ja);
        Button abbrechenKnopf = (Button) abfrage.getDialogPane().lookupButton(abbrechen);
        jaKnopf.setDefaultButton(false);
        abbrechenKnopf.setDefaultButton(true);
        abfrage.setOnShown(event -> abbrechenKnopf.requestFocus());

        // showAndWait() hält an, bis der Dialog geschlossen ist.
        // Optional: leer, wenn das Fenster ohne Knopf geschlossen wurde (z. B. mit X).
        Optional<ButtonType> antwort = abfrage.showAndWait();
        return antwort.isPresent() && antwort.get() == ja;
    }

    /**
     * Aktuelles Semester mit Lage, z. B. "Semester 3 (WiSe)".
     * Liest nur einfache Felder des Profils, kein LAZY.
     */
    static String semesterMitLage(Studiengang profil) {
        return semesterMitLage(profil, profil.getAktuellesSemester());
    }

    /** Ein beliebiges Semester mit Lage, z. B. "Semester 2 (SoSe)". */
    static String semesterMitLage(Studiengang profil, int semester) {
        return "Semester " + semester + " (" + profil.semesterlage(semester).getKuerzel() + ")";
    }

    /**
     * Koppelt Sichtbarkeit an eine Bedingung (Binding): visible = wird gezeichnet,
     * managed = belegt Platz. Beide folgen automatisch der Bedingung.
     */
    static void nurSichtbarWenn(ObservableBooleanValue bedingung, Node... elemente) {
        for (Node element : elemente) {
            element.visibleProperty().bind(bedingung);
            element.managedProperty().bind(bedingung);
        }
    }

    /**
     * Spalte mit der laufenden Nummer der Zeile (1, 2, 3 ...). Der Wert kommt nicht aus dem
     * Objekt, sondern aus der Position in der Tabelle (getIndex() beginnt bei 0).
     */
    static <T> TableColumn<T, Void> nummernSpalte(String titel) {
        TableColumn<T, Void> spalte = new TableColumn<>(titel);
        spalte.setSortable(false);
        spalte.setMinWidth(40);
        spalte.setMaxWidth(50);
        spalte.setCellFactory(s -> new TableCell<>() {
            @Override
            protected void updateItem(Void wert, boolean leer) {
                super.updateItem(wert, leer);
                // setText ist hier erlaubt: Wir sind selbst die Zelle und setzen ihren Text.
                setText(leer ? null : String.valueOf(getIndex() + 1));
            }
        });
        return spalte;
    }

    /**
     * Aktionsspalte ganz rechts in einer Tabelle: ✎ (Bearbeiten) und ✕ (Löschen) pro Zeile.
     * Die Spalte zeigt keinen Wert an, deshalb ist ihr Werttyp Void (= "nichts").
     *
     * @param bearbeiten wird mit dem Objekt der Zeile aufgerufen, wenn ✎ geklickt wird
     * @param loeschen   wird mit dem Objekt der Zeile aufgerufen, wenn ✕ geklickt wird
     */
    static <T> TableColumn<T, Void> aktionsSpalte(Consumer<T> bearbeiten, Consumer<T> loeschen) {
        return aktionsSpalte("✎", "Bearbeiten", bearbeiten, "✕", "Löschen", loeschen);
    }

    /**
     * Wie oben, aber mit frei wählbaren Symbolen und Tooltips (z. B. ↔ "Verschieben").
     * Das zweite Symbol ist rot, weil es immer etwas entfernt.
     */
    static <T> TableColumn<T, Void> aktionsSpalte(String erstesZeichen, String ersterHinweis, Consumer<T> erste,
                                                  String zweitesZeichen, String zweiterHinweis, Consumer<T> zweite) {
        TableColumn<T, Void> spalte = new TableColumn<>("");
        spalte.setSortable(false);
        spalte.setReorderable(false);
        // Feste Breite: min = max = bevorzugt. Die übrigen Spalten teilen sich den Rest.
        spalte.setMinWidth(AKTIONS_BREITE);
        spalte.setPrefWidth(AKTIONS_BREITE);
        spalte.setMaxWidth(AKTIONS_BREITE);

        // CellFactory: Für jede sichtbare Zeile erzeugt JavaFX eine Zelle. Jede Zelle bekommt
        // ihre eigenen zwei Knöpfe (Knöpfe dürfen nicht zwischen Zellen geteilt werden).
        spalte.setCellFactory(s -> new TableCell<>() {
            private final Button links = symbolKnopf(erstesZeichen, ersterHinweis, "#333333");
            private final Button rechts = symbolKnopf(zweitesZeichen, zweiterHinweis, "#c62828");
            private final HBox knoepfe = new HBox(2, links, rechts);

            // Initialisierungsblock: läuft einmal beim Erzeugen der Zelle.
            {
                knoepfe.setAlignment(Pos.CENTER);
                // getIndex() ist die Zeilennummer; daraus holen wir das Objekt der Zeile.
                links.setOnAction(event -> erste.accept(getTableView().getItems().get(getIndex())));
                rechts.setOnAction(event -> zweite.accept(getTableView().getItems().get(getIndex())));
            }

            @Override
            protected void updateItem(Void wert, boolean leer) {
                super.updateItem(wert, leer);
                // Leere Zeilen unter dem letzten Eintrag bekommen keine Knöpfe.
                setGraphic(leer ? null : knoepfe);
            }
        });
        return spalte;
    }

    /**
     * Spalte "Versuch" für Modultabellen: Text aus ModulZeile.versuchText, beim letzten
     * Versuch orange, bei aufgebrauchten Versuchen rot. Die Warnstufe berechnet der Service.
     * Bestandene Module zeigen nur die Nummer des bestandenen Versuchs (mit Tooltip), ohne Farbe.
     */
    static TableColumn<ModulZeile, ModulZeile> versuchSpalte() {
        TableColumn<ModulZeile, ModulZeile> spalte = new TableColumn<>("Versuch");
        // Die ganze Zeile als Wert: Die Zelle braucht Text UND Warnstufe.
        spalte.setCellValueFactory(zeile -> new ReadOnlyObjectWrapper<>(zeile.getValue()));
        spalte.setCellFactory(s -> new TableCell<>() {
            @Override
            protected void updateItem(ModulZeile modul, boolean leer) {
                super.updateItem(modul, leer);
                if (leer || modul == null) {
                    setText(null);
                    setStyle("");
                    setTooltip(null);
                    return;
                }
                setText(modul.versuchText());
                // Bestanden: Die Zelle zeigt nur die Nummer, der Tooltip sagt, was sie bedeutet.
                // Aufgebraucht: Der Tooltip nennt den Härtefallantrag (Text vom Service).
                if (modul.status() == ModulStatus.BESTANDEN) {
                    setTooltip(new Tooltip("Bestanden im " + modul.versuchNummer() + ". Versuch"));
                } else if (modul.haertefallHinweis() != null) {
                    setTooltip(new Tooltip(modul.haertefallHinweis()));
                } else {
                    setTooltip(null);
                }
                setStyle(switch (modul.warnstufe()) {
                    case LETZTER_VERSUCH -> "-fx-text-fill: #e65100; -fx-font-weight: bold;";
                    case AUFGEBRAUCHT -> "-fx-text-fill: #c62828; -fx-font-weight: bold;";
                    case KEINE -> "";
                });
            }
        });
        return spalte;
    }

    /**
     * Füllt eine Auswahlliste und stellt den grauen Hinweis ein: "hinweis", solange nichts
     * gewählt ist; bei leerer Liste gesperrt mit "leerHinweis". Startet ohne Auswahl.
     * Den Text der Einträge bestimmt der Converter der ComboBox (Standard: toString()).
     */
    static <T> void auswahlFuellen(ComboBox<T> auswahl, List<T> eintraege, String hinweis, String leerHinweis) {
        auswahl.getItems().setAll(eintraege);
        boolean leer = eintraege.isEmpty();
        auswahl.setDisable(leer);
        // Modena macht gesperrte Controls per -fx-opacity: 0.4 blasser. Inline-Style hat Vorrang.
        auswahl.setStyle(leer ? "-fx-opacity: 1;" : "");
        // Normaler Aufruf, keine Bindung: JavaFX setzt den Text der Zellen selbst.
        auswahl.setPromptText(leer ? leerHinweis : hinweis);
        auswahl.setValue(null);
        // Jedes Mal eine neue Zelle: So wird ein geänderter Hinweis sicher neu gezeichnet.
        auswahl.setButtonCell(new HinweisZelle<>(auswahl));
    }

    /**
     * Zelle für den geschlossenen Zustand einer ComboBox ("Button-Zelle").
     * Bei einer nicht bearbeitbaren ComboBox erscheint der PromptText nicht zuverlässig
     * wieder, nachdem schon einmal etwas gewählt war. Diese Zelle zeigt bei Wert null den
     * PromptText in Dunkelgrau. Wichtig: nur setText(), niemals textProperty().bind(...),
     * denn JavaFX ruft selbst setText() auf dieser Zelle auf.
     */
    private static final class HinweisZelle<T> extends ListCell<T> {
        private final ComboBox<T> auswahl;

        HinweisZelle(ComboBox<T> auswahl) {
            this.auswahl = auswahl;
        }

        @Override
        protected void updateItem(T eintrag, boolean leer) {
            super.updateItem(eintrag, leer);
            if (leer || eintrag == null) {
                setText(auswahl.getPromptText());
                setStyle("-fx-text-fill: #444444;");
            } else {
                setText(auswahl.getConverter().toString(eintrag));
                setStyle("");
            }
        }
    }

    /**
     * Flacher Knopf mit einem Symbol: ohne Hintergrund, beim Darüberfahren leicht grau.
     * Schrift "Segoe UI Symbol": Die Standardschrift unter Windows enthält ✎ und ✕ nicht
     * sicher; so werden sie nicht als Kästchen angezeigt.
     */
    private static Button symbolKnopf(String zeichen, String hinweis, String farbe) {
        Button knopf = new Button(zeichen);
        knopf.setTooltip(new Tooltip(hinweis));
        String grundstil = "-fx-font-family: 'Segoe UI Symbol'; -fx-font-size: 13px; -fx-padding: 1 6;"
                + " -fx-cursor: hand; -fx-text-fill: " + farbe + ";";
        String normal = grundstil + " -fx-background-color: transparent;";
        String hover = grundstil + " -fx-background-color: #e6e6e6; -fx-background-radius: 3;";
        knopf.setStyle(normal);
        // Maus-Ereignisse statt CSS-":hover", weil wir nur Inline-Styles benutzen.
        knopf.setOnMouseEntered(event -> knopf.setStyle(hover));
        knopf.setOnMouseExited(event -> knopf.setStyle(normal));
        // Klicks hier "verbrauchen" (consume): Sonst wandern sie weiter zur Tabellenzeile,
        // und ein schneller Doppelklick auf ✎ würde zusätzlich den Doppelklick der Zeile auslösen.
        // Die Aktion des Knopfs läuft trotzdem (sie hängt am Loslassen, nicht am "Klick"-Ereignis).
        knopf.addEventHandler(MouseEvent.MOUSE_CLICKED, MouseEvent::consume);
        return knopf;
    }

    /**
     * Einheitliche Knopfzeile für alle Bearbeiten-Formulare:
     * links "Speichern" und "Abbrechen", rechts (flexibler Abstand dazwischen) der rote
     * Löschen-Knopf. Den gibt es nur, wenn loeschenOderNull nicht null ist (Modus "Bearbeiten").
     *
     * @param loeschenText Beschriftung, z. B. "Modul löschen"
     */
    static HBox formularKnoepfe(Runnable speichern, Runnable abbrechen, Runnable loeschenOderNull,
                                String loeschenText) {
        Button speichernKnopf = new Button("Speichern");
        speichernKnopf.setOnAction(event -> speichern.run());
        Button abbrechenKnopf = new Button("Abbrechen");
        abbrechenKnopf.setOnAction(event -> abbrechen.run());

        HBox zeile = new HBox(10, speichernKnopf, abbrechenKnopf);
        zeile.setAlignment(Pos.CENTER_LEFT);
        // Nicht über die ganze Fensterbreite: Der Löschen-Knopf bleibt in der Nähe des Formulars.
        zeile.setMaxWidth(FORMULAR_KNOPF_BREITE);
        if (loeschenOderNull != null) {
            // Leeres Element, das allen freien Platz nimmt: schiebt den Löschen-Knopf nach rechts.
            Region abstand = new Region();
            HBox.setHgrow(abstand, Priority.ALWAYS);
            Button loeschenKnopf = new Button(loeschenText);
            loeschenKnopf.setStyle("-fx-background-color: #c62828; -fx-text-fill: white;");
            loeschenKnopf.setOnAction(event -> loeschenOderNull.run());
            zeile.getChildren().addAll(abstand, loeschenKnopf);
        }
        return zeile;
    }

    /**
     * Feld "Bereits erreichte CP" (Profil und Modulbereich): darunter der graue Hilfetext und eine
     * graue Zeile für "Aus Modulen: … · Gesamt: …" (nur im Bearbeiten-Modus gefüllt, sonst leer
     * und ausgeblendet). Module zählt der StatistikService automatisch mit.
     */
    static VBox startwertFeld(Spinner<Integer> feld, Label uebersicht) {
        Label hilfe = grauerText("Für CP, die du nicht als einzelne Module anlegen willst. "
                + "Module, die du anlegst, werden automatisch dazugerechnet.");
        uebersicht.setStyle(GRAUER_TEXT);
        uebersicht.setWrapText(true);
        sichtbar(uebersicht, false);
        return new VBox(3, feld, hilfe, uebersicht);
    }

    // Breite eines Notenfelds: Der graue Hinweis "leer = unbenotet bestanden" passt ganz hinein.
    private static final double NOTENFELD_BREITE = 220;

    /**
     * Richtet ein Eingabefeld für eine Note einheitlich ein: grauer Hinweis (nur solange das Feld
     * leer ist, Standard von PromptText), Tooltip und eine feste Mindestbreite, damit der Hinweis
     * nicht abgeschnitten wird. Für alle Notenfelder (Neues Modul, Bestanden, Note korrigieren, ✎).
     */
    static void notenfeldEinrichten(TextField feld) {
        feld.setPromptText(Notenformat.NOTE_HINWEIS);
        feld.setTooltip(new Tooltip(Notenformat.NOTE_TOOLTIP));
        feld.setMinWidth(NOTENFELD_BREITE);
        feld.setPrefWidth(NOTENFELD_BREITE);
    }

    /** Stil für kleine graue Hilfetexte. */
    static final String GRAUER_TEXT = "-fx-font-size: 11px; -fx-text-fill: gray;";

    /** Kleiner grauer Hilfetext, der umbricht. */
    static Label grauerText(String text) {
        Label label = new Label(text);
        label.setStyle(GRAUER_TEXT);
        label.setWrapText(true);
        return label;
    }

    /**
     * Füllt die graue Übersichtszeile unter "Bereits erreichte CP" im Bearbeiten-Modus.
     * Alle Zahlen kommen aus dem StatistikService; hier wird nur Text gebaut.
     */
    static void cpUebersichtZeigen(Label uebersicht, int ausModulen, int gesamt, int ziel) {
        uebersicht.setText("Aus Modulen: " + ausModulen + " CP (automatisch) · Gesamt: "
                + gesamt + " von " + ziel + " CP");
        sichtbar(uebersicht, true);
    }

    /** Fettgedruckte Überschrift für eine Seite. */
    static Label ueberschrift(String text) {
        Label label = new Label(text);
        label.setFont(Font.font(null, FontWeight.BOLD, 16));
        return label;
    }

    /** GridPane mit zwei Spalten (Beschriftung | Feld), die Feldspalte ist höchstens 400 px breit. */
    static GridPane formularRaster() {
        GridPane raster = new GridPane();
        raster.setHgap(10);
        raster.setVgap(8);
        ColumnConstraints beschriftung = new ColumnConstraints();
        ColumnConstraints feld = new ColumnConstraints();
        feld.setMaxWidth(MAX_FELDBREITE);
        raster.getColumnConstraints().addAll(beschriftung, feld);
        // USE_PREF_SIZE: Das Raster wird nur so breit wie sein Inhalt
        // und nicht über die ganze Fensterbreite gezogen.
        raster.setMaxWidth(Region.USE_PREF_SIZE);
        return raster;
    }

    /**
     * Blendet ein Element ein oder aus. visible = wird gezeichnet,
     * managed = belegt Platz im Layout. Nur beides zusammen lässt es ganz verschwinden.
     */
    static void sichtbar(Node element, boolean sichtbar) {
        element.setVisible(sichtbar);
        element.setManaged(sichtbar);
    }

    /** Erzeugt einen Spinner für ganze Zahlen, in den man auch direkt tippen darf. */
    static Spinner<Integer> zahlenSpinner(int min, int max, int start) {
        Spinner<Integer> spinner = new Spinner<>(min, max, start);
        spinner.setEditable(true);
        spinner.getEditor().setTextFormatter(nurZiffern());
        return spinner;
    }

    /**
     * Liest die Zahl aus einem Spinner. commitValue() übernimmt vorher eine
     * eingetippte Zahl, auch wenn noch nicht Enter gedrückt wurde.
     */
    static int zahl(Spinner<Integer> spinner) {
        spinner.commitValue();
        Integer wert = spinner.getValue();
        if (wert == null) {
            throw new IllegalArgumentException("Bitte alle Zahlenfelder ausfüllen.");
        }
        return wert;
    }

    /** Textfeld für eine Zahl, die man auch leer lassen darf (leer = keine Vorgabe). */
    static TextField optionalesZahlenfeld() {
        TextField feld = new TextField();
        feld.setPromptText("leer = keine Vorgabe");
        feld.setTextFormatter(nurZiffern());
        return feld;
    }

    /** Liest ein optionales Zahlenfeld: leer ergibt null, sonst die Zahl. */
    static Integer optionaleZahl(TextField feld) {
        String text = feld.getText();
        if (text == null || text.isBlank()) {
            return null;
        }
        // Integer.valueOf ist sicher, weil der TextFormatter nur Ziffern zulässt.
        return Integer.valueOf(text);
    }

    /**
     * Erzeugt eine Tabellenspalte. S ist der Typ einer Zeile (z. B. Studiengang),
     * T der Typ des angezeigten Werts. Die Funktion "wert" holt den Wert aus der Zeile.
     */
    static <S, T> TableColumn<S, T> spalte(String titel, Function<S, T> wert) {
        TableColumn<S, T> spalte = new TableColumn<>(titel);
        // Für jede Zeile ruft JavaFX diese Lambda-Funktion auf: zeile.getValue() ist das Zeilenobjekt.
        // ReadOnlyObjectWrapper verpackt den Wert so, wie die Tabelle ihn erwartet.
        spalte.setCellValueFactory(zeile -> new ReadOnlyObjectWrapper<>(wert.apply(zeile.getValue())));
        return spalte;
    }

    /**
     * Tooltip an der Spaltenüberschrift. Eine TableColumn ist kein Control und hat keinen Tooltip,
     * deshalb wird die Überschrift als Label (mit Tooltip) in die Kopfzeile gesetzt.
     */
    static void kopfTooltip(TableColumn<?, ?> spalte, String text) {
        Label kopf = new Label(spalte.getText());
        kopf.setTooltip(new Tooltip(text));
        spalte.setText("");
        spalte.setGraphic(kopf);
    }

    /** Wie spalte(), aber rechtsbündig, damit Zahlen untereinander stehen. */
    static <S> TableColumn<S, Integer> zahlenSpalte(String titel, Function<S, Integer> wert) {
        TableColumn<S, Integer> spalte = spalte(titel, wert);
        spalte.setStyle("-fx-alignment: CENTER-RIGHT;");
        return spalte;
    }

    /** Lässt in einem Textfeld nur Ziffern zu. Jedes Feld braucht einen eigenen Formatter. */
    private static TextFormatter<String> nurZiffern() {
        return new TextFormatter<>(
                aenderung -> aenderung.getControlNewText().matches(NUR_ZIFFERN) ? aenderung : null);
    }
}
