package de.studienplaner.ui;

import de.studienplaner.service.AnsichtText;
import de.studienplaner.service.LebenService;
import de.studienplaner.service.TrainingImport;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;
import javafx.util.StringConverter;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;

/**
 * Fitness-Import (Bereich Leben): Datei wählen (CSV oder JSON, zum Beispiel ein Export aus Liftosaur), Lesen im Hintergrund ({@link HintergrundArbeit},
 * nie im FX-Thread), Vorschau der ersten Zeilen, Zuordnung der Spalten (vorgeschlagen, gespeichert wird nur die Zuordnung), Zahl der neuen,
 * doppelten und unlesbaren Zeilen, dann „Importieren“. Der Inhalt der Datei wird nie gespeichert und nie geloggt; Fuß wie in den anderen Importen
 * ({@link ImportFuss}). Importierte Trainings kommen nicht in den Kalender.
 */
final class FitnessImportFenster {

    private static final int VORSCHAU = 8;

    private final LebenService dienst;
    private final Long profilId;
    private final Runnable danach;
    private final Executor executor;
    private final Stage fenster = new Stage();
    private final Label status = new Label(AnsichtText.WAEHLE_EINE_DATEI_CSV_ODER);
    private final TableView<List<String>> vorschau = new TableView<>();
    private final List<ComboBox<Integer>> wahl = new ArrayList<>();
    private final Label zahlen = new Label();
    private ImportFuss.Knoepfe fuss;
    private TrainingImport.Tabelle tabelle;

    FitnessImportFenster(LebenService dienst, Long profilId, Runnable danach, Executor executor) {
        this.dienst = dienst;
        this.profilId = profilId;
        this.danach = danach;
        this.executor = executor;
    }

    static FitnessImportFenster zeigen(Window besitzer, LebenService dienst, Long profilId, Runnable danach) {
        FitnessImportFenster f = new FitnessImportFenster(dienst, profilId, danach, r -> {
            Thread t = new Thread(r, "fitness-import");
            t.setDaemon(true);
            t.start();
        });
        f.aufbauen(besitzer);
        f.fenster.show();
        return f;
    }

    void aufbauen(Window besitzer) {
        Button datei = new Button(AnsichtText.DATEI_WAEHLEN);
        datei.getStyleClass().add("hauptknopf");
        datei.setOnAction(e -> dateiWaehlen());
        status.setWrapText(true);
        GridPane zuordnung = new GridPane();
        zuordnung.setHgap(8);
        zuordnung.setVgap(6);
        for (int f = 0; f < TrainingImport.FELDER.length; f++) {
            ComboBox<Integer> box = new ComboBox<>();
            box.setPrefWidth(220);
            box.valueProperty().addListener((o, a, n) -> zahlenRechnen());
            wahl.add(box);
            zuordnung.addRow(f, Formularbausteine.beschriftung(TrainingImport.FELDER[f] + (f == 4 ? " (optional)" : "")), box);
        }
        vorschau.setPrefHeight(220);
        vorschau.setPlaceholder(new Label(AnsichtText.NOCH_KEINE_DATEI_GELESEN));
        fuss = ImportFuss.bauen("Importieren", null, this::importieren, fenster::close);
        VBox inhalt = new VBox(10, Formularbausteine.ueberschrift("Training importieren"),
                Formularbausteine.grauerText("Zum Beispiel ein CSV- oder JSON-Export aus Liftosaur. Jede Zeile ohne Spalte „Sätze“ zählt als ein Satz."),
                new HBox(8, datei, status), vorschau, Formularbausteine.abschnittskopf("Spalten zuordnen"), zuordnung, zahlen, fuss.fuss());
        inhalt.setPadding(new Insets(16));
        inhalt.setPrefWidth(760);
        Scene szene = new Scene(new StackPane(inhalt, Sprechblase.installieren()));
        szene.getStylesheets().add(getClass().getResource("/studienplaner.css").toExternalForm());
        fenster.setScene(szene);
        FensterRahmen.einrichten(fenster); // Runde 15: eigene Titelleiste statt der Windows-Leiste
        fenster.setTitle("Training importieren");
        if (besitzer != null) {
            fenster.initOwner(besitzer);
            fenster.initModality(Modality.WINDOW_MODAL);
        }
        ImportFuss.weiterSetzen(fuss.weiter(), "Wähle zuerst eine Datei.");
    }

    private void dateiWaehlen() {
        FileChooser wahlFenster = new FileChooser();
        wahlFenster.getExtensionFilters().add(new FileChooser.ExtensionFilter("Training (CSV, JSON)", "*.csv", "*.json", "*.txt"));
        java.io.File gewaehlt = wahlFenster.showOpenDialog(fenster);
        if (gewaehlt != null) {
            lesen(gewaehlt.toPath());
        }
    }

