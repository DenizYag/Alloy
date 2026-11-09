package de.studienplaner.ui;

import de.studienplaner.service.LernfreieZeit;
import de.studienplaner.service.MaterialplanService;
import de.studienplaner.service.MaterialplanText;
import de.studienplaner.service.Materialtermine;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.stage.Window;
import javafx.util.StringConverter;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Das Fenster "Materialplan" eines Moduls (Link im Modul-Panel): Anzahl Foliensätze und Übungsblätter, erste und letzte Freigabe, Wochentag,
 * Uhrzeit, Rhythmus, Abgabe in Tagen und Ausfallwochen. "Speichern" berechnet alle Termine und legt sie im Kalender an ({@link MaterialplanService}),
 * Fehler stehen im Statusband. Die Rechnung und alle Regeln stehen im Service; hier ist nur die Oberfläche.
 */
final class MaterialplanDialog {

    private final MaterialplanService service;
    private final Long profilId;
    private final Long modulId;
    private final Spinner<Integer> folien = new Spinner<>(0, Materialtermine.MAX_ANZAHL, 0);
    private final Spinner<Integer> blaetter = new Spinner<>(0, Materialtermine.MAX_ANZAHL, 0);
    private final DatePicker erste = datum(null);
    private final DatePicker letzte = datum(null);
    private final ComboBox<DayOfWeek> wochentag = new ComboBox<>();
    private final TextField uhrzeit = new TextField();
    private final ComboBox<Integer> rhythmus = new ComboBox<>();
    private final Spinner<Integer> frist = new Spinner<>(1, Materialtermine.MAX_FRIST_TAGE, Materialtermine.STANDARD_FRIST_TAGE);
    private final VBox ausfallZeilen = new VBox(6);
    private final List<AusfallZeile> ausfall = new ArrayList<>();
    private final Label fortschritt = new Label();
    private final Button loeschen = new Button(MaterialplanText.LOESCHEN);
    private final Stage fenster = new Stage();

    private MaterialplanDialog(MaterialplanService service, Long profilId, Long modulId) {
        this.service = service;
        this.profilId = profilId;
        this.modulId = modulId;
    }

    /** Öffnet das Fenster; {@code heute} bestimmt die Vorbelegung eines neuen Plans. */
    static MaterialplanDialog zeigen(Window besitzer, MaterialplanService service, Long profilId, Long modulId, String modulName, LocalDate heute) {
        MaterialplanDialog dialog = new MaterialplanDialog(service, profilId, modulId);
        dialog.aufbauen(besitzer, modulName, heute);
        dialog.fenster.show();
        return dialog;
    }

