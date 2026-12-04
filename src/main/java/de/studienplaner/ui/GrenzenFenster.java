package de.studienplaner.ui;

import de.studienplaner.service.Sprache;

import de.studienplaner.service.FensterText;
import de.studienplaner.service.AnsichtText;
import de.studienplaner.service.ArbeitRechnung;
import de.studienplaner.service.LifestyleKennzahlen;
import de.studienplaner.service.LifestyleKennzahlen.Grenzen;
import de.studienplaner.service.LifestyleService;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.util.List;

/**
 * Runde 8: Das Zahnrad rechts im Kopf „Auf einen Blick“ (Lifestyle › Übersicht). Hier legt der Nutzer fest, was für ihn gut ist: Schlaf von
 * bis, Schritte am Tag, Richtung des Gewichts, Trainingstage je Woche, Sparquote. Karten und Sätze der Übersicht nutzen diese Grenzen
 * ({@link LifestyleKennzahlen.Grenzen}); prüfen und speichern tut {@link LifestyleService}.
 */
final class GrenzenFenster {

    private final Stage fenster = new Stage();
    private final LifestyleService dienst;
    private final Long profilId;
    private final Runnable gespeichert;
    final TextField schlafAb = feld();
    final TextField schlafBis = feld();
    final TextField schritte = feld();
    final ComboBox<LifestyleKennzahlen.Richtung> gewicht = new ComboBox<>(FXCollections.observableArrayList(LifestyleKennzahlen.Richtung.values()));
    final TextField training = feld();
    final TextField sparquote = feld();
    private final Formularbausteine.GrundKnopf speichern;
    private Button standard;
    private String ausgang;

    private GrenzenFenster(LifestyleService dienst, Long profilId, Runnable gespeichert) {
        this.dienst = dienst;
        this.profilId = profilId;
        this.gespeichert = gespeichert;
        Button knopf = new Button(FensterText.SPEICHERN);
        knopf.getStyleClass().add("hauptknopf");
        knopf.setOnAction(e -> speichern());
        speichern = new Formularbausteine.GrundKnopf(knopf);
    }

    private static TextField feld() {
        TextField f = new TextField();
        f.setPrefColumnCount(6);
        return f;
    }

    /** Öffnet das Fenster mit den gespeicherten Grenzen; nach dem Speichern läuft {@code gespeichert} (die Übersicht lädt neu). */
    static GrenzenFenster zeigen(Window besitzer, LifestyleService dienst, Long profilId, Runnable gespeichert) {
        GrenzenFenster f = new GrenzenFenster(dienst, profilId, gespeichert);
        f.aufbauen(besitzer);
        f.fenster.show();
        return f;
    }

    /** Für Tests: aufbauen, ohne das Fenster zu zeigen. */
    Stage fensterFuerTest() {
        return fenster;
    }

    static GrenzenFenster fuerTest(LifestyleService dienst, Long profilId, Runnable gespeichert) {
        GrenzenFenster f = new GrenzenFenster(dienst, profilId, gespeichert);
        f.aufbauen(null);
        return f;
    }

