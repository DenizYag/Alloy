package de.studienplaner.ui;

import de.studienplaner.service.KlausurService;
import javafx.scene.control.CheckBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.util.StringConverter;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.function.Consumer;

import static de.studienplaner.ui.Formularbausteine.formularKnoepfe;
import static de.studienplaner.ui.Formularbausteine.formularRaster;
import static de.studienplaner.ui.Formularbausteine.ueberschrift;

/**
 * Formular "Klausurtermin" für genau einen Versuch: Modul, Semester und Versuch stehen schreibgeschützt
 * oben, darunter Datum, Uhrzeit (Maske HH:mm) und Ort. Die Regeln prüft der KlausurService.
 * Wird von der Klausurübersicht und von der Versuchsseite benutzt und ersetzt dort jeweils die Liste.
 */
class KlausurFormular extends VBox {

    private static final String KEIN_TERMIN = "Für diesen Versuch ist noch kein Termin gespeichert.";

    private final KlausurService klausurService;
    private final Long versuchId;
    private final String modulName;
    private final Consumer<String> fertig;

    private final DatePicker datumFeld = new DatePicker();
    private final CheckBox mitUhrzeit = new CheckBox("Uhrzeit angeben");
    private final TextField uhrzeitFeld = new TextField();
    private final Label uhrzeitLabel = new Label("Uhrzeit");
    private final TextField ortFeld = new TextField();
    private final Label meldung = new Label();

    /**
     * @param gespeichertDatum  schon gespeicherter Termin (null = noch keiner; dann ist heute vorgewählt)
     * @param fertig            bekommt nach Speichern/Entfernen die grüne Meldung, nach Abbrechen null;
     *                          schließt danach das Formular
     * @param versucheOeffnen   öffnet die Versuchsseite des Moduls; null = Knopf entfällt
     */
    KlausurFormular(KlausurService klausurService, Long versuchId, String modulName, String semesterText,
                    String terminText, String versuchText, LocalDate gespeichertDatum, LocalTime gespeichertUhrzeit,
                    String gespeicherterOrt, Consumer<String> fertig, Runnable versucheOeffnen) {
        this.klausurService = klausurService;
        this.versuchId = versuchId;
        this.modulName = modulName;
        this.fertig = fertig;

        // Datum: Tippen erlaubt; gelesen wird der Text des Feldes (Datumsformat.datumLesen).
        datumFeld.setEditable(true);
        datumFeld.setPromptText("TT.MM.JJJJ");
        datumFeld.setConverter(new StringConverter<>() {
            @Override
            public String toString(LocalDate datum) {
                return Datumsformat.datum(datum);
            }

            @Override
            public LocalDate fromString(String text) {
                try {
                    return Datumsformat.datumLesen(text);
                } catch (IllegalArgumentException fehler) {
                    return null; // beim Speichern meldet datumLesen den Fehler
                }
            }
        });
        LocalDate startDatum = gespeichertDatum != null ? gespeichertDatum : klausurService.heute();
        datumFeld.setValue(startDatum);
        datumFeld.getEditor().setText(Datumsformat.datum(startDatum));

        Formularbausteine.uhrzeitFeldEinrichten(uhrzeitFeld);
        uhrzeitFeld.setText(gespeichertUhrzeit == null ? "00:00" : Datumsformat.uhrzeit(gespeichertUhrzeit));
        // Ohne Haken keine Uhrzeit: das Feld ist ausgeblendet. 00:00 ist eine echte Uhrzeit.
        mitUhrzeit.setSelected(gespeichertUhrzeit != null);
        Formularbausteine.nurSichtbarWenn(mitUhrzeit.selectedProperty(), uhrzeitLabel, uhrzeitFeld);
        ortFeld.setPromptText("optional, höchstens 100 Zeichen");
        ortFeld.setText(gespeicherterOrt == null ? "" : gespeicherterOrt);

        GridPane raster = formularRaster();
        raster.addRow(0, new Label("Modul"), new Label(modulName));
        raster.addRow(1, new Label("Semester"), new Label(semesterText));
        raster.addRow(2, new Label("Termin"), new Label(terminText));
        raster.addRow(3, new Label("Versuch"), new Label(versuchText));
        raster.addRow(4, new Label("Datum"), datumFeld);
        raster.add(mitUhrzeit, 1, 5);
        raster.addRow(6, uhrzeitLabel, uhrzeitFeld);
        raster.addRow(7, new Label("Ort"), ortFeld);

        HBox knoepfe = formularKnoepfe(this::speichern, () -> fertig.accept(null), this::entfernen,
                "Termin entfernen", gespeichertDatum == null ? KEIN_TERMIN : null);
        getChildren().addAll(ueberschrift("Klausurtermin"), raster, knoepfe);
        if (versucheOeffnen != null) {
            javafx.scene.control.Button versuche = new javafx.scene.control.Button("Versuche des Moduls");
            versuche.setOnAction(event -> versucheOeffnen.run());
            getChildren().add(versuche);
        }
        getChildren().add(meldung);
        setSpacing(10);
    }

    private void speichern() {
        try {
            LocalDate datum = Datumsformat.datumLesen(datumFeld.getEditor().getText());
            LocalTime uhrzeit = mitUhrzeit.isSelected() ? Datumsformat.uhrzeitLesen(
                    Formularbausteine.uhrzeitAufgefuellt(uhrzeitFeld.getText())) : null;
            klausurService.terminSetzen(versuchId, datum, uhrzeit, ortFeld.getText());
            fertig.accept("Klausurtermin für " + modulName + " gespeichert.");
        } catch (IllegalArgumentException fehler) {
            meldung.setText(fehler.getMessage());
            meldung.setTextFill(Color.RED);
        }
    }

    private void entfernen() {
        if (!Formularbausteine.bestaetigen("Termin entfernen",
                "Termin für " + modulName + " entfernen? Der Versuch bleibt bestehen.", "Termin entfernen")) {
            return;
        }
        try {
            klausurService.terminEntfernen(versuchId);
            fertig.accept("Termin für " + modulName + " entfernt.");
        } catch (IllegalArgumentException fehler) {
            meldung.setText(fehler.getMessage());
            meldung.setTextFill(Color.RED);
        }
    }
}