    private void aufbauen(Window besitzer, String modulName, LocalDate heute) {
        folien.setEditable(true);
        blaetter.setEditable(true);
        frist.setEditable(true);
        for (DayOfWeek tag : DayOfWeek.values()) {
            wochentag.getItems().add(tag);
        }
        wochentag.setConverter(new StringConverter<>() {
            @Override
            public String toString(DayOfWeek tag) {
                return tag == null ? "" : tag.getDisplayName(TextStyle.FULL, Locale.GERMAN);
            }

            @Override
            public DayOfWeek fromString(String text) {
                return null;
            }
        });
        rhythmus.getItems().addAll(1, 2);
        rhythmus.setConverter(new StringConverter<>() {
            @Override
            public String toString(Integer wochen) {
                return wochen == null ? "" : wochen == 1 ? MaterialplanText.JEDE_WOCHE : MaterialplanText.ALLE_ZWEI;
            }

            @Override
            public Integer fromString(String text) {
                return null;
            }
        });
        Formularbausteine.uhrzeitFeldEinrichten(uhrzeit);

        Optional<Materialtermine.Eingabe> vorhanden = service.laden(modulId);
        if (vorhanden.isPresent()) {
            Materialtermine.Eingabe e = vorhanden.get();
            folien.getValueFactory().setValue(e.folien());
            blaetter.getValueFactory().setValue(e.blaetter());
            KalenderFormular.datumSetzen(erste, e.erstes());
            KalenderFormular.datumSetzen(letzte, e.letztes());
            wochentag.setValue(e.wochentag());
            uhrzeit.setText(Datumsformat.uhrzeit(e.uhrzeit()));
            rhythmus.setValue(e.rhythmWochen());
            frist.getValueFactory().setValue(e.fristTage());
            e.ausfall().forEach(z -> ausfallEinfuegen(z.von(), z.bis()));
        } else {
            KalenderFormular.datumSetzen(erste, heute);
            KalenderFormular.datumSetzen(letzte, heute.plusWeeks(14));
            wochentag.setValue(DayOfWeek.MONDAY);
            uhrzeit.setText("10:00");
            rhythmus.setValue(1);
        }
        loeschen.setVisible(vorhanden.isPresent());
        loeschen.setManaged(vorhanden.isPresent());
        loeschen.setOnAction(event -> planLoeschen());
        fortschrittAktualisieren();

        GridPane raster = new GridPane();
        raster.setHgap(12);
        raster.setVgap(8);
        int zeile = 0;
        raster.addRow(zeile++, new Label(MaterialplanText.FOLIEN), folien);
        raster.addRow(zeile++, new Label(MaterialplanText.BLAETTER), blaetter);
        raster.addRow(zeile++, new Label(MaterialplanText.ERSTE), erste);
        raster.addRow(zeile++, new Label(MaterialplanText.LETZTE), letzte);
        raster.addRow(zeile++, new Label(MaterialplanText.WOCHENTAG), wochentag);
        raster.addRow(zeile++, new Label(MaterialplanText.UHRZEIT), uhrzeit);
        raster.addRow(zeile++, new Label(MaterialplanText.RHYTHMUS), rhythmus);
        raster.addRow(zeile++, Formularbausteine.erklaertesLabel(MaterialplanText.FRIST, MaterialplanText.FRIST_TIPP), frist);

        Button neu = new Button(MaterialplanText.AUSFALL_NEU);
        neu.setOnAction(event -> ausfallEinfuegen(erste.getValue(), erste.getValue()));
        VBox ausfallBox = new VBox(6, Formularbausteine.erklaertesLabel(MaterialplanText.AUSFALL, MaterialplanText.AUSFALL_TIPP), ausfallZeilen, neu);

        Label erklaerung = new Label(MaterialplanText.ERKLAERUNG);
        erklaerung.setWrapText(true);
        erklaerung.setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
        Button speichern = new Button(MaterialplanText.SPEICHERN);
        speichern.getStyleClass().add("hauptknopf");
        speichern.setOnAction(event -> speichern());
        Button schliessen = new Button(MaterialplanText.SCHLIESSEN);
        schliessen.setOnAction(event -> fenster.close());
        HBox knoepfe = new HBox(10, speichern, loeschen, schliessen);
        knoepfe.setAlignment(Pos.CENTER_LEFT);

        VBox wurzel = new VBox(12, erklaerung, raster, ausfallBox, fortschritt, knoepfe);
        wurzel.setPadding(new Insets(15));
        Scene szene = new Scene(wurzel, 560, 620);
        szene.getStylesheets().add(getClass().getResource("/studienplaner.css").toExternalForm());
        fenster.setScene(szene);
        fenster.setTitle(MaterialplanText.TITEL + ": " + modulName);
        fenster.initOwner(besitzer);
    }

    private static DatePicker datum(LocalDate wert) {
        DatePicker picker = new DatePicker();
        KalenderFormular.datumFeldEinrichten(picker);
        picker.setPrefWidth(150);
        if (wert != null) {
            KalenderFormular.datumSetzen(picker, wert);
        }
        return picker;
    }

    /** Eine Zeile "von ... bis ..." der Ausfallwochen. */
    private final class AusfallZeile {
        final DatePicker von = datum(null);
        final DatePicker bis = datum(null);
        HBox box;

