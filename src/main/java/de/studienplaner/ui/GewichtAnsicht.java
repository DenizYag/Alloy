package de.studienplaner.ui;

import de.studienplaner.service.LebenRechnung;
import de.studienplaner.service.LebenService;
import de.studienplaner.service.LebenService.GewichtZeile;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Seite „Gewicht“ (Bereich Leben): links Statistik (Start, aktuell, Veränderung 7 und 30 Tage) und Verlauf mit 7-Tage-Mittel und optionalem
 * Zielgewicht, rechts das Formular (Datum, kg mit einer Nachkommastelle) und die Liste. Unmögliche Werte (unter 30, über 300 kg) sind ein Fehler am
 * Feld, ungewöhnliche (mehr als 3 kg zum letzten Eintrag) ein Hinweis vor dem Speichern. Keine medizinische Beratung.
 */
final class GewichtAnsicht extends BorderPane implements Verlassbar {

    private static final DateTimeFormatter TAG = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private Ablagefeld appleFeld;
    private final LebenService dienst;
    private final Long profilId;
    private final DatePicker datum = new DatePicker();
    private final TextField kg = new TextField();
    private final TextField ziel = new TextField();
    private final Label hinweis = new Label();
    private final TableView<GewichtZeile> tabelle = new TableView<>();
    private final VBox links = new VBox(12);
    private Formularbausteine.GrundKnopf speichern;
    private Long bearbeitet;
    private String ausgang = "";

    /** @param lifestyle für den Import aus Apple Health (Gewicht und Schlaf stehen im selben Export) */
    GewichtAnsicht(LebenService dienst, de.studienplaner.service.LifestyleService lifestyle, Long profilId) {
        this.dienst = dienst;
        this.profilId = profilId;
        setPadding(new Insets(15));
        Ablagefeld apple = new Ablagefeld("APPLE HEALTH", LifestyleImporte.APPLE_FORMATE, LifestyleImporte.APPLE_ENDUNGEN,
                () -> LifestyleImporte.waehlen(this, "Apple-Health-Export wählen", "Apple Health", LifestyleImporte.APPLE_ENDUNGEN).stream().findFirst()
                        .ifPresent(f -> appleImport(lifestyle, f)), dateien -> appleImport(lifestyle, dateien.get(0)));
        javafx.scene.control.Tooltip.install(apple, TooltipFabrik.neu(LifestyleImporte.APPLE_HILFE));
        appleFeld = apple;
        javafx.scene.layout.Region luecke = new javafx.scene.layout.Region();
        javafx.scene.layout.HBox.setHgrow(luecke, javafx.scene.layout.Priority.ALWAYS);
        javafx.scene.layout.HBox oben = new javafx.scene.layout.HBox(12, LebenBausteine.kopf("Gewicht", LebenBausteine.keineBeratung()), luecke);
        setTop(oben);
        setCenter(links);
        setRight(LebenBausteine.rechtsMitAblage(apple, rechts()));
        BorderPane.setMargin(getRight(), new Insets(0, 0, 0, 16));
        neuLaden();
    }

