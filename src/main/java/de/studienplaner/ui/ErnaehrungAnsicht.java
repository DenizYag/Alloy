package de.studienplaner.ui;

import de.studienplaner.service.Ernaehrung;
import de.studienplaner.service.LebenRechnung;
import de.studienplaner.service.LifestyleService;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Reiter „Ernährung“ (Lifestyle › Gewicht): der Kalorien-Tracker. Links der gewählte Tag (gegessen, Ziel, Rest, Makros), der Verlauf der
 * letzten 14 Tage gegen das Ziel und die Einträge des Tages; rechts Eintragen (mit Vorlagen aus früheren Einträgen) und das Ziel
 * (abnehmen, halten, zunehmen). Das Tagesziel kommt aus dem Gesamtumsatz im Reiter „Körper“.
 */
final class ErnaehrungAnsicht extends BorderPane implements Verlassbar {

    private static final DateTimeFormatter TAG = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final List<Double> TEMPO = List.of(0.25, 0.5, 0.75, 1.0, 1.25, 1.5);

    private final LifestyleService dienst;
    private final Long profilId;
    private final Runnable zumKoerper;
    private static final List<String> ENDUNGEN = List.of(".zip", ".xml", ".csv");
    private javafx.scene.Node importKnopf;
    private final DatePicker datum = new DatePicker();
    private final ComboBox<String> name = new ComboBox<>();
    private final TextField kcal = new TextField();
    private final TextField eiweiss = new TextField();
    private final TextField kh = new TextField();
    private final TextField fett = new TextField();
    private final ComboBox<Ernaehrung.Ziel> ziel = new ComboBox<>();
    private final ComboBox<Double> tempo = new ComboBox<>();
    private final Label zielText = new Label();
    private final TableView<Ernaehrung.Eintrag> tabelle = new TableView<>();
    private final VBox links = new VBox(12);
    private Formularbausteine.GrundKnopf speichern;
    private Long bearbeitet;
    private List<Ernaehrung.Vorlage> vorlagen = List.of();
    private boolean laedt;

    ErnaehrungAnsicht(LifestyleService dienst, Long profilId, Runnable zumKoerper) {
        this.dienst = dienst;
        this.profilId = profilId;
        this.zumKoerper = zumKoerper;
        setPadding(new Insets(15));
        Ablagefeld importieren = new Ablagefeld("ESSEN IMPORTIEREN", "Apple Health (export.zip) oder CSV deiner Kalorien-App", ENDUNGEN,
                this::importieren, this::importieren);
        javafx.scene.control.Tooltip.install(importieren, TooltipFabrik.neu(LifestyleImporte.APPLE_HILFE
                + " Eine CSV (z. B. MyFitnessPal) braucht Spalten für Datum und Kalorien."));
        importKnopf = importieren;
        javafx.scene.layout.Region luecke = new javafx.scene.layout.Region();
        HBox.setHgrow(luecke, Priority.ALWAYS);
        HBox oben = new HBox(12, LebenBausteine.kopf("Ernährung", LebenBausteine.keineBeratung()), luecke);
        dienst.ernaehrungText(profilId).ifPresent(t -> oben.getChildren().add(1, Formularbausteine.grauerText(t))); // Runde 10: aus den Stammdaten
        setTop(oben);
        setCenter(links);
        setRight(LebenBausteine.rechtsMitAblage(importieren, rechts()));
        BorderPane.setMargin(getRight(), new Insets(0, 0, 0, 16));
        tabelleAufbauen();
        neuLaden();
    }

