package de.studienplaner.ui;

import de.studienplaner.service.ZieleRechnung;
import de.studienplaner.service.ZieleService;
import de.studienplaner.service.ZieleService.ReflexionZeile;
import de.studienplaner.service.ZieleText;
import javafx.geometry.Insets;
import javafx.scene.chart.LineChart;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextArea;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.control.Button;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Runde 15 (7): der Reiter „Tagesreflexion“. Links die früheren Einträge, rechts das Formular (Tag, Leistung 1 bis 5, „Was lief gut?“, „Was
 * war objektiv schwach?“, Maßnahme für morgen) und darunter die Leistungskurve der letzten {@value ZieleRechnung#STIMMUNG_TAGE} Tage. Gesundheitsnah: nur
 * lokal; die Texte stehen nie in Meldungen oder Logs. Alle Regeln stehen im {@link ZieleService}.
 */
final class ReflexionAnsicht extends BorderPane implements Verlassbar {

    private final ZieleService dienst;
    private final Long profilId;
    private final Runnable geaendert;

    private final ListView<ReflexionZeile> liste = new ListView<>();
    private final Label formularTitel = new Label();
    private final DatePicker tag = new DatePicker();
    private final ToggleGroup stimmung = new ToggleGroup();
    private final TextArea gut = new TextArea();
    private final TextArea schwach = new TextArea();
    private final TextArea morgen = new TextArea();
    private final VBox verlaufFlaeche = new VBox(8);
    private final Formularbausteine.GrundKnopf speichern;
    private Long gewaehlt;
    private String ausgang = "";
    private boolean laedt;

    ReflexionAnsicht(ZieleService dienst, Long profilId, Runnable geaendert) {
        this.dienst = dienst;
        this.profilId = profilId;
        this.geaendert = geaendert;
        setPadding(new Insets(15));
        Label lokal = Formularbausteine.grauerText(ZieleText.NUR_LOKAL);
        VBox kopf = new VBox(8, Formularbausteine.ueberschrift(ZieleText.REITER_REFLEXION), lokal);
        setTop(kopf);
        BorderPane.setMargin(kopf, new Insets(0, 0, 10, 0));

        liste.getStyleClass().add("notiz-liste");
        liste.setPlaceholder(new Label(ZieleText.REFLEXION_LEER));
        liste.setCellFactory(l -> new ListCell<>() {
            @Override
            protected void updateItem(ReflexionZeile r, boolean leer) {
                super.updateItem(r, leer);
                setText(null);
                if (leer || r == null) {
                    setGraphic(null);
                    return;
                }
                Label t = new Label(ZieleText.datum(r.tag()));
                t.getStyleClass().add("notiz-karte-titel");
                Label s = new Label(r.stimmung() + " · " + ZieleText.stimmung(r.stimmung()));
                s.getStyleClass().addAll("badge", r.stimmung() >= 4 ? "badge-erfolg" : r.stimmung() <= 2 ? "badge-warnung" : "badge-gedaempft");
                VBox karte = new VBox(4, t, s);
                karte.getStyleClass().addAll("notiz-karte", "glas-karte");
                karte.setMaxWidth(260);
                setGraphic(karte);
            }
        });
        liste.getSelectionModel().selectedItemProperty().addListener((o, alt, neu) -> {
            if (laedt || neu == null || Objects.equals(neu.id(), gewaehlt)) {
                return;
            }
            if (!verlassenErlaubt()) {
                laedt = true;
                liste.getSelectionModel().select(alt);
                laedt = false;
                return;
            }
            zeigen(neu);
        });
        Button neu = new Button(ZieleText.NEUER_EINTRAG);
        neu.setOnAction(e -> {
            if (verlassenErlaubt()) {
                zeigen(null);
            }
        });
        Label frueher = Formularbausteine.beschriftung(ZieleText.FRUEHER);
        VBox links = new VBox(8, frueher, liste, neu);
        VBox.setVgrow(liste, Priority.ALWAYS);
        links.setPrefWidth(280);
        links.setMinWidth(280);
        setLeft(links);

        HeuteDatum.einrichten(tag, dienst::heute);
        tag.valueProperty().addListener((o, a, n) -> fehlerZeigen());
        HBox stimmungZeile = new HBox(4);
        stimmungZeile.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        for (int wert = 1; wert <= 5; wert++) {
            ToggleButton knopf = new ToggleButton(wert + " " + ZieleText.stimmung(wert));
            knopf.setUserData(wert);
            knopf.setToggleGroup(stimmung);
            stimmungZeile.getChildren().add(knopf);
        }
        stimmung.selectedToggleProperty().addListener((o, a, n) -> fehlerZeigen());
        gut.setWrapText(true);
        gut.setPrefRowCount(2);
        gut.setMaxHeight(56);
        schwach.setWrapText(true);
        schwach.setPrefRowCount(2);
        schwach.setMaxHeight(56);
        morgen.setWrapText(true);
        morgen.setPrefRowCount(2);
        morgen.setMaxHeight(56);
        HBox knoepfe = Formularbausteine.formularKnoepfe(this::speichern, this::abbrechen, this::loeschen, ZieleText.REFLEXION_LOESCHEN);
        speichern = Formularbausteine.speichernKnopf(knoepfe);
        formularTitel.getStyleClass().add("notiz-karte-titel");
        // Runde 15c: Tag und Leistung in einer Zeile, damit die Seite nicht scrollen muss (nur die Liste links scrollt)
        VBox tagBox = new VBox(4, Formularbausteine.beschriftung(ZieleText.TAG), tag);
        VBox leistungBox = new VBox(4, Formularbausteine.beschriftung(ZieleText.STIMMUNG), stimmungZeile);
        HBox kopfzeile = new HBox(24, tagBox, leistungBox);
        VBox formular = new VBox(6, formularTitel, kopfzeile, Formularbausteine.beschriftung(ZieleText.GUT), gut,
                Formularbausteine.beschriftung(ZieleText.SCHWACH), schwach, Formularbausteine.beschriftung(ZieleText.MORGEN), morgen, knoepfe);
        formular.getStyleClass().addAll("notiz-editor", "reflexion-formular");
        VBox rechts = new VBox(8, formular, verlaufFlaeche);
        HBox.setHgrow(rechts, Priority.ALWAYS);
        BorderPane.setMargin(rechts, new Insets(0, 0, 0, 16));
        setCenter(rechts);

        laden();
        zeigen(null);
    }

    /** Liste und Kurve neu aus der Datenbank (die Wahl bleibt). */
    void laden() {
        Long merk = gewaehlt;
        laedt = true;
        liste.getItems().setAll(dienst.reflexionen(profilId));
        // die Auswahl folgt immer dem Formular (setAll kann sie nach Index behalten und so auf eine andere Zeile legen)
        liste.getSelectionModel().clearSelection();
        liste.getItems().stream().filter(r -> r.id().equals(merk)).findFirst().ifPresent(r -> liste.getSelectionModel().select(r));
        laedt = false;
        verlaufZeigen();
    }

    private void verlaufZeigen() {
        Map<LocalDate, Double> werte = new LinkedHashMap<>();
        List<ZieleRechnung.Punkt> verlauf = dienst.stimmungsverlauf(profilId);
        verlauf.stream().filter(p -> p.stimmung() != null).forEach(p -> werte.put(p.tag(), p.stimmung().doubleValue()));
        verlaufFlaeche.getChildren().setAll(Formularbausteine.ueberschrift(ZieleText.VERLAUF));
        if (werte.isEmpty()) {
            verlaufFlaeche.getChildren().add(Formularbausteine.grauerText(ZieleText.VERLAUF_LEER));
            return;
        }
        List<LocalDate> rahmen = List.of(verlauf.get(0).tag(), verlauf.get(verlauf.size() - 1).tag());
        Map<String, Map<LocalDate, Double>> linien = new LinkedHashMap<>();
        linien.put(ZieleText.REITER_REFLEXION, werte);
        LineChart<Number, Number> kurve = LebenBausteine.linien(ZieleText.ACHSE_LEISTUNG, linien, true, rahmen);
        kurve.setLegendVisible(false);
        kurve.getXAxis().setLabel(ZieleText.ACHSE_DATUM);
        javafx.scene.chart.NumberAxis y = (javafx.scene.chart.NumberAxis) kurve.getYAxis();
        y.setAutoRanging(false); // die Leistung geht von 1 bis 5, die Achse bis 6
        y.setLowerBound(1);
        y.setUpperBound(6);
        y.setTickUnit(1);
        kurve.setMinHeight(150);
        kurve.setPrefHeight(170);
        kurve.setMaxHeight(190);
        verlaufFlaeche.getChildren().add(kurve);
    }

    /** Abbrechen: die Auswahl fällt weg, das Formular ist leer für einen neuen Eintrag (bei Änderungen vorher die Rückfrage). */
    void abbrechen() {
        if (verlassenErlaubt()) {
            zeigen(null);
        }
    }

    ListView<ReflexionZeile> listeFuerTest() {
        return liste;
    }

    DatePicker tagFuerTest() {
        return tag;
    }

    private ReflexionZeile aktuelle() {
        return liste.getItems().stream().filter(r -> r.id().equals(gewaehlt)).findFirst().orElse(null);
    }

    // ---------- Formular

    private void zeigen(ReflexionZeile r) {
        gewaehlt = r == null ? null : r.id();
        tag.setValue(r == null ? dienst.heute() : r.tag());
        stimmung.getToggles().forEach(t -> t.setSelected(r != null && Objects.equals(t.getUserData(), r.stimmung())));
        gut.setText(r == null ? "" : r.gut());
        schwach.setText(r == null ? "" : r.schwach());
        morgen.setText(r == null ? "" : r.morgen());
        formularTitel.setText(r == null ? ZieleText.NEUER_EINTRAG : ZieleText.BEARBEITEN);
        speichern.bestehend(r != null);
        if (r == null) {
            laedt = true;
            liste.getSelectionModel().clearSelection();
            laedt = false;
        }
        ausgang = stand();
        fehlerZeigen();
    }

    private Integer wert() {
        return stimmung.getSelectedToggle() == null ? null : (Integer) stimmung.getSelectedToggle().getUserData();
    }

    private String fehlt() {
        if (tag.getValue() == null) {
            return ZieleText.TAG_FEHLT;
        }
        return wert() == null ? ZieleText.STIMMUNG_FEHLT : null;
    }

    private void fehlerZeigen() {
        if (speichern != null) {
            speichern.setFehler(fehlt());
        }
    }

    private String stand() {
        return tag.getValue() + "|" + wert() + "|" + gut.getText() + "|" + schwach.getText() + "|" + morgen.getText();
    }

    boolean hatAenderungen() {
        boolean leerNeu = gewaehlt == null && wert() == null && gut.getText().isBlank() && schwach.getText().isBlank() && morgen.getText().isBlank();
        return !stand().equals(ausgang) && !leerNeu;
    }

    boolean speichern() {
        String fehler = fehlt();
        if (fehler != null) {
            FehlerKonzept.amFeld(tag.getValue() == null ? tag : stimmung.getToggles().isEmpty() ? tag : (ToggleButton) stimmung.getToggles().get(0), fehler,
                    speichern);
            return false;
        }
        Long id;
        try {
            id = dienst.reflexionSpeichern(profilId, gewaehlt, tag.getValue(), wert(), gut.getText(), schwach.getText(), morgen.getText());
        } catch (IllegalArgumentException falsch) {
            FehlerKonzept.amFeld(tag, falsch.getMessage(), speichern);
            return false;
        }
        Statusband.zeigen(MeldungBox.Typ.ERFOLG, ZieleText.REFLEXION_GESPEICHERT);
        gewaehlt = id;
        laden();
        zeigen(aktuelle());
        geaendert.run();
        return true;
    }

    private void loeschen() {
        ReflexionZeile r = aktuelle();
        if (r == null) {
            zeigen(null);
        } else if (Formularbausteine.loeschen(ZieleText.reflexionLoeschen(r.tag()))) {
            dienst.reflexionLoeschen(r.id());
            zeigen(null);
            laden();
            geaendert.run();
        }
    }

    @Override
    public boolean verlassenErlaubt() {
        return FormularAuswahl.pruefen(hatAenderungen(), AenderungenDialog::fragen, this::speichern, () -> zeigen(aktuelle())).weiter();
    }
}
