package de.studienplaner.ui;

import de.studienplaner.service.LebenRechnung;
import de.studienplaner.service.LebenService;
import de.studienplaner.service.Sprache;
import de.studienplaner.service.TrainingZeitraum;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Reiter „Kraft“ (Seite Sport), seit Runde 5 kompakt: oben vier Kacheln (Last, Sätze, Trainingstage im aktuellen Abschnitt mit Vergleich zum
 * Abschnitt davor; neue Bestwerte), darunter Ansicht (alle Übungen oder eine) und Zeitraum (Wochen oder Monate, wie viele), dann ein Diagramm.
 * Rechts das Ablagefeld, „＋ Satz eintragen“ zum Aufklappen und die Trainingstage mit den Sätzen des gewählten Tages (zugeklappt, solange das
 * Formular offen ist). Gerechnet wird in {@link TrainingZeitraum} und {@link LebenRechnung}; die Seite zeigt nur an.
 */
final class FitnessAnsicht extends BorderPane implements Verlassbar {

    private static final DateTimeFormatter TAG = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private final LebenService dienst;
    private final Long profilId;
    private final Supplier<javafx.stage.Window> fenster;
    private final VBox mitte = new VBox(12);
    private final ComboBox<String> uebung = new ComboBox<>();
    private final ListView<LocalDate> tage = new ListView<>();
    private final DatePicker datum = new DatePicker();
    private final ComboBox<String> neueUebung = new ComboBox<>();
    private final TextField kg = new TextField();
    private final TextField wdh = new TextField();
    private final TextField saetze = new TextField();
    /** Runde 6: Dauer der Einheit in Minuten, freiwillig; bleibt nach dem Speichern für die nächsten Sätze des Tages stehen. */
    private final TextField dauer = new TextField();
    private Formularbausteine.GrundKnopf speichern;
    private final javafx.scene.control.TableView<LebenRechnung.Satz> saetzeTabelle = new javafx.scene.control.TableView<>();
    private final javafx.scene.control.Label saetzeTitel = new javafx.scene.control.Label();
    private List<LebenRechnung.Satz> alleSaetze = List.of();
    private final ComboBox<TrainingZeitraum.Einheit> einheit = new ComboBox<>();
    private final ComboBox<Integer> anzahl = new ComboBox<>();
    private Klappspalte spalte;
    private Klappspalte.Abschnitt saetzeAbschnitt;

    FitnessAnsicht(LebenService dienst, Long profilId, Supplier<javafx.stage.Window> fenster) {
        this.dienst = dienst;
        this.profilId = profilId;
        this.fenster = fenster;
        setPadding(new Insets(15));
        Ablagefeld importieren = new Ablagefeld(Sprache.t("TRAINING IMPORTIEREN", "IMPORT WORKOUTS"),
                Sprache.t("Liftosaur-Export (CSV oder JSON) oder eine andere Trainings-CSV", "Liftosaur export (CSV or JSON) or another workout CSV"), ENDUNGEN,
                this::importOeffnen, this::dateienLesen);
        javafx.scene.control.Tooltip.install(importieren, TooltipFabrik.neu(Sprache.t("Liftosaur: Me › Import / Export › „Export history to CSV file“.\nNichts kommt doppelt.",
                "Liftosaur: Me › Import / Export › “Export history to CSV file”.\nNothing is added twice.")));
        Region luecke = new Region();
        HBox.setHgrow(luecke, Priority.ALWAYS);
        HBox kopfZeile = new HBox(12, LebenBausteine.kopf(Sprache.t("Gym", "Gym"),LebenBausteine.keineBeratung()), luecke);
        kopfZeile.setAlignment(Pos.TOP_LEFT);
        setTop(kopfZeile);
        setCenter(mitte);
        setRight(LebenBausteine.rechtsMitAblage(importieren, rechts()));
        BorderPane.setMargin(getRight(), new Insets(0, 0, 0, 16));
        uebung.valueProperty().addListener((o, a, n) -> neuLaden());
        einheit.getItems().setAll(TrainingZeitraum.Einheit.values());
        einheit.setConverter(new javafx.util.StringConverter<>() {
            @Override
            public String toString(TrainingZeitraum.Einheit e) {
                return e == null ? "" : e.mehrzahl();
            }

            @Override
            public TrainingZeitraum.Einheit fromString(String t) {
                return null;
            }
        });
        einheit.setValue(TrainingZeitraum.Einheit.WOCHE);
        anzahlListe();
        einheit.valueProperty().addListener((o, a, n) -> {
            anzahlListe();
            neuLaden();
        });
        anzahl.valueProperty().addListener((o, a, n) -> {
            if (n != null) {
                neuLaden();
            }
        });
        neuLaden();
    }