    private Node rechts() {
        KalenderFormular.datumFeldEinrichten(datum);
        HeuteDatum.einrichten(datum, dienst::heute);
        datum.valueProperty().addListener((o, a, n) -> {
            if (!laedt) {
                neuLaden();
            }
        });
        name.setEditable(true);
        name.setPromptText("z. B. Haferflocken mit Milch");
        name.setMaxWidth(Double.MAX_VALUE);
        name.valueProperty().addListener((o, a, n) -> vorlageUebernehmen(n));
        kcal.setPromptText("kcal");
        for (TextField f : List.of(eiweiss, kh, fett)) {
            f.setPromptText("g");
        }
        name.getEditor().textProperty().addListener((o, a, n) -> pruefen());
        kcal.textProperty().addListener((o, a, n) -> pruefen());
        HBox knoepfe = Formularbausteine.formularKnoepfe(this::speichern, this::leeren, null, "", null);
        speichern = Formularbausteine.speichernKnopf(knoepfe);
        HBox makros = new HBox(8, KalenderFormular.feld("Eiweiß", eiweiss), KalenderFormular.feld("Kohlenh.", kh), KalenderFormular.feld("Fett", fett));

        ziel.getItems().setAll(Ernaehrung.Ziel.values());
        ziel.setConverter(text(Ernaehrung.Ziel::text));
        tempo.getItems().setAll(TEMPO);
        tempo.setConverter(text(d -> LebenRechnung.zahl(d, 2) + " kg je Woche"));
        Map.Entry<Ernaehrung.Ziel, Double> z = dienst.ziel(profilId);
        ziel.setValue(z.getKey());
        tempo.setValue(TEMPO.contains(z.getValue()) ? z.getValue() : 0.5);
        ziel.valueProperty().addListener((o, a, n) -> zielSpeichern());
        tempo.valueProperty().addListener((o, a, n) -> zielSpeichern());
        zielText.setWrapText(true);
        HBox zielZeile = new HBox(8, ziel, tempo);
        VBox box = new VBox(8, Formularbausteine.abschnittskopf("Eintragen"), KalenderFormular.feld("Datum", datum),
                KalenderFormular.feld("Was", name), KalenderFormular.feld("Kalorien (kcal)", kcal),
                Formularbausteine.erklaertesLabel("Nährwerte (optional)", "Gramm Eiweiß, Kohlenhydrate und Fett, wenn du sie weißt."), makros, knoepfe,
                Formularbausteine.abschnittskopf("Dein Ziel"), zielZeile, zielText);
        box.setPrefWidth(LebenBausteine.RECHTS_BREITE);
        box.setMinWidth(LebenBausteine.RECHTS_BREITE);
        pruefen();
        return box;
    }

    private static <T> StringConverter<T> text(java.util.function.Function<T, String> f) {
        return new StringConverter<>() {
            @Override
            public String toString(T t) {
                return t == null ? "" : f.apply(t);
            }

            @Override
            public T fromString(String s) {
                return null;
            }
        };
    }

    private void tabelleAufbauen() {
        TableColumn<Ernaehrung.Eintrag, String> was = Formularbausteine.spalte("Was", Ernaehrung.Eintrag::name);
        TableColumn<Ernaehrung.Eintrag, String> k = Formularbausteine.spalte("kcal", e -> String.valueOf(e.kcal()));
        TableColumn<Ernaehrung.Eintrag, String> m = Formularbausteine.spalte("E / K / F (g)", e -> makro(e.eiweiss()) + " / " + makro(e.kohlenhydrate())
                + " / " + makro(e.fett()));
        tabelle.getColumns().add(was);
        tabelle.getColumns().add(k);
        tabelle.getColumns().add(m);
        tabelle.getColumns().add(Formularbausteine.<Ernaehrung.Eintrag>aktionsSpalte(this::bearbeiten, this::loeschen));
        Formularbausteine.spaltenBreiten(tabelle);
        for (TableColumn<Ernaehrung.Eintrag, String> fest : List.of(k, m)) {
            double breite = fest == k ? 80 : 140;
            fest.setMinWidth(breite);
            fest.setPrefWidth(breite);
            fest.setMaxWidth(breite);
        }
        Formularbausteine.rechts(k);
        Formularbausteine.nutzerTextMitTooltip(was);
        tabelle.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        tabelle.setPlaceholder(new Label("An diesem Tag noch nichts eingetragen."));
        tabelle.setPrefHeight(220);
    }

    private static String makro(Double g) {
        return g == null ? "–" : LebenRechnung.zahl(g, 0);
    }

    private void vorlageUebernehmen(String gewaehlt) {
        if (laedt || gewaehlt == null || bearbeitet != null) {
            return;
        }
        vorlagen.stream().filter(v -> v.name().equalsIgnoreCase(gewaehlt.strip())).findFirst().ifPresent(v -> {
            kcal.setText(String.valueOf(v.kcal()));
            eiweiss.setText(v.eiweiss() == null ? "" : makro(v.eiweiss()));
            kh.setText(v.kohlenhydrate() == null ? "" : makro(v.kohlenhydrate()));
            fett.setText(v.fett() == null ? "" : makro(v.fett()));
        });
    }

    private Optional<Integer> kcalWert() {
        try {
            String t = kcal.getText() == null ? "" : kcal.getText().strip();
            return t.isEmpty() ? Optional.empty() : Optional.of(Integer.parseInt(t));
        } catch (NumberFormatException keineZahl) {
            return Optional.empty();
        }
    }

    private static Double gramm(TextField f) {
        String t = f.getText() == null ? "" : f.getText().strip().replace(',', '.');
        if (t.isEmpty()) {
            return null;
        }
        try {
            return Double.parseDouble(t);
        } catch (NumberFormatException keineZahl) {
            throw new IllegalArgumentException("„" + f.getText() + "“ ist keine Zahl.");
        }
    }

    private String nameText() {
        return name.getEditor().getText() == null ? "" : name.getEditor().getText().strip();
    }

