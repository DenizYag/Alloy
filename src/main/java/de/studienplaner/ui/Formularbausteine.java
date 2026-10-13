package de.studienplaner.ui;

import de.studienplaner.model.Studiengang;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.value.ObservableBooleanValue;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Region;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;

import java.util.Optional;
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
     * Liest eine Note aus einem Textfeld. Komma oder Punkt sind erlaubt ("1,7" oder "1.7").
     * Leer ergibt null. Ob die Note gültig ist (1,0 bis 4,0), prüft danach der Service.
     *
     * @throws IllegalArgumentException wenn der Text keine Zahl ist
     */
    static Double optionaleNote(TextField feld) {
        String text = feld.getText();
        if (text == null || text.isBlank()) {
            return null;
        }
        try {
            // Java erwartet einen Punkt als Dezimaltrennzeichen.
            return Double.parseDouble(text.strip().replace(',', '.'));
        } catch (NumberFormatException fehler) {
            throw new IllegalArgumentException("Bitte eine Note wie 1,7 eingeben.");
        }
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