    /** Wochen: 4, 8 oder 12; Monate: 3, 6 oder 12. */
    private void anzahlListe() {
        List<Integer> werte = einheit.getValue() == TrainingZeitraum.Einheit.MONAT ? List.of(3, 6, 12) : List.of(4, 8, 12);
        Integer vorher = anzahl.getValue();
        anzahl.getItems().setAll(werte);
        anzahl.setValue(vorher != null && werte.contains(vorher) ? vorher : werte.get(1));
    }

    private static final List<String> ENDUNGEN = List.of(".csv", ".json", ".txt");

    private void dateienLesen(List<java.io.File> dateien) {
        FitnessImportFenster.zeigen(fenster.get(), dienst, profilId, this::neuLaden).lesen(dateien.get(0).toPath());
    }

    void importOeffnen() {
        FitnessImportFenster.zeigen(fenster.get(), dienst, profilId, this::neuLaden);
    }

    private Node rechts() {
        KalenderFormular.datumFeldEinrichten(datum);
        HeuteDatum.einrichten(datum, dienst::heute);
        neueUebung.setEditable(true);
        neueUebung.setPromptText(Sprache.t("z. B. Kniebeuge", "e.g. Squat"));
        neueUebung.setMaxWidth(Double.MAX_VALUE);
        kg.setPromptText(Sprache.t("z. B. 60", "e.g. 60"));
        wdh.setPromptText(Sprache.t("z. B. 8", "e.g. 8"));
        saetze.setText("1");
        dauer.setPromptText(Sprache.t("optional", "optional"));
        neueUebung.getEditor().textProperty().addListener((o, a, n) -> pruefen());
        for (TextField f : List.of(kg, wdh, saetze, dauer)) {
            f.textProperty().addListener((o, a, n) -> pruefen());
        }
        HBox knoepfe = Formularbausteine.formularKnoepfe(this::speichern, this::leeren, null, "", null);
        speichern = Formularbausteine.speichernKnopf(knoepfe);
        HBox zahlen = new HBox(8, KalenderFormular.feld(Sprache.t("Gewicht (kg)", "Weight (kg)"), kg), KalenderFormular.feld(Sprache.t("Wdh.", "Reps"), wdh),
                KalenderFormular.feld(Sprache.t("Sätze", "Sets"), saetze),
                KalenderFormular.feld(Sprache.t("Dauer (min)", "Duration (min)"), dauer));
        tage.setPlaceholder(Formularbausteine.beschriftung(Sprache.t("Noch kein Training.", "No workouts yet.")));
        tage.setPrefHeight(130);
        tage.setMinHeight(104); // mindestens drei Tage sichtbar
        tage.getSelectionModel().selectedItemProperty().addListener((o, a, n) -> tagZeigen(n));
        javafx.scene.control.TableColumn<LebenRechnung.Satz, String> u = Formularbausteine.spalte(Sprache.t("Übung", "Exercise"), LebenRechnung.Satz::uebung);
        javafx.scene.control.TableColumn<LebenRechnung.Satz, String> g = Formularbausteine.spalte("kg", s -> LebenRechnung.zahl(s.kg(), 1));
        javafx.scene.control.TableColumn<LebenRechnung.Satz, String> w = Formularbausteine.spalte(Sprache.t("Wdh.", "Reps"), s -> String.valueOf(s.wiederholungen()));
        javafx.scene.control.TableColumn<LebenRechnung.Satz, String> z = Formularbausteine.spalte(Sprache.t("Sätze", "Sets"), s -> String.valueOf(s.saetze()));
        saetzeTabelle.getColumns().add(u);
        saetzeTabelle.getColumns().add(g);
        saetzeTabelle.getColumns().add(w);
        saetzeTabelle.getColumns().add(z);
        for (javafx.scene.control.TableColumn<LebenRechnung.Satz, String> fest : List.of(g, w, z)) {
            fest.setMinWidth(56);
            fest.setPrefWidth(56);
            fest.setMaxWidth(56);
        }
        Formularbausteine.nutzerTextMitTooltip(u);
        saetzeTabelle.setColumnResizePolicy(javafx.scene.control.TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        saetzeTabelle.setPlaceholder(Formularbausteine.beschriftung(Sprache.t("Wähle oben einen Tag.", "Choose a day above.")));
        VBox formular = new VBox(8, KalenderFormular.feld(Sprache.t("Datum", "Date"), datum), KalenderFormular.feld(Sprache.t("Übung", "Exercise"), neueUebung), zahlen, knoepfe);
        spalte = new Klappspalte(Sprache.t("Satz eintragen", "Log a set"), formular);
        spalte.abschnitt(Sprache.t("Trainingstage", "Training days"), tage, false);
        saetzeAbschnitt = spalte.abschnitt(Sprache.t("Sätze", "Sets"), saetzeTabelle, true);
        saetzeTabelle.setMinHeight(120);
        spalte.setPrefWidth(LebenBausteine.RECHTS_BREITE);
        spalte.setMinWidth(LebenBausteine.RECHTS_BREITE);
        pruefen();
        return spalte;
    }

    private static Optional<Double> zahl(TextField f) {
        String t = f.getText() == null ? "" : f.getText().strip().replace(',', '.');
        try {
            return t.isEmpty() ? Optional.empty() : Optional.of(Double.parseDouble(t));
        } catch (NumberFormatException keineZahl) {
            return Optional.empty();
        }
    }

    private String uebungText() {
        String t = neueUebung.getEditor().getText();
        return t == null ? "" : t.strip();
    }

    private void pruefen() {
        String fehler = null;
        if (uebungText().isEmpty()) {
            fehler = Sprache.t("Gib die Übung an.", "Enter the exercise.");
        } else if (zahl(kg).isEmpty()) {
            fehler = Sprache.t("Gib das Gewicht an (0 bei Körpergewicht).", "Enter the weight (0 for bodyweight).");
        } else if (zahl(wdh).isEmpty() || zahl(saetze).isEmpty()) {
            fehler = Sprache.t("Gib Wiederholungen und Sätze an.", "Enter reps and sets.");
        } else if (!dauer.getText().isBlank() && zahl(dauer).isEmpty()) {
            fehler = Sprache.t("Die Dauer ist eine Zahl in Minuten (oder leer).", "The duration is a number of minutes (or empty).");
        }
        speichern.setFehler(fehler);
    }

    private String gespeicherteUebung = "";

    boolean speichern() {
        pruefen();
        if (speichern.fehler() != null) {
            FehlerKonzept.amFeld(uebungText().isEmpty() ? neueUebung : kg, speichern.fehler(), speichern);
            return false;
        }
        try {
            dienst.satzSpeichern(profilId, datum.getValue(), uebungText(), zahl(kg).orElseThrow(), (int) Math.round(zahl(wdh).orElseThrow()),
                    (int) Math.round(zahl(saetze).orElseThrow()), zahl(dauer).map(m -> (int) Math.round(m)).orElse(null));
        } catch (IllegalArgumentException falsch) {
            FehlerKonzept.amFeld(kg, falsch.getMessage(), speichern);
            return false;
        }
        Statusband.zeigen(MeldungBox.Typ.ERFOLG, Sprache.t("Satz gespeichert. Das Formular bleibt offen für den nächsten Satz.",
                "Set saved. The form stays open for the next set."));
        String gespeichert = uebungText();
        gespeicherteUebung = gespeichert; // bleibt zum nächsten Satz stehen und ist keine offene Änderung
        kg.clear();
        wdh.clear();
        saetze.setText("1");
        uebung.setValue(null);
        neuLaden();
        uebung.setValue(gespeichert); // der Verlauf zeigt gleich die Übung, die man eingetragen hat
        return true;
    }

    private void leeren() {
        gespeicherteUebung = "";
        neueUebung.getEditor().clear();
        kg.clear();
        wdh.clear();
        saetze.setText("1");
        dauer.clear();
        datum.setValue(dienst.heute());
        pruefen();
    }

    /** Offen ist ein eingetippter Satz; die Übung, die nach dem Speichern stehen bleibt, zählt nicht. */
    boolean hatAenderungen() {
        return !uebungText().isEmpty() && !uebungText().equals(gespeicherteUebung) || !kg.getText().isBlank() || !wdh.getText().isBlank();
    }

    @Override
    public boolean verlassenErlaubt() {
        return FormularAuswahl.pruefen(hatAenderungen(), AenderungenDialog::fragen, this::speichern, this::leeren).weiter();
    }

    /** Die Sätze eines Tages (gleiche Sätze stehen zusammengezählt in einer Zeile). */
    private void tagZeigen(LocalDate tag) {
        saetzeTitel.setText(tag == null ? "" : Sprache.t("Sätze am ", "Sets on ") + TAG.format(tag));
        if (saetzeAbschnitt != null) {
            saetzeAbschnitt.setTitel(tag == null ? Sprache.t("Sätze", "Sets") : Sprache.t("Sätze am ", "Sets on ") + TAG.format(tag));
        }
        saetzeTabelle.setItems(FXCollections.observableArrayList(tag == null ? List.of() : alleSaetze.stream().filter(s -> s.datum().equals(tag)).toList()));
    }

    void neuLaden() {
        List<LebenRechnung.Satz> alle = dienst.saetze(profilId);
        alleSaetze = alle;
        List<String> bekannte = LebenRechnung.uebungen(alle);
        if (!neueUebung.getItems().equals(bekannte)) {
            String text = neueUebung.getEditor().getText();
            neueUebung.getItems().setAll(bekannte);
            neueUebung.getEditor().setText(text);
        }
        tage.setItems(FXCollections.observableArrayList(alle.stream().map(LebenRechnung.Satz::datum).distinct()
                .sorted(java.util.Comparator.reverseOrder()).toList()));
        tage.setCellFactory(l -> new TagZelle());
        if (!tage.getItems().isEmpty()) {
            tage.getSelectionModel().select(0); // der neueste Tag mit seinen Sätzen
            tagZeigen(tage.getItems().get(0));
        }
        mitte.getChildren().clear();
        if (alle.isEmpty()) {
            spalte.setOffen(true); // ohne Training: gleich eintragen
            mitte.getChildren().add(LebenBausteine.leer(Sprache.t("Trag rechts deinen ersten Satz ein: Übung, Gewicht, Wiederholungen. Die Seite zeigt dann je"
                    + " Übung deinen Fortschritt und deine Last je Woche oder Monat.",
                    "Log your first set on the right: exercise, weight, reps. The page then shows your progress"
                    + " per exercise and your load per week or month."), () -> {
                        spalte.setOffen(true);
                        neueUebung.requestFocus();
                    }));
            return;
        }
        List<String> auswahl = new ArrayList<>();
        auswahl.add(ALLE);
        auswahl.addAll(bekannte);
        String gewaehlt = uebung.getValue() != null && auswahl.contains(uebung.getValue()) ? uebung.getValue() : ALLE;
        if (!uebung.getItems().equals(auswahl)) {
            uebung.getItems().setAll(auswahl);
        }
        if (!gewaehlt.equals(uebung.getValue())) {
            uebung.setValue(gewaehlt); // löst neuLaden noch einmal aus
            return;
        }
        TrainingZeitraum.Einheit e = einheit.getValue();
        int n = anzahl.getValue() == null ? 8 : anzahl.getValue();
        List<LebenRechnung.Satz> auswahlSaetze = ALLE.equals(gewaehlt) ? alle : alle.stream().filter(x -> x.uebung().equals(gewaehlt)).toList();
        List<TrainingZeitraum.Abschnitt> abschnitte = TrainingZeitraum.abschnitte(auswahlSaetze, dienst.heute(), e, n);
        mitte.getChildren().add(kacheln(alle, abschnitte, e));
        HBox wahlZeile = new HBox(8, Formularbausteine.beschriftung(Sprache.t("Ansicht", "View")), uebung, Formularbausteine.beschriftung(Sprache.t("Zeitraum: letzte", "Period: last")), anzahl,
                einheit);
        wahlZeile.setAlignment(Pos.CENTER_LEFT);
        uebung.setMaxWidth(280);
        mitte.getChildren().add(wahlZeile);
        if (ALLE.equals(gewaehlt)) {
            // Last: wie viel du je Abschnitt bewegst (Gewicht × Wiederholungen × Sätze); Sätze und Tage stehen im Tooltip
            Map<String, Number> last = new LinkedHashMap<>();
            Map<String, String> tipps = new LinkedHashMap<>();
            for (TrainingZeitraum.Abschnitt a : abschnitte) {
                last.put(a.text(), LebenRechnung.runden(a.kg() / 1000.0, 2));
                tipps.put(a.text(), a.text().replace("\n", " ") + ": " + LebenRechnung.zahl(a.kg() / 1000.0, 1) + (Sprache.englisch()
                        ? " t, " + a.saetze() + " sets on " + a.tage() + (a.tage() == 1 ? " day" : " days")
                        : " t, " + a.saetze() + " Sätze an " + a.tage() + (a.tage() == 1 ? " Tag" : " Tagen")));
            }
            javafx.scene.chart.BarChart<String, Number> lastBalken = LebenBausteine.balken(Sprache.t("Tonnen", "Tonnes"), last);
            JetztMarke.kategorie(lastBalken, abschnitte.get(abschnitte.size() - 1).text()); // der letzte Abschnitt enthält heute
            LebenBausteine.balkenTexte(lastBalken, tipps);
            lastBalken.setMinHeight(180);
            VBox.setVgrow(lastBalken, Priority.ALWAYS);
            javafx.scene.Node hilfe = Formularbausteine.erklaert(Formularbausteine.beschriftung(Sprache.t("Last in Tonnen je ", "Load in tonnes per ") + (e == TrainingZeitraum.Einheit.WOCHE
                    ? Sprache.t("Woche", "week") : Sprache.t("Monat", "month"))),
                    Sprache.t("Gewicht × Wiederholungen × Sätze, alle Übungen (ohne 0 kg).", "Weight × reps × sets, all exercises (without 0 kg)."));
            mitte.getChildren().addAll(hilfe, lastBalken);
            return;
        }
        // Eine Übung: eine Linie (geschätztes Maximum je Trainingstag) im gewählten Zeitraum und gestrichelt der Trend
        LocalDate ab = abschnitte.get(0).von();
        Map<LocalDate, Double> e1rm = new LinkedHashMap<>();
        Map<LocalDate, LebenRechnung.Punkt> punkte = new LinkedHashMap<>();
        for (LebenRechnung.Punkt p : LebenRechnung.verlauf(alle, gewaehlt)) {
            if (!p.datum().isBefore(ab)) {
                e1rm.put(p.datum(), p.e1rm());
                punkte.put(p.datum(), p);
            }
        }
        javafx.scene.control.Label satz = new javafx.scene.control.Label(LebenRechnung.kraftSatz(gewaehlt, LebenRechnung.verlauf(alle, gewaehlt)));
        satz.getStyleClass().add("timer-frage");
        satz.setWrapText(true);
        mitte.getChildren().add(satz);
        if (e1rm.isEmpty()) {
            mitte.getChildren().add(Formularbausteine.grauerText(Sprache.t("In diesem Zeitraum hast du diese Übung nicht trainiert. Wähle mehr ",
                    "You did not train this exercise in this period. Choose more ") + e.mehrzahl() + ".")); // e.mehrzahl(): Text aus dem Service
            return;
        }
        Map<String, Map<LocalDate, Double>> linien = new LinkedHashMap<>();
        linien.put(Sprache.t("Deine Kraft (geschätztes Maximum)", "Your strength (estimated max)"), e1rm);
        Map<LocalDate, Double> trend = LebenRechnung.trendLinie(e1rm);
        if (!trend.isEmpty()) {
            linien.put(Sprache.t("Trend", "Trend"), trend);
        }
        javafx.scene.chart.LineChart<Number, Number> verlauf = LebenBausteine.linien("kg", linien);
        TrainingZeitraum.Abschnitt jetzt = abschnitte.get(abschnitte.size() - 1);
        JetztMarke.zeitraum(verlauf, jetzt.von(), jetzt.bis());
        verlauf.getStyleClass().add("mit-prognose");
        verlauf.setMinHeight(180);
        LebenBausteine.punktTexte(verlauf, 0, tag -> {
            LebenRechnung.Punkt p = punkte.get(tag);
            return p == null ? null : TAG.format(tag) + Sprache.t(": schwerster Satz ", ": heaviest set ") + LebenRechnung.zahl(p.bestesKg(), 1)
                    + Sprache.t(" kg, geschätztes Maximum ", " kg, estimated max ") + LebenRechnung.zahl(p.e1rm(), 1) + " kg";
        });
        VBox.setVgrow(verlauf, Priority.ALWAYS);
        javafx.scene.Node hilfe = Formularbausteine.erklaert(Formularbausteine.beschriftung(Sprache.t("Wie lese ich das?", "How do I read this?")),
                Sprache.t("Je Trainingstag: was du einmal schaffen würdest (Epley).\nGestrichelt: Trend. Steigt er, wirst du stärker.",
                        "Per training day: what you could lift once (Epley).\nDashed: trend. If it rises, you are getting stronger."));
        mitte.getChildren().addAll(hilfe, verlauf);
    }

    /**
     * Vier Kacheln (Runde 6): Verbesserung in Prozent (bester Satz je Übung gegen den Abschnitt davor), Trainingstage, neue PRs der letzten
     * 30 Tage und die Dauer je Einheit.
     */
    private GridPane kacheln(List<LebenRechnung.Satz> alle, List<TrainingZeitraum.Abschnitt> abschnitte, TrainingZeitraum.Einheit e) {
        TrainingZeitraum.Abschnitt jetzt = abschnitte.get(abschnitte.size() - 1);
        TrainingZeitraum.Veraenderung[] v = TrainingZeitraum.vergleich(abschnitte).orElse(null);
        String vorher = " " + e.vorher();
        List<VBox> k = new ArrayList<>();
        TrainingZeitraum.Abschnitt davor = abschnitte.size() < 2 ? null : abschnitte.get(abschnitte.size() - 2);
        TrainingZeitraum.Verbesserung besser = davor == null ? new TrainingZeitraum.Verbesserung(null, Map.of())
                : TrainingZeitraum.verbesserung(alle, jetzt, davor);
        VBox staerker = LebenBausteine.kachel(Sprache.t("Verbesserung", "Improvement"), besser.prozent() == null ? "–" : (besser.prozent() > 0 ? "▲ +" : besser.prozent() < 0
                ? "▼ −" : "● ") + LebenRechnung.zahl(Math.abs(besser.prozent()), 1) + " %",
                besser.prozent() == null ? Sprache.t("keine Übung", "no exercise") + vorher
                : besser.jeUebung().size() + (Sprache.englisch() ? (besser.jeUebung().size() == 1 ? " exercise" : " exercises")
                : (besser.jeUebung().size() == 1 ? " Übung" : " Übungen")) + vorher,
                besser.prozent() == null || besser.prozent() == 0 ? null : besser.prozent() > 0 ? "leben-plus" : "leben-minus");
        javafx.scene.control.Tooltip.install(staerker, TooltipFabrik.neu(Sprache.t("Bester Satz je Übung (geschätztes Maximum) ", "Best set per exercise (estimated max) ") + e.jetzt()
                + Sprache.t(" gegen ", " vs. ")
                + e.vorher().replace("zu ", "") // bleibt deutsch: Text aus TrainingZeitraum (Service)
                + Sprache.t(", gemittelt über die Übungen, die in beiden vorkommen.", ", averaged over the exercises that appear in both.")
                + (besser.jeUebung().isEmpty() ? "" : "\n" + String.join("\n", besser.jeUebung().entrySet().stream()
                .map(x -> x.getKey() + ": " + (x.getValue() > 0 ? "+" : x.getValue() < 0 ? "−" : "±") + Math.abs(x.getValue()) + " %").toList()))));
        k.add(staerker);
        k.add(kachel(Sprache.t("Trainingstage", "Training days"), String.valueOf(jetzt.tage()), v == null ? null : v[2], vorher + " ("
                + (v == null ? 0 : (int) v[2].vorher()) + ")"));
        List<LebenRechnung.Bestwert> neu = LebenRechnung.neueBestwerte(alle, dienst.heute(), 30);
        VBox best = LebenBausteine.kachel(Sprache.t("Neue PRs", "New PRs"), String.valueOf(neu.size()), Sprache.t("in 30 Tagen", "in 30 days"), neu.isEmpty() ? null : "leben-plus");
        if (!neu.isEmpty()) {
            javafx.scene.control.Tooltip.install(best, TooltipFabrik.neu(Sprache.t("Neue PRs (persönliche Bestwerte) in den letzten 30 Tagen:\n", "New PRs (personal bests) in the last 30 days:\n") + String.join("\n",
                    neu.stream().map(b -> b.uebung() + ": " + LebenRechnung.zahl(b.kg(), 1) + " kg").toList())));
        }
        k.add(best);
        Optional<Integer> dauerJetzt = TrainingZeitraum.dauerJeEinheit(alle, jetzt);
        Optional<Integer> dauerVorher = davor == null ? Optional.empty() : TrainingZeitraum.dauerJeEinheit(alle, davor);
        String dauerZeile = dauerJetzt.isEmpty() ? Sprache.t("Dauer beim Satz eintragen", "Enter the duration with a set") : dauerVorher.map(d -> {
            int diff = dauerJetzt.get() - d;
            return (diff > 0 ? "▲ " : diff < 0 ? "▼ " : "● ") + LebenRechnung.stunden(Math.abs(diff)) + vorher;
        }).orElse(Sprache.t("je Trainingstag", "per training day"));
        VBox dauerKachel = LebenBausteine.kachel(Sprache.t("Dauer je Einheit", "Duration per session"),dauerJetzt.map(LebenRechnung::stunden).orElse("–"), dauerZeile, null);
        javafx.scene.control.Tooltip.install(dauerKachel, TooltipFabrik.neu(Sprache.t("Schnitt ", "Average ") + e.jetzt() + Sprache.t(". Dauer beim Satz eintragen (freiwillig).",
                ". Enter the duration with a set (optional).")));
        k.add(dauerKachel);
        return LebenBausteine.kachelReihe(k);
    }

    /** Eine Kachel mit der Veränderung zum Abschnitt davor (▲ grün, ▼ rot, nie nur Farbe). */
    private static VBox kachel(String titel, String wert, TrainingZeitraum.Veraenderung v, String zeile) {
        boolean farbig = v != null && v.prozent() != null && v.prozent() != 0;
        return LebenBausteine.kachel(titel, wert, v == null ? zeile.strip() : v.text() + zeile, farbig ? (v.prozent() > 0 ? "leben-plus" : "leben-minus") : null);
    }

    /** Erster Eintrag der Auswahl: alle Übungen zusammen (Wochenlast). */
    static final String ALLE = Sprache.t("Alle Übungen (Last)", "All exercises (load)");

    /** Ein Trainingstag mit ✕ (löscht alle Sätze dieses Tages). */
    private final class TagZelle extends ListCell<LocalDate> {
        @Override
        protected void updateItem(LocalDate d, boolean leer) {
            super.updateItem(d, leer);
            if (leer || d == null) {
                setText(null);
                setGraphic(null);
                return;
            }
            setText(TAG.format(d));
            Button weg = Formularbausteine.symbolKnopf(Symbole.ENTFERNEN, Sprache.t("Training dieses Tages löschen", "Delete this day's training"), Formularbausteine.SYMBOL_ROT);
            weg.setOnAction(e -> {
                if (Formularbausteine.loeschen(de.studienplaner.service.RueckfrageText.tagLoeschen(Sprache.t("Training", "Training"), TAG.format(d)))) {
                    dienst.trainingLoeschen(profilId, d);
                    neuLaden();
                }
            });
            setGraphic(weg);
            setContentDisplay(javafx.scene.control.ContentDisplay.RIGHT);
        }
    }

    ComboBox<String> uebungFuerTest() {
        return uebung;
    }

    VBox mitteFuerTest() {
        return mitte;
    }

    ComboBox<String> neueUebungFuerTest() {
        return neueUebung;
    }

    TextField[] zahlenFuerTest() {
        return new TextField[] {kg, wdh, saetze};
    }
}