    private void pruefen() {
        String fehler = Ernaehrung.fehler(nameText(), kcalWert().orElse(null)).orElse(null);
        if (fehler == null && !kcal.getText().isBlank() && kcalWert().isEmpty()) {
            fehler = "Die Kalorien sind keine ganze Zahl.";
        }
        speichern.setFehler(fehler);
    }

    boolean speichern() {
        pruefen();
        if (speichern.fehler() != null) {
            FehlerKonzept.amFeld(nameText().isEmpty() ? name : kcal, speichern.fehler(), speichern);
            return false;
        }
        try {
            dienst.essenSpeichern(profilId, bearbeitet, datum.getValue(), nameText(), kcalWert().orElseThrow(), gramm(eiweiss), gramm(kh), gramm(fett));
        } catch (IllegalArgumentException falsch) {
            FehlerKonzept.amFeld(kcal, falsch.getMessage(), speichern);
            return false;
        }
        Statusband.zeigen(MeldungBox.Typ.ERFOLG, "Eintrag gespeichert.");
        leeren();
        neuLaden();
        return true;
    }

    private void leeren() {
        bearbeitet = null;
        laedt = true;
        name.setValue(null);
        name.getEditor().clear();
        laedt = false;
        for (TextField f : List.of(kcal, eiweiss, kh, fett)) {
            f.clear();
        }
        pruefen();
    }

    private void bearbeiten(Ernaehrung.Eintrag e) {
        bearbeitet = e.id();
        laedt = true;
        datum.setValue(e.datum());
        name.getEditor().setText(e.name());
        laedt = false;
        kcal.setText(String.valueOf(e.kcal()));
        eiweiss.setText(e.eiweiss() == null ? "" : makro(e.eiweiss()));
        kh.setText(e.kohlenhydrate() == null ? "" : makro(e.kohlenhydrate()));
        fett.setText(e.fett() == null ? "" : makro(e.fett()));
        kcal.requestFocus();
    }

    private void loeschen(Ernaehrung.Eintrag e) {
        if (Formularbausteine.bestaetigen("Eintrag löschen", "„" + e.name() + "“ vom " + TAG.format(e.datum()) + " löschen?", "Löschen")) {
            dienst.essenLoeschen(e.id());
            leeren();
            neuLaden();
        }
    }

    private void zielSpeichern() {
        if (laedt || ziel.getValue() == null || tempo.getValue() == null) {
            return;
        }
        dienst.zielSetzen(profilId, ziel.getValue(), tempo.getValue());
        neuLaden();
    }

    void importieren() {
        List<java.io.File> dateien = LifestyleImporte.waehlen(this, "Ernährung importieren", "Apple Health oder CSV", ENDUNGEN);
        if (!dateien.isEmpty()) {
            importieren(dateien);
        }
    }

    /** Apple Health (export.zip/export.xml: alles darin, auch ohne Ernährung) oder CSV einer Kalorien-App; die Dateien werden nur gelesen. */
    void importieren(List<java.io.File> dateien) {
        List<Ernaehrung.Eintrag> gelesen = new ArrayList<>();
        for (java.io.File f : dateien) {
            try {
                if (f.getName().toLowerCase(java.util.Locale.ROOT).endsWith(".csv")) {
                    gelesen.addAll(de.studienplaner.service.ErnaehrungImport.csv(de.studienplaner.service.NotizDatei.text(java.nio.file.Files.readAllBytes(f.toPath()))));
                } else {
                    LifestyleImporte.appleHealthStarten(dienst, profilId, f, (Ablagefeld) importKnopf, this::neuLaden);
                }
            } catch (java.io.IOException | IllegalArgumentException falsch) {
                FehlerKonzept.amKnopf(falsch instanceof IllegalArgumentException ? falsch.getMessage() : "Die Datei ließ sich nicht lesen.", importKnopf);
                return;
            }
        }
        if (gelesen.isEmpty()) {
            neuLaden();
            return;
        }
        de.studienplaner.service.LifestyleService.ImportZahlen z = dienst.essenImportieren(profilId, gelesen);
        Statusband.zeigen(MeldungBox.Typ.ERFOLG, z.neu() + " Einträge übernommen" + (z.geaendert() > 0 ? ", " + z.geaendert() + " aktualisiert." : "."));
        neuLaden();
    }

    boolean hatAenderungen() {
        return !nameText().isEmpty() || !kcal.getText().isBlank();
    }

    @Override
    public boolean verlassenErlaubt() {
        return FormularAuswahl.pruefen(hatAenderungen(), AenderungenDialog::fragen, this::speichern, this::leeren).weiter();
    }

