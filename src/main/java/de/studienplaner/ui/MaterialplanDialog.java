package de.studienplaner.ui;

import de.studienplaner.service.Sprache;

import de.studienplaner.service.AnsichtText;
import de.studienplaner.service.LernfreieZeit;
import de.studienplaner.service.MaterialplanService;
import de.studienplaner.service.MaterialplanText;
import de.studienplaner.service.Materialtermine;
import de.studienplaner.service.Materialtermine.Art;
import javafx.application.Platform;
import javafx.beans.value.ChangeListener;
import javafx.beans.value.ObservableValue;
import javafx.geometry.Insets;
import javafx.geometry.Rectangle2D;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Spinner;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.control.TextInputControl;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Screen;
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
import java.util.stream.Stream;

/**
 * Das Fenster "Materialplan" eines Moduls (Link im Modul-Panel). Drei feste Zeilen (Folien, Skript, Übungsblätter) und beliebig viele eigene
 * ("Sonstiges hinzufügen", zum Beispiel Praktikum) mit je Anzahl, Wochentag und Uhrzeit; eine Zeile darf leer bleiben. Modulweit stehen darunter
 * erstes und letztes Datum, Rhythmus, die Abgabefrist der Übungsblätter (Zahlenfeld in Tagen, 0 oder leer = keine Frist) und die Ausfallwochen. "Speichern" berechnet alle
 * Termine und legt sie im Kalender an ({@link MaterialplanService}), Fehler stehen nie im Statusband, sondern als roter Rand und Blase in diesem Fenster; nur die grüne Bestätigung geht ins Statusband. Die Rechnung und alle Regeln stehen im
 * Service; hier ist nur die Oberfläche.
 */
final class MaterialplanDialog {

    private static final double NAME_BREITE = 190;
    private static final double BREITE = 700;
    /** Platz für Titelleiste und Fensterrand, den die Szene nicht hat (grob; die genaue Leiste kennt das Fenster erst nach dem Anzeigen). */
    private static final double FENSTERLEISTE = 40;