    private void aufbauen(Window besitzer) {
        Grenzen g = dienst.grenzen(profilId);
        schlafAb.setText(zahl(g.schlafAb()));
        schlafBis.setText(zahl(g.schlafBis()));
        schritte.setText(String.valueOf(g.schritteZiel()));
        gewicht.setValue(g.gewicht());
        training.setText(String.valueOf(g.trainingstage()));
        sparquote.setText(String.valueOf(g.sparquote()));
        ausgang = stand();

        GridPane raster = new GridPane();
        raster.setHgap(8);
        raster.setVgap(10);
        int z = 0;
        raster.addRow(z++, Formularbausteine.beschriftung(Sprache.t("Schlaf gut ab", "Good sleep from")), schlafAb, einheit("h"),
                Formularbausteine.beschriftung(Sprache.t("bis", "to")), schlafBis, einheit("h"));
        raster.addRow(z++, Formularbausteine.beschriftung(Sprache.t("Schritte am Tag", "Steps per day")), schritte, einheit(Sprache.t("Ziel", "Goal")));
        raster.addRow(z++, Formularbausteine.beschriftung(Sprache.t("Gewicht", "Weight")), gewicht);
        GridPane.setColumnSpan(gewicht, 3);
        Label tage = einheit(Sprache.t("Tage je Woche", "days per week"));
        raster.addRow(z++, Formularbausteine.beschriftung(Sprache.t("Training", "Training")), training, tage);
        GridPane.setColumnSpan(tage, 3);
        Label prozent = einheit(Sprache.t("% der Einnahmen", "% of income"));
        raster.addRow(z, Formularbausteine.beschriftung(Sprache.t("Sparquote", "Savings rate")), sparquote, prozent);
        GridPane.setColumnSpan(prozent, 3);
        Label hinweis = Formularbausteine.grauerText(Sprache.t("Mit Zielgewicht (Stammdaten › Körper) zählt das Ziel, sonst die Richtung.",
                "With a target weight (Personal details › Body) the goal counts, otherwise the direction."));
        hinweis.setWrapText(true);
        for (TextField f : List.of(schlafAb, schlafBis, schritte, training, sparquote)) {
            f.textProperty().addListener((o, a, n) -> pruefen());
        }
        gewicht.valueProperty().addListener((o, a, n) -> pruefen());
        Button abbrechen = new Button(FensterText.ABBRECHEN);
        abbrechen.setOnAction(e -> schliessenFragen());
        standard = new Button(AnsichtText.STANDARD);
        standard.setOnAction(e -> {
            Grenzen s = Grenzen.STANDARD;
            schlafAb.setText(zahl(s.schlafAb()));
            schlafBis.setText(zahl(s.schlafBis()));
            schritte.setText(String.valueOf(s.schritteZiel()));
            gewicht.setValue(s.gewicht());
            training.setText(String.valueOf(s.trainingstage()));
            sparquote.setText(String.valueOf(s.sparquote()));
        });
        javafx.scene.control.Tooltip.install(standard, TooltipFabrik.neu(Sprache.t("Schlaf 7 bis 9 h, 7.000 Schritte, 2 Trainingstage, 10 % sparen.", "Sleep 7 to 9 h, 7,000 steps, 2 training days, save 10 %.")));
        HBox knoepfe = new HBox(8, speichern, abbrechen, standard);
        knoepfe.setAlignment(Pos.CENTER_LEFT);
        VBox inhalt = new VBox(12, Formularbausteine.ueberschrift(Sprache.t("Was ist für dich gut?", "What is good for you?")), raster, hinweis, knoepfe);
        inhalt.setPadding(new Insets(16));
        inhalt.setPrefWidth(460);
        Scene szene = new Scene(new StackPane(inhalt, Sprechblase.installieren()));
        szene.getStylesheets().add(getClass().getResource("/studienplaner.css").toExternalForm());
        fenster.setScene(szene);
        FensterRahmen.einrichten(fenster); // Runde 15: eigene Titelleiste statt der Windows-Leiste
        fenster.setTitle(Sprache.t("Auf einen Blick", "At a glance"));
        fenster.setOnCloseRequest(e -> {
            e.consume();
            schliessenFragen();
        });
        if (besitzer != null) {
            fenster.initOwner(besitzer);
            fenster.initModality(Modality.WINDOW_MODAL);
        }
        pruefen();
    }

    private static Label einheit(String text) {
        Label l = Formularbausteine.grauerText(text);
        l.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        return l;
    }

    private static String zahl(double wert) {
        return wert == Math.rint(wert) ? String.valueOf((int) wert) : String.valueOf(wert).replace('.', ',');
    }

    /** Die Grenzen aus den Feldern; leer, wenn eine Zahl fehlt oder unlesbar ist. */
    java.util.Optional<Grenzen> gelesen() {
        try {
            return java.util.Optional.of(new Grenzen(dbl(schlafAb), dbl(schlafBis), ganz(schritte), gewicht.getValue(), ganz(training), ganz(sparquote)));
        } catch (IllegalArgumentException | ArithmeticException unlesbar) {
            return java.util.Optional.empty();
        }
    }

    // Gemeinsame Zahl-Lesung der App (Komma, Punkt, Leerzeichen, „h“, „%“); leer ist hier unlesbar.
    private static double dbl(TextField f) {
        return java.util.Objects.requireNonNull(ArbeitRechnung.zahlLesen(f.getText(), false, Sprache.t("Zahl", "Number"))).doubleValue();
    }

    // In ganzen Zahlen ist der Punkt ein Tausenderpunkt („7.000“).
    private static int ganz(TextField f) {
        return java.util.Objects.requireNonNull(ArbeitRechnung.zahlLesen(f.getText().replace(".", ""), false, Sprache.t("Zahl", "Number"))).intValueExact();
    }

    private void pruefen() {
        // Runde 9 (B1): map(… orElse(null)) machte aus „kein Fehler“ ein leeres Optional und damit immer den Satz „Trag in jedes Feld …“
        java.util.Optional<Grenzen> g = gelesen();
        speichern.setFehler(g.isEmpty() ? Sprache.t("Trag in jedes Feld eine Zahl ein.", "Enter a number in every field.") : g.get().fehler().orElse(null));
    }

    private String stand() {
        return String.join("|", schlafAb.getText(), schlafBis.getText(), schritte.getText(), String.valueOf(gewicht.getValue()), training.getText(),
                sparquote.getText());
    }

    String fehlerFuerTest() {
        return speichern.fehler();
    }

    Button standardFuerTest() {
        return standard;
    }

    boolean hatAenderungen() {
        return !stand().equals(ausgang);
    }

    boolean speichern() {
        String fehler = speichern.fehler();
        if (fehler != null) {
            FehlerKonzept.amKnopf(fehler, speichern);
            return false;
        }
        dienst.grenzenSetzen(profilId, gelesen().orElseThrow());
        ausgang = stand();
        fenster.close();
        gespeichert.run();
        Statusband.zeigen(MeldungBox.Typ.ERFOLG, Sprache.t("Grenzen gespeichert.", "Limits saved."));
        return true;
    }

    private void schliessenFragen() {
        if (FormularAuswahl.pruefen(hatAenderungen(), AenderungenDialog::fragen, this::speichern, () -> ausgang = stand()).weiter()) {
            fenster.close();
        }
    }
}