    void neuLaden() {
        LocalDate tag = datum.getValue() == null ? dienst.heute() : datum.getValue();
        List<Ernaehrung.Eintrag> alle = dienst.essen(profilId);
        vorlagen = Ernaehrung.vorlagen(alle, 30);
        String text = name.getEditor().getText();
        laedt = true;
        name.getItems().setAll(vorlagen.stream().map(Ernaehrung.Vorlage::name).toList());
        name.getEditor().setText(text);
        laedt = false;
        tabelle.setItems(FXCollections.observableArrayList(alle.stream().filter(e -> e.datum().equals(tag)).toList()));

        Optional<Integer> zielKcal = dienst.tagesziel(profilId);
        tempo.setDisable(ziel.getValue() == Ernaehrung.Ziel.HALTEN);
        zielText.getStyleClass().remove("plausi-hinweis");
        if (zielKcal.isEmpty()) {
            zielText.setText("Für das Tagesziel fehlen Größe, Alter, Geschlecht oder ein Gewicht.");
        } else {
            Optional<String> h = dienst.zielHinweis(profilId);
            zielText.setText("Tagesziel: " + zielKcal.get() + " kcal." + h.map(t -> " " + t).orElse(""));
            if (h.isPresent()) {
                zielText.getStyleClass().add("plausi-hinweis");
            }
        }

        links.getChildren().clear();
        List<Ernaehrung.Tag> tage = Ernaehrung.tage(alle);
        Ernaehrung.Tag heute = tage.stream().filter(t -> t.datum().equals(tag)).findFirst().orElse(new Ernaehrung.Tag(tag, 0, 0, 0, 0));
        List<String[]> stat = new ArrayList<>();
        stat.add(new String[] {"Gegessen am " + TAG.format(tag), heute.kcal() + " kcal"});
        if (zielKcal.isPresent()) {
            int rest = zielKcal.get() - heute.kcal();
            stat.add(new String[] {rest >= 0 ? "Noch übrig" : "Über dem Ziel", Math.abs(rest) + (rest >= 0 ? " kcal" : " kcal ▲")});
        } else {
            Hyperlink link = HilfeLink.aktion("Körperdaten eintragen ›", zumKoerper);
            links.getChildren().add(new HBox(8, Formularbausteine.grauerText("Ohne Körperdaten gibt es kein Tagesziel."), link));
        }
        stat.add(new String[] {"Eiweiß / Kohlenh. / Fett", LebenRechnung.zahl(heute.eiweiss(), 0) + " / " + LebenRechnung.zahl(heute.kohlenhydrate(), 0)
                + " / " + LebenRechnung.zahl(heute.fett(), 0) + " g"});
        int schnitt = (int) Math.round(tage.stream().filter(t -> t.datum().isAfter(tag.minusDays(7)) && !t.datum().isAfter(tag))
                .mapToInt(Ernaehrung.Tag::kcal).average().orElse(0));
        stat.add(new String[] {"Schnitt 7 Tage", schnitt == 0 ? "–" : schnitt + " kcal"});
        Map<String, Map<LocalDate, Double>> linien = new LinkedHashMap<>();
        Map<LocalDate, Double> gegessen = new LinkedHashMap<>();
        Map<LocalDate, Double> zielLinie = new LinkedHashMap<>();
        for (int i = 13; i >= 0; i--) {
            LocalDate d = tag.minusDays(i);
            tage.stream().filter(t -> t.datum().equals(d)).findFirst().ifPresent(t -> gegessen.put(d, (double) t.kcal()));
            zielKcal.ifPresent(z -> zielLinie.put(d, (double) z));
        }
        linien.put("Gegessen", gegessen);
        if (!zielLinie.isEmpty()) {
            linien.put("Ziel", zielLinie);
        }
        Node tagTitel = Formularbausteine.abschnittskopf("Einträge am " + TAG.format(tag));
        if (gegessen.isEmpty()) {
            links.getChildren().addAll(LebenBausteine.statistik(stat), tagTitel, tabelle);
            return;
        }
        javafx.scene.chart.LineChart<Number, Number> verlauf = LebenBausteine.linien("kcal", linien);
        JetztMarke.zeitraum(verlauf, dienst.heute(), dienst.heute());
        verlauf.setPrefHeight(220);
        VBox.setVgrow(tabelle, Priority.ALWAYS);
        HBox kopf = new HBox(16, LebenBausteine.statistik(stat));
        kopf.setAlignment(Pos.TOP_LEFT);
        links.getChildren().addAll(kopf, verlauf, tagTitel, tabelle);
    }

    /** Ohne Eingaben geht der Wechsel ohne Rückfrage (für den Test, ohne den Dialog zu öffnen). */
    boolean verlassenErlaubtOhneFrageFuerTest() {
        return !hatAenderungen();
    }

    ComboBox<String> nameFuerTest() {
        return name;
    }

    TextField kcalFuerTest() {
        return kcal;
    }

    TableView<Ernaehrung.Eintrag> tabelleFuerTest() {
        return tabelle;
    }

    Label zielTextFuerTest() {
        return zielText;
    }
}
