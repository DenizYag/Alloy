package de.studienplaner.ui;

import de.studienplaner.model.KalenderArt;
import de.studienplaner.service.AppBereiche;
import de.studienplaner.service.EffizienzService;
import de.studienplaner.service.EffizienzText;
import de.studienplaner.service.JobService;
import de.studienplaner.service.KalenderEingabe;
import de.studienplaner.service.KalenderService;
import de.studienplaner.service.LebenService;
import de.studienplaner.service.Navigationsziel;
import de.studienplaner.service.ProduktivService;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Phase 2 (10): die Schnellerfassung (Strg + N), ein kleines Fenster für Ausgabe, To-do, Einsatz oder Lerneinheit. Nur Arten aus sichtbaren
 * Bereichen; vorbelegt mit heute, dem letzten Job-Profil und dem nächsten offenen Modul ({@link EffizienzService#vorbelegung}). Gespeichert
 * wird über die vorhandenen Service-Methoden (dieselben Regeln wie in den großen Formularen); Fehler zeigt der Knopf.
 */
final class SchnellErfassungFenster {

    enum Art {
        AUSGABE(EffizienzText.AUSGABE), TODO(EffizienzText.TODO), EINSATZ(EffizienzText.EINSATZ), LERNEINHEIT(EffizienzText.LERNEINHEIT);

        private final String text;

        Art(String text) {
            this.text = text;
        }

        @Override
        public String toString() {
            return text;
        }
    }

    /** Die Dienste, über deren vorhandene Methoden gespeichert wird. */
    record Dienste(LebenService leben, ProduktivService produktiv, JobService jobs, KalenderService kalender) {
    }

    private final Stage fenster = new Stage();
    private final Dienste dienste;
    private final Long profilId;
    private final Runnable danach;
    final ComboBox<Art> art;
    final DatePicker datum = new DatePicker();
    final TextField betrag = new TextField();
    final ComboBox<String> kategorie;
    final TextField notiz = new TextField();
    final TextField text = new TextField();
    final ComboBox<EffizienzService.Wahl> job;
    final ComboBox<EffizienzService.Wahl> modul;
    final TextField beginn = new TextField();
    final TextField ende = new TextField();
    private final GridPane raster = Formularbausteine.formularRaster();
    private final Formularbausteine.GrundKnopf speichern;
    private String ausgang;

    /** Die Arten, die das Profil gerade erfassen kann (nur sichtbare Bereiche mit den nötigen Daten). */
    static List<Art> arten(EffizienzService.Vorbelegung v) {
        List<Art> arten = new ArrayList<>();
        if (!v.kategorien().isEmpty()) {
            arten.add(Art.AUSGABE);
        }
        if (AppBereiche.sichtbar(Navigationsziel.NOTIZEN)) {
            arten.add(Art.TODO);
        }
        if (!v.jobs().isEmpty()) {
            arten.add(Art.EINSATZ);
        }
        if (!v.module().isEmpty()) {
            arten.add(Art.LERNEINHEIT);
        }
        return arten;
    }

    private SchnellErfassungFenster(Dienste dienste, Long profilId, EffizienzService.Vorbelegung v, Runnable danach) {
        this.dienste = dienste;
        this.profilId = profilId;
        this.danach = danach;
        art = new ComboBox<>(FXCollections.observableArrayList(arten(v)));
        art.setValue(art.getItems().isEmpty() ? null : art.getItems().get(0));
        kategorie = new ComboBox<>(FXCollections.observableArrayList(v.kategorien()));
        kategorie.setValue(v.kategorien().isEmpty() ? null : v.kategorien().get(0));
        job = new ComboBox<>(FXCollections.observableArrayList(v.jobs()));
        job.setValue(v.jobs().stream().filter(w -> w.id().equals(v.letzterJob())).findFirst().orElse(null));
        modul = new ComboBox<>(FXCollections.observableArrayList(v.module()));
        modul.setValue(v.module().stream().filter(w -> w.id().equals(v.naechstesModul())).findFirst().orElse(null));
        KalenderFormular.datumFeldEinrichten(datum);
        KalenderFormular.datumSetzen(datum, v.heute());
        Formularbausteine.geldFeld(betrag);
        Formularbausteine.uhrzeitFeldEinrichten(beginn, true);
        Formularbausteine.uhrzeitFeldEinrichten(ende, true);
        Formularbausteine.optional(notiz);
        Button knopf = new Button(EffizienzText.SPEICHERN);
        knopf.getStyleClass().add("hauptknopf");
        knopf.setOnAction(e -> speichern());
        speichern = new Formularbausteine.GrundKnopf(knopf);
    }

    /** Öffnet das Fenster; nach dem Speichern läuft {@code danach}. */
    static SchnellErfassungFenster zeigen(Window besitzer, Dienste dienste, Long profilId, EffizienzService.Vorbelegung v, Runnable danach) {
        SchnellErfassungFenster f = new SchnellErfassungFenster(dienste, profilId, v, danach);
        f.aufbauen(besitzer);
        f.fenster.show();
        f.art.requestFocus();
        return f;
    }

    /** Für Tests: aufbauen, ohne das Fenster zu zeigen. */
    static SchnellErfassungFenster fuerTest(Dienste dienste, Long profilId, EffizienzService.Vorbelegung v, Runnable danach) {
        SchnellErfassungFenster f = new SchnellErfassungFenster(dienste, profilId, v, danach);
        f.aufbauen(null);
        return f;
    }

    private void aufbauen(Window besitzer) {
        art.valueProperty().addListener((o, a, n) -> felderZeigen());
        for (TextField f : List.of(betrag, notiz, text, beginn, ende)) {
            f.textProperty().addListener((o, a, n) -> pruefen());
        }
        datum.getEditor().textProperty().addListener((o, a, n) -> pruefen());
        kategorie.valueProperty().addListener((o, a, n) -> pruefen());
        job.valueProperty().addListener((o, a, n) -> pruefen());
        modul.valueProperty().addListener((o, a, n) -> pruefen());
        Button abbrechen = new Button(EffizienzText.ABBRECHEN);
        abbrechen.setOnAction(e -> schliessenFragen());
        HBox knoepfe = new HBox(8, speichern, abbrechen);
        knoepfe.setAlignment(Pos.CENTER_LEFT);
        VBox inhalt = new VBox(12, Formularbausteine.ueberschrift(EffizienzText.ERFASSUNG_TITEL), raster, knoepfe);
        inhalt.setPadding(new Insets(16));
        inhalt.setPrefWidth(440);
        Scene szene = new Scene(new StackPane(inhalt, Sprechblase.installieren()));
        szene.getStylesheets().add(getClass().getResource("/studienplaner.css").toExternalForm());
        szene.setOnKeyPressed(e -> {
            if (e.getCode() == javafx.scene.input.KeyCode.ESCAPE) {
                schliessenFragen();
            }
        });
        fenster.setScene(szene);
        FensterRahmen.einrichten(fenster); // Runde 15: eigene Titelleiste statt der Windows-Leiste
        fenster.setTitle(EffizienzText.ERFASSUNG_TITEL);
        fenster.setResizable(false);
        fenster.setOnCloseRequest(e -> {
            e.consume();
            schliessenFragen();
        });
        if (besitzer != null) {
            fenster.initOwner(besitzer);
            fenster.initModality(Modality.WINDOW_MODAL);
        }
        felderZeigen();
        ausgang = stand();
    }

    /** Die Felder der gewählten Art. */
    private void felderZeigen() {
        raster.getChildren().clear();
        List<Node[]> zeilen = new ArrayList<>();
        zeilen.add(zeile(EffizienzText.ART, art));
        Art a = art.getValue();
        if (a == Art.AUSGABE) {
            zeilen.add(zeile(EffizienzText.BETRAG, betrag));
            zeilen.add(zeile(EffizienzText.KATEGORIE, kategorie));
            zeilen.add(zeile(EffizienzText.NOTIZ, notiz));
            zeilen.add(zeile(EffizienzText.DATUM, datum));
        } else if (a == Art.TODO) {
            zeilen.add(zeile(EffizienzText.TEXT, text));
            zeilen.add(zeile(EffizienzText.FAELLIG, datum));
        } else if (a == Art.EINSATZ || a == Art.LERNEINHEIT) {
            zeilen.add(a == Art.EINSATZ ? zeile(EffizienzText.JOB_PROFIL, job) : zeile(EffizienzText.MODUL, modul));
            zeilen.add(zeile(EffizienzText.DATUM, datum));
            zeilen.add(zeile(EffizienzText.BEGINN, beginn));
            zeilen.add(zeile(EffizienzText.ENDE, ende));
        }
        for (int i = 0; i < zeilen.size(); i++) {
            raster.addRow(i, zeilen.get(i));
        }
        pruefen();
        if (fenster.getScene() != null) {
            fenster.sizeToScene();
        }
    }

    private static Node[] zeile(String beschriftung, Node feld) {
        return new Node[] {Formularbausteine.beschriftung(beschriftung), feld};
    }

    /** Was zum Speichern fehlt; null = nichts. */
    String grund() {
        Art a = art.getValue();
        if (a == null) {
            return EffizienzText.ERFASSUNG_NICHTS;
        }
        if (a != Art.TODO && datumGelesen() == null) {
            return EffizienzText.DATUM_FEHLT;
        }
        return switch (a) {
            case AUSGABE -> FinanzAnsicht.wert(betrag.getText()) == null ? EffizienzText.BETRAG_FEHLT : null;
            case TODO -> text.getText().isBlank() ? EffizienzText.TEXT_FEHLT : null;
            case EINSATZ -> job.getValue() == null ? EffizienzText.JOB_FEHLT : zeitGrund();
            case LERNEINHEIT -> modul.getValue() == null ? EffizienzText.MODUL_FEHLT : zeitGrund();
        };
    }

    private String zeitGrund() {
        return zeit(beginn) == null || zeit(ende) == null ? EffizienzText.ZEIT_FEHLT : null;
    }

    private static LocalTime zeit(TextField feld) {
        try {
            return feld.getText().isBlank() ? null : Datumsformat.uhrzeitLesen(Formularbausteine.uhrzeitAufgefuellt(feld.getText()));
        } catch (IllegalArgumentException unlesbar) {
            return null;
        }
    }

    private LocalDate datumGelesen() {
        try {
            return datum.getEditor().getText().isBlank() ? null : Datumsformat.datumLesen(datum.getEditor().getText());
        } catch (IllegalArgumentException unlesbar) {
            return null;
        }
    }

    private void pruefen() {
        speichern.setFehler(grund());
    }

    private String stand() {
        return String.join("|", String.valueOf(art.getValue()), datum.getEditor().getText(), betrag.getText(), String.valueOf(kategorie.getValue()),
                notiz.getText(), text.getText(), String.valueOf(job.getValue()), String.valueOf(modul.getValue()), beginn.getText(), ende.getText());
    }

    boolean hatAenderungen() {
        return !Objects.equals(stand(), ausgang);
    }

    /** Speichert über den passenden Service; false bei einem Fehler (er steht am Knopf). */
    boolean speichern() {
        String fehler = grund();
        if (fehler != null) {
            FehlerKonzept.amKnopf(fehler, speichern);
            return false;
        }
        Art a = art.getValue();
        LocalDate tag = datumGelesen();
        try {
            switch (a) {
                case AUSGABE -> {
                    BigDecimal wert = FinanzAnsicht.wert(betrag.getText());
                    dienste.leben().buchungSpeichern(profilId, null, tag, wert, false, kategorie.getValue(), notiz.getText(), false);
                }
                case TODO -> dienste.produktiv().todoSpeichern(profilId, null, text.getText(), tag, null);
                case EINSATZ -> dienste.jobs().einsatzAnlegen(profilId, new JobService.TerminEingabe(job.getValue().id(), "", tag, zeit(beginn),
                        zeit(ende), null, false, Set.of(), null, null, null), null);
                case LERNEINHEIT -> dienste.kalender().eintragAnlegen(profilId, new KalenderEingabe(KalenderArt.LERNEINHEIT, null, modul.getValue().id(),
                        null, null, Set.of(tag.getDayOfWeek()), zeit(beginn), zeit(ende), tag, tag, null, null, null, null, null, null), true);
            }
        } catch (IllegalArgumentException abgelehnt) {
            FehlerKonzept.amKnopf(abgelehnt.getMessage(), speichern);
            return false;
        }
        ausgang = stand();
        fenster.close();
        Statusband.zeigen(MeldungBox.Typ.ERFOLG, EffizienzText.gespeichert(a.toString()));
        danach.run();
        return true;
    }

    private void schliessenFragen() {
        if (FormularAuswahl.pruefen(hatAenderungen(), AenderungenDialog::fragen, this::speichern, () -> ausgang = stand()).weiter()) {
            fenster.close();
        }
    }
}