    private final MaterialplanService service;
    private final Long profilId;
    private final Long modulId;
    private final ZeilenFelder folien = new ZeilenFelder(Art.FOLIEN, null);
    private final ZeilenFelder skript = new ZeilenFelder(Art.SKRIPT, null);
    private final ZeilenFelder blaetter = new ZeilenFelder(Art.BLAETTER, null);
    private final Label blaetterHinweis = new Label();
    private final VBox sonstigeBox = new VBox(6);
    private final List<ZeilenFelder> sonstige = new ArrayList<>();
    private final Button sonstigesNeu = new Button(MaterialplanText.SONSTIGES_NEU);
    private final DatePicker erste = datum(null);
    private final DatePicker letzte = datum(null);
    private final ComboBox<Integer> rhythmus = new ComboBox<>();
    // Zahlenfeld in Tagen: größer als 0 = Frist, 0 oder leer = keine (Ausnahme von der Schalter-Regel: Zahl mit der Bedeutung "0 oder leer = aus").
    // Tippen und Einfügen nehmen nur Ziffern (höchstens drei) an; Buchstaben, Minus und Komma werden nicht eingetragen. Ein Wert über 90 bleibt ein Feldfehler.
    private final TextField frist = new TextField(String.valueOf(Materialtermine.STANDARD_FRIST_TAGE)) {
        @Override
        public void replaceText(int von, int bis, String text) {
            if (text.matches("\\d*") && (getText().length() - (bis - von) + text.length()) <= 3) {
                super.replaceText(von, bis, text);
            }
        }

        @Override
        public void replaceSelection(String text) {
            if (text.matches("\\d*") && (getText().length() - (getSelection().getLength()) + text.length()) <= 3) {
                super.replaceSelection(text);
            }
        }
    };
    private final Button speichernKnopf = new Button(MaterialplanText.SPEICHERN);
    private final VBox ausfallZeilen = new VBox(6);
    private final List<AusfallZeile> ausfall = new ArrayList<>();
    private final Label fortschritt = new Label();
    private final Button loeschen = new Button(MaterialplanText.LOESCHEN);
    private final Stage fenster = new Stage();
    private VBox inhalt;
    private ScrollPane scroll;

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
        frist.setPrefWidth(96); // der Platzhalter "Tage, 0–90" steht ganz im Feld
        frist.setMaxWidth(96);
        frist.setPromptText(MaterialplanText.fristPlatzhalter()); // grau wie "optional" in anderen Feldern, nur solange das Feld leer ist
        // Der rote Rand verschwindet, sobald der Wert passt (er erscheint erst nach dem Klick auf "Speichern").
        frist.textProperty().addListener((o, alt, neu) -> {
            if (FehlerZelle.hat(frist) && Materialtermine.fristLesen(neu).fehler() == null) {
                FehlerZelle.setzen(frist, false);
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

        Optional<Materialtermine.Eingabe> vorhanden = service.laden(modulId);
        if (vorhanden.isPresent()) {
            Materialtermine.Eingabe e = vorhanden.get().alsJeRunde(); // das Feld Anzahl gilt je Runde (ältere Pläne: umgerechnet)
            e.zeile(Art.FOLIEN).ifPresent(folien::setzen);
            e.zeile(Art.SKRIPT).ifPresent(skript::setzen);
            e.zeile(Art.BLAETTER).ifPresent(blaetter::setzen);
            e.zeilen().stream().filter(z -> z.art() == Art.SONSTIGES).forEach(z -> sonstigesEinfuegen().setzen(z));
            KalenderFormular.datumSetzen(erste, e.erstes());
            KalenderFormular.datumSetzen(letzte, e.letztes());
            rhythmus.setValue(e.rhythmWochen());
            // Alte Einstellung: "An" mit Tagen bleibt, "Aus" (keine Frist) steht als 0.
            frist.setText(String.valueOf(e.fristTage() == null ? 0 : e.fristTage()));
            e.ausfall().forEach(z -> ausfallEinfuegen(z.von(), z.bis()));
        } else {
            KalenderFormular.datumSetzen(erste, heute);
            KalenderFormular.datumSetzen(letzte, heute.plusWeeks(14));
            rhythmus.setValue(1);
        }
        loeschen.setVisible(vorhanden.isPresent());
        loeschen.setManaged(vorhanden.isPresent());
        loeschen.setOnAction(event -> planLoeschen());
        fortschrittAktualisieren();

        Label erklaerung = new Label(MaterialplanText.ERKLAERUNG);
        erklaerung.setWrapText(true);
        erklaerung.setMinHeight(Region.USE_PREF_SIZE);

        HBox kopf = new HBox(8, spaltenKopf("", NAME_BREITE), anzahlKopf(),
                spaltenKopf(MaterialplanText.WOCHENTAG, ZeilenFelder.TAG_BREITE), spaltenKopf(MaterialplanText.UHRZEIT, ZeilenFelder.ZEIT_BREITE));
        sonstigesNeu.setOnAction(event -> sonstigesEinfuegen());
        blaetterHinweis.getStyleClass().add("materialplan-hinweis");
        blaetterHinweis.setMinHeight(Region.USE_PREF_SIZE);
        VBox zeilen = new VBox(6, kopf, folien.box, skript.box, blaetter.box, blaetterHinweis, sonstigeBox, sonstigesNeu);
        for (javafx.beans.value.ObservableValue<?> wert : List.of(blaetter.anzahl.getEditor().textProperty(), erste.valueProperty(), letzte.valueProperty(),
                erste.getEditor().textProperty(), letzte.getEditor().textProperty(), rhythmus.valueProperty(), blaetter.wochentag.valueProperty())) {
            wert.addListener((o, alt, neu) -> blaetterHinweisAktualisieren());
        }
        blaetterHinweisAktualisieren();

        GridPane modulweit = new GridPane();
        modulweit.setHgap(12);
        modulweit.setVgap(8);
        int zeile = 0;
        modulweit.addRow(zeile++, new Label(MaterialplanText.ERSTE), erste);
        modulweit.addRow(zeile++, new Label(MaterialplanText.LETZTE), letzte);
        modulweit.addRow(zeile++, new Label(MaterialplanText.RHYTHMUS), rhythmus);
        Label fristHinweis = new Label(MaterialplanText.FRIST_HINWEIS);
        fristHinweis.getStyleClass().add("materialplan-hinweis");
        fristHinweis.setMinWidth(Region.USE_PREF_SIZE);
        HBox fristZeile = new HBox(8, Formularbausteine.erklaertesLabel(MaterialplanText.FRIST, MaterialplanText.FRIST_TIPP), frist, fristHinweis);
        fristZeile.setAlignment(Pos.CENTER_LEFT);

        Button neu = new Button(MaterialplanText.AUSFALL_NEU);
        neu.setOnAction(event -> ausfallEinfuegen(erste.getValue(), erste.getValue()));
        VBox ausfallBox = new VBox(6, Formularbausteine.erklaertesLabel(MaterialplanText.AUSFALL, MaterialplanText.AUSFALL_TIPP), ausfallZeilen, neu);

        Button speichern = speichernKnopf;
        speichern.getStyleClass().add("hauptknopf");
        speichern.setOnAction(event -> speichern());
        Button schliessen = new Button(MaterialplanText.SCHLIESSEN);
        schliessen.setOnAction(event -> fenster.close());
        Label sofort = new Label(MaterialplanText.SOFORT);
        sofort.getStyleClass().add("optionen-erklaerung");
        HBox knoepfe = new HBox(10, speichern, loeschen, schliessen, sofort);
        knoepfe.setAlignment(Pos.CENTER_LEFT);

        fortschritt.setWrapText(true);
        fortschritt.setMinHeight(Region.USE_PREF_SIZE);
        Fortschrittsmelder.binden(fortschritt, this::fortschrittAktualisieren); // Haken im Hauptfenster: "x von n" rechnet sofort neu
        VBox wurzel = new VBox(14, erklaerung, zeilen, modulweit, fristZeile, ausfallBox, fortschritt, knoepfe);
        wurzel.setPadding(new Insets(15));
        ScrollPane scroll = new ScrollPane(wurzel);
        scroll.setFitToWidth(true);
        this.inhalt = wurzel;
        this.scroll = scroll;
        // Eigene Blasenebene: Fehler stehen als roter Rand und Blase in diesem Fenster, nie im Statusband des Hauptfensters.
        StackPane huelle = new StackPane(scroll, Sprechblase.installieren());
        String css = getClass().getResource("/studienplaner.css").toExternalForm();
        // Die Höhe passt sich dem Inhalt an: erst messen, dann das Fenster in dieser Höhe bauen (höchstens bis zur Bildschirmhöhe, dann scrollt der Inhalt).
        Scene messen = new Scene(huelle, BREITE, 760);
        messen.getStylesheets().add(css);
        huelle.applyCss();
        huelle.layout();
        double hoehe = Math.min(hoechsteHoehe(), gewuenschteSzenenHoehe());
        messen.setRoot(new StackPane());
        Scene szene = new Scene(huelle, BREITE, hoehe - FensterLeiste.HOEHE); // die Leiste kommt im FensterRahmen dazu
        szene.getStylesheets().add(css);
        fenster.setScene(szene);
        FensterRahmen.einrichten(fenster); // Runde 15: eigene Titelleiste statt der Windows-Leiste
        // Wächst oder schrumpft der Inhalt (zum Beispiel "Sonstiges hinzufügen"), geht das Fenster mit.
        wurzel.heightProperty().addListener((o, vorher, jetzt) -> Platform.runLater(this::hoeheAnpassen));
        fenster.setTitle(MaterialplanText.TITEL + ": " + modulName);
        fenster.initOwner(besitzer);
    }

    /** Die Höhe der Szene, in der der ganze Inhalt ohne Scrollen Platz hat (Inhalt plus Rand des Scrollbereichs plus Fensterleiste). */
    private double gewuenschteSzenenHoehe() {
        return inhalt.getHeight() + scroll.getHeight() - scroll.getViewportBounds().getHeight() + FensterLeiste.HOEHE;
    }

    /** Die Höhe des Bildschirms, auf dem das Fenster steht, ohne Taskleiste, abzüglich der Fensterleiste (grob, damit nichts herausragt). */
    private double hoechsteHoehe() {
        Screen bildschirm = fenster.getWidth() > 0 && fenster.getHeight() > 0
                ? Screen.getScreensForRectangle(fenster.getX(), fenster.getY(), fenster.getWidth(), fenster.getHeight()).stream().findFirst().orElse(Screen.getPrimary())
                : Screen.getPrimary();
        return bildschirm.getVisualBounds().getHeight() - FENSTERLEISTE;
    }

    /** Passt die Fensterhöhe dem Inhalt an (höchstens bis zur Bildschirmhöhe) und hält das Fenster auf dem Bildschirm. */
    private void hoeheAnpassen() {
        if (!fenster.isShowing() || fenster.getScene() == null) {
            return;
        }
        double deko = fenster.getHeight() - fenster.getScene().getHeight();
        double hoehe = Math.min(hoechsteHoehe() + FENSTERLEISTE, gewuenschteSzenenHoehe() + deko);
        if (Math.abs(hoehe - fenster.getHeight()) > 1) {
            fenster.setHeight(hoehe);
        }
        Rectangle2D rand = Screen.getScreensForRectangle(fenster.getX(), fenster.getY(), fenster.getWidth(), hoehe).stream().findFirst()
                .orElse(Screen.getPrimary()).getVisualBounds();
        if (fenster.getY() + hoehe > rand.getMaxY()) {
            fenster.setY(Math.max(rand.getMinY(), rand.getMaxY() - hoehe));
        }
    }

    /** Der Kopf der Spalte Anzahl mit Erklärung: Sie gilt je Termin-Runde. */
    private static Node anzahlKopf() {
        Node kopf = Formularbausteine.erklaertesLabel(MaterialplanText.ANZAHL, MaterialplanText.ANZAHL_TIPP);
        ((Region) kopf).setMinWidth(ZeilenFelder.ANZAHL_BREITE);
        ((Region) kopf).setPrefWidth(ZeilenFelder.ANZAHL_BREITE);
        return kopf;
    }

    private static Label spaltenKopf(String text, double breite) {
        Label label = Formularbausteine.beschriftung(text);
        label.setMinWidth(breite);
        label.setPrefWidth(breite);
        return label;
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

    /** Die Felder einer Zeile: Name (fest als Text, bei Sonstiges ein Feld), Anzahl, Wochentag, Uhrzeit. */
    private static final class ZeilenFelder {
        static final double ANZAHL_BREITE = 90;
        static final double TAG_BREITE = 140;
        static final double ZEIT_BREITE = 80;

        final Art art;
        final TextField name; // nur bei Sonstiges
        final Spinner<Integer> anzahl = new Spinner<>(0, Materialtermine.MAX_ANZAHL, 0);
        final ComboBox<DayOfWeek> wochentag = new ComboBox<>();
        final TextField uhrzeit = new TextField();
        final HBox box;

        ZeilenFelder(Art art, Button weg) {
            this.art = art;
            Node kopf;
            if (art == Art.SONSTIGES) {
                name = new TextField();
                name.setPromptText(MaterialplanText.SONSTIGES_NAME);
                name.setTextFormatter(new TextFormatter<String>(change ->
                        change.getControlNewText().length() <= Materialtermine.MAX_NAME ? change : null));
                kopf = name;
            } else {
                name = null;
                Label label = new Label(art.festerName());
                kopf = label;
            }
            ((Region) kopf).setMinWidth(NAME_BREITE);
            ((Region) kopf).setPrefWidth(NAME_BREITE);
            ((Region) kopf).setMaxWidth(NAME_BREITE);
            anzahl.setEditable(true);
            anzahl.setPrefWidth(ANZAHL_BREITE);
            for (DayOfWeek tag : DayOfWeek.values()) {
                wochentag.getItems().add(tag);
            }
            wochentag.setConverter(new StringConverter<>() {
                @Override
                public String toString(DayOfWeek tag) {
                    return tag == null ? "" : tag.getDisplayName(TextStyle.FULL, de.studienplaner.service.Sprache.locale());
                }

                @Override
                public DayOfWeek fromString(String text) {
                    return null;
                }
            });
            wochentag.setValue(DayOfWeek.MONDAY);
            wochentag.setPrefWidth(TAG_BREITE);
            wochentag.setMinWidth(TAG_BREITE);
            Formularbausteine.uhrzeitFeldEinrichten(uhrzeit);
            uhrzeit.setText("10:00");
            uhrzeit.setPrefWidth(ZEIT_BREITE);
            uhrzeit.setMinWidth(ZEIT_BREITE);
            box = new HBox(8, kopf, anzahl, wochentag, uhrzeit);
            if (weg != null) {
                box.getChildren().add(weg);
            }
            box.setAlignment(Pos.CENTER_LEFT);
        }

        void setzen(Materialtermine.Zeile zeile) {
            if (name != null) {
                name.setText(zeile.name());
            }
            anzahl.getValueFactory().setValue(zeile.anzahl());
            wochentag.setValue(zeile.wochentag());
            uhrzeit.setText(Datumsformat.uhrzeit(zeile.uhrzeit()));
        }

        /** Ist das Feld Anzahl leer? Dann gilt 0 (keine). */
        boolean leer() {
            return anzahl.getEditor().getText() == null || anzahl.getEditor().getText().isBlank();
        }

        /** Die Anzahl je Runde wie eingegeben; leer = 0. */
        int anzahlWert() {
            if (leer()) {
                return 0;
            }
            anzahl.commitValue();
            return anzahl.getValue();
        }

        /** Was an der Zeile nicht lesbar ist (Anzahl, bei gefüllter Zeile auch die Uhrzeit), mit dem Feld; null = lesbar. */
        Sprechblase.Ziel fehler() {
            if (!leer()) {
                try {
                    anzahl.commitValue();
                } catch (RuntimeException ungueltig) {
                    return new Sprechblase.Ziel(anzahl, MaterialplanText.anzahlFalsch(Materialtermine.MAX_ANZAHL));
                }
                if (anzahl.getValue() == null) {
                    return new Sprechblase.Ziel(anzahl, MaterialplanText.anzahlFalsch(Materialtermine.MAX_ANZAHL));
                }
            }
            if (!leer() && anzahl.getValue() > 0) {
                try {
                    Datumsformat.uhrzeitLesen(uhrzeit.getText());
                } catch (IllegalArgumentException ungueltig) {
                    return new Sprechblase.Ziel(uhrzeit, ungueltig.getMessage());
                }
            }
            return null;
        }

        /** Liest die Zeile; eine leere Zeile mit unlesbarer Uhrzeit bekommt 10:00 ({@link #fehler} meldet nur eine gefüllte). */
        Materialtermine.Zeile lesen() {
            int menge = anzahlWert();
            LocalTime zeit;
            try {
                zeit = Datumsformat.uhrzeitLesen(uhrzeit.getText());
            } catch (IllegalArgumentException ungueltig) {
                if (menge != 0) {
                    throw ungueltig;
                }
                zeit = LocalTime.of(10, 0);
            }
            return new Materialtermine.Zeile(art, name == null ? null : name.getText(), menge, wochentag.getValue(), zeit);
        }
    }

    /** Die Zeile unter den Übungsblättern: die Gesamtzahl (dieselbe Rechnung wie beim Speichern, {@link Materialtermine#gesamt}). */
    private void blaetterHinweisAktualisieren() {
        String text = "";
        try {
            List<LernfreieZeit.Zeitraum> zeitraeume = new ArrayList<>();
            for (AusfallZeile z : ausfall) {
                LocalDate von = VonBisFelder.datum(z.von);
                LocalDate bis = VonBisFelder.datum(z.bis);
                if (von != null && bis != null) {
                    zeitraeume.add(new LernfreieZeit.Zeitraum(von, bis));
                }
            }
            String eingabe = blaetter.anzahl.getEditor().getText();
            int menge = eingabe == null || eingabe.isBlank() ? 0 : Integer.parseInt(eingabe.strip());
            Materialtermine.Zeile zeile = Materialtermine.Zeile.fest(Art.BLAETTER, menge, blaetter.wochentag.getValue(), LocalTime.of(10, 0));
            Materialtermine.Eingabe e = new Materialtermine.Eingabe(VonBisFelder.datum(erste), VonBisFelder.datum(letzte),
                    rhythmus.getValue() == null ? 0 : rhythmus.getValue(), null, List.of(zeile), zeitraeume, true);
            text = MaterialplanText.insgesamtBlaetter(Materialtermine.gesamt(e, zeile)); // dieselbe Rechnung wie beim Speichern
        } catch (RuntimeException unlesbar) {
            // unlesbare Eingabe: keine Zeile, der Fehler kommt beim Speichern
        }
        blaetterHinweis.setText(text);
        Formularbausteine.sichtbar(blaetterHinweis, !text.isEmpty());
    }

    private ZeilenFelder sonstigesEinfuegen() {
        Button weg = Formularbausteine.symbolKnopf(Symbole.ENTFERNEN, MaterialplanText.SONSTIGES_ENTFERNEN, Formularbausteine.SYMBOL_ROT);
        ZeilenFelder[] neu = new ZeilenFelder[1];
        weg.setOnAction(event -> {
            sonstige.remove(neu[0]);
            sonstigeBox.getChildren().remove(neu[0].box);
        });
        neu[0] = new ZeilenFelder(Art.SONSTIGES, weg);
        sonstige.add(neu[0]);
        sonstigeBox.getChildren().add(neu[0].box);
        sonstigesNeu.setDisable(sonstige.size() >= Materialtermine.MAX_SONSTIGES);
        return neu[0];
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
            Button weg = Formularbausteine.symbolKnopf(Symbole.ENTFERNEN, Sprache.t("Zeitraum entfernen", "Remove period"),Formularbausteine.SYMBOL_ROT);
            weg.setOnAction(event -> {
                ausfall.remove(this);
                ausfallZeilen.getChildren().remove(this.box);
            });
            box = new HBox(8, new Label(AnsichtText.VON), von, new Label(AnsichtText.BIS), bis, weg);
            box.setAlignment(Pos.CENTER_LEFT);
        }
    }

    private void ausfallEinfuegen(LocalDate von, LocalDate bis) {
        AusfallZeile zeile = new AusfallZeile(von, bis);
        ausfall.add(zeile);
        ausfallZeilen.getChildren().add(zeile.box);
        for (DatePicker feld : List.of(zeile.von, zeile.bis)) {
            feld.getEditor().textProperty().addListener((o, alt, neu) -> blaetterHinweisAktualisieren());
        }
        blaetterHinweisAktualisieren();
    }

    private void fortschrittAktualisieren() {
        fortschritt.setText(service.fortschritt(modulId).map(MaterialplanService.Fortschritt::text).orElse(""));
        Formularbausteine.sichtbar(fortschritt, !fortschritt.getText().isEmpty());
    }

    /** Die Zeilen in der Reihenfolge von {@link Materialtermine.Eingabe#zeilen()}: Folien, Skript, Übungsblätter, dann die eigenen. */
    private List<ZeilenFelder> alleZeilen() {
        List<ZeilenFelder> alle = new ArrayList<>(List.of(folien, skript, blaetter));
        alle.addAll(sonstige);
        return alle;
    }

    /**
     * Liest die Felder. Ein Fehler steht nie im Statusband: roter Rand an den betroffenen Feldern und eine Blase im Formular
     * ({@link FehlerKonzept#zeigen}); gelesen wird dann nichts weiter, die Rückgabe ist null.
     */
    private Materialtermine.Eingabe lesen() {
        List<Sprechblase.Ziel> ziele = new ArrayList<>();
        Materialtermine.Frist fristWert = Materialtermine.fristLesen(frist.getText());
        if (fristWert.fehler() != null) {
            ziele.add(new Sprechblase.Ziel(frist, fristWert.fehler()));
        }
        List<DatePicker> daten = new ArrayList<>(List.of(erste, letzte));
        ausfall.forEach(z -> daten.addAll(List.of(z.von, z.bis)));
        ziele.addAll(FehlerKonzept.datumZiele(daten)); // ein Text, den es als Datum nicht gibt, zählt nicht still als leer
        alleZeilen().forEach(z -> {
            Sprechblase.Ziel fehler = z.fehler();
            if (fehler != null) {
                ziele.add(fehler);
            }
        });
        if (zeigen(ziele, List.of())) {
            return null;
        }
        List<Materialtermine.Zeile> zeilen = alleZeilen().stream().map(ZeilenFelder::lesen).toList();
        List<LernfreieZeit.Zeitraum> zeitraeume = new ArrayList<>();
        for (AusfallZeile z : ausfall) {
            LocalDate von = VonBisFelder.datum(z.von);
            LocalDate bis = VonBisFelder.datum(z.bis);
            if (von != null && bis != null) {
                zeitraeume.add(new LernfreieZeit.Zeitraum(von, bis));
            }
        }
        Materialtermine.Eingabe eingabe = new Materialtermine.Eingabe(VonBisFelder.datum(erste), VonBisFelder.datum(letzte),
                rhythmus.getValue() == null ? 0 : rhythmus.getValue(), fristWert.tage(), zeilen, zeitraeume, true); // Anzahl je Runde
        return stelleZeigen(Materialtermine.fehlerStelle(eingabe)) ? null : eingabe;
    }

    /** Zeigt den Fehler der Regeln an dem Feld, zu dem er gehört; true = es gab einen Fehler. */
    private boolean stelleZeigen(Optional<Materialtermine.Fehler> gefunden) {
        if (gefunden.isEmpty()) {
            return false;
        }
        Materialtermine.Fehler f = gefunden.get();
        List<ZeilenFelder> alle = alleZeilen();
        ZeilenFelder zeile = f.zeile() >= 0 && f.zeile() < alle.size() ? alle.get(f.zeile()) : null;
        Node feld = switch (f.stelle()) {
            case ANZAHL, ZU_WENIGE -> zeile == null ? null : zeile.anzahl;
            case KEINE_ANZAHL -> folien.anzahl;
            case DATEN -> VonBisFelder.datum(erste) == null ? erste : letzte;
            case LETZTES -> letzte;
            case RHYTHMUS -> rhythmus;
            case NAME -> zeile == null ? null : zeile.name;
            case WOCHENTAG -> zeile == null ? null : zeile.wochentag.getValue() == null ? zeile.wochentag : zeile.uhrzeit; // "Wochentag und Uhrzeit wählen"
            case FRIST -> frist;
            case ALLGEMEIN -> null;
        };
        List<Node> weitere = switch (f.stelle()) {
            case ZU_WENIGE -> List.of(letzte);                                // zu wenige Termine bis zum letzten Datum
            case KEINE_ANZAHL -> List.of(skript.anzahl, blaetter.anzahl);     // eine der Anzahlen muss größer als 0 sein
            case DATEN -> Stream.of(erste, letzte).filter(tag -> VonBisFelder.datum(tag) == null).map(tag -> (Node) tag).toList();
            default -> List.of();
        };
        return zeigen(feld == null ? List.of() : List.of(new Sprechblase.Ziel(feld, f.text())), weitere, f.text());
    }

    private boolean zeigen(List<Sprechblase.Ziel> ziele, List<Node> weitere) {
        return zeigen(ziele, weitere, null);
    }

    /** Rand und Blase; ohne Ziel (kein einzelnes Feld) steht {@code ohneFeld} als Blase am Speichern-Knopf. true = es gab einen Fehler. */
    private boolean zeigen(List<Sprechblase.Ziel> ziele, List<Node> weitere, String ohneFeld) {
        if (ziele.isEmpty() && ohneFeld == null) {
            return false;
        }
        if (ziele.isEmpty()) {
            FehlerKonzept.amKnopf(ohneFeld, speichernKnopf);
            return true;
        }
        FehlerKonzept.zeigen(ziele, speichernKnopf);
        // Der Rand bleibt bis zur nächsten Änderung im Feld (die Frist behält ihre eigene Regel: weg, sobald der Wert passt).
        Stream.concat(ziele.stream().map(Sprechblase.Ziel::feld), weitere.stream()).filter(f -> f != frist).forEach(MaterialplanDialog::randBisAenderung);
        return true;
    }

    /** Roter Rand, der beim nächsten Ändern des Feldes wieder verschwindet. */
    private static void randBisAenderung(Node feld) {
        FehlerZelle.setzen(feld, true);
        ObservableValue<?> wert = feld instanceof Spinner<?> zahl ? zahl.getEditor().textProperty()
                : feld instanceof DatePicker tag ? tag.getEditor().textProperty()
                : feld instanceof ComboBox<?> auswahl ? auswahl.valueProperty()
                : feld instanceof TextInputControl text ? text.textProperty() : null;
        if (wert == null) {
            return;
        }
        ChangeListener<Object>[] hoerer = new ChangeListener[1];
        hoerer[0] = (o, alt, neu) -> {
            FehlerZelle.setzen(feld, false);
            wert.removeListener(hoerer[0]);
        };
        ((ObservableValue<Object>) wert).addListener(hoerer[0]);
    }

    private void speichern() {
        Materialtermine.Eingabe eingabe = lesen();
        if (eingabe == null) {
            return;
        }
        try {
            MaterialplanService.Ergebnis ergebnis = service.speichern(profilId, modulId, eingabe);
            Statusband.zeigen(ergebnis.ohnePlatz() == 0 ? MeldungBox.Typ.ERFOLG : MeldungBox.Typ.WARNUNG, ergebnis.meldung());
            fenster.close(); // gespeichert: Das Fenster schließt (bei einem Fehler bleibt es offen)
            Fortschrittsmelder.melden(); // Kurzstatus im Lern-Planer und andere Anzeigen rechnen neu
            Fortschrittsmelder.materialplanMelden(); // der Entwurf im Lern-Planer rechnet neu
        } catch (IllegalArgumentException abgelehnt) {
            FehlerKonzept.amKnopf(abgelehnt.getMessage(), speichernKnopf); // der Dienst lehnt ab: Blase im Formular, nie im Statusband
        }
    }

    private void planLoeschen() {
        if (Formularbausteine.bestaetigen(de.studienplaner.service.DialogFrage.kurz(MaterialplanText.LOESCHEN_FRAGE, MaterialplanText.LOESCHEN_FOLGE),
                MaterialplanText.LOESCHEN, Sprache.t("Abbrechen", "Cancel"), true)) {
            service.loeschen(modulId);
            fenster.close();
            Fortschrittsmelder.melden();
            Fortschrittsmelder.materialplanMelden();
        }
    }

    // ---------- für Tests ----------

    Stage fensterFuerTest() {
        return fenster;
    }

    Node wurzelFuerTest() {
        return fenster.getScene().getRoot();
    }

    /** Wie nach einer Änderung des Inhalts: die Fensterhöhe dem Inhalt anpassen (sonst geschieht das einen Takt später). */
    void hoeheAnpassenFuerTest() {
        fenster.getScene().getRoot().applyCss();
        ((javafx.scene.Parent) fenster.getScene().getRoot()).layout();
        hoeheAnpassen();
        ((javafx.scene.Parent) fenster.getScene().getRoot()).layout();
    }

    /** Die Höhe des Inhalts ohne Scrollen. */
    double inhaltHoeheFuerTest() {
        return inhalt.getHeight();
    }

    double hoechsteHoeheFuerTest() {
        return hoechsteHoehe() + FENSTERLEISTE;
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
        folien.anzahl.getValueFactory().setValue(f);
        blaetter.anzahl.getValueFactory().setValue(b);
    }

    void skriptSetzenFuerTest(int anzahl) {
        skript.anzahl.getValueFactory().setValue(anzahl);
    }

    /** Fügt eine eigene Zeile ein und gibt Name und Anzahl vor. */
    void sonstigesSetzenFuerTest(String name, int anzahl) {
        ZeilenFelder zeile = sonstigesEinfuegen();
        zeile.name.setText(name);
        zeile.anzahl.getValueFactory().setValue(anzahl);
    }

    DatePicker ersteFuerTest() {
        return erste;
    }

    DatePicker letzteFuerTest() {
        return letzte;
    }

    /** Das Feld "Uhrzeit" der Zeile Folien. */
    TextField folienUhrzeitFuerTest() {
        return folien.uhrzeit;
    }

    /** Das Feld "Anzahl" der Zeile Folien. */
    Spinner<Integer> folienAnzahlFuerTest() {
        return folien.anzahl;
    }

    /** Das Namensfeld der eigenen Zeile Nummer {@code i} (ab 0). */
    TextField sonstigeNameFuerTest(int i) {
        return sonstige.get(i).name;
    }

    /** Das Zahlenfeld der Frist. */
    TextField fristFeldFuerTest() {
        return frist;
    }

    /** Das Fortschrittsfeld "Folien 0 von 3, ..." (leer, solange es keinen Plan gibt). */
    String fortschrittTextFuerTest() {
        return fortschritt.getText();
    }

    /** Wie nach einer Meldung der Anzeigen: "x von n" neu rechnen. */
    void fortschrittAktualisierenFuerTest() {
        fortschrittAktualisieren();
    }

    int sonstigeZeilenFuerTest() {
        return sonstige.size();
    }
}