    private Node rechts() {
        KalenderFormular.datumFeldEinrichten(datum);
        HeuteDatum.einrichten(datum, dienst::heute);
        kg.setPromptText("z. B. 72,5");
        kg.textProperty().addListener((o, a, n) -> pruefen());
        datum.valueProperty().addListener((o, a, n) -> pruefen());
        hinweis.getStyleClass().add("plausi-hinweis");
        hinweis.setWrapText(true);
        Formularbausteine.sichtbar(hinweis, false);
        HBox knoepfe = Formularbausteine.formularKnoepfe(this::speichern, this::leeren, null, "", null);
        speichern = Formularbausteine.speichernKnopf(knoepfe);
        dienst.zielgewicht(profilId).ifPresent(z -> ziel.setText(LebenRechnung.zahl(z, 1)));
        Formularbausteine.optional(ziel, "Leer = kein Ziel.");
        ziel.focusedProperty().addListener((o, a, fokus) -> {
            if (!fokus) {
                zielSpeichern();
            }
        });
        ziel.setOnAction(e -> zielSpeichern());

        TableColumn<GewichtZeile, String> d = Formularbausteine.spalte("Datum", g -> TAG.format(g.datum()));
        TableColumn<GewichtZeile, String> w = Formularbausteine.spalte("kg", g -> LebenRechnung.zahl(g.kg(), 1));
        tabelle.getColumns().add(d);
        tabelle.getColumns().add(w);
        tabelle.getColumns().add(Formularbausteine.<GewichtZeile>aktionsSpalte(this::bearbeiten, this::loeschen));
        Formularbausteine.spaltenBreiten(tabelle);
        Formularbausteine.rechts(w);
        tabelle.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        tabelle.setRowFactory(t -> {
            TableRow<GewichtZeile> z = new TableRow<>();
            z.setOnMouseClicked(e -> {
                if (e.getClickCount() == 2 && !z.isEmpty()) {
                    bearbeiten(z.getItem());
                }
            });
            return z;
        });
        tabelle.setPlaceholder(new Label("Noch kein Eintrag."));
        VBox box = new VBox(8, Formularbausteine.abschnittskopf("Eintrag"), KalenderFormular.feld("Datum", datum), KalenderFormular.feld("Gewicht (kg)", kg),
                hinweis, knoepfe, KalenderFormular.feld("Zielgewicht (kg)", ziel), tabelle);
        VBox.setVgrow(tabelle, Priority.ALWAYS);
        box.setPrefWidth(LebenBausteine.RECHTS_BREITE);
        box.setMinWidth(LebenBausteine.RECHTS_BREITE);
        return box;
    }

    private Optional<Double> wert() {
        String t = kg.getText() == null ? "" : kg.getText().strip().replace(',', '.');
        try {
            return t.isEmpty() ? Optional.empty() : Optional.of(Double.parseDouble(t));
        } catch (NumberFormatException keineZahl) {
            return Optional.empty();
        }
    }

    /** Fehler am Feld (unmöglich), Hinweis vorher (ungewöhnlich), Speichern gesperrt bis gültig. */
    private void pruefen() {
        String fehler = null;
        Optional<Double> w = wert();
        if (kg.getText() == null || kg.getText().isBlank()) {
            fehler = "Gib das Gewicht ein.";
        } else if (w.isEmpty()) {
            fehler = "Das ist keine Zahl.";
        } else {
            fehler = LebenRechnung.gewichtFehler(w.get()).orElse(null);
        }
        FehlerZelle.setzen(kg, kg.getText() == null || kg.getText().isBlank() ? null : fehler);
        speichern.setFehler(fehler);
        Optional<String> h = fehler == null && datum.getValue() != null ? dienst.gewichtHinweis(profilId, bearbeitet, datum.getValue(), w.get())
                : Optional.empty();
        hinweis.setText(h.orElse(""));
        Formularbausteine.sichtbar(hinweis, h.isPresent());
    }

    boolean speichern() {
        pruefen();
        String fehler = speichern.fehler();
        if (fehler != null) {
            FehlerKonzept.amFeld(kg, fehler, speichern);
            return false;
        }
        try {
            dienst.gewichtSpeichern(profilId, bearbeitet, datum.getValue(), wert().orElseThrow());
        } catch (IllegalArgumentException falsch) {
            FehlerKonzept.amFeld(kg, falsch.getMessage(), speichern);
            return false;
        }
        Statusband.zeigen(MeldungBox.Typ.ERFOLG, "Gewicht gespeichert.");
        leeren();
        neuLaden();
        return true;
    }

    private void zielSpeichern() {
        String t = ziel.getText() == null ? "" : ziel.getText().strip().replace(',', '.');
        try {
            dienst.zielgewichtSetzen(profilId, t.isEmpty() ? null : Double.parseDouble(t));
            FehlerZelle.setzen(ziel, null);
            neuLaden();
        } catch (IllegalArgumentException falsch) {
            FehlerZelle.setzen(ziel, falsch instanceof NumberFormatException ? "Das ist keine Zahl." : falsch.getMessage());
        }
    }

    private void leeren() {
        bearbeitet = null;
        kg.clear();
        datum.setValue(dienst.heute());
        ausgang = stand();
        pruefen();
        FehlerZelle.setzen(kg, null);
    }

