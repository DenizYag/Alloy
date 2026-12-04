package de.studienplaner.ui;

import de.studienplaner.service.Sprache;

import de.studienplaner.service.AnsichtText;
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
    /** Runde 10 (4.9): das Zielgewicht steht nur in den Stammdaten (Körper); hier nur die Anzeige. */
    private final Label ziel = Formularbausteine.grauerText("");
    private final Label hinweis = new Label();
    private final TableView<GewichtZeile> tabelle = new TableView<>();
    private final VBox links = new VBox(12);
    /** Runde 12 (R11-6): Zeitraum des Diagramms, Standard Woche. */
    private final javafx.scene.control.ComboBox<de.studienplaner.service.GewichtZeitraum> zeitraum = new javafx.scene.control.ComboBox<>();
    private Formularbausteine.GrundKnopf speichern;
    private Long bearbeitet;
    private String ausgang = "";

    /** @param lifestyle für den Import aus Apple Health (Gewicht und Schlaf stehen im selben Export) */
    GewichtAnsicht(LebenService dienst, de.studienplaner.service.LifestyleService lifestyle, Long profilId) {
        this.dienst = dienst;
        this.profilId = profilId;
        setPadding(new Insets(15));
        Ablagefeld apple = new Ablagefeld("APPLE HEALTH", LifestyleImporte.APPLE_FORMATE, LifestyleImporte.APPLE_ENDUNGEN, // bleibt deutsch: Produktname
                () -> LifestyleImporte.waehlen(this, Sprache.t("Apple-Health-Export wählen", "Choose Apple Health export"), "Apple Health",LifestyleImporte.APPLE_ENDUNGEN).stream().findFirst()
                        .ifPresent(f -> appleImport(lifestyle, f)), dateien -> appleImport(lifestyle, dateien.get(0)));
        javafx.scene.control.Tooltip.install(apple, TooltipFabrik.neu(LifestyleImporte.APPLE_HILFE));
        appleFeld = apple;
        javafx.scene.layout.Region luecke = new javafx.scene.layout.Region();
        javafx.scene.layout.HBox.setHgrow(luecke, javafx.scene.layout.Priority.ALWAYS);
        zeitraum.getItems().setAll(de.studienplaner.service.GewichtZeitraum.values());
        zeitraum.setValue(de.studienplaner.service.GewichtZeitraum.STANDARD);
        zeitraum.setConverter(new javafx.util.StringConverter<>() {
            @Override
            public String toString(de.studienplaner.service.GewichtZeitraum z) {
                return z == null ? "" : z.titel();
            }

            @Override
            public de.studienplaner.service.GewichtZeitraum fromString(String text) {
                return zeitraum.getValue();
            }
        });
        zeitraum.valueProperty().addListener((o, alt, neu) -> neuLaden());
        Label zeitraumTitel = new Label(AnsichtText.ZEITRAUM);
        zeitraumTitel.setLabelFor(zeitraum);
        javafx.scene.layout.HBox oben = new javafx.scene.layout.HBox(12, LebenBausteine.kopf(Sprache.t("Gewicht", "Weight"),LebenBausteine.keineBeratung()), luecke,
                zeitraumTitel, zeitraum);
        oben.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        setTop(oben);
        setCenter(links);
        setRight(LebenBausteine.rechtsMitAblage(apple, rechts()));
        BorderPane.setMargin(getRight(), new Insets(0, 0, 0, 16));
        neuLaden();
    }

    private Node rechts() {
        KalenderFormular.datumFeldEinrichten(datum);
        HeuteDatum.einrichten(datum, dienst::heute);
        kg.setPromptText(Sprache.t("z. B. 72,5", "e.g. 72.5"));
        kg.textProperty().addListener((o, a, n) -> pruefen());
        datum.valueProperty().addListener((o, a, n) -> pruefen());
        hinweis.getStyleClass().add("plausi-hinweis");
        hinweis.setWrapText(true);
        Formularbausteine.sichtbar(hinweis, false);
        HBox knoepfe = Formularbausteine.formularKnoepfe(this::speichern, this::leeren, null, "", null);
        speichern = Formularbausteine.speichernKnopf(knoepfe);
        ziel.setText(dienst.zielgewicht(profilId).map(z -> Sprache.t("Zielgewicht ", "Target weight ") + LebenRechnung.zahl(z, 1) + " kg").orElse(Sprache.t("Kein Zielgewicht", "No target weight")));
        ziel.setTooltip(TooltipFabrik.neu(Sprache.t("Festlegen: Einstellungen › Stammdaten › Körper", "Set it in Settings › Personal details › Body")));
        ziel.setWrapText(true);

        TableColumn<GewichtZeile, String> d = Formularbausteine.spalte(Sprache.t("Datum", "Date"), g -> TAG.format(g.datum()));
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
                } else if (e.getClickCount() == 1 && !z.isEmpty() && !Formularbausteine.aufKnopf(e.getTarget())) {
                    var zeile = z.getItem(); // Runde 13c (Master-Detail): ein einfacher Klick lädt, wenn schon ein Eintrag im Formular steht
                    if (FormularAuswahl.einzelklickLaden(bearbeitet, zeile.id(), hatAenderungen(), this::verlassenErlaubt)) {
                        bearbeiten(zeile);
                    }
                }
            });
            return z;
        });
        tabelle.setPlaceholder(new Label(AnsichtText.NOCH_KEIN_EINTRAG));
        VBox box = new VBox(8, Formularbausteine.abschnittskopf(Sprache.t("Eintrag", "Entry")), KalenderFormular.feld(Sprache.t("Datum", "Date"), datum), KalenderFormular.feld(Sprache.t("Gewicht (kg)", "Weight (kg)"), kg),
                hinweis, knoepfe, ziel, tabelle);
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
            fehler = Sprache.t("Gib das Gewicht ein.", "Enter the weight.");
        } else if (w.isEmpty()) {
            fehler = Sprache.t("Das ist keine Zahl.", "That is not a number.");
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
        Statusband.zeigen(MeldungBox.Typ.ERFOLG, Sprache.t("Gewicht gespeichert.", "Weight saved."));
        leeren();
        neuLaden();
        return true;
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
        if (Formularbausteine.loeschen(de.studienplaner.service.RueckfrageText.tagLoeschen(Sprache.t("Gewicht", "Weight"),TAG.format(g.datum())))) {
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
            links.getChildren().add(LebenBausteine.leer(Sprache.t("Trage dein Gewicht ein. Die Seite zeigt dann den Verlauf mit dem Mittel der letzten 7 Tage"
                    + " und, wenn du willst, dein Zielgewicht.", "Enter your weight. The page then shows the trend with the average of the last 7 days"
                    + " and, if you like, your target weight."), kg::requestFocus));
            ausgang = stand();
            return;
        }
        List<LebenRechnung.Gewicht> liste = dienst.gewichtListe(profilId);
        LebenRechnung.GewichtStatistik s = LebenRechnung.gewichtStatistik(liste);
        List<String[]> stat = new ArrayList<>();
        stat.add(new String[] {Sprache.t("Start", "Start"), LebenRechnung.zahl(s.start(), 1) + " kg"});
        stat.add(new String[] {Sprache.t("Aktuell", "Current"), LebenRechnung.zahl(s.aktuell(), 1) + " kg"});
        stat.add(LebenBausteine.veraenderung(Sprache.t("Veränderung 7 Tage", "Change 7 days"), s.veraenderung7(), "kg"));
        stat.add(LebenBausteine.veraenderung(Sprache.t("Veränderung 30 Tage", "Change 30 days"), s.veraenderung30(), "kg"));
        // Runde 12 (R11-6): nur der gewählte Zeitraum bis heute; das Mittel 7 Tage rechnet weiter mit allen Einträgen
        de.studienplaner.service.GewichtZeitraum z = zeitraum.getValue();
        LocalDate heute = dienst.heute();
        List<LebenRechnung.Gewicht> gezeigt = z.im(liste, heute);
        if (gezeigt.isEmpty()) {
            links.getChildren().addAll(LebenBausteine.statistik(stat),
                    Formularbausteine.grauerText(Sprache.englisch() ? "There is no entry in the period “" + z.titel() + "”. Choose a longer period above."
                            : "Im Zeitraum „" + z.titel() + "“ gibt es keinen Eintrag. Wähle oben einen längeren Zeitraum."));
            ausgang = stand();
            return;
        }
        Map<LocalDate, Double> werte = new LinkedHashMap<>();
        Map<LocalDate, Double> mittel = new LinkedHashMap<>();
        Map<LocalDate, Double> zielLinie = new LinkedHashMap<>();
        Optional<Double> zielKg = dienst.zielgewicht(profilId);
        for (LebenRechnung.Gewicht g : gezeigt) {
            werte.put(g.datum(), g.kg());
            LebenRechnung.mittel7(liste, g.datum()).ifPresent(m -> mittel.put(g.datum(), m));
        }
        zielKg.ifPresent(ziel -> {
            zielLinie.put(z.ab(heute), ziel);
            zielLinie.put(heute, ziel);
        });
        Map<String, Map<LocalDate, Double>> linien = new LinkedHashMap<>();
        linien.put(Sprache.t("Gewicht", "Weight"), werte);
        linien.put(Sprache.t("Mittel 7 Tage", "7-day average"), mittel);
        if (zielKg.isPresent()) {
            linien.put(Sprache.t("Ziel", "Target"), zielLinie);
        }
        javafx.scene.chart.LineChart<Number, Number> diagramm = LebenBausteine.linien("kg", linien, true, List.of(z.ab(heute), heute));
        diagramm.getStyleClass().add("gewicht-diagramm");
        // beim Hover über einen Tag: dazu das Mittel des ganzen gezeigten Abschnitts
        z.mittel(liste, heute).ifPresent(m -> diagramm.getData().get(0).getData().forEach(d -> {
            if (d.getNode() != null && d.getNode().getProperties().get(DiagrammZeiger.TEXT) instanceof java.util.function.Supplier<?> alt) {
                d.getNode().getProperties().put(DiagrammZeiger.TEXT, (java.util.function.Supplier<String>) () -> alt.get() + "\n" + z.mittelZeile(m));
            }
        }));
        JetztMarke.zeitraum(diagramm, heute, heute);
        VBox.setVgrow(diagramm, Priority.ALWAYS);
        links.getChildren().addAll(LebenBausteine.statistik(stat), diagramm);
        ausgang = stand();
    }

    // ---------- Tests

    javafx.scene.control.ComboBox<de.studienplaner.service.GewichtZeitraum> zeitraumFuerTest() {
        return zeitraum;
    }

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
