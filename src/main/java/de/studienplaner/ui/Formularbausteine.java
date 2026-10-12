package de.studienplaner.ui;

import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.scene.control.Spinner;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;

import java.util.function.Function;

/**
 * Kleine Bausteine, die mehrere Formulare brauchen: Zahlenfelder und Tabellenspalten.
 * So steht derselbe Code nur einmal im Projekt.
 */
final class Formularbausteine {

    // Höchstens drei Ziffern; leer ist erlaubt, damit man ein Feld löschen und neu tippen kann.
    private static final String NUR_ZIFFERN = "\\d{0,3}";

    private Formularbausteine() {
        // Nur statische Methoden, kein Objekt nötig.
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