    /** Liest die Datei im Hintergrund; danach Vorschau und Zuordnung im FX-Thread. */
    void lesen(Path datei) {
        status.setText("Wird gelesen.");
        HintergrundArbeit.starten(executor, () -> {
            if (Files.size(datei) > 20L * 1024 * 1024) {
                throw new IllegalArgumentException("Die Datei ist größer als 20 MB.");
            }
            return TrainingImport.lesen(Files.readString(datei, StandardCharsets.UTF_8));
        }, this::gelesen, fehler -> {
            Throwable u = fehler instanceof IllegalStateException && fehler.getCause() != null ? fehler.getCause() : fehler;
            status.setText(u instanceof IllegalArgumentException ? u.getMessage() : "Die Datei konnte nicht gelesen werden.");
            ImportFuss.weiterSetzen(fuss.weiter(), status.getText());
        });
    }

    void gelesen(TrainingImport.Tabelle t) {
        this.tabelle = t;
        status.setText(t.zeilen().size() + (t.zeilen().size() == 1 ? " Zeile gelesen." : " Zeilen gelesen."));
        vorschau.getColumns().clear();
        for (int i = 0; i < t.kopf().size(); i++) {
            int spalte = i;
            TableColumn<List<String>, String> c = new TableColumn<>(t.kopf().get(i));
            c.setCellValueFactory(z -> new ReadOnlyObjectWrapper<>(spalte < z.getValue().size() ? z.getValue().get(spalte) : ""));
            c.setSortable(false);
            vorschau.getColumns().add(c);
        }
        vorschau.setItems(FXCollections.observableArrayList(t.zeilen().subList(0, Math.min(VORSCHAU, t.zeilen().size()))));
        List<Integer> nummern = new ArrayList<>();
        nummern.add(-1);
        for (int i = 0; i < t.kopf().size(); i++) {
            nummern.add(i);
        }
        TrainingImport.Zuordnung z = TrainingImport.gespeichert(t.kopf(), dienst.zuordnung(profilId).orElse(null));
        int[] werte = {z.datum(), z.uebung(), z.gewicht(), z.wiederholungen(), z.saetze()};
        for (int f = 0; f < wahl.size(); f++) {
            ComboBox<Integer> box = wahl.get(f);
            box.getItems().setAll(nummern);
            box.setConverter(new StringConverter<>() {
                @Override
                public String toString(Integer i) {
                    return i == null || i < 0 ? "Keine Spalte" : t.kopf().get(i);
                }

                @Override
                public Integer fromString(String s) {
                    return null;
                }
            });
            box.setValue(werte[f]);
        }
        zahlenRechnen();
    }

    private TrainingImport.Zuordnung zuordnung() {
        int[] w = new int[5];
        for (int f = 0; f < 5; f++) {
            w[f] = wahl.get(f).getValue() == null ? -1 : wahl.get(f).getValue();
        }
        return new TrainingImport.Zuordnung(w[0], w[1], w[2], w[3], w[4]);
    }

    private void zahlenRechnen() {
        if (tabelle == null) {
            return;
        }
        TrainingImport.Zuordnung z = zuordnung();
        if (!z.vollstaendig()) {
            zahlen.setText("");
            ImportFuss.weiterSetzen(fuss.weiter(), "Ordne Datum, Übung, Gewicht und Wiederholungen einer Spalte zu.");
            return;
        }
        TrainingImport.Ergebnis e = TrainingImport.umsetzen(tabelle, z);
        int doppelt = dienst.doppelte(profilId, e.eintraege());
        zahlen.setText((e.eintraege().size() - doppelt) + " neu, " + doppelt + " schon vorhanden (werden nicht doppelt angelegt), "
                + e.uebersprungen() + " Zeilen ohne Wiederholungen (nicht gemacht) oder nicht lesbar" +(e.aufwaermen() > 0 ? ", " + e.aufwaermen() + " Aufwärmsätze weggelassen." : "."));
        ImportFuss.weiterSetzen(fuss.weiter(), e.eintraege().size() - doppelt == 0 ? "Es gibt nichts Neues zu importieren." : null);
    }

    void importieren() {
        if (tabelle == null || !zuordnung().vollstaendig()) {
            return;
        }
        TrainingImport.Ergebnis e = TrainingImport.umsetzen(tabelle, zuordnung());
        LebenService.ImportZahlen n = dienst.importieren(profilId, e.eintraege());
        dienst.zuordnungMerken(profilId, TrainingImport.alsText(tabelle.kopf(), zuordnung()));
        Statusband.zeigen(MeldungBox.Typ.ERFOLG, n.neu() + " Einträge importiert, " + n.doppelt() + " doppelte übersprungen.");
        tabelle = null; // der Inhalt bleibt nicht im Speicher des Fensters
        fenster.close();
        danach.run();
    }

    Label zahlenFuerTest() {
        return zahlen;
    }

    Stage fensterFuerTest() {
        return fenster;
    }
}