        AusfallZeile(LocalDate vonTag, LocalDate bisTag) {
            if (vonTag != null) {
                KalenderFormular.datumSetzen(von, vonTag);
            }
            if (bisTag != null) {
                KalenderFormular.datumSetzen(bis, bisTag);
            }
            Button weg = Formularbausteine.symbolKnopf("✕", "Zeitraum entfernen", Formularbausteine.SYMBOL_ROT);
            weg.setOnAction(event -> {
                ausfall.remove(this);
                ausfallZeilen.getChildren().remove(this.box);
            });
            box = new HBox(8, new Label("von"), von, new Label("bis"), bis, weg);
            box.setAlignment(Pos.CENTER_LEFT);
        }
    }

    private void ausfallEinfuegen(LocalDate von, LocalDate bis) {
        AusfallZeile zeile = new AusfallZeile(von, bis);
        ausfall.add(zeile);
        ausfallZeilen.getChildren().add(zeile.box);
    }

    private void fortschrittAktualisieren() {
        fortschritt.setText(service.fortschritt(modulId).map(MaterialplanService.Fortschritt::text).orElse(""));
        Formularbausteine.sichtbar(fortschritt, !fortschritt.getText().isEmpty());
    }

    /** Liest die Felder; bei einer ungültigen Eingabe die Meldung im Statusband und null. */
    private Materialtermine.Eingabe lesen() {
        try {
            folien.commitValue();
            blaetter.commitValue();
            frist.commitValue();
            LocalTime zeit = Datumsformat.uhrzeitLesen(uhrzeit.getText());
            List<LernfreieZeit.Zeitraum> zeitraeume = new ArrayList<>();
            for (AusfallZeile z : ausfall) {
                LocalDate von = VonBisFelder.datum(z.von);
                LocalDate bis = VonBisFelder.datum(z.bis);
                if (von != null && bis != null) {
                    zeitraeume.add(new LernfreieZeit.Zeitraum(von, bis));
                }
            }
            return new Materialtermine.Eingabe(folien.getValue(), blaetter.getValue(), VonBisFelder.datum(erste), VonBisFelder.datum(letzte),
                    wochentag.getValue(), zeit, rhythmus.getValue() == null ? 0 : rhythmus.getValue(), frist.getValue(), zeitraeume);
        } catch (IllegalArgumentException ungueltig) {
            Statusband.zeigen(MeldungBox.Typ.FEHLER, ungueltig.getMessage());
            return null;
        }
    }

    private void speichern() {
        Materialtermine.Eingabe eingabe = lesen();
        if (eingabe == null) {
            return;
        }
        try {
            MaterialplanService.Ergebnis ergebnis = service.speichern(profilId, modulId, eingabe);
            Statusband.zeigen(ergebnis.ohnePlatz() == 0 ? MeldungBox.Typ.ERFOLG : MeldungBox.Typ.WARNUNG, ergebnis.meldung());
            loeschen.setVisible(true);
            loeschen.setManaged(true);
            fortschrittAktualisieren();
        } catch (IllegalArgumentException abgelehnt) {
            Statusband.zeigen(MeldungBox.Typ.FEHLER, abgelehnt.getMessage());
        }
    }

    private void planLoeschen() {
        if (Formularbausteine.bestaetigen(MaterialplanText.TITEL, MaterialplanText.LOESCHEN_FRAGE, MaterialplanText.LOESCHEN)) {
            service.loeschen(modulId);
            fenster.close();
        }
    }

    // ---------- für Tests ----------

    Stage fensterFuerTest() {
        return fenster;
    }

    Node wurzelFuerTest() {
        return fenster.getScene().getRoot();
    }

    boolean speichernFuerTest() {
        Materialtermine.Eingabe eingabe = lesen();
        if (eingabe == null) {
            return false;
        }
        speichern();
        return true;
    }

    void felderSetzenFuerTest(int f, int b) {
        folien.getValueFactory().setValue(f);
        blaetter.getValueFactory().setValue(b);
    }
}