    private void bearbeiten(GewichtZeile g) {
        bearbeitet = g.id();
        datum.setValue(g.datum());
        kg.setText(LebenRechnung.zahl(g.kg(), 1));
        ausgang = stand();
        kg.requestFocus();
    }

    private void loeschen(GewichtZeile g) {
        if (Formularbausteine.bestaetigen("Eintrag löschen", "Gewicht vom " + TAG.format(g.datum()) + " löschen?", "Löschen")) {
            dienst.gewichtLoeschen(g.id());
            leeren();
            neuLaden();
        }
    }

    private String stand() {
        return datum.getValue() + "|" + kg.getText();
    }

    boolean hatAenderungen() {
        return !stand().equals(ausgang) && !(bearbeitet == null && (kg.getText() == null || kg.getText().isBlank()));
    }

    @Override
    public boolean verlassenErlaubt() {
        return FormularAuswahl.pruefen(hatAenderungen(), AenderungenDialog::fragen, this::speichern, this::leeren).weiter();
    }

    void neuLaden() {
        List<GewichtZeile> zeilen = dienst.gewichte(profilId);
        tabelle.setItems(FXCollections.observableArrayList(zeilen));
        links.getChildren().clear();
        if (zeilen.isEmpty()) {
            links.getChildren().add(LebenBausteine.leer("Trage dein Gewicht ein. Die Seite zeigt dann den Verlauf mit dem Mittel der letzten 7 Tage"
                    + " und, wenn du willst, dein Zielgewicht.", kg::requestFocus));
            ausgang = stand();
            return;
        }
        List<LebenRechnung.Gewicht> liste = dienst.gewichtListe(profilId);
        LebenRechnung.GewichtStatistik s = LebenRechnung.gewichtStatistik(liste);
        List<String[]> stat = new ArrayList<>();
        stat.add(new String[] {"Start", LebenRechnung.zahl(s.start(), 1) + " kg"});
        stat.add(new String[] {"Aktuell", LebenRechnung.zahl(s.aktuell(), 1) + " kg"});
        stat.add(LebenBausteine.veraenderung("Veränderung 7 Tage", s.veraenderung7(), "kg"));
        stat.add(LebenBausteine.veraenderung("Veränderung 30 Tage", s.veraenderung30(), "kg"));
        Map<LocalDate, Double> werte = new LinkedHashMap<>();
        Map<LocalDate, Double> mittel = new LinkedHashMap<>();
        Map<LocalDate, Double> zielLinie = new LinkedHashMap<>();
        Optional<Double> zielKg = dienst.zielgewicht(profilId);
        for (LebenRechnung.Gewicht g : liste) {
            werte.put(g.datum(), g.kg());
            LebenRechnung.mittel7(liste, g.datum()).ifPresent(m -> mittel.put(g.datum(), m));
            zielKg.ifPresent(z -> zielLinie.put(g.datum(), z));
        }
        Map<String, Map<LocalDate, Double>> linien = new LinkedHashMap<>();
        linien.put("Gewicht", werte);
        linien.put("Mittel 7 Tage", mittel);
        if (zielKg.isPresent()) {
            linien.put("Ziel", zielLinie);
        }
        javafx.scene.chart.LineChart<Number, Number> diagramm = LebenBausteine.linien("kg", linien);
        JetztMarke.zeitraum(diagramm, dienst.heute(), dienst.heute());
        VBox.setVgrow(diagramm, Priority.ALWAYS);
        links.getChildren().addAll(LebenBausteine.statistik(stat), diagramm);
        ausgang = stand();
    }

    // ---------- Tests

    TextField kgFuerTest() {
        return kg;
    }

    Label hinweisFuerTest() {
        return hinweis;
    }

    TableView<GewichtZeile> tabelleFuerTest() {
        return tabelle;
    }

    private void appleImport(de.studienplaner.service.LifestyleService lifestyle, java.io.File datei) {
        LifestyleImporte.appleHealthStarten(lifestyle, profilId, datei, appleFeld, this::neuLaden);
    }
}
